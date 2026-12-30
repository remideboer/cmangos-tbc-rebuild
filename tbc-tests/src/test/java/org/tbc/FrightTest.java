package org.tbc;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.tbc.common.WowBuffer;
import org.tbc.world.companion.CompanionBehavior;
import org.tbc.world.entity.Creature;
import org.tbc.world.entity.Player;
import org.tbc.world.entity.Unit;
import org.tbc.world.net.wow8606.MovementInfo;
import org.tbc.world.net.wow8606.Opcodes;
import org.tbc.world.net.wow8606.UpdateFields;
import org.tbc.world.spell.AuraEngine;
import org.tbc.world.spell.SpellEngine;
import org.tbc.world.world.Teleports;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** TP-SL34-345 to 349: who is feared runs about, who is confused staggers, and the player gets the reins back after. */
class FrightTest extends NpcScriptFixture {
    private static final int SCARE = 99_371;
    private static final int SCARE_MS = 8_000;

    private Creature foe;
    private float homeX;
    private float homeY;
    /** The furthest the unit under test got from home, and the furthest it went in a tenth of a second. */
    private double furthest;
    private double longestStep;

    @BeforeEach
    void enemy() {
        foe = npc(MONSTER, 2);
        foe.setInt(UpdateFields.UNIT_FIELD_MAXHEALTH, 1_000_000);
        foe.setHealth(1_000_000);
        homeX = p.x;
        homeY = p.y;
    }

    private void scare(Unit who, int aura) {
        world.spells.catalog.putTemplate(SCARE, SpellEngine.EFFECT_APPLY_AURA, aura, 1, 0, 1, 1, 100f, 0, 0, 0, SCARE_MS,
                0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0);
        client.clear();
        world.creatureCast(foe, who, SCARE);
    }

    private void watch(Unit who, int ms) {
        for (int t = 0; t < ms; t += 100) {
            float x = who.x;
            float y = who.y;
            run(100);
            CompanionBehavior.tick(world, p, 100);
            longestStep = Math.max(longestStep, Math.hypot(who.x - x, who.y - y));
            furthest = Math.max(furthest, Math.hypot(who.x - homeX, who.y - homeY));
        }
    }

    /** What the client was told about the control of its own character, in order. */
    private List<Integer> reins() {
        return packets(Opcodes.SMSG_CLIENT_CONTROL_UPDATE).stream().map(WowBuffer::new)
                .filter(b -> b.getPackedGuid() == p.guid).map(WowBuffer::getU8).toList();
    }

    private long moves(long guid) {
        return packets(Opcodes.SMSG_MONSTER_MOVE).stream().filter(b -> new WowBuffer(b).getPackedGuid() == guid).count();
    }

    /** TP-SL34-345 */
    @Test
    void aFearedPlayerRunsAboutAndGetsTheReinsBack() {
        scare(p, AuraEngine.SPELL_AURA_MOD_FEAR);
        watch(p, 100);
        assertEquals(List.of(0), reins());
        assertTrue((client.valuesField(p.guid, UpdateFields.UNIT_FIELD_FLAGS) & Unit.UNIT_FLAG_FLEEING) != 0);
        p.runner.motion.rng(() -> 0.9);
        watch(p, SCARE_MS - 600);
        assertTrue(furthest > 8, "ran " + furthest);
        assertEquals(p.runSpeed() / 10, longestStep, 0.05);
        assertTrue(moves(p.guid) > 0, "the client sees it");

        float x = p.x;
        client.heartbeat(world, homeX - 5, homeY, p.z, 0f);
        assertEquals(x, p.x, "the client has no say in it");

        watch(p, 1_000);
        assertEquals(List.of(0, 1), reins());
        x = p.x;
        watch(p, 3_000);
        assertEquals(x, p.x, "stands still");
        client.heartbeat(world, x + 1, p.y, p.z, 0f);
        assertEquals(x + 1, p.x, "and walks on by itself");
    }

    /** TP-SL34-346 */
    @Test
    void aConfusedPlayerStaggersAroundTheSpot() {
        scare(p, AuraEngine.SPELL_AURA_MOD_CONFUSE);
        watch(p, SCARE_MS - 500);
        assertEquals(List.of(0), reins());
        assertTrue(furthest > 0.2 && furthest <= 2.6, "went " + furthest);
        assertTrue(longestStep <= 0.26, "walks, " + longestStep);
        watch(p, 1_000);
        assertEquals(List.of(0, 1), reins());
    }

    /** TP-SL34-347: held to the spot, or without ground to run on. */
    @ParameterizedTest
    @ValueSource(booleans = {true, false})
    void aRootedOrSwimmingPlayerOnlyLosesTheReins(boolean rooted) {
        if (rooted) {
            p.setRooted(true);
        } else {
            p.movement.moveFlags = MovementInfo.MOVEFLAG_SWIMMING;
        }
        scare(p, AuraEngine.SPELL_AURA_MOD_FEAR);
        watch(p, 5_000);
        assertEquals(List.of(0), reins());
        assertEquals(0, furthest);
    }

    /** TP-SL34-348 */
    @Test
    void deathEndsTheRunAndATeleportMovesIt() {
        scare(p, AuraEngine.SPELL_AURA_MOD_FEAR);
        watch(p, 1_000);
        Teleports.teleport(world, p, p.mapId, homeX + 200, homeY, p.z, 0f);
        watch(p, 1_000);
        assertTrue(p.x > homeX + 150, "runs on from there");
        client.clear();
        p.setHealth(0);
        watch(p, 100);
        assertEquals(List.of(1), reins());
    }

    /** TP-SL34-349 */
    @Test
    void aFearedCompanionRunsAboutAndComesBackToTheFight() {
        Player alt = world.characters.create(client.session().account().id(), "Helper", 1, 1, 0, 1, 1, 1, 1, 0,
                world.objectMgr);
        world.characters.save(alt);
        world.companions.summon(world, p, "Helper");
        Creature body = p.companion.worldBody();
        body.setInt(UpdateFields.UNIT_FIELD_MAXHEALTH, 100_000);
        body.setHealth(100_000);
        hit(foe);
        watch(body, 5_000);
        homeX = body.x;
        homeY = body.y;
        furthest = 0;
        body.motion.rng(() -> 0.9);
        scare(body, AuraEngine.SPELL_AURA_MOD_FEAR);
        watch(body, SCARE_MS - 500);
        assertTrue(furthest > 8, "ran " + furthest);
        assertTrue(moves(body.guid) > 0, "the client sees it");
        assertTrue(reins().isEmpty(), "the player keeps the reins");

        watch(body, 15_000);
        assertFalse(body.motion.frightened());
        assertTrue(body.distance2d(foe) < 6, "back at the enemy, " + body.distance2d(foe));
    }
}
