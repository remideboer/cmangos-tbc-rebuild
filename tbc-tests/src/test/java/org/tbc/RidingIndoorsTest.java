package org.tbc;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.tbc.common.Conf;
import org.tbc.common.WowBuffer;
import org.tbc.world.entity.Creature;
import org.tbc.world.entity.Unit;
import org.tbc.world.net.wow8606.Opcodes;
import org.tbc.world.net.wow8606.UpdateFields;
import org.tbc.world.spell.SpellEngine;
import org.tbc.world.spell.SpellTraits;
import org.tbc.world.training.TravelDonkey;
import org.tbc.world.world.World;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.ByteBuffer;
import java.nio.ByteOrder;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** D-108, TP-SL34-1310 to 1313: nobody rides indoors. East of the start stands an inn, and behind it lies a paved street. */
class RidingIndoorsTest extends NpcScriptFixture {
    private static final float START_X = -8949.95f;
    private static final float START_Y = -132.493f;
    private static final float START_Z = 83.5312f;
    private static final float MIDDLE = 0.5f * 64 * 533.33333f;
    private static final float DOOR = 20;
    private static final float BACK = 60;
    private static final float STREET_END = 100;
    private static final float INN = 40;
    private static final float STREET = 80;
    private static final int ONLY_OUTDOORS = 0x58;
    private static final int ATTR_ONLY_OUTDOORS = 0x8000;
    private static final int ATTR_PASSIVE = 0x40;

    @TempDir
    Path dir;
    private Creature body;

    @Override
    World create() {
        try {
            Path vmaps = Files.createDirectories(dir.resolve("vmaps"));
            float[] lo = {-1e6f, -1e6f, -1e6f};
            float[] hi = {1e6f, 1e6f, 1e6f};
            String name = "inn.wmo";
            Bytes model = new Bytes().text("VMAP_7.0").text("WMOD").ints(8, 1).text("GMOD").ints(2);
            floor(model, 0x2805, DOOR, BACK);
            floor(model, 0x8009, BACK, STREET_END);
            Files.write(vmaps.resolve(name + ".vmo"), model.text("GBIH").leaf(lo, hi, 2).done());
            Files.write(vmaps.resolve("000.vmtree"), new Bytes().text("VMAP_7.0").raw(0).text("NODE").leaf(lo, hi, 1).text("GOBJ")
                    .ints(4).raw(0, 0).ints(1).floats(0, 0, 0, 0, 0, 0, 1).floats(lo).floats(hi).ints(name.length()).text(name)
                    .ints(0).done());
            Path conf = dir.resolve("world.conf");
            Files.writeString(conf, "DataDir = " + dir.toString().replace('\\', '/') + "\n");
            return new World(Conf.load(conf, null), null, null, null);
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }

    /** A part of the building from {@code from} to {@code to} yards east of the start, open to all heights above its floor. */
    private static void floor(Bytes model, int flags, float from, float to) {
        float west = MIDDLE - (START_X + from);
        float east = MIDDLE - (START_X + to);
        float y = MIDDLE - START_Y;
        float z = START_Z - 0.05f;
        model.floats(east, y - 100, z - 1).floats(west, y + 100, z + 20).ints(flags, 1)
                .text("VERT").ints(4 + 36, 3).floats(east - 300, y - 300, z, west + 300, y - 300, z, (east + west) / 2, y + 600, z)
                .text("TRIM").ints(4 + 12, 1).ints(0, 1, 2)
                .text("MBIH").leaf(new float[]{-1e6f, -1e6f, -1e6f}, new float[]{1e6f, 1e6f, 1e6f}, 1).text("LIQU").ints(0);
    }

    @BeforeEach
    void companion() {
        world.characters.save(world.characters.create(ACC.id(), "Helper", 1, 1, 0, 1, 1, 1, 1, 0, world.objectMgr));
        world.addSession(client.session());
        assertEquals("Companion summoned.", world.companions.summon(world, p, "Helper"));
        body = p.companions[0].worldBody();
        run(500);
    }

    /** TP-SL34-1310: through the door on foot, main and companion. Out again nothing mounts by itself. */
    @Test
    void whoRidesIntoAnInnGetsOff() {
        float onFoot = p.runSpeed();
        mount();
        assertTrue(body.isMounted());
        go(DOOR - 1);
        assertTrue(p.mounted, "in front of the door");
        client.clear();
        go(INN);
        assertFalse(p.mounted);
        assertFalse(p.hasAura(TravelDonkey.SPELL));
        assertEquals(onFoot, p.runSpeed(), 0.001f);
        run(200);
        assertEquals(0, client.valuesField(p.guid, UpdateFields.UNIT_FIELD_MOUNTDISPLAYID));
        assertFalse(body.isMounted());
        assertEquals(0, client.valuesField(body.guid, UpdateFields.UNIT_FIELD_MOUNTDISPLAYID));
        go(0);
        run(200);
        assertFalse(p.mounted);
    }

    /** TP-SL34-1311: a companion that is still inside goes on foot while its owner rides outside, and gets on out there. */
    @Test
    void aCompanionInsideGoesOnFoot() {
        mount();
        assertTrue(body.isMounted());
        body.relocate(START_X + DOOR + 3, START_Y, START_Z, 0);
        run(100);
        assertTrue(p.mounted);
        assertFalse(body.isMounted());
        run(5_000);
        assertTrue(body.distance2d(p) < DOOR, "it came out");
        assertTrue(body.isMounted());
    }

    /** TP-SL34-1312: indoors the client hears why it cannot mount; on the street behind the inn it can. */
    @Test
    void indoorsNobodyGetsOn() {
        go(INN);
        client.clear();
        client.castSpell(world, TravelDonkey.SPELL, 1, 0);
        run(TravelDonkey.CAST_MS + 200);
        assertFalse(p.mounted);
        WowBuffer refused = new WowBuffer(packets(SpellEngine.opcodeCastResult()).get(0));
        assertEquals(TravelDonkey.SPELL, refused.getU32());
        assertEquals(ONLY_OUTDOORS, refused.getU8());
        go(STREET);
        mount();
        go(STREET + 5);
        assertTrue(p.mounted, "a street is part of a building too");
    }

    /** TP-SL34-1313: a game master keeps all, a passive talent stays, and any other spell for outdoors ends, such as Ghost Wolf. */
    @Test
    void theSpellAndThePlayerDecide() {
        p.auras.add(new Unit.Aura(BUFF, 60_000, 1));
        trait(ATTR_ONLY_OUTDOORS);
        p.gmMode = true;
        go(INN);
        assertTrue(p.hasAura(BUFF), "a game master");
        p.gmMode = false;
        trait(ATTR_ONLY_OUTDOORS | ATTR_PASSIVE);
        go(INN + 1);
        assertTrue(p.hasAura(BUFF), "a passive one");
        trait(ATTR_ONLY_OUTDOORS);
        go(0);
        assertTrue(p.hasAura(BUFF), "outdoors");
        go(INN);
        assertFalse(p.hasAura(BUFF));
    }

    private void trait(int attributes) {
        world.spells.rules.traits.put(BUFF, new SpellTraits.Trait(SpellTraits.MAGIC, attributes, 0, 0));
    }

    private void go(float east) {
        client.heartbeat(world, START_X + east, START_Y, START_Z, 0);
    }

    private void mount() {
        client.castSpell(world, TravelDonkey.SPELL, 1, 0);
        run(TravelDonkey.CAST_MS + 200);
        assertTrue(p.mounted);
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

        /** A tree with one leaf that holds {@code n} objects. */
        Bytes leaf(float[] lo, float[] hi, int n) {
            floats(lo).floats(hi).ints(3, 3 << 30, n, 0, n);
            for (int i = 0; i < n; i++) {
                ints(i);
            }
            return this;
        }

        byte[] done() {
            return out.toByteArray();
        }
    }
}
