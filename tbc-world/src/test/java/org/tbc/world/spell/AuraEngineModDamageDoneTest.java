package org.tbc.world.spell;

import org.tbc.world.entity.Creature;
import org.tbc.world.entity.Player;
import org.tbc.world.net.wow8606.UpdateFields;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * TP-SL26-176 — SPELL_AURA_MOD_DAMAGE_DONE (13). Flat school bonus EquippedItemClass −1:
 * NORMAL → PLAYER_FIELD_MOD_DAMAGE_DONE_POS; magic mask → POS+i (CMaNGOS HandleModDamageDone).
 * Negative amount uses NEG fields.
 */
class AuraEngineModDamageDoneTest {
    /** Synthetic flat +35 all-magic (mask 126), EquippedItemClass −1 — Greater Arcane Elixir shape. */
    private static final SpellEngine.SpellInfo FLAT_MAGIC = new SpellEngine.SpellInfo(
            999013, SpellEngine.EFFECT_APPLY_AURA,
            AuraEngine.SPELL_AURA_MOD_DAMAGE_DONE, 0, 0, 35, 35, 0f, 126, -1);

    private static final SpellEngine.SpellInfo FLAT_PHYSICAL = new SpellEngine.SpellInfo(
            999014, SpellEngine.EFFECT_APPLY_AURA,
            AuraEngine.SPELL_AURA_MOD_DAMAGE_DONE, 0, 0, 10, 10, 0f, 1, -1);

    @Test
    void applyAuraWhenModDamageDoneMagicOnPlayerShouldRaiseDonePosPerSchool() {
        SpellEngine eng = new SpellEngine();
        assertTrue(eng.auras().knownAura(AuraEngine.SPELL_AURA_MOD_DAMAGE_DONE));
        Player player = new Player();

        eng.apply(player, player, FLAT_MAGIC);

        assertTrue(player.hasAura(999013));
        assertEquals(0, player.getInt(UpdateFields.PLAYER_FIELD_MOD_DAMAGE_DONE_POS));
        for (int i = 1; i < AuraEngine.MAX_SPELL_SCHOOL; i++) {
            assertEquals(35, player.getInt(UpdateFields.PLAYER_FIELD_MOD_DAMAGE_DONE_POS + i));
        }
    }

    @Test
    void unapplyWhenModDamageDoneShouldRestoreDonePos() {
        SpellEngine eng = new SpellEngine();
        Player player = new Player();
        eng.apply(player, player, FLAT_MAGIC);
        eng.auras().unapply(player, FLAT_MAGIC);
        for (int i = 1; i < AuraEngine.MAX_SPELL_SCHOOL; i++) {
            assertEquals(0, player.getInt(UpdateFields.PLAYER_FIELD_MOD_DAMAGE_DONE_POS + i));
        }
    }

    @Test
    void applyWhenNormalSchoolMaskShouldRaisePhysicalDonePos() {
        SpellEngine eng = new SpellEngine();
        Player player = new Player();
        eng.apply(player, player, FLAT_PHYSICAL);
        assertEquals(10, player.getInt(UpdateFields.PLAYER_FIELD_MOD_DAMAGE_DONE_POS));
    }

    @Test
    void applyWhenNegativeAmountShouldRaiseDoneNeg() {
        SpellEngine eng = new SpellEngine();
        Player player = new Player();
        eng.apply(player, player, new SpellEngine.SpellInfo(
                999015, SpellEngine.EFFECT_APPLY_AURA, AuraEngine.SPELL_AURA_MOD_DAMAGE_DONE,
                0, 0, -20, -20, 0f, 1, -1));
        assertEquals(0, player.getInt(UpdateFields.PLAYER_FIELD_MOD_DAMAGE_DONE_POS));
        assertEquals(-20, player.getInt(UpdateFields.PLAYER_FIELD_MOD_DAMAGE_DONE_NEG));
    }

    @Test
    void applyWhenEquippedItemClassNotMinusOneShouldSkipMagicDonePos() {
        SpellEngine eng = new SpellEngine();
        Player player = new Player();
        eng.apply(player, player, new SpellEngine.SpellInfo(
                999016, SpellEngine.EFFECT_APPLY_AURA, AuraEngine.SPELL_AURA_MOD_DAMAGE_DONE,
                0, 0, 35, 35, 0f, 126, 2));
        for (int i = 1; i < AuraEngine.MAX_SPELL_SCHOOL; i++) {
            assertEquals(0, player.getInt(UpdateFields.PLAYER_FIELD_MOD_DAMAGE_DONE_POS + i));
        }
    }

    @Test
    void applyWhenAmountZeroShouldLeaveDonePos() {
        SpellEngine eng = new SpellEngine();
        Player player = new Player();
        eng.apply(player, player, new SpellEngine.SpellInfo(
                999017, SpellEngine.EFFECT_APPLY_AURA, AuraEngine.SPELL_AURA_MOD_DAMAGE_DONE,
                0, 0, 0, 0, 0f, 126, -1));
        assertEquals(0, player.getInt(UpdateFields.PLAYER_FIELD_MOD_DAMAGE_DONE_POS + 2));
    }

    @Test
    void applyWhenCreatureShouldNoOpWithoutPlayerDonePosField() {
        SpellEngine eng = new SpellEngine();
        Creature mob = new Creature();
        eng.apply(new Player(), mob, FLAT_MAGIC);
        assertTrue(mob.hasAura(999013));
    }

    @Test
    void applyWhenTargetMissingShouldNoOp() {
        new AuraEngine().apply(null, FLAT_MAGIC);
        new AuraEngine().unapply(null, FLAT_MAGIC);
    }

    /** Hex of Weakness: less damage per blow, and all of it back afterwards. */
    @Test
    void aWeakeningDebuffShouldLowerTheMeleeDamageAndGiveItBack() {
        SpellEngine eng = new SpellEngine();
        Player player = new Player();
        player.setBaseMainhandWeapon(20f, 30f, 2_000);
        float min = player.getFloat(UpdateFields.UNIT_FIELD_MINDAMAGE);
        SpellEngine.SpellInfo flat = new SpellEngine.SpellInfo(9035, SpellEngine.EFFECT_APPLY_AURA,
                AuraEngine.SPELL_AURA_MOD_DAMAGE_DONE, 0, 0, -4, -4, 0f, 1, -1);
        SpellEngine.SpellInfo half = new SpellEngine.SpellInfo(9036, SpellEngine.EFFECT_APPLY_AURA,
                AuraEngine.SPELL_AURA_MOD_DAMAGE_PERCENT_DONE, 0, 0, -50, -50, 0f, 1, -1);
        eng.apply(player, player, flat);
        assertEquals(min - 4, player.getFloat(UpdateFields.UNIT_FIELD_MINDAMAGE), 0.01f);
        eng.apply(player, player, half);
        assertEquals((min - 4) / 2, player.getFloat(UpdateFields.UNIT_FIELD_MINDAMAGE), 0.01f);
        AuraRemoval.unapply(eng, player, 9035);
        AuraRemoval.unapply(eng, player, 9036);
        assertEquals(min, player.getFloat(UpdateFields.UNIT_FIELD_MINDAMAGE), 0.01f);
    }

    /** New gear while a spell damage buff runs: the buff stays on the sheet. */
    @Test
    void gearRefreshShouldKeepTheSpellDamageBuff() {
        SpellEngine eng = new SpellEngine();
        Player player = new Player();
        eng.apply(player, player, FLAT_MAGIC);
        player.updateSpellDamageBonusDone(10, 10, 10, 10, 10, 10);
        assertEquals(45, player.getInt(UpdateFields.PLAYER_FIELD_MOD_DAMAGE_DONE_POS + 2));
        AuraRemoval.unapply(eng, player, FLAT_MAGIC.id());
        assertEquals(10, player.getInt(UpdateFields.PLAYER_FIELD_MOD_DAMAGE_DONE_POS + 2));
    }

    /** A debuff that ends on a corpse still gives its modifier back. */
    @Test
    void unapplyOnACorpseShouldRestoreDamageTaken() {
        SpellEngine eng = new SpellEngine();
        Player player = new Player();
        player.setInt(UpdateFields.UNIT_FIELD_MAXHEALTH, 100);
        player.setHealth(100);
        SpellEngine.SpellInfo curse = new SpellEngine.SpellInfo(9037, SpellEngine.EFFECT_APPLY_AURA,
                AuraEngine.SPELL_AURA_MOD_DAMAGE_TAKEN, 0, 0, 10, 10, 0f, 1, -1);
        int taken = player.damageTakenBonus(1);
        eng.apply(player, player, curse);
        assertEquals(taken + 10, player.damageTakenBonus(1));
        player.setHealth(0);
        AuraRemoval.unapply(eng, player, 9037);
        assertEquals(taken, player.damageTakenBonus(1));
    }
}
