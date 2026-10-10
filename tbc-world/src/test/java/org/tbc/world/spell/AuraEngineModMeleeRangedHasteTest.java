package org.tbc.world.spell;

import org.tbc.world.entity.Player;
import org.tbc.world.net.wow8606.UpdateFields;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * TP-SL26-298 — SPELL_AURA_MOD_MELEE_RANGED_HASTE (192).
 * CMaNGOS HandleModMeleeRangedSpeedPct → ApplyAttackTimePercentMod BASE+OFF+RANGED.
 */
class AuraEngineModMeleeRangedHasteTest {
    private static final SpellEngine.SpellInfo HASTE = new SpellEngine.SpellInfo(
            999192, SpellEngine.EFFECT_APPLY_AURA,
            AuraEngine.SPELL_AURA_MOD_MELEE_RANGED_HASTE, 0, 0, 20, 20, 0f);

    @Test
    void applyAuraWhenMeleeRangedHasteShouldShortenMainOffAndRanged() {
        SpellEngine eng = new SpellEngine();
        assertTrue(eng.auras().knownAura(AuraEngine.SPELL_AURA_MOD_MELEE_RANGED_HASTE));
        Player player = new Player();
        player.setHealth(100);
        assertEquals(2000, player.getInt(UpdateFields.UNIT_FIELD_BASEATTACKTIME));
        eng.apply(player, player, HASTE);
        assertTrue(player.hasAura(999192));
        int expected = Math.round(2000 * 100.0f / 120.0f);
        assertEquals(expected, player.getInt(UpdateFields.UNIT_FIELD_BASEATTACKTIME));
        assertEquals(expected, player.getInt(UpdateFields.UNIT_FIELD_BASEATTACKTIME + 1));
        assertEquals(expected, player.getInt(UpdateFields.UNIT_FIELD_RANGEDATTACKTIME));
    }

    @Test
    void unapplyWhenMeleeRangedHasteShouldRestoreAttackTimes() {
        SpellEngine eng = new SpellEngine();
        Player player = new Player();
        player.setHealth(100);
        eng.apply(player, player, HASTE);
        eng.auras().unapply(player, HASTE);
        assertEquals(2000, player.getInt(UpdateFields.UNIT_FIELD_BASEATTACKTIME));
        assertEquals(2000, player.getInt(UpdateFields.UNIT_FIELD_BASEATTACKTIME + 1));
        assertEquals(2000, player.getInt(UpdateFields.UNIT_FIELD_RANGEDATTACKTIME));
    }

    @Test
    void applyWhenDeadOrZeroShouldNoOp() {
        SpellEngine eng = new SpellEngine();
        Player dead = new Player();
        dead.setHealth(0);
        eng.apply(dead, dead, HASTE);
        assertEquals(2000, dead.getInt(UpdateFields.UNIT_FIELD_BASEATTACKTIME));

        Player player = new Player();
        player.setHealth(100);
        eng.apply(player, player, new SpellEngine.SpellInfo(
                999302, SpellEngine.EFFECT_APPLY_AURA, AuraEngine.SPELL_AURA_MOD_MELEE_RANGED_HASTE,
                0, 0, 0, 0, 0f));
        assertEquals(2000, player.getInt(UpdateFields.UNIT_FIELD_BASEATTACKTIME));
        new AuraEngine().apply(null, HASTE);
        new AuraEngine().unapply(null, HASTE);
    }
}
