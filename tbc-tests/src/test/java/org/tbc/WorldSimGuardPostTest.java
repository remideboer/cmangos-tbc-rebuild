package org.tbc;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.tbc.bdd.WowClientDouble;
import org.tbc.common.Conf;
import org.tbc.world.content.Spawn;
import org.tbc.world.entity.Creature;
import org.tbc.world.entity.Guid;
import org.tbc.world.entity.Player;
import org.tbc.world.entity.Posture;
import org.tbc.world.gm.GmCommands;
import org.tbc.world.net.wow8606.Opcodes;
import org.tbc.world.net.wow8606.UpdateFields;
import org.tbc.world.routine.GuardPostCatalog;
import org.tbc.world.world.Account;
import org.tbc.world.world.KillRewardService;
import org.tbc.world.world.World;

import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** docs/features/worldsim/guard-post-step-1.md: what a player sees of two guards at one post (TP-SL35-072). */
class WorldSimGuardPostTest {
    private static final int GUARD = 1423;
    private static final int SHIFT_MS = 600_000;
    /** 24 yards from rest to post at walking speed. */
    private static final int WALK_MS = 12_000;
    private static final int SALUTE = 66;
    private static final float X = -8000f;
    private static final float Y = -2000f;
    private static final float REST_Y = Y - 24;

    @TempDir
    Path dir;
    private World world;
    private WowClientDouble client;
    private Player p;

    @BeforeEach
    void post() throws Exception {
        Files.createDirectory(dir.resolve("posts"));
        write("npc: 1423");
        start("WorldSim.Enable = 1\n");
    }

    @Test
    void shiftShouldEndWithAWalkASaluteAndTheFirstGuardSittingDown() {
        pass(30_000);
        assertAt(0, Y);
        assertAt(1, REST_Y);
        assertEquals(Posture.UNIT_STAND_STATE_SIT, shownStandState(1));
        client.clear();
        pass(SHIFT_MS - 30_000 - 2_000);
        assertFalse(client.saw(Opcodes.SMSG_MONSTER_MOVE), "nobody moves during the shift");

        pass(4_000);
        assertEquals(1, moves(1), "the relief walks in one go");
        assertEquals(0, moves(0), "the guard on duty waits for him");
        assertEquals(Posture.UNIT_STAND_STATE_STAND, shownStandState(1));
        assertEquals(0, salutes());
        pass(WALK_MS);
        assertEquals(2, salutes());
        pass(WALK_MS + 4_000);
        assertAt(1, Y);
        assertAt(0, REST_Y);
        assertEquals(Posture.UNIT_STAND_STATE_SIT, shownStandState(0));
        assertEquals(Posture.UNIT_STAND_STATE_STAND, guard(1).posture.standState());

        pass(SHIFT_MS + 2 * WALK_MS);
        assertAt(0, Y);
        assertAt(1, REST_Y);
    }

    @Test
    void guardShouldStayWhileHisReliefIsDead() {
        pass(30_000);
        kill(1);
        pass(SHIFT_MS + 60_000);
        assertAt(0, Y);
        assertTrue(say(".guardpost").contains("guard 900011 is on duty, the relief comes as soon as he can."));
    }

    @Test
    void restingGuardShouldTakeOverWhenTheOtherDies() {
        pass(30_000);
        kill(0);
        pass(WALK_MS + 3_000);
        assertAt(1, Y);
        assertEquals(Posture.UNIT_STAND_STATE_STAND, guard(1).posture.standState());
    }

    @Test
    void reliefWhoIsAttackedOnTheWayShouldFightAndComeLater() {
        pass(30_000);
        p.gmLevel = GmCommands.SEC_ADMINISTRATOR;
        assertTrue(say(".guardpost relieve").contains("comes as soon as he can"));
        pass(4_000);
        Creature relief = guard(1);
        for (int i = 0; i < 30; i++) {
            relief.inCombat = true; // the fight goes on
            relief.victim = p.guid;
            relief.motion.moveChase(p);
            pass(1000);
            assertAt(0, Y);
        }
        world.combat.evade(relief, null);
        pass(60_000);
        assertAt(1, Y);
        assertAt(0, REST_Y);
    }

    /** TP-SL34-1119: on his way and at his post he stands still for a player, and the shift goes on afterwards. */
    @Test
    void guardWhoIsSpokenToShouldStandStillAndGoOnAfterwards() {
        guard(0).setInt(UpdateFields.UNIT_FIELD_FACTIONTEMPLATE, 35);
        guard(1).setInt(UpdateFields.UNIT_FIELD_FACTIONTEMPLATE, 35);
        pass(30_000);
        p.gmLevel = GmCommands.SEC_ADMINISTRATOR;
        say(".guardpost relieve");
        pass(4_000);
        Creature relief = guard(1);
        talk(relief);
        float halfway = relief.y;
        assertTrue(halfway > REST_Y + 2 && halfway < Y - 4, "on his way: " + halfway);
        pass(30_000);
        assertEquals(halfway, relief.y, 0.01);
        assertAt(0, Y);
        moveTo(X + 20);
        pass(WALK_MS - 4_000);
        talk(guard(0));
        pass(20_000);
        assertAt(0, Y);
        assertAt(1, Y);
        moveTo(X + 20);
        pass(WALK_MS + 4_000);
        assertAt(0, REST_Y);
    }

    private void talk(Creature guard) {
        guard.npcFlags = 1;
        float ox = p.x;
        float oy = p.y;
        p.relocate(guard.x + 2, guard.y, 80f, 0f);
        world.map(0, 0).reindex(p, ox, oy);
        client.gossipHello(world, guard.guid);
        assertTrue(client.saw(Opcodes.SMSG_GOSSIP_MESSAGE), world.content.npcs.refusal(p, guard));
    }

    @Test
    void shiftWithNobodyNearShouldChangeWithoutAWalk() {
        pass(30_000);
        moveTo(X + 1000);
        client.clear();
        pass(SHIFT_MS);
        assertAt(1, Y);
        assertAt(0, REST_Y);
        assertFalse(client.saw(Opcodes.SMSG_MONSTER_MOVE));
        moveTo(X + 20);
        pass(5_000);
        assertAt(1, Y);
        assertFalse(client.saw(Opcodes.SMSG_MONSTER_MOVE), "both are in place already");
    }

    @Test
    void relieveShouldBeForTestersAndAdministratorsOnly() {
        assertTrue(say(".guardpost relieve").contains("do not have access"));
        assertTrue(say(".guardpost").contains("Test post: guard 900011 is on duty, relief in 10 min."), say(".guardpost"));
    }

    @Test
    void guardsWhenOffOrWrongShouldStandWhereTheyStood() throws Exception {
        start("");
        pass(SHIFT_MS + 60_000);
        assertAt(1, Y + 5);
        assertTrue(say(".guardpost").contains("No guard posts are active"));
        write("npc: 68");
        start("WorldSim.Enable = 1\n");
        pass(SHIFT_MS + 60_000);
        assertAt(1, Y + 5);
    }

    /** A mistake in a shipped post is only a warning at run time, so it has to fail here. */
    @Test
    void shippedPostsShouldAllLoad() throws Exception {
        Path shipped = Path.of("..", "content", "worldsim", "posts");
        try (var files = Files.list(shipped)) {
            assertEquals(files.count(), GuardPostCatalog.read(shipped).size());
        }
    }

    private void write(String npc) throws Exception {
        Files.writeString(dir.resolve("posts").resolve("post.yaml"), "id: post\nname: Test post\nmap: 0\n" + npc
                + "\nshiftMinutes: 10\nguards: [900011, 900012]\npost: {x: " + X + ", y: " + Y + ", z: 80, o: 1}\n"
                + "rest: {x: " + X + ", y: " + REST_Y + ", z: 80, o: 2}\n");
    }

    private void start(String conf) throws Exception {
        Path file = dir.resolve("world.conf");
        Files.writeString(file, conf + "WorldSim.HabitatDir = " + dir + "\n");
        world = new World(Conf.load(file, null), null, null, null);
        for (int i = 0; i < 2; i++) {
            world.map(0, 0).add(world.objectMgr.spawnCreature(new Spawn(900_011 + i, GUARD, 0, X, Y + 5 * i, 80f, 0f),
                    world.scripts));
        }
        world.guardPosts.start(world);
        client = new WowClientDouble();
        client.connect(new Account(1, "PLAYER", new byte[40], 0, 1, "Win", "x86"));
        client.login(world, world.characters.create(1, "Watcher", 1, 1, 0, 1, 1, 1, 1, 0, world.objectMgr).guid);
        p = client.session().player();
        moveTo(X + 20);
    }

    private void moveTo(float x) {
        float ox = p.x;
        float oy = p.y;
        p.relocate(x, Y, 80f, 0f);
        world.map(0, 0).reindex(p, ox, oy);
    }

    private Creature guard(int i) {
        return world.map(0, 0).creatures.get(Guid.HIGH_CREATURE | (900_011L + i));
    }

    private void assertAt(int i, float y) {
        assertEquals(X, guard(i).x, 0.6f, "x of guard " + i);
        assertEquals(y, guard(i).y, 0.6f, "y of guard " + i);
    }

    private int shownStandState(int i) {
        return client.valuesField(guard(i).guid, UpdateFields.UNIT_FIELD_BYTES_1) & 0xFF;
    }

    private int salutes() {
        int n = 0;
        for (int i = 0; i < client.opcodes.size(); i++) {
            n += client.opcodes.get(i) == Opcodes.SMSG_EMOTE && WowClientDouble.u32le(client.payloads.get(i), 0) == SALUTE
                    ? 1 : 0;
        }
        return n;
    }

    /** Walks of one guard: SMSG_MONSTER_MOVE starts with his packed guid. */
    private int moves(int guard) {
        org.tbc.common.WowBuffer head = new org.tbc.common.WowBuffer(9);
        head.putPackedGuid(guard(guard).guid);
        byte[] want = head.array();
        int n = 0;
        for (int i = 0; i < client.opcodes.size(); i++) {
            byte[] got = client.payloads.get(i);
            n += client.opcodes.get(i) == Opcodes.SMSG_MONSTER_MOVE && got.length >= want.length
                    && java.util.Arrays.equals(want, 0, want.length, got, 0, want.length) ? 1 : 0;
        }
        return n;
    }

    private void kill(int i) {
        guard(i).setHealth(0);
        KillRewardService.onCreatureKilledBySpell(world, p, guard(i));
        guard(i).respawnAtMs = 0;
    }

    private void pass(int ms) {
        for (int t = 0; t < ms; t += 1000) {
            p.setHealth(p.maxHealth());
            world.advanceMs(1000);
            world.tick(1000);
        }
    }

    private String say(String line) {
        client.clear();
        client.say(world, line);
        return new String(client.payload(Opcodes.SMSG_MESSAGECHAT), StandardCharsets.UTF_8);
    }
}
