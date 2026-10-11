package org.tbc.world.spell;

import org.tbc.world.entity.Creature;
import org.tbc.world.entity.Player;
import org.tbc.world.net.wow8606.UpdateFields;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * TP-SL26-326 — SPELL_AURA_MOD_EXPERTISE (240).
 * CMaNGOS HandleAuraModExpertise → Player::UpdateExpertise for BASE and OFF.
 * Item-neutral (EquippedItemClass −1) like Weapon Expertise 30919.
 */
class AuraEngineModExpertiseTest {
    private static final SpellEngine.SpellInfo EXPERTISE_5 = new SpellEngine.SpellInfo(
            999240, SpellEngine.EFFECT_APPLY_AURA, AuraEngine.SPELL_AURA_MOD_EXPERTISE,
            0, 0, 5, 5, 0f, 0, -1);
    private static final SpellEngine.SpellInfo EXPERTISE_4 = new SpellEngine.SpellInfo(
            999241, SpellEngine.EFFECT_APPLY_AURA, AuraEngine.SPELL_AURA_MOD_EXPERTISE,
            0, 0, 4, 4, 0f, 0, -1);

    @Test
    void applyAuraWhenModExpertiseShouldRaisePlayerExpertiseFields() {
        SpellEngine eng = new SpellEngine();
        assertTrue(eng.auras().knownAura(AuraEngine.SPELL_AURA_MOD_EXPERTISE));
        Player player = new Player();
        eng.apply(player, player, EXPERTISE_5);
        assertTrue(player.hasAura(999240));
        assertEquals(5, player.getInt(UpdateFields.PLAYER_EXPERTISE));
        assertEquals(5, player.getInt(UpdateFields.PLAYER_OFFHAND_EXPERTISE));
    }

    @Test
    void applyWhenStackedShouldSumExpertise() {
        SpellEngine eng = new SpellEngine();
        Player player = new Player();
        eng.apply(player, player, EXPERTISE_5);
        eng.apply(player, player, EXPERTISE_4);
        assertEquals(9, player.getInt(UpdateFields.PLAYER_EXPERTISE));
        assertEquals(9, player.getInt(UpdateFields.PLAYER_OFFHAND_EXPERTISE));
    }

    @Test
    void unapplyWhenModExpertiseShouldRestoreOrKeepOther() {
        SpellEngine eng = new SpellEngine();
        Player player = new Player();
        eng.apply(player, player, EXPERTISE_5);
        eng.apply(player, player, EXPERTISE_4);
        eng.auras().unapply(player, EXPERTISE_4);
        assertEquals(5, player.getInt(UpdateFields.PLAYER_EXPERTISE));
        assertEquals(5, player.getInt(UpdateFields.PLAYER_OFFHAND_EXPERTISE));
        eng.auras().unapply(player, EXPERTISE_5);
        assertEquals(0, player.getInt(UpdateFields.PLAYER_EXPERTISE));
        assertEquals(0, player.getInt(UpdateFields.PLAYER_OFFHAND_EXPERTISE));
    }

    @Test
    void applyWhenCreatureOrZeroOrNullShouldNoOp() {
        new AuraEngine().apply(null, EXPERTISE_5);
        new AuraEngine().unapply(null, EXPERTISE_5);
        new AuraEngine().apply(new Creature(), EXPERTISE_5);
        Player player = new Player();
        new AuraEngine().apply(player, new SpellEngine.SpellInfo(
                999242, SpellEngine.EFFECT_APPLY_AURA, AuraEngine.SPELL_AURA_MOD_EXPERTISE,
                0, 0, 0, 0, 0f, 0, -1));
        assertEquals(0, player.getInt(UpdateFields.PLAYER_EXPERTISE));
        assertEquals(0, player.getInt(UpdateFields.PLAYER_OFFHAND_EXPERTISE));
    }
}
