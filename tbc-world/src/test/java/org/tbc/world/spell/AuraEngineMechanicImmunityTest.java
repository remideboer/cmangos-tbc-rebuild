package org.tbc.world.spell;

import org.tbc.world.entity.Player;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * TP-SL26-230 — SPELL_AURA_MECHANIC_IMMUNITY (77).
 * CMaNGOS HandleModMechanicImmunity → ApplySpellImmune(IMMUNITY_MECHANIC, miscvalue).
 */
class AuraEngineMechanicImmunityTest {
    /** SharedDefines MECHANIC_FEAR = 5. */
    private static final int MECHANIC_FEAR = 5;
    /** SharedDefines MECHANIC_ROOT = 7. */
    private static final int MECHANIC_ROOT = 7;

    private static final SpellInfo FEAR_IMMUNE = new SpellInfo(
            999179, SpellEngine.EFFECT_APPLY_AURA,
            AuraEngine.SPELL_AURA_MECHANIC_IMMUNITY, 0, 0, 1, 1, 0f, MECHANIC_FEAR);

    @Test
    void applyAuraWhenMechanicImmunityShouldBlockMatchingMechanic() {
        SpellEngine eng = new SpellEngine();
        assertTrue(eng.auras().knownAura(AuraEngine.SPELL_AURA_MECHANIC_IMMUNITY));
        Player player = new Player();
        player.setHealth(100);

        eng.apply(player, player, FEAR_IMMUNE);

        assertTrue(player.hasAura(999179));
        assertTrue(player.immunities.isImmuneToMechanic(MECHANIC_FEAR));
        assertFalse(player.immunities.isImmuneToMechanic(MECHANIC_ROOT));
    }

    @Test
    void unapplyWhenMechanicImmunityShouldClearImmunity() {
        SpellEngine eng = new SpellEngine();
        Player player = new Player();
        player.setHealth(100);
        eng.apply(player, player, FEAR_IMMUNE);
        eng.auras().unapply(player, FEAR_IMMUNE);
        assertFalse(player.immunities.isImmuneToMechanic(MECHANIC_FEAR));
    }

    @Test
    void applyWhenDeadOrMiscZeroShouldNoOp() {
        SpellEngine eng = new SpellEngine();
        Player dead = new Player();
        dead.setHealth(0);
        eng.apply(dead, dead, FEAR_IMMUNE);
        assertFalse(dead.immunities.isImmuneToMechanic(MECHANIC_FEAR));

        Player player = new Player();
        player.setHealth(100);
        eng.apply(player, player, new SpellInfo(
                999180, SpellEngine.EFFECT_APPLY_AURA, AuraEngine.SPELL_AURA_MECHANIC_IMMUNITY,
                0, 0, 1, 1, 0f, 0));
        assertFalse(player.immunities.isImmuneToMechanic(0));
        new AuraEngine().apply(null, FEAR_IMMUNE);
        new AuraEngine().unapply(null, FEAR_IMMUNE);
    }
}
