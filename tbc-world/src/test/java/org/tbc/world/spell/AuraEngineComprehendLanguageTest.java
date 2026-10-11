package org.tbc.world.spell;

import org.tbc.world.entity.Creature;
import org.tbc.world.entity.Player;
import org.tbc.world.entity.Unit;
import org.tbc.world.net.wow8606.UpdateFields;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * TP-SL26-329 — SPELL_AURA_COMPREHEND_LANGUAGE (244).
 * CMaNGOS HandleComprehendLanguage → UNIT_FLAG2_COMPREHEND_LANG on UNIT_FIELD_FLAGS_2.
 */
class AuraEngineComprehendLanguageTest {
    private static final SpellEngine.SpellInfo COMPREHEND = new SpellEngine.SpellInfo(
            999244, SpellEngine.EFFECT_APPLY_AURA, AuraEngine.SPELL_AURA_COMPREHEND_LANGUAGE,
            0, 0, 0, 0, 0f);

    @Test
    void applyAuraWhenComprehendLanguageShouldSetFlag2() {
        SpellEngine eng = new SpellEngine();
        assertTrue(eng.auras().knownAura(AuraEngine.SPELL_AURA_COMPREHEND_LANGUAGE));
        Player player = new Player();
        eng.apply(player, player, COMPREHEND);
        assertTrue(player.hasAura(999244));
        assertEquals(Unit.UNIT_FLAG2_COMPREHEND_LANG,
                player.getInt(UpdateFields.UNIT_FIELD_FLAGS_2) & Unit.UNIT_FLAG2_COMPREHEND_LANG);
    }

    @Test
    void unapplyWhenComprehendLanguageShouldClearFlag2() {
        SpellEngine eng = new SpellEngine();
        Player player = new Player();
        eng.apply(player, player, COMPREHEND);
        eng.auras().unapply(player, COMPREHEND);
        assertEquals(0, player.getInt(UpdateFields.UNIT_FIELD_FLAGS_2) & Unit.UNIT_FLAG2_COMPREHEND_LANG);
    }

    @Test
    void applyWhenCreatureShouldSetFlag2() {
        SpellEngine eng = new SpellEngine();
        Creature mob = new Creature();
        eng.apply(new Player(), mob, COMPREHEND);
        assertEquals(Unit.UNIT_FLAG2_COMPREHEND_LANG,
                mob.getInt(UpdateFields.UNIT_FIELD_FLAGS_2) & Unit.UNIT_FLAG2_COMPREHEND_LANG);
    }

    @Test
    void applyWhenTargetMissingShouldNoOp() {
        new AuraEngine().apply(null, COMPREHEND);
        new AuraEngine().unapply(null, COMPREHEND);
    }
}
