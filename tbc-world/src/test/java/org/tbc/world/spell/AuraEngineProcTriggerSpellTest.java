package org.tbc.world.spell;

import org.tbc.world.entity.Player;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * TP-SL26-220 — SPELL_AURA_PROC_TRIGGER_SPELL (42).
 * CMaNGOS HandleAuraProcTriggerSpell is mostly no-immediate-effect; melee swing proc is
 * {@link SpellEngine#procMelee} (see SpellEngineTest.procMeleeWhenProcTriggerSpellShouldCastTrigger).
 */
class AuraEngineProcTriggerSpellTest {
    /** Lightning Shield-style holder (proc wired via putTemplate in SpellEngineTest). */
    private static final SpellEngine.SpellInfo PROC_AURA = new SpellEngine.SpellInfo(
            324, SpellEngine.EFFECT_APPLY_AURA,
            AuraEngine.SPELL_AURA_PROC_TRIGGER_SPELL, 0, 0, 0, 0, 0f);

    @Test
    void applyAuraWhenProcTriggerSpellShouldBeCataloged() {
        SpellEngine eng = new SpellEngine();
        assertTrue(eng.auras().knownAura(AuraEngine.SPELL_AURA_PROC_TRIGGER_SPELL));
        Player player = new Player();
        player.setHealth(100);
        eng.apply(player, player, PROC_AURA);
        assertTrue(player.hasAura(324));
    }
}
