package org.tbc.world.spell;

import org.tbc.world.entity.Creature;
import org.tbc.world.entity.Player;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * TP-SL26-334 — SPELL_AURA_PHASE (261). Bash'ir Phasing Device 44856 family.
 * CMaNGOS HandleAuraPhase → SetPhaseMask(misc) / restore 1.
 */
class AuraEnginePhaseTest {
    /** misc 18 like Bash'ir Phasing Device 44856. */
    private static final SpellEngine.SpellInfo PHASE_18 = new SpellEngine.SpellInfo(
            999261, SpellEngine.EFFECT_APPLY_AURA, AuraEngine.SPELL_AURA_PHASE,
            0, 0, 0, 0, 0f, 18);

    @Test
    void applyAuraWhenPhaseShouldSetPhaseMask() {
        SpellEngine eng = new SpellEngine();
        assertTrue(eng.auras().knownAura(AuraEngine.SPELL_AURA_PHASE));
        Player player = new Player();
        assertEquals(1, player.phaseMask());
        eng.apply(player, player, PHASE_18);
        assertTrue(player.hasAura(999261));
        assertEquals(18, player.phaseMask());
    }

    @Test
    void unapplyWhenPhaseShouldRestoreDefaultMask() {
        SpellEngine eng = new SpellEngine();
        Player player = new Player();
        eng.apply(player, player, PHASE_18);
        eng.auras().unapply(player, PHASE_18);
        assertEquals(1, player.phaseMask());
    }

    @Test
    void applyWhenCreatureShouldSetPhaseMask() {
        SpellEngine eng = new SpellEngine();
        Creature mob = new Creature();
        eng.apply(new Player(), mob, PHASE_18);
        assertEquals(18, mob.phaseMask());
    }

    @Test
    void applyWhenNullShouldNoOp() {
        new AuraEngine().apply(null, PHASE_18);
        new AuraEngine().unapply(null, PHASE_18);
    }
}
