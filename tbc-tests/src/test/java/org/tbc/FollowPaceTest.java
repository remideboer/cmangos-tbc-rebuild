package org.tbc;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.tbc.common.WowBuffer;
import org.tbc.world.content.CreatureTemplate;
import org.tbc.world.entity.Creature;
import org.tbc.world.entity.Speeds;
import org.tbc.world.net.wow8606.MovementInfo;
import org.tbc.world.net.wow8606.Opcodes;
import org.tbc.world.net.wow8606.UpdateBuilder;
import org.tbc.world.spell.AuraEngine;
import org.tbc.world.spell.AuraRemoval;
import org.tbc.world.spell.PetStats;
import org.tbc.world.spell.SpellEngine;
import org.tbc.world.world.CalmPace;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** docs/features/calm-pace.md: what the client shows of a follower while its player moves, from the packets. */
class FollowPaceTest extends NpcScriptFixture {
    /** The 2.4.3 client tells its place twice a second. */
    private static final int HEARTBEAT_MS = 500;
    private static final int LATE_MS = 50;
    private static final int STEP_MS = 50;
    private static final int WARM_UP_MS = 4_000;
    private static final int RUN_MS = 20_000;

    private static final int IMP = 416;
    private static final int SUMMON_IMP = 688;
    private static final int CHEETAH = 960_002;
    private static final int SLOW = 960_003;
    private static final int FINS = 960_004;

    private Creature body;
    /** Whether the client showed the last move as a run. */
    private boolean asARun;

    @BeforeEach
    void setUp() {
        world.characters.save(world.characters.create(client.session().account().id(), "Helper", 1, 1, 0, 1, 1, 1, 1, 0,
                world.objectMgr));
        world.addSession(client.session());
        assertEquals("Companion summoned.", world.companions.summon(world, p, "Helper"));
        body = p.companions[0].worldBody();
        run(1_000);
    }

    @AfterEach
    void settingsBack() {
        CalmPace.speed(Speeds.BASE_RUN_SPEED);
        CalmPace.walk(Speeds.BASE_WALK_SPEED);
    }

    /** What the client shows: standing still between two moves, and how fast the moves are. */
    private record Seen(int stoodMs, float slowest, float fastest, float farthest) {
    }

    private Seen runAhead(long guid, Creature who, int how) {
        boolean swims = how == MovementInfo.MOVEFLAG_SWIMMING;
        boolean walks = how == MovementInfo.MOVEFLAG_WALK_MODE;
        int stood = 0;
        int left = 0;
        int seen = client.opcodes.size();
        float slowest = Float.MAX_VALUE;
        float fastest = 0;
        float farthest = 0;
        p.movement.moveFlags = MovementInfo.MOVEFLAG_FORWARD | how;
        for (int t = 0; t < WARM_UP_MS + RUN_MS; t += STEP_MS) {
            // The network brings every second packet a little late.
            boolean late = t % (2 * HEARTBEAT_MS) == HEARTBEAT_MS + LATE_MS;
            if (late || t % (2 * HEARTBEAT_MS) == 0) {
                client.heartbeat(world, p.x + (swims ? p.speeds.swimSpeed() : walks ? p.speeds.walkSpeed() : p.runSpeed()) * HEARTBEAT_MS / 1000, p.y, p.z, 0);
                p.movement.moveFlags = MovementInfo.MOVEFLAG_FORWARD | how;
            }
            world.advanceMs(STEP_MS);
            world.tick(STEP_MS);
            left -= STEP_MS;
            for (; seen < client.opcodes.size(); seen++) {
                if (client.opcodes.get(seen) != Opcodes.SMSG_MONSTER_MOVE) {
                    continue;
                }
                WowBuffer b = new WowBuffer(client.payloads.get(seen));
                if (b.getPackedGuid() != guid) {
                    continue;
                }
                float x = b.getFloat();
                float y = b.getFloat();
                b.getFloat();
                b.getU32();
                if (b.getU8() != 0) {
                    left = 0;
                    continue;
                }
                asARun = b.getU32() != 0;
                left = b.getU32();
                b.getU32();
                float speed = (float) Math.hypot(b.getFloat() - x, b.getFloat() - y) / left * 1000;
                if (t >= WARM_UP_MS) {
                    slowest = Math.min(slowest, speed);
                    fastest = Math.max(fastest, speed);
                }
            }
            if (t >= WARM_UP_MS) {
                stood += left <= 0 ? STEP_MS : 0;
                farthest = Math.max(farthest, (float) who.distance2d(p));
            }
        }
        return new Seen(stood, slowest, fastest, farthest);
    }

    private void assertKeepsStep(float pace, Seen seen) {
        assertEquals(0, seen.stoodMs, "it stood still on the way: " + seen);
        assertEquals(pace, seen.slowest, pace * 0.15f, "its slowest move: " + seen);
        assertEquals(pace, seen.fastest, pace * 0.15f, "its fastest move: " + seen);
        assertTrue(seen.farthest < pace / 2 + 5, "it falls behind: " + seen);
    }

    /** The walking speed in the block that creates the companion; above twice this the client shows a run (Wow.exe 006068c0). */
    private float shownWalk() {
        WowBuffer b = new WowBuffer(UpdateBuilder.createUnit(body, false, 0));
        b.getU32();
        b.getU8();
        b.getU8();
        b.getPackedGuid();
        b.skip(2);
        MovementInfo.readC2s(b);
        return b.getFloat();
    }

    /** TP-SL34-1302: a companion is seen to run with a runner, to walk with a fast walker, and to run when it catches up. */
    @Test
    void aCompanionLooksLikeItsPlayer() {
        CalmPace.walk(4.5f);
        runAhead(body.guid, body, 0);
        assertTrue(7f * 0.85f > 2 * shownWalk());
        runAhead(body.guid, body, MovementInfo.MOVEFLAG_WALK_MODE);
        assertTrue(4.5f <= 2 * shownWalk() && 7f > 2 * shownWalk());
        CalmPace.speed(4.75f);
        client.clear();
        runAhead(body.guid, body, 0);
        assertTrue(4.75f * 0.85f > 2 * shownWalk());
        assertTrue(client.saw(Opcodes.SMSG_SPLINE_SET_WALK_SPEED), "who sees the companion already hears of it");
    }

    /** TP-SL34-1076: at the normal speed, and at a slower one that was chosen. */
    @Test
    void aCompanionRunsAsFastAsItsPlayer() {
        assertKeepsStep(7f, runAhead(body.guid, body, 0));
        CalmPace.speed(4.75f);
        run(100);
        assertKeepsStep(4.75f, runAhead(body.guid, body, 0));
    }

    /** TP-SL34-1077: Aspect of the Cheetah and Dazed. */
    @Test
    void aCompanionKeepsStepWithAFasterAndASlowerPlayer() {
        speedAura(CHEETAH, AuraEngine.SPELL_AURA_MOD_INCREASE_SPEED, 30);
        assertKeepsStep(9.1f, runAhead(body.guid, body, 0));
        AuraRemoval.unapply(world.spells, p, CHEETAH);
        speedAura(SLOW, AuraEngine.SPELL_AURA_MOD_DECREASE_SPEED, -30);
        assertKeepsStep(7f * 0.7f, runAhead(body.guid, body, 0));
    }

    /** TP-SL34-1078: in the water at the swimming speed, also with one that is raised. */
    @Test
    void aCompanionSwimsAsFastAsItsPlayer() {
        assertKeepsStep(p.speeds.swimSpeed(), runAhead(body.guid, body, MovementInfo.MOVEFLAG_SWIMMING));
        speedAura(FINS, AuraEngine.SPELL_AURA_MOD_INCREASE_SWIM_SPEED, 50);
        assertTrue(p.speeds.swimSpeed() > 7f);
        assertKeepsStep(p.speeds.swimSpeed(), runAhead(body.guid, body, MovementInfo.MOVEFLAG_SWIMMING));
    }

    /** TP-SL34-1079: the own demon, on foot, in the water and beside a mount. */
    @Test
    void theOwnPetKeepsStepToo() {
        world.companions.dismiss(world, p);
        Creature imp = imp();
        assertKeepsStep(7f, runAhead(imp.guid, imp, 0));
        assertKeepsStep(p.speeds.swimSpeed(), runAhead(imp.guid, imp, MovementInfo.MOVEFLAG_SWIMMING));
        p.mount(100, true);
        p.speeds.setIncreaseMountedSpeedPct(60);
        assertKeepsStep(p.runSpeed(), runAhead(imp.guid, imp, 0));
    }

    /** TP-SL34-1124: beside a player that walks, slower or faster than 2.5, a follower walks as fast, and is seen to walk. */
    @Test
    void followersWalkAlong() {
        assertWalksAlong(2.5f, body);
        assertWalksAlong(4f, body);
        assertWalksAlong(1.5f, body);
        world.companions.dismiss(world, p);
        assertWalksAlong(4f, imp());
    }

    private void assertWalksAlong(float speed, Creature who) {
        CalmPace.walk(speed);
        run(2_000);
        assertKeepsStep(speed, runAhead(who.guid, who, MovementInfo.MOVEFLAG_WALK_MODE));
        assertFalse(asARun, "the client shows a run at " + speed);
    }

    /** TP-SL34-1125: a follower that is far behind a walker runs to catch up. */
    @Test
    void whoIsFarBehindAWalkerRuns() {
        p.movement.moveFlags = MovementInfo.MOVEFLAG_FORWARD | MovementInfo.MOVEFLAG_WALK_MODE;
        client.heartbeat(world, p.x + 20, p.y, p.z, 0);
        run(3_000);
        assertTrue(body.distance2d(p) < 6, body.distance2d(p) + " yards behind");
    }

    /** TP-SL34-1080: when the player stops, it ends at its place and stands. */
    @Test
    void itStopsWhereItBelongs() {
        runAhead(body.guid, body, 0);
        p.movement.moveFlags = 0;
        run(2_000);
        float x = body.x;
        assertTrue(body.distance2d(p) < 3, body.distance2d(p) + " yards away");
        client.clear();
        run(2_000);
        assertEquals(x, body.x, 0.01f);
        assertTrue(packets(Opcodes.SMSG_MONSTER_MOVE).isEmpty());
    }

    private void speedAura(int id, int aura, int amount) {
        spell(id, SpellEngine.EFFECT_APPLY_AURA, aura, amount);
        p.spells.add(id);
        client.castSpell(world, id, 1, p.guid);
        assertTrue(p.hasAura(id));
    }

    private Creature imp() {
        world.objectMgr.creatures.put(IMP, new CreatureTemplate(IMP, "Demon", 1, MONSTER, 40, 1, 0, "", "", 0));
        world.spells.catalog.putTemplate(SUMMON_IMP, SpellEngine.EFFECT_SUMMON_PET, 0, 32, 0, 0, 0, 0f, 0, 0, 0, 0,
                0, 0, 0, 0, 0, 0, 0, 0, 0, 0, IMP, 0, 0);
        world.spells.rules.pets.put(IMP, p.level, new PetStats.Level(700, 300, 500, 20, 50, 20, 40, 30, 30));
        p.clazz = 9;
        p.spells.add(SUMMON_IMP);
        client.castSpell(world, SUMMON_IMP, 1, p.guid);
        Creature imp = map.creatures.get(p.ownPet().guid);
        assertNotNull(imp);
        return imp;
    }
}
