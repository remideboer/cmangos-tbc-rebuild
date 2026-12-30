package org.tbc.world.spell;

import org.tbc.world.entity.Player;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * TP-SL26-218 — SPELL_AURA_DAMAGE_IMMUNITY (40).
 * CMaNGOS HandleAuraModDmgImmunity → ApplySpellImmune(IMMUNITY_DAMAGE, miscvalue).
 */
class AuraEngineDamageImmunityTest {
    /** Immune to fire damage (school mask 4). */
    private static final SpellInfo IMMUNE_FIRE_DMG = new SpellInfo(
            999140, SpellEngine.EFFECT_APPLY_AURA,
            AuraEngine.SPELL_AURA_DAMAGE_IMMUNITY, 0, 0, 1, 1, 0f, 4);

    @Test
    void applyAuraWhenDamageImmunityShouldBlockMatchingSchoolDamage() {
        SpellEngine eng = new SpellEngine();
        assertTrue(eng.auras().knownAura(AuraEngine.SPELL_AURA_DAMAGE_IMMUNITY));
        Player player = new Player();
        player.setHealth(100);

        eng.apply(player, player, IMMUNE_FIRE_DMG);

        assertTrue(player.hasAura(999140));
        assertTrue(player.immunities.isImmuneToDamage(4));
        assertFalse(player.immunities.isImmuneToDamage(1));
    }

    @Test
    void unapplyWhenDamageImmunityShouldClearImmunity() {
        SpellEngine eng = new SpellEngine();
        Player player = new Player();
        player.setHealth(100);
        eng.apply(player, player, IMMUNE_FIRE_DMG);
        eng.auras().unapply(player, IMMUNE_FIRE_DMG);
        assertFalse(player.immunities.isImmuneToDamage(4));
    }

    @Test
    void applyWhenDeadOrMiscZeroShouldNoOp() {
        SpellEngine eng = new SpellEngine();
        Player dead = new Player();
        dead.setHealth(0);
        eng.apply(dead, dead, IMMUNE_FIRE_DMG);
        assertFalse(dead.immunities.isImmuneToDamage(4));

        Player player = new Player();
        player.setHealth(100);
        eng.apply(player, player, new SpellInfo(
                999141, SpellEngine.EFFECT_APPLY_AURA, AuraEngine.SPELL_AURA_DAMAGE_IMMUNITY,
                0, 0, 1, 1, 0f, 0));
        assertFalse(player.immunities.isImmuneToDamage(0));
        new AuraEngine().apply(null, IMMUNE_FIRE_DMG);
        new AuraEngine().unapply(null, IMMUNE_FIRE_DMG);
    }
}
