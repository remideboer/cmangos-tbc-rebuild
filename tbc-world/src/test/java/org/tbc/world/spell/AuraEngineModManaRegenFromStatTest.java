package org.tbc.world.spell;

import org.tbc.world.content.ObjectMgr;
import org.tbc.world.entity.Player;
import org.tbc.world.net.wow8606.UpdateFields;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * TP-SL26-319 — SPELL_AURA_MOD_MANA_REGEN_FROM_STAT (219).
 * CMaNGOS HandleModManaRegen → Player::UpdateManaRegen:
 * power_regen_mp5 += GetStat(misc) * amount / 500.
 */
class AuraEngineModManaRegenFromStatTest {
    private static final int STAT_INTELLECT = 3;
    /** +30% of intellect / 500 as mana per second (misc = STAT_INTELLECT). */
    private static final SpellEngine.SpellInfo FROM_INT = new SpellEngine.SpellInfo(
            999319, SpellEngine.EFFECT_APPLY_AURA,
            AuraEngine.SPELL_AURA_MOD_MANA_REGEN_FROM_STAT, 0, 0, 30, 30, 0f, STAT_INTELLECT);

    private static Player mage() {
        ObjectMgr mgr = new ObjectMgr();
        mgr.load(null, null);
        Player p = new Player();
        p.race = 1;
        p.clazz = 8;
        p.level = 1;
        p.initStatsForLevel(mgr.levelStats);
        p.applyCreateFields();
        p.setHealth(100);
        return p;
    }

    @Test
    void applyAuraWhenModManaRegenFromStatShouldRaiseManaRegenField() {
        SpellEngine eng = new SpellEngine();
        assertTrue(eng.auras().knownAura(AuraEngine.SPELL_AURA_MOD_MANA_REGEN_FROM_STAT));
        Player player = mage();
        float before = player.getFloat(UpdateFields.PLAYER_FIELD_MOD_MANA_REGEN);
        int intellect = player.getInt(UpdateFields.UNIT_FIELD_STAT0 + STAT_INTELLECT);
        eng.apply(player, player, FROM_INT);
        assertTrue(player.hasAura(999319));
        float expectedBonus = intellect * 30 / 500.0f;
        assertEquals(expectedBonus, player.manaRegenFromStatPerSecond(), 0.001f);
        assertEquals(before + expectedBonus, player.getFloat(UpdateFields.PLAYER_FIELD_MOD_MANA_REGEN), 0.001f);
    }

    @Test
    void unapplyWhenModManaRegenFromStatShouldRestoreManaRegenField() {
        SpellEngine eng = new SpellEngine();
        Player player = mage();
        float before = player.getFloat(UpdateFields.PLAYER_FIELD_MOD_MANA_REGEN);
        eng.apply(player, player, FROM_INT);
        eng.auras().unapply(player, FROM_INT);
        assertEquals(0f, player.manaRegenFromStatPerSecond(), 0.001f);
        assertEquals(before, player.getFloat(UpdateFields.PLAYER_FIELD_MOD_MANA_REGEN), 0.001f);
    }

    @Test
    void applyWhenDeadZeroOrBadMiscShouldNoOp() {
        SpellEngine eng = new SpellEngine();
        Player dead = mage();
        dead.setHealth(0);
        float deadBefore = dead.getFloat(UpdateFields.PLAYER_FIELD_MOD_MANA_REGEN);
        eng.apply(dead, dead, FROM_INT);
        assertEquals(deadBefore, dead.getFloat(UpdateFields.PLAYER_FIELD_MOD_MANA_REGEN), 0.001f);

        Player player = mage();
        float before = player.getFloat(UpdateFields.PLAYER_FIELD_MOD_MANA_REGEN);
        eng.apply(player, player, new SpellEngine.SpellInfo(
                999320, SpellEngine.EFFECT_APPLY_AURA, AuraEngine.SPELL_AURA_MOD_MANA_REGEN_FROM_STAT,
                0, 0, 0, 0, 0f, STAT_INTELLECT));
        assertEquals(before, player.getFloat(UpdateFields.PLAYER_FIELD_MOD_MANA_REGEN), 0.001f);

        eng.apply(player, player, new SpellEngine.SpellInfo(
                999321, SpellEngine.EFFECT_APPLY_AURA, AuraEngine.SPELL_AURA_MOD_MANA_REGEN_FROM_STAT,
                0, 0, 30, 30, 0f, 5));
        assertEquals(before, player.getFloat(UpdateFields.PLAYER_FIELD_MOD_MANA_REGEN), 0.001f);

        new AuraEngine().apply(null, FROM_INT);
        new AuraEngine().unapply(null, FROM_INT);
        new AuraEngine().apply(new org.tbc.world.entity.Creature(), FROM_INT);
    }
}
