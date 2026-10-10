package org.tbc.world.spell;

import org.tbc.world.entity.Creature;
import org.tbc.world.entity.Player;
import org.tbc.world.net.wow8606.UpdateFields;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * TP-SL26-295 — SPELL_AURA_MOD_RATING (189).
 * CMaNGOS HandleModRating → ApplyRatingMod for each bit in misc mask.
 */
class AuraEngineModRatingTest {
    /** CR_HIT_MELEE = 5 → misc bit (1 << 5). */
    private static final int CR_HIT_MELEE = 5;
    private static final int RATING_MASK_HIT_MELEE = 1 << CR_HIT_MELEE;

    private static final SpellEngine.SpellInfo RATING = new SpellEngine.SpellInfo(
            999189, SpellEngine.EFFECT_APPLY_AURA,
            AuraEngine.SPELL_AURA_MOD_RATING, 0, 0, 10, 10, 0f, RATING_MASK_HIT_MELEE);

    @Test
    void applyAuraWhenModRatingShouldRaiseCombatRatingField() {
        SpellEngine eng = new SpellEngine();
        assertTrue(eng.auras().knownAura(AuraEngine.SPELL_AURA_MOD_RATING));
        Player player = new Player();
        player.setHealth(100);
        eng.apply(player, player, RATING);
        assertTrue(player.hasAura(999189));
        assertEquals(10, player.getInt(UpdateFields.PLAYER_FIELD_COMBAT_RATING_1 + CR_HIT_MELEE));
    }

    @Test
    void unapplyWhenModRatingShouldClearCombatRatingField() {
        SpellEngine eng = new SpellEngine();
        Player player = new Player();
        player.setHealth(100);
        eng.apply(player, player, RATING);
        eng.auras().unapply(player, RATING);
        assertEquals(0, player.getInt(UpdateFields.PLAYER_FIELD_COMBAT_RATING_1 + CR_HIT_MELEE));
    }

    @Test
    void applyWhenNonPlayerOrDeadOrZeroOrMaskZeroShouldNoOp() {
        SpellEngine eng = new SpellEngine();
        Creature mob = new Creature();
        mob.setHealth(100);
        eng.apply(mob, mob, RATING);

        Player dead = new Player();
        dead.setHealth(0);
        eng.apply(dead, dead, RATING);
        assertEquals(0, dead.getInt(UpdateFields.PLAYER_FIELD_COMBAT_RATING_1 + CR_HIT_MELEE));

        Player player = new Player();
        player.setHealth(100);
        eng.apply(player, player, new SpellEngine.SpellInfo(
                999297, SpellEngine.EFFECT_APPLY_AURA, AuraEngine.SPELL_AURA_MOD_RATING,
                0, 0, 0, 0, 0f, RATING_MASK_HIT_MELEE));
        eng.apply(player, player, new SpellEngine.SpellInfo(
                999298, SpellEngine.EFFECT_APPLY_AURA, AuraEngine.SPELL_AURA_MOD_RATING,
                0, 0, 10, 10, 0f, 0));
        assertEquals(0, player.getInt(UpdateFields.PLAYER_FIELD_COMBAT_RATING_1 + CR_HIT_MELEE));
        new AuraEngine().apply(null, RATING);
        new AuraEngine().unapply(null, RATING);
    }
}
