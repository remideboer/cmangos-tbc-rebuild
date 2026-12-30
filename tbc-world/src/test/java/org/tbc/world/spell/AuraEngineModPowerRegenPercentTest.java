package org.tbc.world.spell;

import org.tbc.world.content.ObjectMgr;
import org.tbc.world.entity.Player;
import org.tbc.world.entity.Recovery;
import org.tbc.world.net.wow8606.UpdateFields;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * TP-SL26-243 — SPELL_AURA_MOD_POWER_REGEN_PERCENT (110).
 * CMaNGOS HandleModPowerRegenPCT → UpdateManaRegen multiplies spirit mana regen.
 */

class AuraEngineModPowerRegenPercentTest {
    private static final int POWER_MANA = 0;

    /** +100% mana regen percent (misc = POWER_MANA). */
    private static final SpellInfo MANA_PCT = new SpellInfo(
            999202, SpellEngine.EFFECT_APPLY_AURA,
            AuraEngine.SPELL_AURA_MOD_POWER_REGEN_PERCENT, 0, 0, 100, 100, 0f, POWER_MANA);

    private static Player mageLowMana() {
        ObjectMgr mgr = new ObjectMgr();
        mgr.load(null, null);
        Player p = new Player();
        p.race = 1;
        p.clazz = 8;
        p.level = 1;
        p.initStatsForLevel(mgr.levelStats);
        p.applyCreateFields();
        p.setHealth(100);
        p.setInt(UpdateFields.UNIT_FIELD_POWER1, 100);
        return p;
    }

    @Test
    void applyAuraWhenModPowerRegenPercentShouldRaiseMultiplier() {
        SpellEngine eng = new SpellEngine();
        assertTrue(eng.auras().knownAura(AuraEngine.SPELL_AURA_MOD_POWER_REGEN_PERCENT));
        Player player = mageLowMana();
        eng.apply(player, player, MANA_PCT);
        assertTrue(player.hasAura(999202));
        assertEquals(2.0f, player.regeneration.powerRegenPctMultiplier(POWER_MANA), 0.001f);
    }

    @Test
    void regenerateAllWhenManaPercentShouldScaleOocManaGain() {
        SpellEngine eng = new SpellEngine();
        Player player = mageLowMana();
        eng.apply(player, player, MANA_PCT);
        // Baseline OOC: ~3.689/s * 2 s → +7 → 107. With +100%: ×2 → +14 → 114.
        player.recovery.regenerateAll(Recovery.REGEN_TIME_FULL);
        assertEquals(114, player.power());
    }

    @Test
    void unapplyWhenModPowerRegenPercentShouldRestoreMultiplier() {
        SpellEngine eng = new SpellEngine();
        Player player = mageLowMana();
        eng.apply(player, player, MANA_PCT);
        eng.auras().unapply(player, MANA_PCT);
        assertEquals(1.0f, player.regeneration.powerRegenPctMultiplier(POWER_MANA), 0.001f);
    }

    @Test
    void applyWhenDeadOrZeroAmountOrNonPlayerShouldNoOp() {
        SpellEngine eng = new SpellEngine();
        Player dead = mageLowMana();
        dead.setHealth(0);
        eng.apply(dead, dead, MANA_PCT);
        assertEquals(1.0f, dead.regeneration.powerRegenPctMultiplier(POWER_MANA), 0.001f);

        Player player = mageLowMana();
        eng.apply(player, player, new SpellInfo(
                999203, SpellEngine.EFFECT_APPLY_AURA, AuraEngine.SPELL_AURA_MOD_POWER_REGEN_PERCENT,
                0, 0, 0, 0, 0f, POWER_MANA));
        assertEquals(1.0f, player.regeneration.powerRegenPctMultiplier(POWER_MANA), 0.001f);
        new AuraEngine().apply(null, MANA_PCT);
        new AuraEngine().unapply(null, MANA_PCT);
    }
}
