package org.tbc.world.spell;

import org.tbc.world.entity.Player;
import org.tbc.world.net.wow8606.UpdateFields;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * TP-SL26-324 — SPELL_AURA_MOD_SPELL_HEALING_OF_ATTACK_POWER (238).
 * CMaNGOS SpellBaseHealingBonusDone: GetTotalAttackPowerValue(BASE) * amount / 100 by school.
 */
class AuraEngineModSpellHealingOfAttackPowerTest {
    private static final int SCHOOL_MASK_HOLY = 2;

    private static final SpellEngine.SpellInfo HEAL_OF_AP = new SpellEngine.SpellInfo(
            999240, SpellEngine.EFFECT_APPLY_AURA,
            AuraEngine.SPELL_AURA_MOD_SPELL_HEALING_OF_ATTACK_POWER, 0, 0, 25, 25, 0f, SCHOOL_MASK_HOLY);

    @Test
    void applyAuraWhenSpellHealingOfAttackPowerShouldRaiseSpellBaseHealingBonusDone() {
        SpellEngine eng = new SpellEngine();
        assertTrue(eng.auras().knownAura(AuraEngine.SPELL_AURA_MOD_SPELL_HEALING_OF_ATTACK_POWER));
        Player player = new Player();
        player.setHealth(100);
        player.setInt(UpdateFields.UNIT_FIELD_ATTACK_POWER, 200);
        eng.apply(player, player, HEAL_OF_AP);
        assertTrue(player.hasAura(999240));
        assertEquals(50, player.spellBaseHealingBonusDone(SCHOOL_MASK_HOLY));
        assertEquals(0, player.spellBaseHealingBonusDone(4));
    }

    @Test
    void unapplyWhenSpellHealingOfAttackPowerShouldClearBonus() {
        SpellEngine eng = new SpellEngine();
        Player player = new Player();
        player.setHealth(100);
        player.setInt(UpdateFields.UNIT_FIELD_ATTACK_POWER, 200);
        eng.apply(player, player, HEAL_OF_AP);
        eng.auras().unapply(player, HEAL_OF_AP);
        assertEquals(0, player.spellBaseHealingBonusDone(SCHOOL_MASK_HOLY));
    }

    @Test
    void applyWhenDeadOrZeroOrMaskInvalidShouldNoOp() {
        SpellEngine eng = new SpellEngine();
        Player dead = new Player();
        dead.setHealth(0);
        dead.setInt(UpdateFields.UNIT_FIELD_ATTACK_POWER, 200);
        eng.apply(dead, dead, HEAL_OF_AP);
        assertEquals(0, dead.spellBaseHealingBonusDone(SCHOOL_MASK_HOLY));

        Player player = new Player();
        player.setHealth(100);
        player.setInt(UpdateFields.UNIT_FIELD_ATTACK_POWER, 200);
        eng.apply(player, player, new SpellEngine.SpellInfo(
                999241, SpellEngine.EFFECT_APPLY_AURA, AuraEngine.SPELL_AURA_MOD_SPELL_HEALING_OF_ATTACK_POWER,
                0, 0, 0, 0, 0f, SCHOOL_MASK_HOLY));
        eng.apply(player, player, new SpellEngine.SpellInfo(
                999242, SpellEngine.EFFECT_APPLY_AURA, AuraEngine.SPELL_AURA_MOD_SPELL_HEALING_OF_ATTACK_POWER,
                0, 0, 25, 25, 0f, 0));
        assertEquals(0, player.spellBaseHealingBonusDone(SCHOOL_MASK_HOLY));
        new AuraEngine().apply(null, HEAL_OF_AP);
        new AuraEngine().unapply(null, HEAL_OF_AP);
    }
}
