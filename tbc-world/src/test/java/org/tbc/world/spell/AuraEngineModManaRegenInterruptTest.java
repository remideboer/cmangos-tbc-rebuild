package org.tbc.world.spell;

import org.tbc.world.content.ObjectMgr;
import org.tbc.world.entity.Player;
import org.tbc.world.net.wow8606.UpdateFields;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * TP-SL26-257 — SPELL_AURA_MOD_MANA_REGEN_INTERRUPT (134).
 * CMaNGOS HandleAuraModRegenInterrupt → Player::UpdateManaRegen:
 * PLAYER_FIELD_MOD_MANA_REGEN_INTERRUPT = spiritRegen * amount/100 (capped 100).
 */
class AuraEngineModManaRegenInterruptTest {
    /** Meditation-shaped 50% casting regen. */
    private static final SpellEngine.SpellInfo INTERRUPT_50 = new SpellEngine.SpellInfo(
            999271, SpellEngine.EFFECT_APPLY_AURA,
            AuraEngine.SPELL_AURA_MOD_MANA_REGEN_INTERRUPT, 0, 0, 50, 50, 0f);

    private static Player mage() {
        ObjectMgr mgr = new ObjectMgr();
        mgr.load(null, null);
        Player p = new Player();
        p.race = 1;
        p.clazz = 8;
        p.level = 1;
        p.initStatsForLevel(mgr.levelStats);
        p.applyCreateFields();
        return p;
    }

    @Test
    void applyAuraWhenModManaRegenInterruptShouldRaiseInterruptField() {
        SpellEngine eng = new SpellEngine();
        assertTrue(eng.auras().knownAura(AuraEngine.SPELL_AURA_MOD_MANA_REGEN_INTERRUPT));
        Player player = mage();
        float spiritRegen = player.getFloat(UpdateFields.PLAYER_FIELD_MOD_MANA_REGEN);
        eng.apply(player, player, INTERRUPT_50);
        assertTrue(player.hasAura(999271));
        assertEquals(50, player.manaRegenInterruptBonus());
        assertEquals(spiritRegen * 0.5f, player.getFloat(UpdateFields.PLAYER_FIELD_MOD_MANA_REGEN_INTERRUPT), 0.001f);
    }

    @Test
    void unapplyWhenModManaRegenInterruptShouldClearInterruptField() {
        SpellEngine eng = new SpellEngine();
        Player player = mage();
        eng.apply(player, player, INTERRUPT_50);
        eng.auras().unapply(player, INTERRUPT_50);
        assertEquals(0, player.manaRegenInterruptBonus());
        assertEquals(0f, player.getFloat(UpdateFields.PLAYER_FIELD_MOD_MANA_REGEN_INTERRUPT), 0.001f);
    }

    @Test
    void applyWhenDeadOrZeroOrOverCapShouldClampOrNoOp() {
        SpellEngine eng = new SpellEngine();
        Player dead = mage();
        dead.setHealth(0);
        eng.apply(dead, dead, INTERRUPT_50);
        assertEquals(0, dead.manaRegenInterruptBonus());

        Player player = mage();
        eng.apply(player, player, new SpellEngine.SpellInfo(
                999272, SpellEngine.EFFECT_APPLY_AURA, AuraEngine.SPELL_AURA_MOD_MANA_REGEN_INTERRUPT,
                0, 0, 0, 0, 0f));
        assertEquals(0, player.manaRegenInterruptBonus());

        eng.apply(player, player, new SpellEngine.SpellInfo(
                999273, SpellEngine.EFFECT_APPLY_AURA, AuraEngine.SPELL_AURA_MOD_MANA_REGEN_INTERRUPT,
                0, 0, 150, 150, 0f));
        float spiritRegen = player.getFloat(UpdateFields.PLAYER_FIELD_MOD_MANA_REGEN);
        assertEquals(150, player.manaRegenInterruptBonus());
        assertEquals(spiritRegen, player.getFloat(UpdateFields.PLAYER_FIELD_MOD_MANA_REGEN_INTERRUPT), 0.001f);
        new AuraEngine().apply(null, INTERRUPT_50);
        new AuraEngine().unapply(null, INTERRUPT_50);
    }
}
