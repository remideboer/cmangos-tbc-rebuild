package org.tbc.world.spell;

import org.tbc.world.entity.Player;
import org.tbc.world.net.wow8606.UpdateFields;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * TP-SL26-282 — SPELL_AURA_MOD_SPELL_HEALING_OF_STAT_PERCENT (175).
 * CMaNGOS HandleModSpellHealingPercentFromStat → SpellBaseHealingBonusDone.
 */
class AuraEngineModSpellHealingOfStatPercentTest {
    private static final int STAT_SPIRIT = 4;

    private static final SpellEngine.SpellInfo HEAL_OF_STAT = new SpellEngine.SpellInfo(
            999175, SpellEngine.EFFECT_APPLY_AURA,
            AuraEngine.SPELL_AURA_MOD_SPELL_HEALING_OF_STAT_PERCENT, 0, 0, 25, 25, 0f, STAT_SPIRIT);

    @Test
    void applyAuraWhenSpellHealingOfStatPercentShouldRaiseSpellBaseHealingBonusDone() {
        SpellEngine eng = new SpellEngine();
        assertTrue(eng.auras().knownAura(AuraEngine.SPELL_AURA_MOD_SPELL_HEALING_OF_STAT_PERCENT));
        Player player = new Player();
        player.setHealth(100);
        player.setInt(UpdateFields.UNIT_FIELD_STAT4, 80);
        eng.apply(player, player, HEAL_OF_STAT);
        assertTrue(player.hasAura(999175));
        assertEquals(20, player.spellBaseHealingBonusDone());
    }

    @Test
    void unapplyWhenSpellHealingOfStatPercentShouldClearBonus() {
        SpellEngine eng = new SpellEngine();
        Player player = new Player();
        player.setHealth(100);
        player.setInt(UpdateFields.UNIT_FIELD_STAT4, 80);
        eng.apply(player, player, HEAL_OF_STAT);
        eng.auras().unapply(player, HEAL_OF_STAT);
        assertEquals(0, player.spellBaseHealingBonusDone());
    }

    @Test
    void applyWhenDeadOrZeroOrStatInvalidShouldNoOp() {
        SpellEngine eng = new SpellEngine();
        Player dead = new Player();
        dead.setHealth(0);
        dead.setInt(UpdateFields.UNIT_FIELD_STAT4, 80);
        eng.apply(dead, dead, HEAL_OF_STAT);
        assertEquals(0, dead.spellBaseHealingBonusDone());

        Player player = new Player();
        player.setHealth(100);
        player.setInt(UpdateFields.UNIT_FIELD_STAT4, 80);
        eng.apply(player, player, new SpellEngine.SpellInfo(
                999178, SpellEngine.EFFECT_APPLY_AURA, AuraEngine.SPELL_AURA_MOD_SPELL_HEALING_OF_STAT_PERCENT,
                0, 0, 0, 0, 0f, STAT_SPIRIT));
        eng.apply(player, player, new SpellEngine.SpellInfo(
                999179, SpellEngine.EFFECT_APPLY_AURA, AuraEngine.SPELL_AURA_MOD_SPELL_HEALING_OF_STAT_PERCENT,
                0, 0, 25, 25, 0f, 5));
        assertEquals(0, player.spellBaseHealingBonusDone());
        new AuraEngine().apply(null, HEAL_OF_STAT);
        new AuraEngine().unapply(null, HEAL_OF_STAT);
    }
}
