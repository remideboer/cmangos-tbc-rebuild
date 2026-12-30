package org.tbc.world.companion;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.tbc.common.Conf;
import org.tbc.common.WowBuffer;
import org.tbc.world.entity.Creature;
import org.tbc.world.entity.Player;
import org.tbc.world.net.wow8606.Opcodes;
import org.tbc.world.session.PacketSink;
import org.tbc.world.session.TaxiHandler;
import org.tbc.world.session.WorldSession;
import org.tbc.world.vmap.VMapFixture;
import org.tbc.world.world.Account;
import org.tbc.world.world.World;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** Follow walks the vmap floor and stops at a WMO like a creature step does. */
class CompanionFollowCollisionTest {
    private static final Account ACC =
            new Account(1, "PLAYER", new byte[40], 3, 1, "Win", "x86");
    private static final float X = -100f;
    private static final float Y = 200f;
    private static final float[] LO = {-1e5f, -1e5f, -1e5f};
    private static final float[] HI = {1e5f, 1e5f, 1e5f};

    @TempDir
    Path dataDir;

    @Test
    void followWhenStepCrossesWallShouldStayThisSideAndStop() throws IOException {
        writeWmo(wallBetween(X + 0.5f));
        World world = worldWithVmaps();
        Sink sink = login(world, "Owner");
        Player owner = sink.session.player();
        owner.relocate(X, Y, 0f, 0f);
        Creature body = summon(world, owner);
        CompanionBehavior.tick(world, owner, 50);
        assertTrue(body.x < X + 0.5f, "body spawns on the owner's side of the wall");

        owner.relocate(X + 8f, Y, 0f, 0f);
        sink.moves.clear();
        for (int i = 0; i < 20; i++) {
            CompanionBehavior.tick(world, owner, 50);
        }

        assertTrue(body.x < X + 0.5f, "follow must not step through the WMO: x=" + body.x);
        assertEquals(0, count(sink, TaxiHandler.MONSTER_MOVE_NORMAL),
                "client must not receive a straight spline through the wall");
        assertEquals(1, count(sink, TaxiHandler.MONSTER_MOVE_STOP), "one MonsterMoveStop at the wall");
    }

    @Test
    void followWhenOwnerLeapsAcrossWallShouldNotTeleportThroughWall() throws IOException {
        writeWmo(wallBetween(X + 0.5f));
        World world = worldWithVmaps();
        Sink sink = login(world, "Owner");
        Player owner = sink.session.player();
        owner.relocate(X, Y, 0f, 0f);
        Creature body = summon(world, owner);
        CompanionBehavior.tick(world, owner, 50);

        owner.relocate(X + 50f, Y, 0f, 0f);
        sink.moves.clear();
        CompanionBehavior.tick(world, owner, 50);

        assertTrue(body.x < X + 0.5f, "leash snap must not pass the WMO: x=" + body.x);
        assertEquals(0, count(sink, TaxiHandler.MONSTER_MOVE_NORMAL),
                "client must not receive a spline through the wall");
        assertEquals(1, count(sink, TaxiHandler.MONSTER_MOVE_STOP), "one MonsterMoveStop at the wall");
    }

    @Test
    void followWhenOwnerHoversAboveFloorShouldWalkOnTheFloor() throws IOException {
        writeWmo(floorTriangleAtQuery(10f));
        World world = worldWithVmaps();
        Sink sink = login(world, "Owner");
        Player owner = sink.session.player();
        owner.relocate(X - 2f, Y, 10f, 0f);
        Creature body = summon(world, owner);
        CompanionBehavior.tick(world, owner, 50);

        owner.relocate(X + 2f, Y, 14f, 0f);
        sink.last.clear();
        for (int i = 0; i < 40; i++) {
            CompanionBehavior.tick(world, owner, 50);
        }

        assertEquals(10f, body.z, 0.1f, "body stays on the slab, not at the owner's hovering z");
        assertEquals(10f, destZ(sink.last.get(Opcodes.SMSG_MONSTER_MOVE)), 0.1f,
                "spline destination is on the floor");
    }

    @Test
    void followWhenBodyIsUnderFloorShouldStandOnFloorFoundFromOwner() throws IOException {
        writeWmo(floorTriangleAtQuery(10f));
        World world = worldWithVmaps();
        Sink sink = login(world, "Owner");
        Player owner = sink.session.player();
        owner.relocate(X, Y, 10f, 0f);
        Creature body = summon(world, owner);
        CompanionBehavior.tick(world, owner, 50);
        body.relocate(body.x, body.y, 8f, body.o);
        sink.last.clear();
        CompanionBehavior.tick(world, owner, 50);
        assertEquals(10f, body.z, 0.1f, "a point under the floor is lifted by the ray from the owner");
        if (sink.last.containsKey(Opcodes.SMSG_MONSTER_MOVE)) {
            assertEquals(10f, destZ(sink.last.get(Opcodes.SMSG_MONSTER_MOVE)), 0.1f);
        }
    }

    private World worldWithVmaps() throws IOException {
        Path conf = dataDir.resolve("test.conf");
        Files.writeString(conf, "DataDir = \"" + dataDir.toString().replace('\\', '/') + "\"\n");
        return new World(Conf.load(conf, null), null, null, null);
    }

    private void writeWmo(float[] verts) throws IOException {
        Path dir = Files.createDirectories(dataDir.resolve("vmaps"));
        Files.write(dir.resolve("floor.wmo.vmo"), VMapFixture.model(verts, new int[]{0, 1, 2}));
        VMapFixture.tree(false, 1)
                .spawn(VMapFixture.HAS_BOUND, 1, new float[3], 1f, LO, HI, "floor.wmo").u32(0)
                .write(dir.resolve("000.vmtree"));
    }

    /** Horizontal triangle around the internal-rep image of (X, Y). */
    private static float[] floorTriangleAtQuery(float z) {
        float[] c = VMapFixture.internal(X, Y, z);
        return new float[]{c[0] - 5, c[1] - 5, z, c[0] + 5, c[1] - 5, z, c[0], c[1] + 5, z};
    }

    /** Vertical WMO in the plane world-x = wallX, covering the chest-height ray along +X. */
    private static float[] wallBetween(float wallX) {
        float[] a = VMapFixture.internal(wallX, Y - 4f, -2f);
        float[] b = VMapFixture.internal(wallX, Y + 4f, -2f);
        float[] c = VMapFixture.internal(wallX, Y, 6f);
        return new float[]{a[0], a[1], a[2], b[0], b[1], b[2], c[0], c[1], c[2]};
    }

    private static Creature summon(World world, Player owner) {
        Player alt = world.characters.create(ACC.id(), "Alt", 1, 1, 0, 1, 1, 1, 1, 0, world.objectMgr);
        world.characters.save(alt);
        assertEquals(CompanionService.OK_SUMMON, world.companions.summon(world, owner, "Alt"));
        return owner.companion.worldBody();
    }

    private static int count(Sink sink, int moveType) {
        int n = 0;
        for (byte[] p : sink.moves) {
            if (moveType(p) == moveType) {
                n++;
            }
        }
        return n;
    }

    private static int moveType(byte[] spline) {
        WowBuffer pkt = new WowBuffer(spline);
        pkt.getPackedGuid();
        pkt.getFloat();
        pkt.getFloat();
        pkt.getFloat();
        pkt.getU32();
        return pkt.getU8();
    }

    private static float destZ(byte[] spline) {
        WowBuffer pkt = new WowBuffer(spline);
        pkt.getPackedGuid();
        pkt.getFloat();
        pkt.getFloat();
        pkt.getFloat();
        pkt.getU32();
        pkt.getU8();
        pkt.getU32();
        pkt.getU32();
        pkt.getU32();
        pkt.getFloat();
        pkt.getFloat();
        return pkt.getFloat();
    }

    private static Sink login(World world, String name) {
        Sink sink = new Sink();
        WorldSession s = new WorldSession(sink, ACC.id());
        s.injectAccount(ACC);
        Player created = world.characters.create(ACC.id(), name, 1, 1, 0, 1, 1, 1, 1, 0, world.objectMgr);
        WowBuffer g = new WowBuffer(8);
        g.putU64(created.guid);
        s.handle(world, Opcodes.CMSG_PLAYER_LOGIN, g.array());
        sink.ops.clear();
        sink.session = s;
        return sink;
    }

    private static final class Sink implements PacketSink {
        final List<Integer> ops = new ArrayList<>();
        final List<byte[]> moves = new ArrayList<>();
        final java.util.Map<Integer, byte[]> last = new java.util.HashMap<>();
        WorldSession session;

        @Override
        public void send(int opcode, byte[] payload) {
            ops.add(opcode);
            last.put(opcode, payload);
            if (opcode == Opcodes.SMSG_MONSTER_MOVE) {
                moves.add(payload);
            }
        }

        @Override
        public void close() {
        }
    }
}
