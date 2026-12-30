package org.tbc.world.spell;

import org.tbc.world.entity.Player;
import org.tbc.world.net.wow8606.UpdateFields;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * TP-SL26-240 — SPELL_AURA_MANA_SHIELD (97).
 * CMaNGOS HandleManaShield; CalculateAbsorbAndResist burns mana × EffectMultipleValue (2).
 */
class AuraEngineManaShieldTest {
    /** Mana Shield–style +50 all schools (mask 127), 2 mana per damage. */
    private static final SpellInfo MANA_SHIELD = new SpellInfo(
            1463, SpellEngine.EFFECT_APPLY_AURA,
            AuraEngine.SPELL_AURA_MANA_SHIELD, 0, 0, 50, 50, 0f, 127);

    @Test
    void applyAuraWhenManaShieldShouldBeCataloged() {
        SpellEngine eng = new SpellEngine();
        assertTrue(eng.auras().knownAura(AuraEngine.SPELL_AURA_MANA_SHIELD));
        Player mage = mageWithMana(200);
        eng.apply(mage, mage, MANA_SHIELD);
        assertTrue(mage.hasAura(1463));
        assertEquals(1, mage.shields.manaShields().size());
        assertEquals(50, mage.shields.manaShields().get(0).amount());
    }

    @Test
    void dealWhenManaShieldShouldAbsorbAndBurnMana() {
        SpellEngine eng = new SpellEngine();
        Player mage = mageWithMana(200);
        mage.setInt(UpdateFields.UNIT_FIELD_MAXHEALTH, 200);
        mage.setHealth(200);
        eng.apply(mage, mage, MANA_SHIELD);

        // 30 damage → absorb 30, burn 60 mana; shield left 20
        assertEquals(0, SchoolAbsorbs.deal(mage, 4, 30, null));
        assertEquals(200, mage.health());
        assertEquals(140, mage.power());
        assertEquals(20, mage.shields.manaShields().get(0).amount());
    }

    @Test
    void dealWhenManaInsufficientShouldCapAbsorb() {
        SpellEngine eng = new SpellEngine();
        Player mage = mageWithMana(20);
        mage.setInt(UpdateFields.UNIT_FIELD_MAXHEALTH, 200);
        mage.setHealth(200);
        eng.apply(mage, mage, MANA_SHIELD);

        // maxAbsorb = 20/2 = 10; 40 damage → absorb 10, deal 30, mana 0
        assertEquals(30, SchoolAbsorbs.deal(mage, 4, 40, null));
        assertEquals(170, mage.health());
        assertEquals(0, mage.power());
    }

    @Test
    void unapplyWhenManaShieldShouldClear() {
        SpellEngine eng = new SpellEngine();
        Player mage = mageWithMana(100);
        eng.apply(mage, mage, MANA_SHIELD);
        eng.auras().unapply(mage, MANA_SHIELD);
        assertTrue(mage.shields.manaShields().isEmpty());
    }

    @Test
    void applyWhenDeadOrZeroOrMaskZeroShouldNoOp() {
        SpellEngine eng = new SpellEngine();
        Player dead = mageWithMana(100);
        dead.setHealth(0);
        eng.apply(dead, dead, MANA_SHIELD);
        assertTrue(dead.shields.manaShields().isEmpty());

        Player mage = mageWithMana(100);
        eng.apply(mage, mage, new SpellInfo(
                1464, SpellEngine.EFFECT_APPLY_AURA, AuraEngine.SPELL_AURA_MANA_SHIELD,
                0, 0, 0, 0, 0f, 127));
        assertTrue(mage.shields.manaShields().isEmpty());
        eng.apply(mage, mage, new SpellInfo(
                1465, SpellEngine.EFFECT_APPLY_AURA, AuraEngine.SPELL_AURA_MANA_SHIELD,
                0, 0, 50, 50, 0f, 0));
        assertTrue(mage.shields.manaShields().isEmpty());
        new AuraEngine().apply(null, MANA_SHIELD);
        new AuraEngine().unapply(null, MANA_SHIELD);
    }

    private static Player mageWithMana(int mana) {
        Player p = new Player();
        p.setHealth(100);
        p.setInt(UpdateFields.UNIT_FIELD_MAXPOWER1, mana);
        p.setPower(mana);
        return p;
    }
}
