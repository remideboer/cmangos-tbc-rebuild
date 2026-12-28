package org.tbc.world.world;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.tbc.common.Conf;
import org.tbc.common.WowBuffer;
import org.tbc.world.ai.EventAi;
import org.tbc.world.entity.Creature;
import org.tbc.world.entity.Player;
import org.tbc.world.map.GameMap;
import org.tbc.world.net.wow8606.Opcodes;
import org.tbc.world.session.PacketSink;
import org.tbc.world.session.WorldSession;
import org.tbc.world.vmap.VMapFixture;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** The alive tick binds the map's vmap sight to EventAI so creature casts stop at walls. */
class CreatureTickServiceTest {
    private static final World.Account ACC =
            new World.Account(1, "PLAYER", new byte[40], 3, 1, "Win", "x86");
    private static final float X = -100f;
    private static final float Y = 200f;
    private static final int SPELL = 7164;

    @TempDir
    Path dataDir;

    private int waterTiles;

    /** VanCleef behind the cabin: a building with water had no walls, so an enemy came for whoever stood behind one. */
    @Test
    void enemyBehindTheWallOfABuildingWithWaterShouldNotNoticeThePlayer() throws IOException {
        waterTiles = 2;
        assertTrue(noticed(), "in the open the enemy comes");
        writeWall(X + 0.5f);
        assertFalse(noticed(), "not through the wall");
    }

    private boolean noticed() throws IOException {
        World world = worldWithVmaps();
        Player p = login(world).session.player();
        float ox = p.x;
        float oy = p.y;
        p.relocate(X + 3f, Y, 0f, (float) Math.PI);
        GameMap m = world.map(0, 0);
        m.reindex(p, ox, oy);
        Creature c = world.objectMgr.spawnCreature(6, 0, X, Y, 0f, 0f, null);
        m.add(c);
        for (int i = 0; i < 12; i++) {
            CreatureTickService.tickAlive(world, m, c, 250);
        }
        return c.victim != 0;
    }

    @Test
    void tickAliveWhenEventAiVictimBehindWallShouldNotCast() throws IOException {
        writeWall(X + 0.5f);
        Sink sink = castAcrossWall();
        assertFalse(sink.ops.contains(Opcodes.SMSG_SPELL_START), "no SPELL_START through a WMO");
    }

    @Test
    void tickAliveWhenEventAiVictimInSightShouldCast() throws IOException {
        writeWall(X + 50f);
        Sink sink = castAcrossWall();
        assertTrue(sink.ops.contains(Opcodes.SMSG_SPELL_START));
    }

    /** Creature at (X, Y) in combat with the player at (X + 3, Y); one EventAI timer cast after 500 ms. */
    private Sink castAcrossWall() throws IOException {
        World world = worldWithVmaps();
        Sink sink = login(world);
        Player p = sink.session.player();
        float ox = p.x;
        float oy = p.y;
        p.relocate(X + 3f, Y, 0f, (float) Math.PI);
        GameMap m = world.map(0, 0);
        m.reindex(p, ox, oy);
        Creature c = world.objectMgr.spawnCreature(6, 0, X, Y, 0f, 0f, null);
        c.eventAi = new EventAi();
        c.eventAi.load(List.of(EventAi.Script.timerInCombat(0, 1000, SPELL, EventAi.TARGET_HOSTILE)));
        m.add(c);
        world.engage(c, p);
        sink.ops.clear();
        CreatureTickService.tickAlive(world, m, c, 501);
        return sink;
    }

    private World worldWithVmaps() throws IOException {
        Path conf = dataDir.resolve("test.conf");
        Files.writeString(conf, "DataDir = \"" + dataDir.toString().replace('\\', '/') + "\"\n");
        return new World(Conf.load(conf, null), null, null, null);
    }

    /** Vertical WMO in the plane world-x = wallX across Y ± 4, tall enough for the chest-height ray. */
    private void writeWall(float wallX) throws IOException {
        float[] a = VMapFixture.internal(wallX, Y - 4f, -2f);
        float[] b = VMapFixture.internal(wallX, Y + 4f, -2f);
        float[] c = VMapFixture.internal(wallX, Y, 6f);
        float[] verts = {a[0], a[1], a[2], b[0], b[1], b[2], c[0], c[1], c[2]};
        Path dir = Files.createDirectories(dataDir.resolve("vmaps"));
        Files.write(dir.resolve("wall.wmo.vmo"), VMapFixture.model(verts, new int[]{0, 1, 2}, waterTiles, waterTiles));
        float[] lo = {-1e5f, -1e5f, -1e5f};
        float[] hi = {1e5f, 1e5f, 1e5f};
        VMapFixture.tree(false, 1)
                .spawn(VMapFixture.HAS_BOUND, 1, new float[3], 1f, lo, hi, "wall.wmo").u32(0)
                .write(dir.resolve("000.vmtree"));
    }

    private static Sink login(World world) {
        Sink sink = new Sink();
        WorldSession s = new WorldSession(sink, ACC.id());
        s.injectAccount(ACC);
        Player created = world.characters.create(ACC.id(), "Owner", 1, 1, 0, 1, 1, 1, 1, 0, world.objectMgr);
        WowBuffer g = new WowBuffer(8);
        g.putU64(created.guid);
        s.handle(world, Opcodes.CMSG_PLAYER_LOGIN, g.array());
        sink.ops.clear();
        sink.session = s;
        return sink;
    }

    private static final class Sink implements PacketSink {
        final List<Integer> ops = new ArrayList<>();
        WorldSession session;

        @Override
        public void send(int opcode, byte[] payload) {
            ops.add(opcode);
        }

        @Override
        public void close() {
        }
    }
}
