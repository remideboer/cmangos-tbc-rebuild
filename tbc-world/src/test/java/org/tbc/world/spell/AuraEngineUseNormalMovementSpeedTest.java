package org.tbc.world.spell;

import org.tbc.world.entity.Player;
import org.tbc.world.entity.Unit;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * TP-SL26-297 — SPELL_AURA_USE_NORMAL_MOVEMENT_SPEED (191).
 * CMaNGOS HandleAuraModUseNormalSpeed → UpdateSpeed clamp by max positive amount.
 */
class AuraEngineUseNormalMovementSpeedTest {
    private static final SpellEngine.SpellInfo NORMAL_SPEED = new SpellEngine.SpellInfo(
            999191, SpellEngine.EFFECT_APPLY_AURA,
            AuraEngine.SPELL_AURA_USE_NORMAL_MOVEMENT_SPEED, 0, 0, 7, 7, 0f);

    @Test
    void applyAuraWhenUseNormalMovementSpeedShouldClampMountedRunSpeed() {
        SpellEngine eng = new SpellEngine();
        assertTrue(eng.auras().knownAura(AuraEngine.SPELL_AURA_USE_NORMAL_MOVEMENT_SPEED));
        Player player = new Player();
        player.setHealth(100);
        player.mounted = true;
        player.setIncreaseMountedSpeedPct(100);
        assertEquals(Unit.BASE_RUN_SPEED * 2.0f, player.runSpeed(), 0.001f);
        eng.apply(player, player, NORMAL_SPEED);
        assertTrue(player.hasAura(999191));
        assertEquals(7, player.useNormalMovementSpeed());
        assertEquals(Unit.BASE_RUN_SPEED, player.runSpeed(), 0.001f);
    }

    @Test
    void unapplyWhenUseNormalMovementSpeedShouldRestoreMountedRunSpeed() {
        SpellEngine eng = new SpellEngine();
        Player player = new Player();
        player.setHealth(100);
        player.mounted = true;
        player.setIncreaseMountedSpeedPct(100);
        eng.apply(player, player, NORMAL_SPEED);
        eng.auras().unapply(player, NORMAL_SPEED);
        assertEquals(0, player.useNormalMovementSpeed());
        assertEquals(Unit.BASE_RUN_SPEED * 2.0f, player.runSpeed(), 0.001f);
    }

    @Test
    void applyWhenDeadOrZeroOrNonPlayerClampSkipShouldNoOp() {
        SpellEngine eng = new SpellEngine();
        Player dead = new Player();
        dead.setHealth(0);
        eng.apply(dead, dead, NORMAL_SPEED);
        assertEquals(0, dead.useNormalMovementSpeed());

        Player player = new Player();
        player.setHealth(100);
        eng.apply(player, player, new SpellEngine.SpellInfo(
                999301, SpellEngine.EFFECT_APPLY_AURA, AuraEngine.SPELL_AURA_USE_NORMAL_MOVEMENT_SPEED,
                0, 0, 0, 0, 0f));
        assertEquals(0, player.useNormalMovementSpeed());
        new AuraEngine().apply(null, NORMAL_SPEED);
        new AuraEngine().unapply(null, NORMAL_SPEED);
    }
}
