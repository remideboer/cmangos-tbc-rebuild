package org.tbc.world.spell;

import org.tbc.world.entity.Concealment;
import org.tbc.world.entity.Player;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * TP-SL26-203 — SPELL_AURA_MOD_INVISIBILITY_DETECTION (19).
 * CMaNGOS HandleInvisibilityDetect → SetInvisibilityDetectMask + AddInvisibilityDetectValue.
 */
class AuraEngineModInvisibilityDetectTest {
    private static final SpellInfo DETECT_INVIS = new SpellInfo(
            132, SpellEngine.EFFECT_APPLY_AURA,
            AuraEngine.SPELL_AURA_MOD_INVISIBILITY_DETECTION, 0, 0, 30, 30, 0f,
            Concealment.INVISIBILITY_TRAP);

    @Test
    void applyAuraWhenModInvisibilityDetectShouldSetMaskAndValue() {
        SpellEngine eng = new SpellEngine();
        assertTrue(eng.auras().knownAura(AuraEngine.SPELL_AURA_MOD_INVISIBILITY_DETECTION));
        Player player = new Player();

        eng.apply(player, player, DETECT_INVIS);

        assertTrue(player.hasAura(132));
        assertTrue(player.concealment.hasInvisibilityDetectMask(Concealment.INVISIBILITY_TRAP));
        assertEquals(30, player.concealment.invisibilityDetectValue(Concealment.INVISIBILITY_TRAP));
    }

    @Test
    void unapplyWhenModInvisibilityDetectShouldClearMaskAndValue() {
        SpellEngine eng = new SpellEngine();
        Player player = new Player();
        eng.apply(player, player, DETECT_INVIS);
        eng.auras().unapply(player, DETECT_INVIS);
        assertFalse(player.concealment.hasInvisibilityDetectMask(Concealment.INVISIBILITY_TRAP));
        assertEquals(0, player.concealment.invisibilityDetectValue(Concealment.INVISIBILITY_TRAP));
    }

    @Test
    void applyWhenTargetMissingShouldNoOp() {
        new AuraEngine().apply(null, DETECT_INVIS);
        new AuraEngine().unapply(null, DETECT_INVIS);
    }
}
