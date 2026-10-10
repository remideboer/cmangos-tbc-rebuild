package org.tbc.world.spell;

import org.tbc.world.entity.Player;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * TP-SL26-265 — SPELL_AURA_RETAIN_COMBO_POINTS (148).
 * CMaNGOS HandleAuraRetainComboPoints — subtract amount only on AURA_REMOVE_BY_EXPIRE.
 */
class AuraEngineRetainComboPointsTest {
    private static final SpellEngine.SpellInfo RETAIN = new SpellEngine.SpellInfo(
            999293, SpellEngine.EFFECT_APPLY_AURA,
            AuraEngine.SPELL_AURA_RETAIN_COMBO_POINTS, 0, 0, 2, 2, 0f);

    @Test
    void applyAuraWhenRetainComboPointsShouldCatalogAndHold() {
        SpellEngine eng = new SpellEngine();
        assertTrue(eng.auras().knownAura(AuraEngine.SPELL_AURA_RETAIN_COMBO_POINTS));
        Player player = new Player();
        player.setHealth(100);
        eng.apply(player, player, RETAIN);
        assertTrue(player.hasAura(999293));
    }

    @Test
    void expireWhenRetainComboPointsShouldSubtractComboOnTarget() {
        SpellEngine eng = new SpellEngine();
        Player player = new Player();
        player.setHealth(100);
        Player victim = new Player();
        victim.guid = 42L;
        player.addComboPoints(victim, 5);
        eng.apply(player, player, RETAIN);
        eng.auras().expireRetainComboPoints(player, RETAIN);
        assertEquals(3, player.comboPoints());
    }

    @Test
    void unapplyWhenCancelShouldNotSubtractComboPoints() {
        SpellEngine eng = new SpellEngine();
        Player player = new Player();
        player.setHealth(100);
        Player victim = new Player();
        victim.guid = 42L;
        player.addComboPoints(victim, 5);
        eng.apply(player, player, RETAIN);
        eng.auras().unapply(player, RETAIN);
        assertEquals(5, player.comboPoints());
    }

    @Test
    void expireWhenDeadOrZeroOrNoComboTargetShouldNoOp() {
        SpellEngine eng = new SpellEngine();
        Player dead = new Player();
        dead.setHealth(0);
        eng.auras().expireRetainComboPoints(dead, RETAIN);
        assertEquals(0, dead.comboPoints());

        Player player = new Player();
        player.setHealth(100);
        Player victim = new Player();
        victim.guid = 7L;
        player.addComboPoints(victim, 4);
        eng.auras().expireRetainComboPoints(player, new SpellEngine.SpellInfo(
                999294, SpellEngine.EFFECT_APPLY_AURA, AuraEngine.SPELL_AURA_RETAIN_COMBO_POINTS,
                0, 0, 0, 0, 0f));
        assertEquals(4, player.comboPoints());

        Player noTarget = new Player();
        noTarget.setHealth(100);
        noTarget.comboPoints = 3;
        eng.auras().expireRetainComboPoints(noTarget, RETAIN);
        assertEquals(3, noTarget.comboPoints());
        new AuraEngine().expireRetainComboPoints(null, RETAIN);
        new AuraEngine().apply(null, RETAIN);
        new AuraEngine().unapply(null, RETAIN);
    }
}
