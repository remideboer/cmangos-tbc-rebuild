package org.tbc.world.spell;

import org.tbc.world.entity.Player;
import org.tbc.world.entity.Unit;
import org.tbc.world.net.wow8606.UpdateFields;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * TP-SL26-231 — SPELL_AURA_MOUNTED (78).
 * CMaNGOS HandleAuraMounted: Mount(displayId) → UNIT_FIELD_MOUNTDISPLAYID + UNIT_FLAG_MOUNT;
 * unapply Unmount clears display and flag.
 */
class AuraEngineMountedTest {
    /** Pinto-style: amount is resolved mount display id; misc = creature entry. */
    private static final SpellEngine.SpellInfo PINTO = new SpellEngine.SpellInfo(
            472, SpellEngine.EFFECT_APPLY_AURA,
            AuraEngine.SPELL_AURA_MOUNTED, 0, 0, 2404, 2404, 0f, 306);

    @Test
    void applyAuraWhenMountedShouldSetMountDisplayAndFlag() {
        SpellEngine eng = new SpellEngine();
        assertTrue(eng.auras().knownAura(AuraEngine.SPELL_AURA_MOUNTED));
        Player player = new Player();
        player.setHealth(100);

        eng.apply(player, player, PINTO);

        assertTrue(player.hasAura(472));
        assertEquals(2404, player.getInt(UpdateFields.UNIT_FIELD_MOUNTDISPLAYID));
        assertTrue((player.getInt(UpdateFields.UNIT_FIELD_FLAGS) & Unit.UNIT_FLAG_MOUNT) != 0);
        assertTrue(player.mounted);
        assertTrue(player.isMounted());
    }

    @Test
    void unapplyWhenMountedShouldClearMountDisplayAndFlag() {
        SpellEngine eng = new SpellEngine();
        Player player = new Player();
        player.setHealth(100);
        eng.apply(player, player, PINTO);
        eng.auras().unapply(player, PINTO);
        assertEquals(0, player.getInt(UpdateFields.UNIT_FIELD_MOUNTDISPLAYID));
        assertEquals(0, player.getInt(UpdateFields.UNIT_FIELD_FLAGS) & Unit.UNIT_FLAG_MOUNT);
        assertFalse(player.mounted);
        assertFalse(player.isMounted());
    }

    @Test
    void applyWhenMountedWithSpeedAuraShouldUseMountedSpeed() {
        SpellEngine eng = new SpellEngine();
        Player player = new Player();
        player.setHealth(100);
        eng.apply(player, player, new SpellEngine.SpellInfo(
                999032, SpellEngine.EFFECT_APPLY_AURA,
                AuraEngine.SPELL_AURA_MOD_INCREASE_MOUNTED_SPEED, 0, 0, 60, 60, 0f));
        eng.apply(player, player, PINTO);
        assertEquals(Unit.BASE_RUN_SPEED * 1.6f, player.runSpeed(), 0.001f);
    }

    @Test
    void applyWhenDeadOrZeroDisplayShouldNoOp() {
        SpellEngine eng = new SpellEngine();
        Player dead = new Player();
        dead.setHealth(0);
        eng.apply(dead, dead, PINTO);
        assertEquals(0, dead.getInt(UpdateFields.UNIT_FIELD_MOUNTDISPLAYID));
        assertFalse(dead.mounted);

        Player player = new Player();
        player.setHealth(100);
        eng.apply(player, player, new SpellEngine.SpellInfo(
                473, SpellEngine.EFFECT_APPLY_AURA, AuraEngine.SPELL_AURA_MOUNTED,
                0, 0, 0, 0, 0f, 306));
        assertEquals(0, player.getInt(UpdateFields.UNIT_FIELD_MOUNTDISPLAYID));
        assertFalse(player.mounted);
        new AuraEngine().apply(null, PINTO);
        new AuraEngine().unapply(null, PINTO);
    }
}
