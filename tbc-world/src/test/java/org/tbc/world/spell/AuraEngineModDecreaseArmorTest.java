package org.tbc.world.spell;

import org.tbc.world.entity.Player;
import org.tbc.world.net.wow8606.UpdateFields;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Faerie Fire–style armor reduce is SPELL_AURA_MOD_RESISTANCE (22) school mask normal —
 * not aura 15 (DAMAGE_SHIELD). Kept filename for TP history.
 */
class AuraEngineModDecreaseArmorTest {
    private static final SpellEngine.SpellInfo FAERIE = new SpellEngine.SpellInfo(
            25602, SpellEngine.EFFECT_APPLY_AURA, AuraEngine.SPELL_AURA_MOD_RESISTANCE,
            0, 0, -175, -175, 30f, 1);

    @Test
    void applyWhenFaerieFireShouldLowerPhysicalArmor() {
        AuraEngine auras = new AuraEngine();
        assertTrue(auras.knownAura(AuraEngine.SPELL_AURA_MOD_RESISTANCE));
        Player p = new Player();
        p.setInt(UpdateFields.UNIT_FIELD_RESISTANCES, 200);
        auras.apply(p, FAERIE);
        assertEquals(25, p.getInt(UpdateFields.UNIT_FIELD_RESISTANCES));
        assertEquals(-175, p.getInt(UpdateFields.UNIT_FIELD_RESISTANCEBUFFMODSNEGATIVE));
    }

    @Test
    void unapplyWhenFaerieFireShouldRestoreArmor() {
        AuraEngine auras = new AuraEngine();
        Player p = new Player();
        p.setInt(UpdateFields.UNIT_FIELD_RESISTANCES, 200);
        auras.apply(p, FAERIE);
        auras.unapply(p, FAERIE);
        assertEquals(200, p.getInt(UpdateFields.UNIT_FIELD_RESISTANCES));
        assertEquals(0, p.getInt(UpdateFields.UNIT_FIELD_RESISTANCEBUFFMODSNEGATIVE));
    }

    @Test
    void applyWhenZeroAmountOrMaskZeroShouldNoOp() {
        AuraEngine auras = new AuraEngine();
        Player p = new Player();
        p.setInt(UpdateFields.UNIT_FIELD_RESISTANCES, 200);
        auras.apply(p, new SpellEngine.SpellInfo(
                25603, SpellEngine.EFFECT_APPLY_AURA, AuraEngine.SPELL_AURA_MOD_RESISTANCE,
                0, 0, 0, 0, 0f, 1));
        assertEquals(200, p.getInt(UpdateFields.UNIT_FIELD_RESISTANCES));
        auras.apply(p, new SpellEngine.SpellInfo(
                25604, SpellEngine.EFFECT_APPLY_AURA, AuraEngine.SPELL_AURA_MOD_RESISTANCE,
                0, 0, -10, -10, 0f, 0));
        assertEquals(200, p.getInt(UpdateFields.UNIT_FIELD_RESISTANCES));
        auras.apply(null, FAERIE);
        auras.unapply(null, FAERIE);
    }
}
