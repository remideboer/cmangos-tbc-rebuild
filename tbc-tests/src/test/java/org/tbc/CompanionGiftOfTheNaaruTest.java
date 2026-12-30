package org.tbc;

import org.junit.jupiter.api.Test;
import org.tbc.bdd.WowClientDouble;
import org.tbc.world.companion.CompanionBehavior;
import org.tbc.world.companion.role.CompanionRole;
import org.tbc.world.entity.Creature;
import org.tbc.world.entity.Player;
import org.tbc.world.net.wow8606.UpdateFields;
import org.tbc.world.spell.AuraEngine;
import org.tbc.world.spell.SpellEngine;
import org.tbc.world.world.Account;
import org.tbc.world.world.World;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Draenei companion with Gift of the Naaru (Spell.dbc 28880: APPLY_AURA + PERIODIC_HEAL, 15 s,
 * RecoveryTime 180 s). Context pack companion-spell-classification: not a buff, a heal below 50%,
 * and the normal buffs on the same bar keep working.
 */
class CompanionGiftOfTheNaaruTest {
    private static final Account ACC =
            new Account(1, "PLAYER", new byte[40], 3, 1, "Win", "x86");
    private static final int GIFT = 28880;
    private static final int RACE_DRAENEI = 11;

    @Test
    void fullHealthGetsNoGiftButTheNormalBuffStillLands() {
        World world = World.inMemory();
        giftFromSpellDbc(world);
        Player owner = draeneiSetup(world, SpellEngine.POWER_WORD_FORTITUDE);
        Creature body = owner.companion.worldBody();

        for (int i = 0; i < 6; i++) {
            CompanionBehavior.tick(world, owner, 1_600);
        }

        assertFalse(owner.hasAura(GIFT), "Gift of the Naaru is not a buff");
        assertFalse(body.hasAura(GIFT));
        assertTrue(owner.companion.snapshot().cooldowns.isSpellReady(GIFT, world.nowMs()), "never cast");
        assertTrue(body.hasAura(SpellEngine.POWER_WORD_FORTITUDE) || owner.hasAura(SpellEngine.POWER_WORD_FORTITUDE),
                "Fortitude is still cast as a buff");
    }

    @Test
    void ownerBelowHalfGetsOneGiftThenThreeMinutesNothing() {
        World world = World.inMemory();
        giftFromSpellDbc(world);
        Player owner = draeneiSetup(world, 0);

        owner.setHealth(40);
        CompanionBehavior.tick(world, owner, 50);

        assertTrue(owner.hasAura(GIFT), "owner at 20% gets the HoT");
        long cast = world.nowMs();
        Player snap = owner.companion.snapshot();
        assertFalse(snap.cooldowns.isSpellReady(GIFT, cast + 179_000), "180 s RecoveryTime");
        assertTrue(snap.cooldowns.isSpellReady(GIFT, cast + 180_001));
    }

    /** Gift of the Naaru as cMaNGOS spell_template exports it (instant here; 1.5 s in Spell.dbc). */
    private static void giftFromSpellDbc(World world) {
        world.spells.catalog.putTemplate(GIFT, SpellEngine.EFFECT_APPLY_AURA, AuraEngine.SPELL_AURA_PERIODIC_HEAL, 2, 0,
                10, 10, 40f, 0, 1_500, 180_000, 15_000,
                0, 0, 0, 0, 0, 0, 0, 0, 0, 0,
                0, 0, 0, 3_000, 0, 0);
    }

    private static Player draeneiSetup(World world, int extraSpell) {
        WowClientDouble client = new WowClientDouble();
        client.connect(ACC);
        Player created = world.characters.create(ACC.id(), "Owner", 1, 1, 0, 1, 1, 1, 1, 0, world.objectMgr);
        client.login(world, created.guid);
        Player owner = client.session().player();
        Player alt = world.characters.create(ACC.id(), "Naaru", RACE_DRAENEI, Player.CLASS_PALADIN, 0, 1, 1, 1, 1, 0,
                world.objectMgr);
        alt.spells.add(GIFT);
        alt.actionButtons[0] = GIFT;
        if (extraSpell != 0) {
            alt.spells.add(extraSpell);
            alt.actionButtons[1] = extraSpell;
        }
        alt.setInt(UpdateFields.UNIT_FIELD_POWER1, 2000);
        alt.setInt(UpdateFields.UNIT_FIELD_MAXPOWER1, 2000);
        world.characters.save(alt);
        world.companions.summon(world, owner, "Naaru");
        world.companions.setRole(owner, 0, CompanionRole.DPS);
        Creature body = owner.companion.worldBody();
        body.setInt(UpdateFields.UNIT_FIELD_MAXHEALTH, 200);
        body.setHealth(200);
        body.setInt(UpdateFields.UNIT_FIELD_MAXPOWER1, 2000);
        body.setInt(UpdateFields.UNIT_FIELD_POWER1, 2000);
        owner.companion.snapshot().setInt(UpdateFields.UNIT_FIELD_MAXPOWER1, 2000);
        owner.companion.snapshot().setInt(UpdateFields.UNIT_FIELD_POWER1, 2000);
        owner.setInt(UpdateFields.UNIT_FIELD_MAXHEALTH, 200);
        owner.setHealth(200);
        return owner;
    }
}
