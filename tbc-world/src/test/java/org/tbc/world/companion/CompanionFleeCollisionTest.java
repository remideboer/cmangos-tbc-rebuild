package org.tbc.world.companion;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.tbc.common.Conf;
import org.tbc.common.WowBuffer;
import org.tbc.world.entity.Creature;
import org.tbc.world.entity.Player;
import org.tbc.world.entity.Unit;
import org.tbc.world.net.wow8606.Opcodes;
import org.tbc.world.net.wow8606.UpdateFields;
import org.tbc.world.session.PacketSink;
import org.tbc.world.session.WorldSession;
import org.tbc.world.vmap.VMapFixture;
import org.tbc.world.world.Account;
import org.tbc.world.world.World;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.HashMap;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** The near-death flee dash obeys the same vmap floor and WMO rule as a creature step. */
class CompanionFleeCollisionTest {
    private static final Account ACC =
            new Account(1, "PLAYER", new byte[40], 3, 1, "Win", "x86");
    private static final float X = -100f;
    private static final float Y = 200f;
    private static final float[] LO = {-1e5f, -1e5f, -1e5f};
    private static final float[] HI = {1e5f, 1e5f, 1e5f};

    @TempDir
    Path dataDir;

    @Test
    void fleeWhenDashCrossesWallShouldStopThisSideOfTheWall() throws IOException {
        writeWmo(wallBetween(X + 3f));
        World world = worldWithVmaps();
        Sink sink = login(world, "Owner");
        Player owner = sink.session.player();
        Creature body = summonNearDeath(world, owner, 0f);
        Creature mob = spawnPrey(world, owner, X - 1f, 0f);
        owner.victim = mob.guid;

        CompanionBehavior.tick(world, owner, 50);

        assertEquals(Unit.UNIT_FLAG_FLEEING, body.getInt(UpdateFields.UNIT_FIELD_FLAGS) & Unit.UNIT_FLAG_FLEEING);
        assertTrue(body.x > X, "companion still runs away from the prey: x=" + body.x);
        assertTrue(body.x < X + 3f, "flee must not dash through the WMO: x=" + body.x);
        assertEquals(body.x, destX(sink.last.get(Opcodes.SMSG_MONSTER_MOVE)), 0.01f,
                "spline destination stops at the wall too");
    }

    @Test
    void fleeWhenBodyHoversAboveFloorShouldLandOnTheFloor() throws IOException {
        writeWmo(floorSlabAround(X + 9f, 10f));
        World world = worldWithVmaps();
        Sink sink = login(world, "Owner");
        Player owner = sink.session.player();
        Creature body = summonNearDeath(world, owner, 14f);
        Creature mob = spawnPrey(world, owner, X - 1f, 14f);
        owner.victim = mob.guid;

        CompanionBehavior.tick(world, owner, 50);

        assertEquals(10f, body.z, 0.1f, "flee destination is on the slab, not at the hovering z");
        assertEquals(10f, destZ(sink.last.get(Opcodes.SMSG_MONSTER_MOVE)), 0.1f,
                "spline destination is on the floor");
    }

    private World worldWithVmaps() throws IOException {
        Path conf = dataDir.resolve("test.conf");
        Files.writeString(conf, "DataDir = \"" + dataDir.toString().replace('\\', '/') + "\"\n");
        return new World(Conf.load(conf, null), null, null, null);
    }

    private void writeWmo(float[] verts) throws IOException {
        Path dir = Files.createDirectories(dataDir.resolve("vmaps"));
        Files.write(dir.resolve("wall.wmo.vmo"), VMapFixture.model(verts, new int[]{0, 1, 2}));
        VMapFixture.tree(false, 1)
                .spawn(VMapFixture.HAS_BOUND, 1, new float[3], 1f, LO, HI, "wall.wmo").u32(0)
                .write(dir.resolve("000.vmtree"));
    }

    /** Vertical WMO in the plane world-x = wallX, covering the chest-height ray along +X. */
    private static float[] wallBetween(float wallX) {
        float[] a = VMapFixture.internal(wallX, Y - 4f, -2f);
        float[] b = VMapFixture.internal(wallX, Y + 4f, -2f);
        float[] c = VMapFixture.internal(wallX, Y, 6f);
        return new float[]{a[0], a[1], a[2], b[0], b[1], b[2], c[0], c[1], c[2]};
    }

    /** Horizontal triangle wide enough to sit under both the start and the 18 yd flee destination. */
    private static float[] floorSlabAround(float x, float z) {
        float[] c = VMapFixture.internal(x, Y, z);
        return new float[]{c[0] - 30, c[1] - 30, z, c[0] + 30, c[1] - 30, z, c[0], c[1] + 30, z};
    }

    private static Creature summonNearDeath(World world, Player owner, float z) {
        owner.relocate(X, Y, z, 0f);
        world.characters.create(ACC.id(), "Alt", 1, 1, 0, 1, 1, 1, 1, 0, world.objectMgr);
        assertEquals(CompanionService.OK_SUMMON, world.companions.summon(world, owner, "Alt"));
        Creature body = owner.companion.worldBody();
        body.relocate(X, Y, z, 0f);
        body.setInt(UpdateFields.UNIT_FIELD_MAXHEALTH, 100);
        body.setHealth(15);
        return body;
    }

    private static Creature spawnPrey(World world, Player owner, float x, float z) {
        Creature mob = new Creature();
        mob.guid = 0xF1300000000000A1L;
        mob.applyTemplate(6, "Prey", 1, 7, 500, 1);
        mob.applyCombatStats(5f, 5f, 2000, 1.5f);
        mob.mapId = owner.mapId;
        mob.x = x;
        mob.y = Y;
        mob.z = z;
        world.map(owner.mapId, owner.instanceId).creatures.put(mob.guid, mob);
        return mob;
    }

    private static float destX(byte[] spline) {
        WowBuffer pkt = splineDest(spline);
        return pkt.getFloat();
    }

    private static float destZ(byte[] spline) {
        WowBuffer pkt = splineDest(spline);
        pkt.getFloat();
        pkt.getFloat();
        return pkt.getFloat();
    }

    /** Position the reader on the first destination float of a MONSTER_MOVE_NORMAL spline. */
    private static WowBuffer splineDest(byte[] spline) {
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
        return pkt;
    }

    private static Sink login(World world, String name) {
        Sink sink = new Sink();
        WorldSession s = new WorldSession(sink, ACC.id());
        s.injectAccount(ACC);
        Player created = world.characters.create(ACC.id(), name, 1, 1, 0, 1, 1, 1, 1, 0, world.objectMgr);
        WowBuffer g = new WowBuffer(8);
        g.putU64(created.guid);
        s.handle(world, Opcodes.CMSG_PLAYER_LOGIN, g.array());
        sink.last.clear();
        sink.session = s;
        return sink;
    }

    private static final class Sink implements PacketSink {
        final Map<Integer, byte[]> last = new HashMap<>();
        WorldSession session;

        @Override
        public void send(int opcode, byte[] payload) {
            last.put(opcode, payload);
        }

        @Override
        public void close() {
        }
    }
}
