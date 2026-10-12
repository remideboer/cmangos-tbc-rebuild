package org.tbc.world.spell;

import org.tbc.world.entity.Player;
import org.tbc.world.net.wow8606.UpdateFields;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * TP-SL26-323 — SPELL_AURA_MOD_SPELL_DAMAGE_OF_ATTACK_POWER (237).
 * CMaNGOS SpellBaseDamageBonusDone: GetTotalAttackPowerValue(BASE) * amount / 100.
 * Catalog 233/236: TP-SL26-356/357; 231–235 filled earlier.
 */
class AuraEngineModSpellDamageOfAttackPowerTest {
    private static final int SCHOOL_MASK_FIRE = 4;

    private static final SpellEngine.SpellInfo DMG_OF_AP = new SpellEngine.SpellInfo(
            999237, SpellEngine.EFFECT_APPLY_AURA,
            AuraEngine.SPELL_AURA_MOD_SPELL_DAMAGE_OF_ATTACK_POWER, 0, 0, 25, 25, 0f, SCHOOL_MASK_FIRE);

    @Test
    void applyAuraWhenSpellDamageOfAttackPowerShouldRaiseSpellBaseDamageBonusDone() {
        SpellEngine eng = new SpellEngine();
        assertTrue(eng.auras().knownAura(AuraEngine.SPELL_AURA_MOD_SPELL_DAMAGE_OF_ATTACK_POWER));
        Player player = new Player();
        player.setHealth(100);
        player.setInt(UpdateFields.UNIT_FIELD_ATTACK_POWER, 200);
        eng.apply(player, player, DMG_OF_AP);
        assertTrue(player.hasAura(999237));
        assertEquals(50, player.spellBaseDamageBonusDone(SCHOOL_MASK_FIRE));
        assertEquals(0, player.spellBaseDamageBonusDone(2));
    }

    @Test
    void unapplyWhenSpellDamageOfAttackPowerShouldClearBonus() {
        SpellEngine eng = new SpellEngine();
        Player player = new Player();
        player.setHealth(100);
        player.setInt(UpdateFields.UNIT_FIELD_ATTACK_POWER, 200);
        eng.apply(player, player, DMG_OF_AP);
        eng.auras().unapply(player, DMG_OF_AP);
        assertEquals(0, player.spellBaseDamageBonusDone(SCHOOL_MASK_FIRE));
    }

    @Test
    void applyWhenDeadOrZeroOrMaskInvalidShouldNoOp() {
        SpellEngine eng = new SpellEngine();
        Player dead = new Player();
        dead.setHealth(0);
        dead.setInt(UpdateFields.UNIT_FIELD_ATTACK_POWER, 200);
        eng.apply(dead, dead, DMG_OF_AP);
        assertEquals(0, dead.spellBaseDamageBonusDone(SCHOOL_MASK_FIRE));

        Player player = new Player();
        player.setHealth(100);
        player.setInt(UpdateFields.UNIT_FIELD_ATTACK_POWER, 200);
        eng.apply(player, player, new SpellEngine.SpellInfo(
                999238, SpellEngine.EFFECT_APPLY_AURA, AuraEngine.SPELL_AURA_MOD_SPELL_DAMAGE_OF_ATTACK_POWER,
                0, 0, 0, 0, 0f, SCHOOL_MASK_FIRE));
        eng.apply(player, player, new SpellEngine.SpellInfo(
                999239, SpellEngine.EFFECT_APPLY_AURA, AuraEngine.SPELL_AURA_MOD_SPELL_DAMAGE_OF_ATTACK_POWER,
                0, 0, 25, 25, 0f, 0));
        assertEquals(0, player.spellBaseDamageBonusDone(SCHOOL_MASK_FIRE));
        new AuraEngine().apply(null, DMG_OF_AP);
        new AuraEngine().unapply(null, DMG_OF_AP);
    }
}
