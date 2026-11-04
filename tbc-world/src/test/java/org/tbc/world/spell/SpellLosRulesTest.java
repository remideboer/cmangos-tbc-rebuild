package org.tbc.world.spell;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** Spell.dbc AttributesEx2 IGNORE_LOS — CMaNGOS IsIgnoreLosSpellCast. */
class SpellLosRulesTest {
    @AfterEach
    void reset() {
        SpellLosRules.clear();
    }

    @Test
    void ignoresLosWhenAttributeSetShouldBeTrue() {
        SpellLosRules.put(133, SpellLosRules.ATTR_EX2_IGNORE_LOS | 0x100);
        assertTrue(SpellLosRules.ignoresLos(133));
    }

    @Test
    void ignoresLosWhenAttributeClearShouldBeFalse() {
        SpellLosRules.put(133, 0x100);
        assertFalse(SpellLosRules.ignoresLos(133));
    }

    @Test
    void ignoresLosWhenUnknownSpellShouldBeFalse() {
        assertFalse(SpellLosRules.ignoresLos(999_999));
    }

    @Test
    void clearWhenCalledShouldForgetEverySpell() {
        SpellLosRules.put(133, SpellLosRules.ATTR_EX2_IGNORE_LOS);
        SpellLosRules.clear();
        assertFalse(SpellLosRules.ignoresLos(133));
    }
}
