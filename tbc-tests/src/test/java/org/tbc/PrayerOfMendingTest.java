package org.tbc;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.tbc.bdd.WowClientDouble;
import org.tbc.common.WowBuffer;
import org.tbc.world.entity.Creature;
import org.tbc.world.entity.Group;
import org.tbc.world.entity.Player;
import org.tbc.world.entity.Unit;
import org.tbc.world.net.wow8606.Opcodes;
import org.tbc.world.net.wow8606.UpdateFields;
import org.tbc.world.spell.AuraEngine;
import org.tbc.world.spell.SpellEngine;
import org.tbc.world.world.World;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** TP-SL26-347, 351 and 353, TP-SL34-171: auras that act when their holder is hurt and then jump. */
class PrayerOfMendingTest extends NpcScriptFixture {
    private static final int PRAYER = 33076;
    private static final int MENDING = 41635;
    private static final int HEAL = 33110;
    private static final int STARE = 43593;
    private static final int STARE_HARM = 43594;
    private static final int WORTH = 800;

    private Player mate;

    @BeforeEach
    void priest() {
        spell(PRAYER, SpellEngine.EFFECT_TRIGGER_SPELL_WITH_VALUE, 0, WORTH, MENDING, 100f);
        spell(MENDING, SpellEngine.EFFECT_APPLY_AURA, AuraEngine.SPELL_AURA_RAID_PROC_FROM_CHARGE_WITH_VALUE, 0, 0, 20f);
        spell(HEAL, SpellEngine.EFFECT_HEAL, 0, 0, 0, 100f);
        spell(STARE, SpellEngine.EFFECT_APPLY_AURA, AuraEngine.SPELL_AURA_RAID_PROC_FROM_CHARGE, 0, 0, 20f);
        spell(STARE_HARM, SpellEngine.EFFECT_SCHOOL_DAMAGE, 0, 70, 0, 100f);
        p.spells.add(PRAYER);
        mate = enter(new World.Account(2, "MATE", new byte[40], 3, 1, "Win", "x86"), "Mate", 1).session().player();
        mate.x = p.x + 5;
        mate.y = p.y;
        mate.z = p.z;
        Group group = new Group();
        group.members.addAll(List.of(p, mate));
        p.group = group;
        mate.group = group;
        p.setHealth(400_000);
        mate.setHealth(300_000);
        client.clear();
    }

    @Test
    void aHitHealsForWhatThePriestCastAndSendsThePrayerOn() {
        client.castSpell(world, PRAYER, 1, p.guid);
        run(200);
        assertEquals(5, charges(p));
        assertEquals(400_000, p.health(), "nothing happens before the priest is hurt");

        hurt(p, 1_000);

        assertEquals(400_000 - 1_000 + WORTH, p.health());
        assertEquals(WORTH, healLogged(p));
        assertFalse(p.hasAura(MENDING));
        assertEquals(4, charges(mate));
        run(5_000);
        assertEquals(4, charges(mate), "it waits for the next hit");
        assertEquals(300_000, mate.health());

        hurt(mate, 500);

        assertEquals(300_000 - 500 + WORTH, mate.health(), "the worth of the cast travels along");
        assertEquals(3, charges(p));
    }

    @Test
    void theLastChargeHealsAndEnds() {
        client.castSpell(world, PRAYER, 1, p.guid);
        run(200);
        for (int i = 0; i < 5; i++) {
            hurt(i % 2 == 0 ? p : mate, 1_000);
        }
        assertFalse(p.hasAura(MENDING));
        assertFalse(mate.hasAura(MENDING));
        assertEquals(400_000 - 3 * 1_000 + 3 * WORTH, p.health());
    }

    @Test
    void outOfReachOrAloneItOnlyHeals() {
        mate.x = p.x + 25;
        client.castSpell(world, PRAYER, 1, p.guid);
        run(200);
        hurt(p, 1_000);
        assertFalse(p.hasAura(MENDING));
        assertFalse(mate.hasAura(MENDING));
        assertEquals(399_800, p.health());
    }

    @Test
    void aSecondCastTakesThePrayerFromTheFirst() {
        client.castSpell(world, PRAYER, 1, p.guid);
        run(12_000);
        client.castSpell(world, PRAYER, 2, mate.guid);
        run(200);
        assertTrue(mate.hasAura(MENDING));
        assertFalse(p.hasAura(MENDING));
    }

    @Test
    void thePriceOfAnAbilityIsNotAHit() {
        client.castSpell(world, PRAYER, 1, p.guid);
        run(200);
        p.payHealth(500);
        run(200);
        assertTrue(p.hasAura(MENDING));
    }

    @Test
    void aColdStareHurtsAndMovesOn() {
        Creature hawk = npc(MONSTER, 10);
        world.spells.apply(hawk, p, world.spells.info(STARE), world.nowMs());
        run(200);
        hurt(p, 1_000);
        assertEquals(400_000 - 1_000 - 70, p.health());
        assertFalse(p.hasAura(STARE));
        assertTrue(mate.hasAura(STARE));
    }

    @Test
    void aCompanionTakesThePrayerOverAndIsHealed() {
        p.group = null;
        world.characters.create(ACC.id(), "Helper", 1, 1, 0, 1, 1, 1, 1, 0, world.objectMgr);
        world.companions.summon(world, p, "Helper");
        Creature body = p.companion.worldBody();
        body.setInt(UpdateFields.UNIT_FIELD_MAXHEALTH, 50_000);
        body.setHealth(20_000);
        client.castSpell(world, PRAYER, 1, p.guid);
        run(200);

        hurt(p, 1_000);

        assertEquals(4, charges(body));

        hurt(body, 1_000);

        assertEquals(20_000 - 1_000 + WORTH, body.health());
        assertEquals(WORTH, healLogged(body));
        assertEquals(3, charges(p));
    }

    private void hurt(Unit unit, int damage) {
        client.clear();
        unit.setHealth(unit.health() - damage);
        run(100);
    }

    private static int charges(Unit unit) {
        return unit.auras.stream().filter(a -> a.spellId() == MENDING).mapToInt(Unit.Aura::stacks).findFirst().orElse(0);
    }

    private int healLogged(Unit unit) {
        WowBuffer log = new WowBuffer(client.payload(Opcodes.SMSG_SPELLHEALLOG));
        assertEquals(unit.guid, log.getPackedGuid());
        assertEquals(unit.guid, log.getPackedGuid());
        assertEquals(HEAL, log.getU32());
        return (int) log.getU32();
    }

    private void spell(int id, int effect, int aura, int amount, int trigger, float range) {
        world.spells.putTemplate(id, effect, aura, 2, 0, amount, amount, range, 0, 0, 0, 30_000,
                0, 0, 0, 0, 0, 0, 0, 0, 0, 0, trigger, 0, 0);
    }
}
