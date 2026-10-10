package org.tbc.world.spell;

import org.tbc.world.entity.Player;
import org.tbc.world.net.wow8606.UpdateFields;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * TP-SL26-318 — SPELL_AURA_HASTE_RANGED (218).
 * CMaNGOS HandleAuraModRangedHaste → ApplyAttackTimePercentMod(RANGED).
 */
class AuraEngineHasteRangedTest {
    private static final SpellEngine.SpellInfo HASTE = new SpellEngine.SpellInfo(
            999218, SpellEngine.EFFECT_APPLY_AURA,
            AuraEngine.SPELL_AURA_HASTE_RANGED, 0, 0, 20, 20, 0f);

    @Test
    void applyAuraWhenHasteRangedShouldShortenRangedAttackTime() {
        SpellEngine eng = new SpellEngine();
        assertTrue(eng.auras().knownAura(AuraEngine.SPELL_AURA_HASTE_RANGED));
        Player player = new Player();
        eng.apply(player, player, HASTE);
        assertTrue(player.hasAura(999218));
        assertEquals(Math.round(2000 * 100.0f / 120.0f),
                player.getInt(UpdateFields.UNIT_FIELD_RANGEDATTACKTIME));
    }

    @Test
    void unapplyWhenHasteRangedShouldRestoreRangedAttackTime() {
        SpellEngine eng = new SpellEngine();
        Player player = new Player();
        eng.apply(player, player, HASTE);
        eng.auras().unapply(player, HASTE);
        assertEquals(2000, player.getInt(UpdateFields.UNIT_FIELD_RANGEDATTACKTIME));
    }

    @Test
    void applyWhenZeroOrMissingShouldNoOp() {
        new AuraEngine().apply(null, HASTE);
        new AuraEngine().unapply(null, HASTE);
        Player player = new Player();
        new AuraEngine().apply(player, new SpellEngine.SpellInfo(
                999323, SpellEngine.EFFECT_APPLY_AURA, AuraEngine.SPELL_AURA_HASTE_RANGED,
                0, 0, 0, 0, 0f));
        assertEquals(2000, player.getInt(UpdateFields.UNIT_FIELD_RANGEDATTACKTIME));
    }
}
