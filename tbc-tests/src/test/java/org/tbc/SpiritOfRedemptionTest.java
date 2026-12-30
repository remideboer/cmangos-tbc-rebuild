package org.tbc;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.tbc.world.entity.Creature;
import org.tbc.world.entity.Item;
import org.tbc.world.entity.Player;
import org.tbc.world.net.wow8606.UpdateFields;
import org.tbc.world.spell.AuraEngine;
import org.tbc.world.spell.AuraTargets;
import org.tbc.world.spell.SpellEngine;
import org.tbc.world.world.CreatureCasts;
import org.tbc.world.world.SpiritOfRedemption;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** TP-SL34-506 to 508: a priest with the talent heals for fifteen seconds after the deadly blow. */
class SpiritOfRedemptionTest extends NpcScriptFixture {
    private static final int AURA = SpellEngine.EFFECT_APPLY_AURA;
    private static final int TALENT = 20711;
    private static final int SPIRIT = 27827;
    private static final int UNTOUCHED = 27792;
    private static final int ROOTED = 27795;
    private static final int FORM = 32;
    private static final int DEADLY = 74_200;
    private static final int FULL = 1_000;

    @BeforeEach
    void priest() {
        p.clazz = 5;
        p.spells.add(TALENT);
        p.setInt(UpdateFields.UNIT_FIELD_MAXHEALTH, FULL);
        p.setHealth(FULL);
        p.powerType = Player.POWER_MANA;
        p.setInt(UpdateFields.UNIT_FIELD_MAXPOWER1, FULL);
        put(SPIRIT, 15_000, AuraEngine.SPELL_AURA_MOD_SHAPESHIFT, FORM, 0, 0);
        put(UNTOUCHED, 0, AuraEngine.SPELL_AURA_MOD_UNATTACKABLE, 0, AuraEngine.SPELL_AURA_MOD_ROOT, 0);
        put(ROOTED, 0, AuraEngine.SPELL_AURA_MOD_PACIFY, 0, AuraEngine.SPELL_AURA_SPIRIT_OF_REDEMPTION, 0);
        spell(DEADLY, SpellEngine.EFFECT_SCHOOL_DAMAGE, 0, 5 * FULL);
    }

    /** TP-SL34-506 */
    @Test
    void aDeadlyBlowLeavesASpiritThatDiesFifteenSecondsLater() {
        Item robe = new Item(world.nextItemGuid(), 90_100);
        robe.slot = 4;
        robe.maxDurability = 100;
        robe.durability = 100;
        p.items.put((int) robe.guid, robe);
        Creature foe = npc(MONSTER, 10);
        struck(foe);
        assertTrue(p.alive());
        assertEquals(FULL, p.health());
        assertEquals(FULL, p.power());
        assertEquals(FORM, p.shapeshiftForm());
        assertTrue(p.rooted());
        assertEquals(90, robe.durability, "the blow costs durability");
        assertEquals(FULL, client.valuesField(p.guid, UpdateFields.UNIT_FIELD_HEALTH));

        struck(foe);
        step(14_000);
        assertEquals(FULL, p.health(), "nobody can hurt a spirit");
        assertTrue(foe.victim != p.guid);
        assertEquals(0, p.deathTimerEndsAtMs);

        client.clear();
        step(2_000);
        assertFalse(p.alive());
        assertEquals(0, p.shapeshiftForm());
        assertTrue(p.deathTimerEndsAtMs > 0, "the window to release the spirit");
        assertEquals(90, robe.durability, "and the end does not");
        assertEquals(0, client.valuesField(p.guid, UpdateFields.UNIT_FIELD_HEALTH));
    }

    /** TP-SL34-507 */
    @Test
    void withoutTheTalentTheBlowKills() {
        p.spells.remove(Integer.valueOf(TALENT));
        struck(npc(MONSTER, 10));
        assertFalse(p.alive());
        assertFalse(p.shapeshiftForm() == FORM);
    }

    /** TP-SL34-508: nobody escapes death by logging out. */
    @Test
    void whoLogsOutAsASpiritIsDead() {
        struck(npc(MONSTER, 10));
        assertEquals(FORM, p.shapeshiftForm());
        long guid = p.guid;
        client.session().logout(world, true);
        client.login(world, guid);
        Player back = client.session().player();
        assertTrue(back.ghost);
        assertFalse(back.hasAura(SPIRIT));
        assertFalse(back.hasAura(UNTOUCHED));
    }

    private void struck(Creature foe) {
        step(100);
        client.clear();
        new CreatureCasts(world, map).cast(foe, p, DEADLY);
        step(100);
    }

    /** What SessionTicks does once per world step. */
    private void step(int ms) {
        for (int t = 0; t < ms; t += 100) {
            run(100);
            SpiritOfRedemption.step(world, p);
            world.spells.rules.talentAuras.tick(world.spells, map, p, world.nowMs());
        }
    }

    private void put(int id, int lastsMs, int first, int misc, int second, int misc2) {
        world.spells.catalog.putTemplate(id, AURA, first, 1, 0, 1, 1, 0f, 0, 0, 0, lastsMs,
                second == 0 ? 0 : AURA, second, 1, 1, 0, 0, 0, 0, 0, 0, misc, misc2, 0);
        world.spells.rules.auraTargets.put(id, new AuraTargets.Row(0, 0, 0, new int[] {AURA, AURA, 0},
                new int[] {1, 1, 0}, new int[3]));
    }
}
