package org.tbc.world.spell;

import org.tbc.world.entity.Player;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * TP-SL26-264 — SPELL_AURA_MECHANIC_IMMUNITY_MASK (147).
 * CMaNGOS HandleModMechanicImmunityMask; IsImmuneToSpell misc mask & convertEnumToFlag(mechanic).
 */
class AuraEngineMechanicImmunityMaskTest {
    /** SharedDefines MECHANIC_FEAR = 5 → flag 1<<(5-1) = 16. */
    private static final int MECHANIC_FEAR = 5;
    private static final int MECHANIC_ROOT = 7;
    private static final int FEAR_FLAG = 1 << (MECHANIC_FEAR - 1);

    private static final SpellInfo FEAR_MASK = new SpellInfo(
            999291, SpellEngine.EFFECT_APPLY_AURA,
            AuraEngine.SPELL_AURA_MECHANIC_IMMUNITY_MASK, 0, 0, 1, 1, 0f, FEAR_FLAG);

    @Test
    void applyAuraWhenMechanicImmunityMaskShouldBlockMatchingMechanicFlag() {
        SpellEngine eng = new SpellEngine();
        assertTrue(eng.auras().knownAura(AuraEngine.SPELL_AURA_MECHANIC_IMMUNITY_MASK));
        Player player = new Player();
        player.setHealth(100);
        eng.apply(player, player, FEAR_MASK);
        assertTrue(player.hasAura(999291));
        assertTrue(player.immunities.isImmuneToMechanic(MECHANIC_FEAR));
        assertFalse(player.immunities.isImmuneToMechanic(MECHANIC_ROOT));
    }

    @Test
    void unapplyWhenMechanicImmunityMaskShouldClearImmunity() {
        SpellEngine eng = new SpellEngine();
        Player player = new Player();
        player.setHealth(100);
        eng.apply(player, player, FEAR_MASK);
        eng.auras().unapply(player, FEAR_MASK);
        assertFalse(player.immunities.isImmuneToMechanic(MECHANIC_FEAR));
    }

    @Test
    void applyWhenDeadOrMaskZeroShouldNoOp() {
        SpellEngine eng = new SpellEngine();
        Player dead = new Player();
        dead.setHealth(0);
        eng.apply(dead, dead, FEAR_MASK);
        assertFalse(dead.immunities.isImmuneToMechanic(MECHANIC_FEAR));

        Player player = new Player();
        player.setHealth(100);
        eng.apply(player, player, new SpellInfo(
                999292, SpellEngine.EFFECT_APPLY_AURA, AuraEngine.SPELL_AURA_MECHANIC_IMMUNITY_MASK,
                0, 0, 1, 1, 0f, 0));
        assertFalse(player.immunities.isImmuneToMechanic(MECHANIC_FEAR));
        new AuraEngine().apply(null, FEAR_MASK);
        new AuraEngine().unapply(null, FEAR_MASK);
    }
}
