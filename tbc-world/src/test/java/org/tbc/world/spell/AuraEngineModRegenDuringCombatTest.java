package org.tbc.world.spell;

import org.tbc.world.content.ObjectMgr;
import org.tbc.world.entity.Player;
import org.tbc.world.entity.Recovery;
import org.tbc.world.net.wow8606.UpdateFields;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * TP-SL26-251 — SPELL_AURA_MOD_REGEN_DURING_COMBAT (116).
 * CMaNGOS HandleNoImmediateEffect; Player::RegenerateAll / RegenerateHealth.
 */
class AuraEngineModRegenDuringCombatTest {
    /** 100% of spirit regen while in combat (Spirit of Redemption–shaped amount). */
    private static final SpellInfo COMBAT_REGEN = new SpellInfo(
            999258, SpellEngine.EFFECT_APPLY_AURA,
            AuraEngine.SPELL_AURA_MOD_REGEN_DURING_COMBAT, 0, 0, 100, 100, 0f);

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
    void applyAuraWhenModRegenDuringCombatShouldRaiseBonus() {
        SpellEngine eng = new SpellEngine();
        assertTrue(eng.auras().knownAura(AuraEngine.SPELL_AURA_MOD_REGEN_DURING_COMBAT));
        Player player = mageAtLowHealth();
        eng.apply(player, player, COMBAT_REGEN);
        assertTrue(player.hasAura(999258));
        assertEquals(100, player.regeneration.regenDuringCombatBonus());
    }

    @Test
    void regenerateAllWhenInCombatWithAuraShouldHealAtCombatPct() {
        SpellEngine eng = new SpellEngine();
        Player player = mageAtLowHealth();
        eng.apply(player, player, COMBAT_REGEN);
        player.inCombat = true;
        // OOC baseline ≈ +3; in combat with 100% modifier → same +3.
        player.recovery.regenerateAll(Recovery.REGEN_TIME_FULL);
        assertEquals(23, player.health());
    }

    @Test
    void regenerateAllWhenInCombatWithoutAuraShouldNotHeal() {
        Player player = mageAtLowHealth();
        player.inCombat = true;
        player.recovery.regenerateAll(Recovery.REGEN_TIME_FULL);
        assertEquals(20, player.health());
    }

    @Test
    void unapplyWhenModRegenDuringCombatShouldClearBonus() {
        SpellEngine eng = new SpellEngine();
        Player player = mageAtLowHealth();
        eng.apply(player, player, COMBAT_REGEN);
        eng.auras().unapply(player, COMBAT_REGEN);
        assertEquals(0, player.regeneration.regenDuringCombatBonus());
    }

    @Test
    void applyWhenDeadOrZeroAmountShouldNoOp() {
        SpellEngine eng = new SpellEngine();
        Player dead = mageAtLowHealth();
        dead.setHealth(0);
        eng.apply(dead, dead, COMBAT_REGEN);
        assertEquals(0, dead.regeneration.regenDuringCombatBonus());

        Player player = mageAtLowHealth();
        eng.apply(player, player, new SpellInfo(
                999259, SpellEngine.EFFECT_APPLY_AURA, AuraEngine.SPELL_AURA_MOD_REGEN_DURING_COMBAT,
                0, 0, 0, 0, 0f));
        assertEquals(0, player.regeneration.regenDuringCombatBonus());
        new AuraEngine().apply(null, COMBAT_REGEN);
        new AuraEngine().unapply(null, COMBAT_REGEN);
    }
}
