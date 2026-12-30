package org.tbc;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.tbc.bdd.WowClientDouble;
import org.tbc.common.Conf;
import org.tbc.common.DbPool;
import org.tbc.world.content.Spawn;
import org.tbc.world.entity.Creature;
import org.tbc.world.entity.Player;
import org.tbc.world.gm.GmCommands;
import org.tbc.world.net.wow8606.Opcodes;
import org.tbc.world.world.Account;
import org.tbc.world.world.EvadeService;
import org.tbc.world.world.KillRewardService;
import org.tbc.world.world.World;

import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** docs/features/worldsim/habitat-step-1.md: what a player sees of a habitat (TP-SL35-070). */
class WorldSimHabitatTest {
    private static final int WOLF = 6;
    private static final int FIRST = 900_001;
    private static final int WOLVES = 4;
    private static final int RECOVERY_MS = 600_000;
    /** The own timer of the spawn, much shorter than the habitat: it must not decide. */
    private static final int OWN_RESPAWN_SECS = 60;
    private static final float X = -8000f;
    private static final float Y = -2000f;

    @TempDir
    Path dir;
    private DbPool chars;
    private World world;
    private WowClientDouble client;
    private Player p;

    @BeforeEach
    void habitat() throws Exception {
        Files.writeString(dir.resolve("wolves.yaml"), "id: wolves\nname: Test wolves\nmap: 0\nnpc: " + WOLF
                + "\nrecoveryMinutes: 10\nspawns: [900001, 900002, 900003, 900004]\n");
        chars = new DbPool("jdbc:h2:mem:habitat_" + UUID.randomUUID().toString().replace("-", "")
                + ";MODE=MySQL;DB_CLOSE_DELAY=-1", "sa", "", "habitat-test");
        world = world("WorldSim.Enable = 1\n");
        client = login();
        p = client.session().player();
    }

    @AfterEach
    void close() {
        chars.close();
    }

    @Test
    void killedWolvesShouldReturnOneAtATimeAfterTheHabitatInterval() {
        killAll();
        pass(OWN_RESPAWN_SECS * 1000 * 5);
        assertEquals(0, alive(), "the own respawn timer no longer counts");
        leave();
        pass(RECOVERY_MS - OWN_RESPAWN_SECS * 1000 * 5);
        client.clear();
        comeBack();
        assertEquals(1, alive());
        assertTrue(client.sawCreateObject(wolf(0).guid), "the player sees the returned wolf");
        leave();
        pass(RECOVERY_MS);
        comeBack();
        assertEquals(2, alive());
    }

    @Test
    void dueWolfShouldWaitWhileAPlayerStandsAtItsSpawn() {
        kill(0);
        pass(RECOVERY_MS * 2);
        assertFalse(wolf(0).alive());
        String stand = say(".habitat");
        assertTrue(stand.contains("3 of 4 alive, the next one waits until nobody is near."), stand);
        moveTo(X + 60, Y);
        pass(2000);
        assertTrue(wolf(0).alive(), "60 yards away is far enough");
    }

    @Test
    void playerShouldReadOnceThatHalfIsLeftAndThatNoneAreLeft() {
        client.clear();
        kill(0);
        pass(1000);
        assertEquals("", chat());
        kill(1);
        pass(1000);
        assertTrue(chat().contains("Test wolves: only 2 of 4 are left."), chat());
        client.clear();
        kill(2);
        pass(1000);
        assertEquals("", chat());
        kill(3);
        pass(1000);
        assertTrue(chat().contains("Test wolves: none are left."), chat());
    }

    @Test
    void restartShouldKeepTheStandAndTheClock() throws Exception {
        killAll();
        pass(RECOVERY_MS / 2);
        world.stop();

        world = world("WorldSim.Enable = 1\n");
        assertEquals(0, alive(), "a restart is no refill");
        world.advanceMs(RECOVERY_MS * 3L);
        pass(1000);
        assertEquals(4, WOLVES - world.habitats.alive("wolves"), "the clock counts running time only");
        pass(RECOVERY_MS / 2);
        assertEquals(3, WOLVES - world.habitats.alive("wolves"));
    }

    @Test
    void restartWithOfflineRecoveryShouldCountTheTimeOff() throws Exception {
        killAll();
        pass(1000);
        world.stop();
        try (var c = chars.get(); var st = c.createStatement()) {
            st.executeUpdate("UPDATE worldsim_habitat SET saved_at_ms = saved_at_ms - " + RECOVERY_MS * 2L);
        }
        world = world("WorldSim.Enable = 1\nWorldSim.OfflineRecovery = 1\n");
        assertEquals(2, alive());
    }

    @Test
    void wolvesWhenWorldSimIsOffShouldKeepTheirOwnTimer() throws Exception {
        world = world("");
        client = login();
        p = client.session().player();
        assertTrue(say(".habitat").contains("No habitats are active"));
        killAll();
        pass(OWN_RESPAWN_SECS * 1000 + 2000);
        assertEquals(WOLVES, alive());
    }

    @Test
    void habitatWhenASpawnIsAnotherCreatureShouldStayOffAndKeepTheOwnTimer() throws Exception {
        Files.writeString(dir.resolve("wolves.yaml"), "id: wolves\nname: Test wolves\nmap: 0\nnpc: 299"
                + "\nrecoveryMinutes: 10\nspawns: [900001]\n");
        world = world("WorldSim.Enable = 1\n");
        client = login();
        p = client.session().player();
        kill(0);
        pass(OWN_RESPAWN_SECS * 1000 + 2000);
        assertTrue(wolf(0).alive());
    }

    @Test
    void recoverAndResetShouldBeForTestersAndAdministratorsOnly() {
        killAll();
        pass(OWN_RESPAWN_SECS * 1000);
        assertTrue(say(".habitat reset").contains("do not have access"));
        assertTrue(say(".habitat").contains("Test wolves: 0 of 4 alive, next in 9 min."), say(".habitat"));
        p.gmLevel = GmCommands.SEC_ADMINISTRATOR;
        assertTrue(say(".habitat recover").contains("1 of 4 alive"));
        assertTrue(say(".habitat reset").contains("4 of 4 alive."));
        pass(1000);
        assertEquals(WOLVES, alive());
    }

    /** Four wolves 5 yards apart: what the client is told about where they walk to. */
    @Test
    void wanderingWolvesShouldWalkToPointsAwayFromEachOther() throws Exception {
        spacedWorld("roamYards: 30\nspacingYards: 15\n");
        assertTrue(closestWhileWandering() >= 15, "with spacing");
        assertTrue(client.saw(Opcodes.SMSG_MONSTER_MOVE), "they do walk");
        spacedWorld("roamYards: 30\n");
        assertTrue(closestWhileWandering() < 8, "without spacing they walk through each other");
    }

    @Test
    void wolfWithoutRoomShouldStandStillInsteadOfLeavingItsTerritory() throws Exception {
        spacedWorld("roamYards: 3\nspacingYards: 100\n");
        client.clear();
        for (int i = 0; i < 600; i++) {
            pass(1000);
            for (int w = 0; w < WOLVES; w++) {
                assertTrue(wolf(w).spawnDistance2d(wolf(w).x, wolf(w).y) <= 3.5);
            }
        }
    }

    @Test
    void spacedWolfShouldStillAttackAndGoHome() throws Exception {
        spacedWorld("roamYards: 30\nspacingYards: 15\n");
        Creature c = wolf(0);
        moveTo(c.x + 3, c.y);
        client.attackSwing(world, c.guid);
        pass(3000);
        assertTrue(c.inCombat);
        EvadeService.enterEvadeMode(world, world.map(0, 0), c, null);
        moveTo(X + 60, Y);
        pass(120_000);
        assertFalse(c.inCombat);
        assertTrue(c.spawnDistance2d(c.x, c.y) <= 30.5);
    }

    private void spacedWorld(String extra) throws Exception {
        Files.writeString(dir.resolve("wolves.yaml"), "id: wolves\nname: Test wolves\nmap: 0\nnpc: " + WOLF
                + "\nrecoveryMinutes: 10\n" + extra + "spawns: [900001, 900002, 900003, 900004]\n");
        world = world("WorldSim.Enable = 1\n");
        client = login();
        moveTo(X + 60, Y);
    }

    /** Smallest distance between two wolves at the end of their walks, after they had time to spread. */
    private double closestWhileWandering() {
        pass(120_000);
        client.clear();
        double closest = Double.MAX_VALUE;
        for (int t = 0; t < 300; t++) {
            pass(1000);
            for (int a = 0; a < WOLVES; a++) {
                for (int b = 0; b < a; b++) {
                    var to = wolf(a).motion.roamDestination();
                    var from = wolf(b).motion.roamDestination();
                    if (to != null && from != null) {
                        closest = Math.min(closest, Math.hypot(to.x() - from.x(), to.y() - from.y()));
                    }
                }
            }
        }
        return closest;
    }

    private World world(String conf) throws Exception {
        Path file = dir.resolve("world.conf");
        Files.writeString(file, conf + "WorldSim.HabitatDir = " + dir + "\n");
        World w = new World(Conf.load(file, null), null, null, chars);
        for (int i = 0; i < WOLVES; i++) {
            w.map(0, 0).add(w.objectMgr.spawnCreature(new Spawn(FIRST + i, WOLF, 0, X + 5 * i, Y, 80f, 0f, 15f, 1,
                    OWN_RESPAWN_SECS, OWN_RESPAWN_SECS), w.scripts));
        }
        w.habitats.start(w);
        return w;
    }

    private WowClientDouble login() {
        WowClientDouble c = new WowClientDouble();
        c.connect(new Account(1, "PLAYER", new byte[40], 0, 1, "Win", "x86"));
        Player created = world.characters.create(1, "Hunter" + (char) ('a' + (int) (System.nanoTime() % 26)), 1, 1, 0,
                1, 1, 1, 1, 0, world.objectMgr);
        c.login(world, created.guid);
        p = c.session().player();
        moveTo(X, Y);
        return c;
    }

    private void leave() {
        moveTo(X + 1000, Y);
    }

    private void comeBack() {
        moveTo(X + 60, Y);
        pass(1000);
    }

    private void moveTo(float x, float y) {
        float ox = p.x;
        float oy = p.y;
        p.relocate(x, y, 80f, 0f);
        world.map(0, 0).reindex(p, ox, oy);
    }

    private Creature wolf(int i) {
        return world.map(0, 0).creatures.get(org.tbc.world.entity.Guid.HIGH_CREATURE | (long) (FIRST + i));
    }

    private long alive() {
        long n = 0;
        for (int i = 0; i < WOLVES; i++) {
            n += wolf(i).alive() ? 1 : 0;
        }
        return n;
    }

    private void kill(int i) {
        Creature c = wolf(i);
        c.setHealth(0);
        KillRewardService.onCreatureKilledBySpell(world, p, c);
    }

    private void killAll() {
        for (int i = 0; i < WOLVES; i++) {
            kill(i);
        }
    }

    /** World time in steps of a second. The living wolves bite; the player does not die of it. */
    private void pass(int ms) {
        for (int t = 0; t < ms; t += 1000) {
            if (p != null) {
                p.setHealth(p.maxHealth());
            }
            world.advanceMs(1000);
            world.tick(1000);
        }
    }

    private String say(String line) {
        client.clear();
        client.say(world, line);
        return chat();
    }

    private String chat() {
        StringBuilder out = new StringBuilder();
        for (int i = 0; i < client.opcodes.size(); i++) {
            if (client.opcodes.get(i) == Opcodes.SMSG_MESSAGECHAT) {
                String line = new String(client.payloads.get(i), StandardCharsets.UTF_8);
                if (line.contains("wolves") || line.contains("habitat") || line.contains("access")) {
                    out.append(line);
                }
            }
        }
        return out.toString();
    }
}
