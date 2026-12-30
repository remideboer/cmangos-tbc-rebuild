package org.tbc.world.spell;

import org.tbc.world.content.ObjectMgr;
import org.tbc.world.entity.Player;
import org.tbc.world.entity.Recovery;
import org.tbc.world.net.wow8606.UpdateFields;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * TP-SL26-235 — SPELL_AURA_MOD_HEALTH_REGEN_PERCENT (88).
 * CMaNGOS HandleNoImmediateEffect; Player::RegenerateHealth multiplies OOC addvalue.
 */
class AuraEngineModHealthRegenPercentTest {
    /** +100% OOC spirit health regen. */
    private static final SpellInfo REGEN_PCT = new SpellInfo(
            999191, SpellEngine.EFFECT_APPLY_AURA,
            AuraEngine.SPELL_AURA_MOD_HEALTH_REGEN_PERCENT, 0, 0, 100, 100, 0f, 0);

    private static Player mageAtLowHealth() {
        ObjectMgr mgr = new ObjectMgr();
        mgr.load(null, null);
        Player p = new Player();
        p.race = 1;
        p.clazz = 8;
        p.level = 1;
        p.initStatsForLevel(mgr.levelStats);
        p.applyCreateFields();
        p.setHealth(20);
        p.setInt(UpdateFields.UNIT_FIELD_POWER1, 100);
        return p;
    }

    @Test
    void applyAuraWhenModHealthRegenPercentShouldRaiseMultiplier() {
        SpellEngine eng = new SpellEngine();
        assertTrue(eng.auras().knownAura(AuraEngine.SPELL_AURA_MOD_HEALTH_REGEN_PERCENT));
        Player player = mageAtLowHealth();
        eng.apply(player, player, REGEN_PCT);
        assertTrue(player.hasAura(999191));
        assertEquals(2.0f, player.regeneration.healthRegenPctMultiplier(), 0.001f);
    }

    @Test
    void regenerateAllWhenPercentShouldScaleOocHealthGain() {
        SpellEngine eng = new SpellEngine();
        Player player = mageAtLowHealth();
        eng.apply(player, player, REGEN_PCT);
        // Baseline OOC: spirit 22 * gtOCTRegenHP(mage L1) * 2 s ≈ 3.49 → +3 → 23.
        // With +100%: ×2 → +6 → 26.
        player.recovery.regenerateAll(Recovery.REGEN_TIME_FULL);
        assertEquals(26, player.health());
    }

    @Test
    void unapplyWhenModHealthRegenPercentShouldRestoreMultiplier() {
        SpellEngine eng = new SpellEngine();
        Player player = mageAtLowHealth();
        eng.apply(player, player, REGEN_PCT);
        eng.auras().unapply(player, REGEN_PCT);
        assertEquals(1.0f, player.regeneration.healthRegenPctMultiplier(), 0.001f);
    }

    @Test
    void applyWhenDeadOrZeroAmountShouldNoOp() {
        SpellEngine eng = new SpellEngine();
        Player dead = mageAtLowHealth();
        dead.setHealth(0);
        eng.apply(dead, dead, REGEN_PCT);
        assertEquals(1.0f, dead.regeneration.healthRegenPctMultiplier(), 0.001f);

        Player player = mageAtLowHealth();
        eng.apply(player, player, new SpellInfo(
                999192, SpellEngine.EFFECT_APPLY_AURA, AuraEngine.SPELL_AURA_MOD_HEALTH_REGEN_PERCENT,
                0, 0, 0, 0, 0f, 0));
        assertEquals(1.0f, player.regeneration.healthRegenPctMultiplier(), 0.001f);
        new AuraEngine().apply(null, REGEN_PCT);
        new AuraEngine().unapply(null, REGEN_PCT);
    }
}
