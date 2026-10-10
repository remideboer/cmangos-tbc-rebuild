package org.tbc.world.spell;

import org.tbc.world.entity.Player;
import org.tbc.world.net.wow8606.UpdateFields;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * TP-SL26-281 — SPELL_AURA_MOD_SPELL_DAMAGE_OF_STAT_PERCENT (174).
 * CMaNGOS HandleModSpellDamagePercentFromStat → SpellBaseDamageBonusDone.
 */
class AuraEngineModSpellDamageOfStatPercentTest {
    private static final int SCHOOL_MASK_FIRE = 4;
    private static final int STAT_INTELLECT = 3;

    private static final SpellEngine.SpellInfo DMG_OF_STAT = new SpellEngine.SpellInfo(
            999174, SpellEngine.EFFECT_APPLY_AURA,
            AuraEngine.SPELL_AURA_MOD_SPELL_DAMAGE_OF_STAT_PERCENT, 0, 0, 20, 20, 0f, SCHOOL_MASK_FIRE)
            .withMiscB(STAT_INTELLECT);

    @Test
    void applyAuraWhenSpellDamageOfStatPercentShouldRaiseSpellBaseDamageBonusDone() {
        SpellEngine eng = new SpellEngine();
        assertTrue(eng.auras().knownAura(AuraEngine.SPELL_AURA_MOD_SPELL_DAMAGE_OF_STAT_PERCENT));
        Player player = new Player();
        player.setHealth(100);
        player.setInt(UpdateFields.UNIT_FIELD_STAT3, 100);
        eng.apply(player, player, DMG_OF_STAT);
        assertTrue(player.hasAura(999174));
        assertEquals(20, player.spellBaseDamageBonusDone(SCHOOL_MASK_FIRE));
        assertEquals(0, player.spellBaseDamageBonusDone(2));
    }

    @Test
    void unapplyWhenSpellDamageOfStatPercentShouldClearBonus() {
        SpellEngine eng = new SpellEngine();
        Player player = new Player();
        player.setHealth(100);
        player.setInt(UpdateFields.UNIT_FIELD_STAT3, 100);
        eng.apply(player, player, DMG_OF_STAT);
        eng.auras().unapply(player, DMG_OF_STAT);
        assertEquals(0, player.spellBaseDamageBonusDone(SCHOOL_MASK_FIRE));
    }

    @Test
    void applyWhenDeadOrZeroOrMaskOrStatInvalidShouldNoOp() {
        SpellEngine eng = new SpellEngine();
        Player dead = new Player();
        dead.setHealth(0);
        dead.setInt(UpdateFields.UNIT_FIELD_STAT3, 100);
        eng.apply(dead, dead, DMG_OF_STAT);
        assertEquals(0, dead.spellBaseDamageBonusDone(SCHOOL_MASK_FIRE));

        Player player = new Player();
        player.setHealth(100);
        player.setInt(UpdateFields.UNIT_FIELD_STAT3, 100);
        eng.apply(player, player, new SpellEngine.SpellInfo(
                999175, SpellEngine.EFFECT_APPLY_AURA, AuraEngine.SPELL_AURA_MOD_SPELL_DAMAGE_OF_STAT_PERCENT,
                0, 0, 0, 0, 0f, SCHOOL_MASK_FIRE).withMiscB(STAT_INTELLECT));
        eng.apply(player, player, new SpellEngine.SpellInfo(
                999176, SpellEngine.EFFECT_APPLY_AURA, AuraEngine.SPELL_AURA_MOD_SPELL_DAMAGE_OF_STAT_PERCENT,
                0, 0, 20, 20, 0f, 0).withMiscB(STAT_INTELLECT));
        eng.apply(player, player, new SpellEngine.SpellInfo(
                999177, SpellEngine.EFFECT_APPLY_AURA, AuraEngine.SPELL_AURA_MOD_SPELL_DAMAGE_OF_STAT_PERCENT,
                0, 0, 20, 20, 0f, SCHOOL_MASK_FIRE));
        assertEquals(0, player.spellBaseDamageBonusDone(SCHOOL_MASK_FIRE));
        new AuraEngine().apply(null, DMG_OF_STAT);
        new AuraEngine().unapply(null, DMG_OF_STAT);
    }
}
