package org.tbc.world.spell;

import org.tbc.world.entity.Player;
import org.junit.jupiter.api.Test;
import org.tbc.world.entity.Speeds;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * TP-SL26-205 — SPELL_AURA_MOD_INCREASE_MOUNTED_SPEED (32).
 * CMaNGOS HandleAuraModIncreaseMountedSpeed → UpdateSpeed(MOVE_RUN);
 * when mounted, main_speed_mod = GetMaxPositiveAuraModifier(MOUNTED_SPEED).
 */
class AuraEngineModIncreaseMountedSpeedTest {
    private static final SpellInfo MOUNTED_SPEED = new SpellInfo(
            999032, SpellEngine.EFFECT_APPLY_AURA,
            AuraEngine.SPELL_AURA_MOD_INCREASE_MOUNTED_SPEED, 0, 0, 60, 60, 0f);

    @Test
    void applyAuraWhenMountedShouldRaiseRunSpeedFromMountedModifier() {
        SpellEngine eng = new SpellEngine();
        assertTrue(eng.auras().knownAura(AuraEngine.SPELL_AURA_MOD_INCREASE_MOUNTED_SPEED));
        Player player = new Player();
        player.mounted = true;

        eng.apply(player, player, MOUNTED_SPEED);

        assertTrue(player.hasAura(999032));
        assertEquals(60, player.speeds.increaseMountedSpeedPct());
        assertEquals(Speeds.BASE_RUN_SPEED * 1.6f, player.runSpeed(), 0.001f);
    }

    @Test
    void unapplyWhenMountedShouldRestoreBaseRunSpeed() {
        SpellEngine eng = new SpellEngine();
        Player player = new Player();
        player.mounted = true;
        eng.apply(player, player, MOUNTED_SPEED);
        eng.auras().unapply(player, MOUNTED_SPEED);
        assertEquals(0, player.speeds.increaseMountedSpeedPct());
        assertEquals(Speeds.BASE_RUN_SPEED, player.runSpeed(), 0.001f);
    }

    @Test
    void applyWhenNotMountedShouldStoreModifierButLeaveGroundSpeed() {
        SpellEngine eng = new SpellEngine();
        Player player = new Player();
        player.mounted = false;
        eng.apply(player, player, MOUNTED_SPEED);
        assertEquals(60, player.speeds.increaseMountedSpeedPct());
        assertEquals(Speeds.BASE_RUN_SPEED, player.runSpeed(), 0.001f);
        new AuraEngine().apply(null, MOUNTED_SPEED);
        new AuraEngine().unapply(null, MOUNTED_SPEED);
    }
}
