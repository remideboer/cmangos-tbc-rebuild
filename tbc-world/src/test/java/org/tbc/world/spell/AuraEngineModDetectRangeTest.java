package org.tbc.world.spell;

import org.tbc.world.combat.Combat;
import org.tbc.world.entity.Creature;
import org.tbc.world.entity.Player;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * TP-SL26-237 — SPELL_AURA_MOD_DETECT_RANGE (91).
 * CMaNGOS HandleNoImmediateEffect; Unit::GetAttackDistance += GetTotalAuraModifier.
 * Catalog 90 MOD_RESIST_CHANCE is HandleUnused — skipped.
 */
class AuraEngineModDetectRangeTest {
    /** +10 yards aggro detect. */
    private static final SpellInfo DETECT = new SpellInfo(
            999195, SpellEngine.EFFECT_APPLY_AURA,
            AuraEngine.SPELL_AURA_MOD_DETECT_RANGE, 0, 0, 10, 10, 0f);

    @Test
    void applyAuraWhenModDetectRangeShouldRaiseBonus() {
        SpellEngine eng = new SpellEngine();
        assertTrue(eng.auras().knownAura(AuraEngine.SPELL_AURA_MOD_DETECT_RANGE));
        Creature c = new Creature();
        c.setHealth(100);
        eng.apply(c, c, DETECT);
        assertTrue(c.hasAura(999195));
        assertEquals(10, c.concealment.detectRangeBonus());
    }

    @Test
    void attackDistanceWhenDetectRangeShouldExtendAggro() {
        SpellEngine eng = new SpellEngine();
        Creature c = new Creature();
        c.level = 1;
        c.detectionRange = Combat.DEFAULT_DETECTION;
        c.setHealth(100);
        Player p = new Player();
        p.level = 1;
        eng.apply(c, c, DETECT);
        assertEquals(Combat.DEFAULT_DETECTION + 10f, Combat.attackDistance(c, p), 1e-4f);
    }

    @Test
    void unapplyWhenModDetectRangeShouldRestoreBonus() {
        SpellEngine eng = new SpellEngine();
        Creature c = new Creature();
        c.setHealth(100);
        eng.apply(c, c, DETECT);
        eng.auras().unapply(c, DETECT);
        assertEquals(0, c.concealment.detectRangeBonus());
    }

    @Test
    void applyWhenDeadOrZeroAmountShouldNoOp() {
        SpellEngine eng = new SpellEngine();
        Creature dead = new Creature();
        dead.setHealth(0);
        eng.apply(dead, dead, DETECT);
        assertEquals(0, dead.concealment.detectRangeBonus());

        Creature c = new Creature();
        c.setHealth(100);
        eng.apply(c, c, new SpellInfo(
                999196, SpellEngine.EFFECT_APPLY_AURA, AuraEngine.SPELL_AURA_MOD_DETECT_RANGE,
                0, 0, 0, 0, 0f));
        assertEquals(0, c.concealment.detectRangeBonus());
        new AuraEngine().apply(null, DETECT);
        new AuraEngine().unapply(null, DETECT);
    }
}
