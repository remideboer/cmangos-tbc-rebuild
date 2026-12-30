package org.tbc;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.tbc.common.WowBuffer;
import org.tbc.world.entity.Creature;
import org.tbc.world.entity.Player;
import org.tbc.world.net.wow8606.Opcodes;
import org.tbc.world.net.wow8606.UpdateFields;
import org.tbc.world.spell.SpellEngine;
import org.tbc.world.world.MeleeHitService;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** TP-SL34-248 and 249 (D-32): an enemy that kills a companion goes on with the next one it hates. */
class CompanionFallsTest extends NpcScriptFixture {
    private static final int POISON = 99_103;
    private static final int WOUNDED = 6_000;

    private Creature body;

    @BeforeEach
    void companion() {
        Player alt = world.characters.create(client.session().account().id(), "Helper", 1, 1, 0, 1, 1, 1, 1, 0,
                world.objectMgr);
        world.characters.save(alt);
        world.companions.summon(world, p, "Helper");
        body = p.companion.worldBody();
    }

    @Test
    void aSwingThatKillsTheCompanionTurnsTheEnemyToThePlayer() {
        Creature foe = fightsTheCompanion(true);
        kill(foe);
        assertGoesOnWithThePlayer(foe);
    }

    /** Another enemy that was on the same companion keeps fighting as well. */
    @Test
    void theOthersOnTheCompanionGoOnToo() {
        Creature killer = fightsTheCompanion(true);
        Creature other = fightsTheCompanion(true);
        kill(killer);
        assertGoesOnWithThePlayer(other);
    }

    @Test
    void aPoisonThatKillsTheCompanionTurnsTheEnemyToThePlayer() {
        world.spells.catalog.putTemplate(POISON, SpellEngine.EFFECT_APPLY_AURA, SpellEngine.SPELL_AURA_PERIODIC_DAMAGE, 1, 0,
                50, 50, 100f, 0, 0, 0, 60_000, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 1_000, 0, 0);
        Creature foe = fightsTheCompanion(true);
        foe.setInt(UpdateFields.UNIT_FIELD_BASEATTACKTIME, 600_000);
        foe.meleeCooldownMs = 600_000;
        world.creatureCast(foe, body, POISON);
        body.setHealth(1);
        for (int i = 0; i < 100 && body.alive(); i++) {
            run(100);
        }
        assertGoesOnWithThePlayer(foe);
    }

    /** A companion that is sent away in the middle of the fight leaves the enemy with the player. */
    @Test
    void aCompanionThatIsDismissedLeavesTheEnemyWithThePlayer() {
        Creature foe = fightsTheCompanion(true);
        world.companions.dismiss(world, p);
        run(300);
        assertGoesOnWithThePlayer(foe);
    }

    @Test
    void withNobodyLeftToHateItGoesHomeAndHeals() {
        Creature foe = fightsTheCompanion(false);
        kill(foe);
        assertFalse(foe.inCombat);
        assertEquals(HEALTH, foe.health());
    }

    private Creature fightsTheCompanion(boolean hatesPlayer) {
        Creature foe = npc(MONSTER, 2);
        foe.threatManager.add(body, 500f);
        if (hatesPlayer) {
            foe.threatManager.add(p, 50f);
        }
        foe.inCombat = true;
        foe.victim = body.guid;
        foe.lastHitMs = world.nowMs();
        foe.combatStartX = foe.x;
        foe.combatStartY = foe.y;
        foe.motion.moveChase(body);
        foe.setHealth(WOUNDED);
        run(200);
        assertEquals(body.guid, foe.victim);
        return foe;
    }

    private void kill(Creature foe) {
        for (int i = 0; i < 100 && body.alive(); i++) {
            body.setHealth(1);
            MeleeHitService.applyCreatureVsCreature(world, foe, body);
        }
    }

    private void assertGoesOnWithThePlayer(Creature foe) {
        assertTrue(foe.inCombat, "it gave up the fight");
        assertEquals(p.guid, foe.victim);
        foe.setInt(UpdateFields.UNIT_FIELD_BASEATTACKTIME, 1_000);
        foe.meleeCooldownMs = 0;
        run(6_000);
        assertTrue(foe.health() < HEALTH, "it is back at full health");
        assertTrue(turnedToThePlayerOnTheWire(foe), "the client shows it turning to the player");
        assertTrue(swingsAtThePlayer(foe) >= 3, "it swings at the player");
    }

    private long swingsAtThePlayer(Creature foe) {
        return packets(Opcodes.SMSG_ATTACKERSTATEUPDATE).stream().map(WowBuffer::new).filter(b -> {
            b.getU32();
            return b.getPackedGuid() == foe.guid && b.getPackedGuid() == p.guid;
        }).count();
    }

    private boolean turnedToThePlayerOnTheWire(Creature foe) {
        return packets(Opcodes.SMSG_ATTACKSTART).stream().map(WowBuffer::new)
                .anyMatch(b -> b.getU64() == foe.guid && b.getU64() == p.guid);
    }
}
