package org.tbc;

import org.junit.jupiter.api.Test;
import org.tbc.bdd.WowClientDouble;
import org.tbc.world.companion.CompanionBehavior;
import org.tbc.world.companion.role.CompanionRole;
import org.tbc.world.entity.Creature;
import org.tbc.world.entity.Player;
import org.tbc.world.net.wow8606.UpdateFields;
import org.tbc.world.spell.SpellEngine;
import org.tbc.world.spell.SpellInfo;
import org.tbc.world.world.Account;
import org.tbc.world.world.World;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Companion casts follow the represented character's SpellCooldowns (context pack companion-cooldowns):
 * RecoveryTime is registered on the snapshot after a cast and checked before a bar spell is picked;
 * the cast gate (Companion.castCooldownMs) spaces casts; cooldowns survive dismiss + summon.
 */
class CompanionCooldownTest {
    private static final Account ACC =
            new Account(1, "PLAYER", new byte[40], 3, 1, "Win", "x86");
    private static final int RECOVERY_MS = 10_000;
    /** Flash of Light rank 1, used as a second heal sharing a category. */
    private static final int SECOND_HEAL = 19750;
    private static final int SHARED_CATEGORY = 900;

    @Test
    void healIsNotRecastDuringItsRecoveryTime() {
        World world = World.inMemory();
        instantHolyLight(world, RECOVERY_MS);
        Player owner = healerSetup(world);

        CompanionBehavior.tick(world, owner, 50);
        assertTrue(owner.health() > 40, "first heal lands");
        assertFalse(owner.companion.snapshot().cooldowns.isSpellReady(SpellEngine.HOLY_LIGHT, world.nowMs()),
                "RecoveryTime registered on the represented character");

        injure(owner);
        CompanionBehavior.tick(world, owner, 2000);
        CompanionBehavior.tick(world, owner, 50);
        assertEquals(40, owner.health(), "no recast while Holy Light is on cooldown");

        world.advanceMs(RECOVERY_MS + 1);
        CompanionBehavior.tick(world, owner, 50);
        assertTrue(owner.health() > 40, "heals again once the cooldown has expired");
    }

    @Test
    void castGateBlocksASecondCastRightAfterTheFirst() {
        World world = World.inMemory();
        instantHolyLight(world, 0);
        Player owner = healerSetup(world);

        CompanionBehavior.tick(world, owner, 50);
        assertTrue(owner.health() > 40);
        injure(owner);
        CompanionBehavior.tick(world, owner, 100);
        assertEquals(40, owner.health(), "global cooldown between casts");

        CompanionBehavior.tick(world, owner, 1500);
        assertTrue(owner.health() > 40, "casts again after the global cooldown");
    }

    @Test
    void cooldownSurvivesDismissAndSummon() {
        World world = World.inMemory();
        instantHolyLight(world, RECOVERY_MS);
        Player owner = healerSetup(world);
        CompanionBehavior.tick(world, owner, 50);
        assertTrue(owner.health() > 40);

        world.companions.dismiss(world, owner);
        world.companions.summon(world, owner, "Healer");
        world.companions.setRole(owner, 0, CompanionRole.HEALER);
        refill(owner);
        injure(owner);

        assertFalse(owner.companion.snapshot().cooldowns.isSpellReady(SpellEngine.HOLY_LIGHT, world.nowMs()),
                "cooldown kept on the saved snapshot");
        CompanionBehavior.tick(world, owner, 2000);
        CompanionBehavior.tick(world, owner, 50);
        assertEquals(40, owner.health(), "re-summoned companion still waits");
    }


    @Test
    void sharedCategoryBlocksTheOtherSpellToo() {
        World world = World.inMemory();
        instantHolyLight(world, 0);
        SpellInfo hl = world.spells.catalog.info(SpellEngine.HOLY_LIGHT);
        world.spells.catalog.putTemplate(SECOND_HEAL, hl.effect(), hl.aura(), hl.school(), hl.mana(),
                hl.minDmg(), hl.maxDmg(), hl.maxRange(), 0, hl.gcdMs(), 0, 0,
                0, 0, 0, 0, 0, 0, 0, 0, 0, 0);
        world.spells.categories.put(SpellEngine.HOLY_LIGHT, SHARED_CATEGORY, RECOVERY_MS);
        world.spells.categories.put(SECOND_HEAL, SHARED_CATEGORY, RECOVERY_MS);
        Player owner = healerSetup(world, SECOND_HEAL);

        CompanionBehavior.tick(world, owner, 50);
        assertTrue(owner.health() > 40, "first heal lands");

        injure(owner);
        CompanionBehavior.tick(world, owner, 2000);
        CompanionBehavior.tick(world, owner, 50);
        assertEquals(40, owner.health(), "both heals share the category cooldown");

        world.advanceMs(RECOVERY_MS + 1);
        CompanionBehavior.tick(world, owner, 50);
        assertTrue(owner.health() > 40, "category cooldown expired");
    }

    /** Holy Light as an instant heal with the given RecoveryTime (Spell.dbc layout via putTemplate). */
    private static void instantHolyLight(World world, int recoveryMs) {
        SpellInfo hl = world.spells.catalog.info(SpellEngine.HOLY_LIGHT);
        world.spells.catalog.putTemplate(SpellEngine.HOLY_LIGHT, hl.effect(), hl.aura(), hl.school(), hl.mana(),
                hl.minDmg(), hl.maxDmg(), hl.maxRange(), 0, hl.gcdMs(), recoveryMs, 0,
                0, 0, 0, 0, 0, 0, 0, 0, 0, 0);
    }

    private static Player healerSetup(World world) {
        return healerSetup(world, 0);
    }

    private static Player healerSetup(World world, int extraSpell) {
        WowClientDouble client = new WowClientDouble();
        client.connect(ACC);
        Player created = world.characters.create(ACC.id(), "Owner", 1, 1, 0, 1, 1, 1, 1, 0, world.objectMgr);
        client.login(world, created.guid);
        Player owner = client.session().player();
        Player alt = world.characters.create(ACC.id(), "Healer", 1, Player.CLASS_PALADIN, 0, 1, 1, 1, 1, 0,
                world.objectMgr);
        alt.spells.add(SpellEngine.HOLY_LIGHT);
        alt.actionButtons[0] = SpellEngine.HOLY_LIGHT;
        if (extraSpell != 0) {
            alt.spells.add(extraSpell);
            alt.actionButtons[1] = extraSpell;
        }
        alt.setInt(UpdateFields.UNIT_FIELD_POWER1, 2000);
        alt.setInt(UpdateFields.UNIT_FIELD_MAXPOWER1, 2000);
        world.characters.save(alt);
        world.companions.summon(world, owner, "Healer");
        world.companions.setRole(owner, 0, CompanionRole.HEALER);
        refill(owner);
        owner.setInt(UpdateFields.UNIT_FIELD_MAXHEALTH, 200);
        injure(owner);
        return owner;
    }

    private static void refill(Player owner) {
        Creature body = owner.companion.worldBody();
        body.setInt(UpdateFields.UNIT_FIELD_MAXHEALTH, 200);
        body.setHealth(200);
        body.setInt(UpdateFields.UNIT_FIELD_MAXPOWER1, 2000);
        body.setInt(UpdateFields.UNIT_FIELD_POWER1, 2000);
        owner.companion.snapshot().setInt(UpdateFields.UNIT_FIELD_MAXPOWER1, 2000);
        owner.companion.snapshot().setInt(UpdateFields.UNIT_FIELD_POWER1, 2000);
    }

    private static void injure(Player owner) {
        owner.setHealth(40);
        refill(owner);
    }
}
