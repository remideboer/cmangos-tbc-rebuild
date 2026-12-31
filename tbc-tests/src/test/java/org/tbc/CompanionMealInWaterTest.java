package org.tbc;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.tbc.common.Conf;
import org.tbc.world.companion.PetHandlerBar;
import org.tbc.world.content.ItemTemplate;
import org.tbc.world.entity.Player;
import org.tbc.world.net.wow8606.MovementInfo;
import org.tbc.world.net.wow8606.UpdateFields;
import org.tbc.world.spell.AuraEngine;
import org.tbc.world.spell.SpellEngine;
import org.tbc.world.world.World;

import java.nio.ByteBuffer;
import java.nio.ByteOrder;
import java.nio.file.Files;
import java.nio.file.Path;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** TP-SL34-1323 to 1325, D-113: a companion does not eat or drink where it swims. */
class CompanionMealInWaterTest extends CompanionBagsFixture {
    private static final int STRENGTH_STAT = 0;
    private static final int MEAL = 99_207;
    private static final int WELL_FED = 33256;
    private static final int ELIXIR_SPELL = 2367;
    private static final int SWIMS = MovementInfo.MOVEFLAG_SWIMMING;
    /** Flat ground at 0. One tile with a lake of 20 yards deep beside dry land, and one where the water is 1 deep. */
    private static final float X = -100f;
    private static final float LAKE = -10f;
    private static final float DRY = -470f;
    private static final float SHALLOWS = -800f;
    private static final float SURFACE = 20f;

    @TempDir
    static Path data;
    private ItemTemplate meal;

    @Override
    World create() {
        try {
            Path maps = Files.createDirectories(data.resolve("maps"));
            Files.write(maps.resolve("0003232.map"), tile(SURFACE, 4));
            Files.write(maps.resolve("0003233.map"), tile(1f, 16));
            Path conf = data.resolve("world.conf");
            Files.writeString(conf, "DataDir = " + data + "\n");
            return new World(Conf.load(conf, null), null, null, null);
        } catch (Exception e) {
            throw new IllegalStateException(e);
        }
    }

    @BeforeEach
    void things() {
        stat(WELL_FED, STRENGTH_STAT, 20);
        stat(ELIXIR_SPELL, STRENGTH_STAT, 10);
        world.spells.catalog.putTemplate(MEAL, SpellEngine.EFFECT_APPLY_AURA, AuraEngine.SPELL_AURA_MOD_REGEN, 1, 0,
                100, 100, 0f, 0, 0, 0, 30_000, SpellEngine.EFFECT_APPLY_AURA,
                AuraEngine.SPELL_AURA_PERIODIC_TRIGGER_SPELL, 0, 0, 0, 0, 0, 0, 0, WELL_FED, 0, 0, 0, 5_000, 10_000, 0);
        world.spells.rules.endings.putFlags(world.spells, MEAL, SpellEngine.AURA_INTERRUPT_FLAG_STANDING_CANCELS);
        summon(Player.CLASS_PALADIN);
        meal = usable("Stew", 5, MEAL, 0);
        have(snap, meal, 5);
        both(DRY, 0f);
    }

    /** TP-SL34-1323: hunger, on the bottom of the lake. */
    @Test
    void underWaterItStaysHungryUntilItIsOnLand() {
        both(LAKE, 0f);
        hungry();
        run(5_000);
        assertEquals(5, carried(snap, meal));
        assertFalse(body.posture.isSitState());

        both(DRY, 0f);
        run(100);
        assertEquals(4, carried(snap, meal), "on land it eats after all");
        assertTrue(body.posture.isSitState());
    }

    /** TP-SL34-1323: food for its buff, while an elixir is fine. */
    @Test
    void underWaterItTakesTheElixirAndKeepsTheStatFood() {
        both(LAKE, 0f);
        ItemTemplate elixir = usable("Elixir", ELIXIR, ELIXIR_SPELL, 0);
        have(snap, elixir, 1);
        run(8_000);
        assertEquals(0, carried(snap, elixir));
        assertEquals(5, carried(snap, meal));

        both(DRY, 0f);
        run(4_000);
        assertEquals(4, carried(snap, meal));
    }

    /** TP-SL34-1324 */
    @Test
    void whoIsEatingStopsAndStandsUpInDeepWater() {
        both(DRY, 0f);
        hungry();
        run(500);
        assertTrue(body.hasAura(MEAL));
        client.clear();

        both(LAKE, 0f);
        run(100);
        assertFalse(body.hasAura(MEAL));
        assertFalse(body.posture.isSitState());
        assertEquals(0, client.valuesField(body.guid, UpdateFields.UNIT_FIELD_BYTES_1) & 0xFF, "the player sees it stand");
        int before = carried(snap, meal);
        run(3_000);
        assertEquals(before, carried(snap, meal), "and it does not start again");
    }

    /** TP-SL34-1325: as a player may. */
    @Test
    void inShallowWaterItEats() {
        both(SHALLOWS, 0f);
        hungry();
        run(100);
        assertEquals(4, carried(snap, meal));
        assertTrue(body.posture.isSitState());
    }

    /** TP-SL34-1325: on a bridge over the lake, and in a cave under it. */
    @Test
    void aboveAndBelowTheLakeItEats() {
        p.pet.commandState = PetHandlerBar.COMMAND_STAY;
        both(LAKE, SURFACE + 5f);
        hungry();
        run(100);
        assertEquals(4, carried(snap, meal));

        both(LAKE, -10f);
        run(1_000);
        assertTrue(body.hasAura(MEAL));
    }

    /** TP-SL34-1323: the maps do not know this water, but the player swims in it. */
    @Test
    void inTheWaterOfABuildingThePlayerTells() {
        hungry();
        p.movement.moveFlags |= SWIMS;
        run(1_000);
        assertEquals(5, carried(snap, meal));

        p.z = body.z - 3f;
        run(100);
        assertEquals(4, carried(snap, meal), "it stands higher, so on the side");
    }

    /** TP-SL34-1323 */
    @Test
    void farFromAPlayerWhoSwimsItEats() {
        hungry();
        p.movement.moveFlags |= SWIMS;
        p.pet.commandState = PetHandlerBar.COMMAND_STAY;
        p.x += 30f;
        run(100);
        assertEquals(4, carried(snap, meal));
    }

    private void hungry() {
        body.setHealth(300);
    }

    /** The player and the companion, side by side. */
    private void both(float y, float z) {
        p.relocate(X, y, z, 0f);
        float x = body.x;
        float old = body.y;
        body.relocate(X - 2f, y, z, 0f);
        map.reindex(body, x, old);
    }

    private static byte[] tile(float surface, int wetColumns) {
        ByteBuffer b = ByteBuffer.allocate(56 + 16 + 512 + 256).order(ByteOrder.LITTLE_ENDIAN);
        b.put("MAPS".getBytes()).put("s1.4".getBytes());
        b.putInt(0).putInt(0).putInt(40).putInt(16).putInt(56).putInt(784).putInt(0).putInt(0);
        b.put("MHGT".getBytes()).putInt(1).putFloat(0f).putFloat(0f);
        b.put("MLIQ".getBytes()).put((byte) 2).put((byte) 0).putShort((short) 0);
        b.put((byte) 0).put((byte) 0).put((byte) 128).put((byte) 128).putFloat(surface);
        b.position(b.position() + 512);
        for (int i = 0; i < 256; i++) {
            b.put((byte) (i % 16 < wetColumns ? 8 : 0));
        }
        return b.array();
    }
}
