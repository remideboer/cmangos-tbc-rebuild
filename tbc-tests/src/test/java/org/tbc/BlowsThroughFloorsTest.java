package org.tbc;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.tbc.common.Conf;
import org.tbc.world.ai.NavQuery;
import org.tbc.world.ai.PathFinder;
import org.tbc.world.ai.Waypoint;
import org.tbc.world.combat.MeleeReach;
import org.tbc.world.content.CreatureTemplate;
import org.tbc.world.entity.Creature;
import org.tbc.world.entity.Player;
import org.tbc.world.net.wow8606.Opcodes;
import org.tbc.world.net.wow8606.UpdateFields;
import org.tbc.world.session.PetHandler;
import org.tbc.world.spell.PetStats;
import org.tbc.world.spell.SpellEngine;
import org.tbc.world.world.World;
import org.tbc.common.WowBuffer;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.ByteBuffer;
import java.nio.ByteOrder;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** D-101: nobody strikes through a floor. Planks lie over the start of the player. */
class BlowsThroughFloorsTest extends NpcScriptFixture {
    private static final float START_X = -8949.95f;
    private static final float START_Y = -132.493f;
    private static final float START_Z = 83.5312f;
    private static final float MIDDLE = 0.5f * 64 * 533.33333f;
    private static final float PLANKS = START_Z + 3.4f;
    /** So far from the player the planks end. */
    private static final float EDGE = 8f;
    /** Mr. Smite stood 6.8 yards higher, with arms of 6.4 yards. */
    private static final float SMITE_HIGH = 6.8f;
    private static final float SMITE_REACH = 4.9f;
    private static final int SUMMON_VOIDWALKER = 697;

    @TempDir
    Path dir;
    private boolean stairs;

    @Override
    World create() {
        try {
            Path vmaps = Files.createDirectories(dir.resolve("vmaps"));
            float x = MIDDLE - START_X;
            float edge = MIDDLE - (START_Y + EDGE);
            float[] corners = {x - 300, edge, PLANKS, x + 300, edge, PLANKS, x, edge + 600, PLANKS};
            float[] lo = {-1e6f, -1e6f, -1e6f};
            float[] hi = {1e6f, 1e6f, 1e6f};
            Files.write(vmaps.resolve("planks.wmo.vmo"), new Bytes().text("VMAP_7.0").text("WMOD").ints(8, 1).text("GMOD")
                    .ints(1).floats(lo).floats(hi).ints(0, 1).text("VERT").ints(4 + 36, 3).floats(corners).text("TRIM")
                    .ints(4 + 12, 1).ints(0, 1, 2).text("MBIH").leaf(lo, hi).text("LIQU").ints(0).text("GBIH").leaf(lo, hi).done());
            String name = "planks.wmo";
            Files.write(vmaps.resolve("000.vmtree"), new Bytes().text("VMAP_7.0").raw(0).text("NODE").leaf(lo, hi).text("GOBJ")
                    .ints(4).raw(0, 0).ints(1).floats(0, 0, 0, 0, 0, 0, 1).floats(lo).floats(hi).ints(name.length()).text(name)
                    .ints(0).done());
            Path conf = dir.resolve("world.conf");
            Files.writeString(conf, "DataDir = " + dir.toString().replace('\\', '/') + "\n");
            return new World(Conf.load(conf, null), null, null, null);
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }

    @BeforeEach
    void planks() {
        world.addSession(client.session());
        assertEquals(START_Z, p.z, 0.5f, "the planks are made for this start");
        assertFalse(world.surfaces().lineOfSight().clear(0, p.x, p.y, p.z, p.x, p.y, p.z + SMITE_HIGH));
        world.pathFinder(PathFinder.requiring(new Mesh()));
    }

    @Test
    @DisplayName("TP-SL34-1236: an enemy on the floor above does not strike through it, however long its arms, and gives up")
    void anEnemyUpstairsDoesNotStrike() {
        Creature smite = upstairs(SMITE_HIGH, SMITE_REACH);
        fight(smite);
        smite.setHealth(HEALTH / 2);
        run(8_000);
        assertEquals(0, blows(), "blows through the planks");
        assertTrue(smite.health() < HEALTH, "it gives up only after ten seconds");
        run(4_000);
        assertEquals(HEALTH, smite.health());
    }

    @Test
    @DisplayName("TP-SL34-1236: nor does one with short arms that looks down from the edge")
    void anEnemyFarAboveInTheOpenDoesNotStrike() {
        Creature guard = upstairs(8f, 1.5f);
        p.relocate(p.x + 400f, p.y, p.z, p.o);
        guard.relocate(p.x + 2f, p.y, p.z + 8f, guard.o);
        assertTrue(world.surfaces().lineOfSight().clear(guard, p));
        fight(guard);
        run(8_000);
        assertEquals(0, blows());
    }

    @Test
    @DisplayName("TP-SL34-1237: with stairs it runs down to the player, and strikes there")
    void anEnemyUpstairsTakesTheStairs() {
        stairs = true;
        Creature smite = upstairs(SMITE_HIGH, SMITE_REACH);
        fight(smite);
        run(1_000);
        assertEquals(0, blows());
        assertTrue(client.saw(Opcodes.SMSG_MONSTER_MOVE), "the client sees it run");
        run(12_000);
        assertEquals(p.z, smite.z, 0.5f);
        assertTrue(blows() > 0);
    }

    @Test
    @DisplayName("TP-SL34-1238: a pet does not strike through the floor either")
    void aPetDoesNotStrike() {
        Creature voidwalker = pet();
        Creature foe = npc(MONSTER, 1f);
        attack(foe);
        run(3_000);
        assertTrue(foe.health() < HEALTH, "beside it, it strikes");
        foe.relocate(voidwalker.x, voidwalker.y, p.z + 3.8f, foe.o);
        assertTrue(voidwalker.distance3d(foe) < MeleeReach.meleeRange(voidwalker, foe), "near enough");
        assertFalse(MeleeReach.canReachWithMeleeAttack(voidwalker, foe));
    }

    @Test
    @DisplayName("TP-SL34-1238: a companion does not strike through the floor either")
    void aCompanionDoesNotStrike() {
        Player alt = world.characters.create(ACC.id(), "Helper", 1, 1, 0, 1, 1, 1, 1, 0, world.objectMgr);
        world.characters.save(alt);
        world.companions.summon(world, p, "Helper");
        Creature body = p.companions[0].worldBody();
        Creature foe = npc(MONSTER, 1f);
        hit(foe);
        run(3_000);
        assertTrue(MeleeReach.canReachWithMeleeAttack(body, foe), "beside it, it strikes");
        foe.relocate(body.x + 0.5f, body.y, body.z + 3.8f, foe.o);
        assertTrue(body.distance3d(foe) < MeleeReach.meleeRange(body, foe), "near enough");
        assertFalse(MeleeReach.canReachWithMeleeAttack(body, foe));
    }

    @Test
    @DisplayName("TP-SL34-1239: on a slope, or from a step in the open, it strikes as before")
    void aSlopeIsNoFloor() {
        p.relocate(p.x + 400f, p.y, p.z, p.o);
        Creature near = npc(MONSTER, 3f);
        near.relocate(near.x, near.y, p.z + 2.9f, near.o);
        fight(near);
        run(4_000);
        assertTrue(blows() > 0, "on a slope");
        map.remove(near);
        client.clear();
        Creature giant = upstairs(6f, SMITE_REACH);
        giant.relocate(p.x + 3f, p.y, p.z + 6f, giant.o);
        fight(giant);
        run(4_000);
        assertTrue(blows() > 0, "a giant on a ledge");
    }

    private void fight(Creature foe) {
        world.engage(foe, p);
        foe.threatManager.add(p, 100f);
        client.clear();
    }

    private int blows() {
        return packets(Opcodes.SMSG_ATTACKERSTATEUPDATE).size();
    }

    private Creature upstairs(float high, float reach) {
        Creature c = npc(MONSTER, 2f);
        c.setFloat(UpdateFields.UNIT_FIELD_COMBATREACH, reach);
        c.relocate(c.x, c.y, p.z + high, c.o);
        return c;
    }

    private Creature pet() {
        p.clazz = 9;
        p.level = 20;
        world.spells.catalog.putTemplate(SUMMON_VOIDWALKER, SpellEngine.EFFECT_SUMMON_PET, 0, 32, 0, 0, 0, 0f, 0, 0, 0, 0,
                0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 1860, 0, 0);
        world.objectMgr.creatures.put(1860, new CreatureTemplate(1860, "Voidwalker", 1, MONSTER, 40, 1, 0, "", "", 0));
        world.spells.rules.pets.put(1860, 20, new PetStats.Level(700, 300, 500, 20, 50, 20, 40, 30, 30));
        p.spells.add(SUMMON_VOIDWALKER);
        client.castSpell(world, SUMMON_VOIDWALKER, 1, p.guid);
        return map.creatures.get(p.pet.guid);
    }

    private void attack(Creature foe) {
        WowBuffer b = new WowBuffer(20);
        b.putU64(p.pet.guid);
        b.putU32(PetHandler.COMMAND_ATTACK | PetHandler.ACT_COMMAND << 24);
        b.putU64(foe.guid);
        client.handle(world, Opcodes.CMSG_PET_ACTION, b.array());
    }

    /** Walks straight on one floor. To another one only by the stairs, beyond the planks; without them it ends above. */
    private final class Mesh implements NavQuery {
        @Override
        public boolean available(int mapId) {
            return true;
        }

        @Override
        public List<Waypoint> findPath(int mapId, float sx, float sy, float sz, float dx, float dy, float dz,
                boolean straightLine) {
            if (Math.abs(sz - dz) < 3f) {
                return List.of(new Waypoint(dx, dy, dz));
            }
            if (!stairs) {
                return List.of(new Waypoint(dx, dy, sz));
            }
            return List.of(new Waypoint(sx, START_Y + EDGE + 2f, sz), new Waypoint(sx, START_Y + EDGE + 12f, dz),
                    new Waypoint(dx, dy, dz));
        }

        @Override
        public List<Waypoint> randomPoint(int mapId, float hx, float hy, float hz, float radius, double angle01,
                double dist01) {
            return List.of();
        }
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
