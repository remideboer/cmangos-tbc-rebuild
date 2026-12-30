package org.tbc.world.spell;

import org.tbc.world.combat.Combat;
import org.tbc.world.entity.Creature;
import org.tbc.world.entity.Player;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * TP-SL26-267 — SPELL_AURA_MOD_DETECTED_RANGE (152).
 * CMaNGOS HandleNoImmediateEffect; GetAttackDistance += target GetTotalAuraModifier.
 */
class AuraEngineModDetectedRangeTest {
    private static final SpellInfo DETECTED = new SpellInfo(
            999297, SpellEngine.EFFECT_APPLY_AURA,
            AuraEngine.SPELL_AURA_MOD_DETECTED_RANGE, 0, 0, 8, 8, 0f);

    @Test
    void applyAuraWhenModDetectedRangeShouldRaiseBonusOnTarget() {
        SpellEngine eng = new SpellEngine();
        assertTrue(eng.auras().knownAura(AuraEngine.SPELL_AURA_MOD_DETECTED_RANGE));
        Player player = new Player();
        player.setHealth(100);
        eng.apply(player, player, DETECTED);
        assertTrue(player.hasAura(999297));
        assertEquals(8, player.concealment.detectedRangeBonus());
    }

    @Test
    void attackDistanceWhenDetectedRangeOnTargetShouldExtendAggro() {
        SpellEngine eng = new SpellEngine();
        Creature c = new Creature();
        c.level = 1;
        c.detectionRange = Combat.DEFAULT_DETECTION;
        c.setHealth(100);
        Player p = new Player();
        p.level = 1;
        p.setHealth(100);
        eng.apply(p, p, DETECTED);
        assertEquals(Combat.DEFAULT_DETECTION + 8f, Combat.attackDistance(c, p), 1e-4f);
    }

    @Test
    void unapplyWhenModDetectedRangeShouldClearBonus() {
        SpellEngine eng = new SpellEngine();
        Player player = new Player();
        player.setHealth(100);
        eng.apply(player, player, DETECTED);
        eng.auras().unapply(player, DETECTED);
        assertEquals(0, player.concealment.detectedRangeBonus());
    }

    @Test
    void applyWhenDeadOrZeroAmountShouldNoOp() {
        SpellEngine eng = new SpellEngine();
        Player dead = new Player();
        dead.setHealth(0);
        eng.apply(dead, dead, DETECTED);
        assertEquals(0, dead.concealment.detectedRangeBonus());

        Player player = new Player();
        player.setHealth(100);
        eng.apply(player, player, new SpellInfo(
                999298, SpellEngine.EFFECT_APPLY_AURA, AuraEngine.SPELL_AURA_MOD_DETECTED_RANGE,
                0, 0, 0, 0, 0f));
        assertEquals(0, player.concealment.detectedRangeBonus());
        new AuraEngine().apply(null, DETECTED);
        new AuraEngine().unapply(null, DETECTED);
    }
}
