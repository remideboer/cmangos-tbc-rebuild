package org.tbc.world.spell;

import org.tbc.world.entity.Player;
import org.junit.jupiter.api.Test;
import org.tbc.world.entity.Speeds;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * TP-SL26-280 — SPELL_AURA_MOD_MOUNTED_SPEED_NOT_STACK (172).
 * CMaNGOS HandleAuraModIncreaseMountedSpeed; UpdateSpeed non_stack_bonus when mounted.
 */
class AuraEngineModMountedSpeedNotStackTest {
    private static final SpellInfo MOUNTED_NOT_STACK = new SpellInfo(
            999280, SpellEngine.EFFECT_APPLY_AURA,
            AuraEngine.SPELL_AURA_MOD_MOUNTED_SPEED_NOT_STACK, 0, 0, 50, 50, 0f);

    @Test
    void applyAuraWhenMountedShouldRaiseRunSpeedByNonStackBonus() {
        SpellEngine eng = new SpellEngine();
        assertTrue(eng.auras().knownAura(AuraEngine.SPELL_AURA_MOD_MOUNTED_SPEED_NOT_STACK));
        Player player = new Player();
        player.setHealth(100);
        player.mounted = true;
        eng.apply(player, player, MOUNTED_NOT_STACK);
        assertTrue(player.hasAura(999280));
        assertEquals(50, player.speeds.mountedSpeedNotStackPct());
        assertEquals(Speeds.BASE_RUN_SPEED * 1.5f, player.runSpeed(), 0.001f);
    }

    @Test
    void unapplyWhenMountedShouldRestoreBaseRunSpeed() {
        SpellEngine eng = new SpellEngine();
        Player player = new Player();
        player.setHealth(100);
        player.mounted = true;
        eng.apply(player, player, MOUNTED_NOT_STACK);
        eng.auras().unapply(player, MOUNTED_NOT_STACK);
        assertEquals(0, player.speeds.mountedSpeedNotStackPct());
        assertEquals(Speeds.BASE_RUN_SPEED, player.runSpeed(), 0.001f);
    }

    @Test
    void applyWhenNotMountedOrDeadOrZeroShouldNoOpSpeed() {
        SpellEngine eng = new SpellEngine();
        Player grounded = new Player();
        grounded.setHealth(100);
        grounded.mounted = false;
        eng.apply(grounded, grounded, MOUNTED_NOT_STACK);
        assertEquals(50, grounded.speeds.mountedSpeedNotStackPct());
        assertEquals(Speeds.BASE_RUN_SPEED, grounded.runSpeed(), 0.001f);

        Player dead = new Player();
        dead.setHealth(0);
        dead.mounted = true;
        eng.apply(dead, dead, MOUNTED_NOT_STACK);
        assertEquals(0, dead.speeds.mountedSpeedNotStackPct());

        Player player = new Player();
        player.setHealth(100);
        player.mounted = true;
        eng.apply(player, player, new SpellInfo(
                999281, SpellEngine.EFFECT_APPLY_AURA, AuraEngine.SPELL_AURA_MOD_MOUNTED_SPEED_NOT_STACK,
                0, 0, 0, 0, 0f));
        assertEquals(0, player.speeds.mountedSpeedNotStackPct());
        new AuraEngine().apply(null, MOUNTED_NOT_STACK);
        new AuraEngine().unapply(null, MOUNTED_NOT_STACK);
    }
}
