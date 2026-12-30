package org.tbc.world.spell;

import org.tbc.world.entity.Player;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * TP-SL26-289 — SPELL_AURA_MOD_CRITICAL_THREAT (183).
 * CMaNGOS HandleNoImmediateEffect; ThreatCalcHelper GetTotalAuraMultiplierByMiscMask.
 */
class AuraEngineModCriticalThreatTest {
    private static final int SCHOOL_MASK_FIRE = 4;

    private static final SpellInfo CRIT_THREAT = new SpellInfo(
            999183, SpellEngine.EFFECT_APPLY_AURA,
            AuraEngine.SPELL_AURA_MOD_CRITICAL_THREAT, 0, 0, -30, -30, 0f, SCHOOL_MASK_FIRE);

    @Test
    void applyAuraWhenCriticalThreatShouldMultiplyThreatForSchoolMask() {
        SpellEngine eng = new SpellEngine();
        assertTrue(eng.auras().knownAura(AuraEngine.SPELL_AURA_MOD_CRITICAL_THREAT));
        Player player = new Player();
        player.setHealth(100);
        eng.apply(player, player, CRIT_THREAT);
        assertTrue(player.hasAura(999183));
        assertEquals(0.7f, player.threatMods.criticalThreatMultiplier(SCHOOL_MASK_FIRE), 0.001f);
        assertEquals(1.0f, player.threatMods.criticalThreatMultiplier(2), 0.001f);
    }

    @Test
    void unapplyWhenCriticalThreatShouldRestoreMultiplier() {
        SpellEngine eng = new SpellEngine();
        Player player = new Player();
        player.setHealth(100);
        eng.apply(player, player, CRIT_THREAT);
        eng.auras().unapply(player, CRIT_THREAT);
        assertEquals(1.0f, player.threatMods.criticalThreatMultiplier(SCHOOL_MASK_FIRE), 0.001f);
    }

    @Test
    void applyWhenDeadOrZeroOrMaskZeroShouldNoOp() {
        SpellEngine eng = new SpellEngine();
        Player dead = new Player();
        dead.setHealth(0);
        eng.apply(dead, dead, CRIT_THREAT);
        assertEquals(1.0f, dead.threatMods.criticalThreatMultiplier(SCHOOL_MASK_FIRE), 0.001f);

        Player player = new Player();
        player.setHealth(100);
        eng.apply(player, player, new SpellInfo(
                999289, SpellEngine.EFFECT_APPLY_AURA, AuraEngine.SPELL_AURA_MOD_CRITICAL_THREAT,
                0, 0, 0, 0, 0f, SCHOOL_MASK_FIRE));
        eng.apply(player, player, new SpellInfo(
                999290, SpellEngine.EFFECT_APPLY_AURA, AuraEngine.SPELL_AURA_MOD_CRITICAL_THREAT,
                0, 0, -30, -30, 0f, 0));
        assertEquals(1.0f, player.threatMods.criticalThreatMultiplier(SCHOOL_MASK_FIRE), 0.001f);
        new AuraEngine().apply(null, CRIT_THREAT);
        new AuraEngine().unapply(null, CRIT_THREAT);
    }
}