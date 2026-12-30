package org.tbc.world.spell;

import org.tbc.world.entity.Player;
import org.junit.jupiter.api.Test;
import org.tbc.world.entity.Speeds;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * TP-SL26-255 — SPELL_AURA_MOD_MOUNTED_SPEED_ALWAYS (130).
 * CMaNGOS HandleAuraModIncreaseMountedSpeed; GetTotalAuraMultiplier stack_bonus when mounted.
 */
class AuraEngineModMountedSpeedAlwaysTest {
    private static final SpellInfo MOUNTED_ALWAYS = new SpellInfo(
            999266, SpellEngine.EFFECT_APPLY_AURA,
            AuraEngine.SPELL_AURA_MOD_MOUNTED_SPEED_ALWAYS, 0, 0, 20, 20, 0f);

    @Test
    void applyAuraWhenMountedShouldMultiplyRunSpeed() {
        SpellEngine eng = new SpellEngine();
        assertTrue(eng.auras().knownAura(AuraEngine.SPELL_AURA_MOD_MOUNTED_SPEED_ALWAYS));
        Player player = new Player();
        player.setHealth(100);
        player.mounted = true;
        eng.apply(player, player, MOUNTED_ALWAYS);
        assertTrue(player.hasAura(999266));
        assertEquals(1.2f, player.speeds.mountedSpeedAlwaysMultiplier(), 0.001f);
        assertEquals(Speeds.BASE_RUN_SPEED * 1.2f, player.runSpeed(), 0.001f);
    }

    @Test
    void unapplyWhenMountedShouldRestoreBaseRunSpeed() {
        SpellEngine eng = new SpellEngine();
        Player player = new Player();
        player.setHealth(100);
        player.mounted = true;
        eng.apply(player, player, MOUNTED_ALWAYS);
        eng.auras().unapply(player, MOUNTED_ALWAYS);
        assertEquals(1.0f, player.speeds.mountedSpeedAlwaysMultiplier(), 0.001f);
        assertEquals(Speeds.BASE_RUN_SPEED, player.runSpeed(), 0.001f);
    }

    @Test
    void applyWhenNotMountedOrDeadOrZeroShouldNoOpSpeed() {
        SpellEngine eng = new SpellEngine();
        Player grounded = new Player();
        grounded.setHealth(100);
        grounded.mounted = false;
        eng.apply(grounded, grounded, MOUNTED_ALWAYS);
        assertEquals(1.2f, grounded.speeds.mountedSpeedAlwaysMultiplier(), 0.001f);
        assertEquals(Speeds.BASE_RUN_SPEED, grounded.runSpeed(), 0.001f);

        Player dead = new Player();
        dead.setHealth(0);
        dead.mounted = true;
        eng.apply(dead, dead, MOUNTED_ALWAYS);
        assertEquals(1.0f, dead.speeds.mountedSpeedAlwaysMultiplier(), 0.001f);

        Player player = new Player();
        player.setHealth(100);
        player.mounted = true;
        eng.apply(player, player, new SpellInfo(
                999267, SpellEngine.EFFECT_APPLY_AURA, AuraEngine.SPELL_AURA_MOD_MOUNTED_SPEED_ALWAYS,
                0, 0, 0, 0, 0f));
        assertEquals(1.0f, player.speeds.mountedSpeedAlwaysMultiplier(), 0.001f);
        new AuraEngine().apply(null, MOUNTED_ALWAYS);
        new AuraEngine().unapply(null, MOUNTED_ALWAYS);
    }
}
