package org.tbc.world.spell;

import org.tbc.world.entity.Player;
import org.tbc.world.net.wow8606.UpdateFields;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * TP-SL26-299 — SPELL_AURA_HASTE_ALL (193).
 * CMaNGOS HandleModCombatSpeedPct → cast + BASE+OFF+RANGED attack time %.
 */
class AuraEngineHasteAllTest {
    private static final float EPS = 1e-5f;
    private static final SpellEngine.SpellInfo HASTE_ALL = new SpellEngine.SpellInfo(
            999193, SpellEngine.EFFECT_APPLY_AURA,
            AuraEngine.SPELL_AURA_HASTE_ALL, 0, 0, 20, 20, 0f);

    @Test
    void applyAuraWhenHasteAllShouldHastenCastAndAllAttackTimes() {
        SpellEngine eng = new SpellEngine();
        assertTrue(eng.auras().knownAura(AuraEngine.SPELL_AURA_HASTE_ALL));
        Player player = new Player();
        player.setHealth(100);
        eng.apply(player, player, HASTE_ALL);
        assertTrue(player.hasAura(999193));
        assertEquals(100.0f / 120.0f, player.getFloat(UpdateFields.UNIT_MOD_CAST_SPEED), EPS);
        int expected = Math.round(2000 * 100.0f / 120.0f);
        assertEquals(expected, player.getInt(UpdateFields.UNIT_FIELD_BASEATTACKTIME));
        assertEquals(expected, player.getInt(UpdateFields.UNIT_FIELD_BASEATTACKTIME + 1));
        assertEquals(expected, player.getInt(UpdateFields.UNIT_FIELD_RANGEDATTACKTIME));
    }

    @Test
    void unapplyWhenHasteAllShouldRestoreCastAndAttackTimes() {
        SpellEngine eng = new SpellEngine();
        Player player = new Player();
        player.setHealth(100);
        eng.apply(player, player, HASTE_ALL);
        eng.auras().unapply(player, HASTE_ALL);
        assertEquals(1.0f, player.getFloat(UpdateFields.UNIT_MOD_CAST_SPEED), EPS);
        assertEquals(2000, player.getInt(UpdateFields.UNIT_FIELD_BASEATTACKTIME));
        assertEquals(2000, player.getInt(UpdateFields.UNIT_FIELD_BASEATTACKTIME + 1));
        assertEquals(2000, player.getInt(UpdateFields.UNIT_FIELD_RANGEDATTACKTIME));
    }

    @Test
    void applyWhenDeadOrZeroShouldNoOp() {
        SpellEngine eng = new SpellEngine();
        Player dead = new Player();
        dead.setHealth(0);
        eng.apply(dead, dead, HASTE_ALL);
        assertEquals(1.0f, dead.getFloat(UpdateFields.UNIT_MOD_CAST_SPEED), EPS);

        Player player = new Player();
        player.setHealth(100);
        eng.apply(player, player, new SpellEngine.SpellInfo(
                999303, SpellEngine.EFFECT_APPLY_AURA, AuraEngine.SPELL_AURA_HASTE_ALL,
                0, 0, 0, 0, 0f));
        assertEquals(1.0f, player.getFloat(UpdateFields.UNIT_MOD_CAST_SPEED), EPS);
        new AuraEngine().apply(null, HASTE_ALL);
        new AuraEngine().unapply(null, HASTE_ALL);
    }
}
