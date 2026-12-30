package org.tbc;

import ch.qos.logback.classic.Logger;
import ch.qos.logback.classic.spi.ILoggingEvent;
import ch.qos.logback.core.read.ListAppender;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.Timeout;
import org.junit.jupiter.api.io.TempDir;
import org.slf4j.LoggerFactory;
import org.tbc.bdd.WowClientDouble;
import org.tbc.common.Conf;
import org.tbc.common.WowBuffer;
import org.tbc.world.companion.Companion;
import org.tbc.world.companion.CompanionTravel;
import org.tbc.world.entity.Creature;
import org.tbc.world.entity.Player;
import org.tbc.world.map.SurroundingTiles;
import org.tbc.world.net.wow8606.Opcodes;
import org.tbc.world.world.Account;
import org.tbc.world.world.Teleports;
import org.tbc.world.world.World;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.ByteBuffer;
import java.nio.ByteOrder;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.concurrent.Semaphore;
import java.util.function.BooleanSupplier;
import java.util.function.Supplier;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** TP-SL34-1160 to 1163, 1240 and 1241 (D-93): the world does not stand still while the files of buildings are read. */
@Timeout(60)
class BuildingFilesTest extends NpcScriptFixture {
    private static final Account GUEST = new Account(2, "GUEST", new byte[40], 0, 1, "Win", "x86");
    private static final float GRID = 533.33333f;
    private static final float MIDDLE = 0.5f * 64 * GRID;
    private static final int EASTERN = 0;
    private static final int KALIMDOR = 1;
    /** The middle of a tile, far from every start. */
    private static final float X = 10.5f * GRID;
    private static final float Y = 10.5f * GRID;
    private static final float Z = 50f;
    private static final float WALL_AT = 4f;
    private static final long TICK_MAX_MS = 500;
    /** Far more than the reader ever needs, less than the timeout of a test: a failure says what was missing. */
    private static final long UNTIL_MAX_NS = 20_000_000_000L;

    @TempDir
    Path dir;

    /** A disk that gives one tile for each permit. */
    private final Semaphore disk = new Semaphore(1_000_000);
    private final Set<String> readers = ConcurrentHashMap.newKeySet();
    private final Set<String> tilesRead = ConcurrentHashMap.newKeySet();
    private final ListAppender<ILoggingEvent> lines = new ListAppender<>();
    private final List<String> routesLoaded = new CopyOnWriteArrayList<>();
    private volatile boolean loadingRoutes;
    private long slowestTick;

    @Override
    World create() {
        try {
            for (int mapId : new int[] {EASTERN, KALIMDOR}) {
                wallEastOf(mapId, X, Y);
            }
            Path conf = Files.writeString(dir.resolve("world.conf"), "TickMetrics = 0\nDataDir = " + dir.toString()
                    .replace('\\', '/') + "\n");
            return new World(Conf.load(conf, null), null, null, null);
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }

    @BeforeEach
    void slowDisk() {
        lines.start();
        ((Logger) LoggerFactory.getLogger("org.tbc.world")).addAppender(lines);
        SurroundingTiles tiles = world.surfaces().tiles();
        SurroundingTiles.Source files = tiles.files();
        tiles.start((mapId, x, y) -> {
            disk.acquireUninterruptibly();
            readers.add(Thread.currentThread().getName());
            files.read(mapId, x, y);
            tiles.betweenTicks(() -> {
                loadingRoutes = true;
                routesLoaded.add(mapId + ":" + x + "," + y);
                pause(3);
                loadingRoutes = false;
            });
            tilesRead.add(mapId + ":" + x + "," + y);
        });
        world.addSession(client.session());
        until(() -> tilesRead.size() >= 9);
        client.clear();
    }

    @AfterEach
    void healthyDisk() {
        ((Logger) LoggerFactory.getLogger("org.tbc.world")).detachAppender(lines);
        disk.release(1_000_000);
    }

    /** TP-SL34-1160: a login waits for the disk; the world and the others do not. */
    @Test
    void whoLogsInWaitsAlone() {
        disk.drainPermits();
        WowClientDouble guest = guestAt(KALIMDOR, X, Y);

        ticks(20);

        assertFalse(guest.saw(Opcodes.SMSG_LOGIN_VERIFY_WORLD), "the loading screen stays");
        assertFalse(guest.saw(Opcodes.SMSG_CHARACTER_LOGIN_FAILED));
        guest.clear();
        guest.ping(world, 30);
        assertTrue(guest.saw(Opcodes.SMSG_PONG), "the connection stays alive");
        client.clear();
        world.queuePacket(client.session(), Opcodes.CMSG_QUERY_TIME, new byte[0]);
        ticks(1);
        assertTrue(client.saw(Opcodes.SMSG_QUERY_TIME_RESPONSE), "the other one plays on");

        disk.release(1_000);
        until(() -> guest.saw(Opcodes.SMSG_LOGIN_VERIFY_WORLD));
        assertWallStands(guest.session().player());
        assertQuickTicks();
    }

    /** TP-SL34-1160: who gives up during the loading screen does not come in after all. */
    @Test
    void whoLeavesDuringTheLoadingScreenIsGone() {
        disk.drainPermits();
        WowClientDouble guest = guestAt(KALIMDOR, X, Y);
        ticks(3);
        guest.session().markSocketClosed();
        ticks(3);
        disk.release(1_000);
        until(() -> tilesRead.contains(KALIMDOR + ":" + tile(X) + "," + tile(Y)));
        ticks(5);
        assertFalse(guest.saw(Opcodes.SMSG_LOGIN_VERIFY_WORLD));
        assertEquals(null, world.maps.playerByName("Guest"));
    }

    /** TP-SL34-1161: a teleport to another continent, and an enemy behind the wall there. */
    @Test
    void whoGoesToAnotherContinentArrivesInAWorldWithWalls() {
        disk.drainPermits();
        Teleports.teleport(world, p, KALIMDOR, X, Y, Z, 0f);
        map = world.map(KALIMDOR, p.instanceId);
        Creature hidden = enemy(WALL_AT * 2);
        Creature open = enemy(-WALL_AT * 2);
        client.clear();
        world.queuePacket(client.session(), Opcodes.MSG_MOVE_WORLDPORT_ACK, new byte[0]);

        ticks(20);

        assertTrue(p.teleportPending, "the client is still at its loading screen");
        assertFalse(client.saw(Opcodes.SMSG_UPDATE_OBJECT));
        assertFalse(open.inCombat, "nobody attacks who is not there yet");

        disk.release(1_000);
        until(() -> !p.teleportPending);
        until(() -> open.inCombat);
        ticks(20);
        assertFalse(hidden.inCombat, "the wall is in between");
        assertWallStands(p);
        assertQuickTicks();
    }

    /** TP-SL34-1161: the companions come along to an inn on the same map, after the files. */
    @Test
    void companionsStandBesideTheirOwnerAtTheInn() {
        world.characters.save(world.characters.create(ACC.id(), "Helper", 1, 1, 0, 1, 1, 1, 1, 0, world.objectMgr));
        assertEquals("Companion summoned.", world.companions.summon(world, p, "Helper"));
        Companion helper = java.util.Arrays.stream(p.companions).filter(java.util.Objects::nonNull).findFirst().orElseThrow();
        p.setHomebindToLocation(p.mapId, 12, X, Y, Z);
        disk.drainPermits();

        CompanionTravel.hearth(world, p);
        ticks(10);

        assertEquals(X, p.x);
        disk.release(1_000);
        until(() -> world.map(p.mapId, p.instanceId).creatures.containsKey(helper.worldBody().guid));
        assertTrue(helper.worldBody().distance2d(p) < 6);
        assertTrue(client.session().hasSeen(helper.worldBody().guid));
        assertQuickTicks();
    }

    /** TP-SL34-1162: the next tiles are there long before a walking player is, so that nobody waits on the way. */
    @Test
    void whoWalksFindsTheNextTilesReady() {
        Teleports.teleport(world, p, EASTERN, X, Y, Z, 0f);
        until(() -> tilesRead.contains(EASTERN + ":" + (tile(X) + 1) + "," + (tile(Y) + 1)));
        lines.list.clear();
        for (int i = 1; i <= 60; i++) {
            client.heartbeat(world, X - i * GRID / 20, Y, Z, 0f);
            ticks(1);
            // Walking takes time, so the reader has it too.
            until(() -> readAround(p), () -> "the tiles around the player are not read ahead at x " + p.x + ": " + tilesRead);
        }
        assertTrue(tilesRead.contains(EASTERN + ":" + (tile(X) + 4) + "," + tile(Y)), "one ahead of three tiles further");
        until(() -> logged("ahead").size() >= 3);
        assertEquals(List.of(), logged("waited"));
        assertEquals(List.of(), logged("itself had to wait"));
        assertQuickTicks();
    }

    /** TP-SL34-1162: where someone waits goes before what lies ahead of another. */
    @Test
    void whoWaitsGoesFirst() {
        disk.drainPermits();
        Teleports.teleport(world, p, EASTERN, X, Y, Z, 0f);
        ticks(1);
        disk.release(1);
        until(() -> tilesRead.contains(EASTERN + ":" + tile(X) + "," + tile(Y)));
        ticks(2);
        WowClientDouble guest = guestAt(KALIMDOR, X, Y);
        ticks(1);
        disk.release(2); // the reader has one of the tiles ahead in its hands already
        until(() -> guest.saw(Opcodes.SMSG_LOGIN_VERIFY_WORLD));
    }

    /** TP-SL34-1163: the log tells what was read, how long it took, which thread did it and who waited. */
    @Test
    void theLogTellsWhatWasReadAndByWhom() {
        lines.list.clear();
        Teleports.teleport(world, p, KALIMDOR, X, Y, Z, 0f);
        until(() -> !logged("waited").isEmpty());
        assertTrue(logged("where someone waits").getFirst()
                .matches("Building files: map 1, 1 tiles up to 21,21 where someone waits, read in \\d+ ms by building-files"),
                () -> "in " + logged(""));
        assertTrue(logged("waited").getFirst().matches("Building files: Hero waited \\d+ ms on map 1"));
        assertEquals(Set.of(SurroundingTiles.THREAD), readers);
    }

    /** TP-SL34-1163: a tile that cannot be read leaves nobody at the loading screen. */
    @Test
    void aBrokenFileKeepsNobodyWaiting() throws IOException {
        Path tile = dir.resolve("vmaps").resolve(tileFile(KALIMDOR, X, Y));
        Files.write(tile, new byte[] {1, 2, 3});
        Teleports.teleport(world, p, KALIMDOR, X, Y, Z, 0f);
        world.queuePacket(client.session(), Opcodes.MSG_MOVE_WORLDPORT_ACK, new byte[0]);
        until(() -> !p.teleportPending);
    }

    /** TP-SL34-1240: the library of the routes does one thing at a time, so no route is loaded while the world needs it. */
    @Test
    void routesAreLoadedBetweenTwoTicks() {
        List<Boolean> seen = new ArrayList<>();
        disk.drainPermits();
        world.arrivals.whenRead(client.session(), KALIMDOR, X, Y, () -> {
            // This is inside the tick, and the reader has the tiles ahead of the player in hand.
            world.surfaces().tiles().ahead(EASTERN, X, Y);
            disk.release(1_000);
            for (int i = 0; i < 40; i++) {
                seen.add(loadingRoutes);
                pause(2);
            }
        });
        p.mapId = KALIMDOR;
        p.relocate(X, Y, Z, 0f);
        disk.release(1);
        until(() -> !seen.isEmpty());
        assertEquals(40, seen.size());
        assertFalse(seen.contains(true), "a route was loaded in the middle of a tick");
        until(() -> tilesRead.contains(EASTERN + ":" + tile(X) + "," + tile(Y)));
    }

    /** TP-SL34-1241: what lies ahead goes one tile at a time, so that a tick never waits for two. */
    @Test
    void oneTileAheadPerTick() {
        SurroundingTiles tiles = world.surfaces().tiles();
        int before = routesLoaded.size();
        tiles.ahead(EASTERN, X, Y);
        pause(100);
        assertTrue(routesLoaded.size() - before <= 1, "without a tick in between: " + (routesLoaded.size() - before));
        for (int i = 1; i <= 3; i++) {
            ticks(1);
            pause(30);
            assertTrue(routesLoaded.size() - before <= i + 1, (routesLoaded.size() - before) + " tiles after " + i + " ticks");
        }
        until(() -> routesLoaded.size() - before >= 9);
    }

    /** TP-SL34-1241: the loading screen does not last longer for it: where someone waits, all tiles come at once. */
    @Test
    void whoWaitsGetsAllTilesAtOnce() {
        SurroundingTiles tiles = world.surfaces().tiles();
        int before = routesLoaded.size();
        assertFalse(tiles.ready(KALIMDOR, X, Y, GRID));
        long start = System.nanoTime();
        while (!tiles.ready(KALIMDOR, X, Y, GRID)) {
            assertTrue(System.nanoTime() - start < UNTIL_MAX_NS, () -> "without a tick only " + (routesLoaded.size() - before));
            pause(2);
        }
        assertEquals(9, routesLoaded.size() - before);
    }

    private static void pause(long ms) {
        try {
            Thread.sleep(ms);
        } catch (InterruptedException e) {
            throw new AssertionError(e);
        }
    }

    private Creature enemy(float away) {
        int entry = 60_900 + (int) away;
        world.objectMgr.creatures.put(entry, new org.tbc.world.content.CreatureTemplate(entry, "Enemy " + entry, 1, PACK,
                HEALTH, 1, 0, "EventAI", "", 0));
        Creature c = world.objectMgr.spawnCreature(entry, p.mapId, p.x + away, p.y, p.z, away > 0 ? (float) Math.PI : 0f,
                world.scripts);
        map.add(c);
        return c;
    }

    private WowClientDouble guestAt(int mapId, float x, float y) {
        Player who = world.characters.create(GUEST.id(), "Guest", 1, 1, 0, 1, 1, 1, 1, 0, world.objectMgr);
        who.mapId = mapId;
        who.relocate(x, y, Z, 0f);
        world.characters.save(who);
        WowClientDouble guest = new WowClientDouble();
        guest.connect(GUEST);
        world.addSession(guest.session());
        WowBuffer login = new WowBuffer(8);
        login.putU64(who.guid);
        world.queuePacket(guest.session(), Opcodes.CMSG_PLAYER_LOGIN, login.array());
        return guest;
    }

    private void assertWallStands(Player at) {
        assertNotNull(at);
        assertFalse(world.surfaces().lineOfSight().clear(at.mapId, X, Y, Z, X + 2 * WALL_AT, Y, Z), "through the wall");
        assertTrue(world.surfaces().lineOfSight().clear(at.mapId, X, Y, Z, X - 2 * WALL_AT, Y, Z), "the other way");
        assertEquals(Set.of(SurroundingTiles.THREAD), readers, "the tick reads nothing itself");
        assertEquals(List.of(), logged("itself had to wait"));
    }

    private void assertQuickTicks() {
        assertTrue(slowestTick < TICK_MAX_MS, "a tick of " + slowestTick + " ms");
    }

    private void ticks(int count) {
        for (int i = 0; i < count; i++) {
            world.advanceMs(50);
            long start = System.nanoTime();
            world.tick(50);
            slowestTick = Math.max(slowestTick, (System.nanoTime() - start) / 1_000_000);
        }
    }

    private void until(BooleanSupplier done) {
        until(done, () -> "it did not happen; the log says " + logged(""));
    }

    private void until(BooleanSupplier done, Supplier<String> otherwise) {
        long start = System.nanoTime();
        while (!done.getAsBoolean()) {
            assertTrue(System.nanoTime() - start < UNTIL_MAX_NS, otherwise);
            ticks(1);
            try {
                Thread.sleep(2);
            } catch (InterruptedException e) {
                throw new AssertionError(e);
            }
        }
    }

    private boolean readAround(Player who) {
        for (int x = -1; x <= 1; x++) {
            for (int y = -1; y <= 1; y++) {
                if (!tilesRead.contains(EASTERN + ":" + (tile(who.x) + x) + "," + (tile(who.y) + y))) {
                    return false;
                }
            }
        }
        return true;
    }

    private List<String> logged(String part) {
        return new ArrayList<>(lines.list).stream().map(ILoggingEvent::getFormattedMessage)
                .filter(l -> l.startsWith("Building files:") && l.contains(part)).toList();
    }

    private static int tile(float world) {
        return (int) (32 - world / GRID);
    }

    private static String tileFile(int mapId, float x, float y) {
        return String.format("%03d_%02d_%02d.vmtile", mapId, tile(y), tile(x));
    }

    /** One wall from north to south, as high as a house, in the files that the extractor writes. */
    private void wallEastOf(int mapId, float x, float y) throws IOException {
        Path vmaps = Files.createDirectories(dir.resolve("vmaps"));
        float wx = MIDDLE - (x + WALL_AT);
        float wy = MIDDLE - y;
        float[] corners = {wx, wy - 100, Z - 50, wx, wy + 100, Z - 50, wx, wy, Z + 200};
        float[] lo = {-1e6f, -1e6f, -1e6f};
        float[] hi = {1e6f, 1e6f, 1e6f};
        Files.write(vmaps.resolve("wall.wmo.vmo"), new Bytes().text("VMAP_7.0").text("WMOD").ints(8, 1).text("GMOD").ints(1)
                .floats(lo).floats(hi).ints(0, 1).text("VERT").ints(4 + 36, 3).floats(corners).text("TRIM").ints(4 + 12, 1)
                .ints(0, 1, 2).text("MBIH").leaf(lo, hi).text("LIQU").ints(0).text("GBIH").leaf(lo, hi).done());
        Files.write(vmaps.resolve(String.format("%03d.vmtree", mapId)),
                new Bytes().text("VMAP_7.0").raw(1).text("NODE").leaf(lo, hi).text("GOBJ").done());
        String name = "wall.wmo";
        Files.write(vmaps.resolve(tileFile(mapId, x, y)), new Bytes().text("VMAP_7.0").ints(1).ints(4).raw(0, 0).ints(1)
                .floats(0, 0, 0, 0, 0, 0, 1).floats(lo).floats(hi).ints(name.length()).text(name).ints(0).done());
    }

    private static final class Bytes {
        private final ByteArrayOutputStream out = new ByteArrayOutputStream();

        Bytes text(String s) {
            out.writeBytes(s.getBytes(StandardCharsets.US_ASCII));
            return this;
        }

        Bytes raw(int... values) {
            for (int v : values) {
                out.write(v);
            }
            return this;
        }

        Bytes ints(int... values) {
            for (int v : values) {
                out.writeBytes(ByteBuffer.allocate(4).order(ByteOrder.LITTLE_ENDIAN).putInt(v).array());
            }
            return this;
        }

        Bytes floats(float... values) {
            for (float v : values) {
                ints(Float.floatToRawIntBits(v));
            }
            return this;
        }

        /** A tree with one leaf that holds one object. */
        Bytes leaf(float[] lo, float[] hi) {
            return floats(lo).floats(hi).ints(3, 3 << 30, 1, 0, 1, 0);
        }

        byte[] done() {
            return out.toByteArray();
        }
    }
}
