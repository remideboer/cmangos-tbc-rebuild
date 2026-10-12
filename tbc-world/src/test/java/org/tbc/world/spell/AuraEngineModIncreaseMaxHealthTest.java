package org.tbc.world.spell;

import org.tbc.world.entity.Player;
import org.tbc.world.net.wow8606.UpdateFields;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * TP-SL26-321 — SPELL_AURA_MOD_INCREASE_MAX_HEALTH (230). Commanding Shout family.
 * CMaNGOS HandleAuraModIncreaseMaxHealth: TOTAL_VALUE on health, then refresh current
 * to the same percent of max. Catalog 222: TP-SL26-354; 224 unused deferred.
 */
class AuraEngineModIncreaseMaxHealthTest {
    /** +100 max health (Commanding Shout–shaped). */
    private static final SpellEngine.SpellInfo MAX_HP = new SpellEngine.SpellInfo(
            999230, SpellEngine.EFFECT_APPLY_AURA,
            AuraEngine.SPELL_AURA_MOD_INCREASE_MAX_HEALTH, 0, 0, 100, 100, 0f);

    @Test
    void applyAuraWhenModIncreaseMaxHealthShouldRaiseMaxAndScaleCurrent() {
        SpellEngine eng = new SpellEngine();
        assertTrue(eng.auras().knownAura(AuraEngine.SPELL_AURA_MOD_INCREASE_MAX_HEALTH));
        Player player = new Player();
        player.setInt(UpdateFields.UNIT_FIELD_MAXHEALTH, 100);
        player.setHealth(50);
        eng.apply(player, player, MAX_HP);
        assertTrue(player.hasAura(999230));
        assertEquals(200, player.maxHealth());
        assertEquals(100, player.health());
    }

    @Test
    void unapplyWhenModIncreaseMaxHealthShouldRestoreMaxAndPercent() {
        SpellEngine eng = new SpellEngine();
        Player player = new Player();
        player.setInt(UpdateFields.UNIT_FIELD_MAXHEALTH, 100);
        player.setHealth(50);
        eng.apply(player, player, MAX_HP);
        eng.auras().unapply(player, MAX_HP);
        assertEquals(100, player.maxHealth());
        assertEquals(50, player.health());
    }

    @Test
    void applyWhenZeroOrNullShouldNoOp() {
        new AuraEngine().apply(null, MAX_HP);
        new AuraEngine().unapply(null, MAX_HP);
        Player player = new Player();
        player.setInt(UpdateFields.UNIT_FIELD_MAXHEALTH, 100);
        player.setHealth(100);
        new AuraEngine().apply(player, new SpellEngine.SpellInfo(
                999231, SpellEngine.EFFECT_APPLY_AURA, AuraEngine.SPELL_AURA_MOD_INCREASE_MAX_HEALTH,
                0, 0, 0, 0, 0f));
        assertEquals(100, player.maxHealth());
        assertEquals(100, player.health());
    }
}
