package org.tbc.world.spell;

import org.tbc.world.entity.Player;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * TP-SL26-219 — SPELL_AURA_DISPEL_IMMUNITY (41).
 * CMaNGOS HandleAuraModDispelImmunity → ApplySpellDispelImmunity(DispelType).
 */
class AuraEngineDispelImmunityTest {
    /** SharedDefines.h DISPEL_MAGIC = 1. */
    private static final int DISPEL_MAGIC = 1;
    /** SharedDefines.h DISPEL_CURSE = 2. */
    private static final int DISPEL_CURSE = 2;

    private static final SpellInfo IMMUNE_MAGIC = new SpellInfo(
            999141, SpellEngine.EFFECT_APPLY_AURA,
            AuraEngine.SPELL_AURA_DISPEL_IMMUNITY, 0, 0, 1, 1, 0f, DISPEL_MAGIC);

    @Test
    void applyAuraWhenDispelImmunityShouldBlockMatchingDispelType() {
        SpellEngine eng = new SpellEngine();
        assertTrue(eng.auras().knownAura(AuraEngine.SPELL_AURA_DISPEL_IMMUNITY));
        Player player = new Player();
        player.setHealth(100);

        eng.apply(player, player, IMMUNE_MAGIC);

        assertTrue(player.hasAura(999141));
        assertTrue(player.immunities.isImmuneToDispel(DISPEL_MAGIC));
        assertFalse(player.immunities.isImmuneToDispel(DISPEL_CURSE));
    }

    @Test
    void unapplyWhenDispelImmunityShouldClearImmunity() {
        SpellEngine eng = new SpellEngine();
        Player player = new Player();
        player.setHealth(100);
        eng.apply(player, player, IMMUNE_MAGIC);
        eng.auras().unapply(player, IMMUNE_MAGIC);
        assertFalse(player.immunities.isImmuneToDispel(DISPEL_MAGIC));
    }

    @Test
    void applyWhenDeadOrMiscZeroShouldNoOp() {
        SpellEngine eng = new SpellEngine();
        Player dead = new Player();
        dead.setHealth(0);
        eng.apply(dead, dead, IMMUNE_MAGIC);
        assertFalse(dead.immunities.isImmuneToDispel(DISPEL_MAGIC));

        Player player = new Player();
        player.setHealth(100);
        eng.apply(player, player, new SpellInfo(
                999142, SpellEngine.EFFECT_APPLY_AURA, AuraEngine.SPELL_AURA_DISPEL_IMMUNITY,
                0, 0, 1, 1, 0f, 0));
        assertFalse(player.immunities.isImmuneToDispel(0));
        new AuraEngine().apply(null, IMMUNE_MAGIC);
        new AuraEngine().unapply(null, IMMUNE_MAGIC);
    }
}
