package org.tbc.world.map;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.tbc.world.map.LeapPath.Spot;

import java.nio.ByteBuffer;
import java.nio.ByteOrder;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.function.DoubleUnaryOperator;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** TP-SL34-191: where Blink ends. The jumps go east (x grows) over 20 yards. */
class LeapPathTest {
    private static final double NOTHING = Double.NaN;

    private static Spot jump(float z, DoubleUnaryOperator floor, DoubleUnaryOperator water, double wall) {
        return LeapPath.end(new LeapPath.Ground() {
            @Override
            public float floor(float x, float y, float at, float range) {
                float f = (float) floor.applyAsDouble(x);
                return Math.abs(f - at) < range ? f : Float.NaN;
            }

            @Override
            public float water(float x, float y) {
                return (float) water.applyAsDouble(x);
            }

            @Override
            public boolean clear(Spot from, Spot to) {
                return !(from.x() < wall && to.x() >= wall);
            }
        }, new Spot(0, 0, z), 0f, 20f);
    }

    @Test
    void aFlatFieldGivesTheFullDistance() {
        assertEquals(new Spot(20, 0, 10), jump(10, x -> 10, x -> NOTHING, 99));
    }

    @Test
    void aSlopeIsFollowedUpAndDown() {
        assertEquals(20f, jump(10, x -> 10 + x / 2, x -> NOTHING, 99).z(), 0.1f);
        assertEquals(0f, jump(10, x -> 10 - x / 2, x -> NOTHING, 99).z(), 0.1f);
    }

    @Test
    void aSteepSlopeStopsTheJump() {
        assertEquals(6f, jump(10, x -> x <= 6 ? 10 : 10 + (x - 6) * 1.5, x -> NOTHING, 99).x(), 0.01f);
    }

    @Test
    void aWallStopsTheJump() {
        assertEquals(8f, jump(10, x -> 10, x -> NOTHING, 9).x(), 0.01f);
        assertEquals(8f, jump(10, x -> NOTHING, x -> NOTHING, 9).x(), 0.01f);
    }

    @Test
    void anEdgeStopsTheJump() {
        assertEquals(12f, jump(10, x -> x <= 13 ? 10 : -50, x -> NOTHING, 99).x(), 0.01f);
        assertEquals(12f, jump(10, x -> x <= 13 ? 10 : -50, x -> 0, 99).x(), 0.01f);
    }

    @Test
    void theWayGoesOnOverTheWater() {
        Spot end = jump(10, x -> x <= 5 ? 10 : 10 - (x - 5) / 2, x -> 9.5, 99);
        assertEquals(20f, end.x(), 0.01f);
        assertEquals(8.7f, end.z(), 0.01f);
    }

    @Test
    void aSwimmerKeepsItsDepthAndRisesWithTheBottom() {
        assertEquals(new Spot(20, 0, 3), jump(3, x -> -40, x -> 9.5, 99));
        assertEquals(5f, jump(3, x -> x < 10 ? 1 : 5, x -> 9.5, 99).z(), 0.01f);
    }

    @Test
    void aFallGoesStraightOnAndLandsWhenTheGroundIsNear() {
        assertEquals(new Spot(20, 0, 30), jump(30, x -> 10, x -> NOTHING, 99));
        assertEquals(new Spot(20, 0, 10), jump(16, x -> 10, x -> NOTHING, 99));
    }

    @Test
    void theWaterComesFromTheMapFile(@TempDir Path dir) throws Exception {
        Files.createDirectories(dir.resolve("maps"));
        write(dir, "0003232.map", 3, 42f);
        write(dir, "0003132.map", 3, -5f);
        write(dir, "0003231.map", 0, 42f);
        Terrain t = new Terrain(dir);

        assertEquals(42f, t.water(0, -1f, -1f), 0.01f);
        assertTrue(Float.isNaN(t.water(0, 1f, -1f)), "the surface is under the ground");
        assertTrue(Float.isNaN(t.water(0, -1f, 1f)), "no kind of water");
        assertTrue(Float.isNaN(t.water(1, -1f, -1f)), "no file");
        assertTrue(Float.isNaN(new Terrain(null).water(0, 0, 0)));
    }

    /** One tile with ground at 10 and a full sheet of water. */
    private static void write(Path dir, String name, int kind, float level) throws Exception {
        ByteBuffer b = ByteBuffer.allocate(72).order(ByteOrder.LITTLE_ENDIAN);
        b.put("MAPSs1.4".getBytes());
        for (int v : new int[] {0, 0, 40, 16, 56, 16, 0, 0}) {
            b.putInt(v);
        }
        b.put("MHGT".getBytes()).putInt(1).putFloat(10f).putFloat(10f);
        b.put("MLIQ".getBytes()).put((byte) 3).put((byte) kind).putShort((short) 0);
        b.put(new byte[] {0, 0, (byte) 128, (byte) 128}).putFloat(level);
        Files.write(dir.resolve("maps").resolve(name), b.array());
    }
}
