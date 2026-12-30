package org.tbc.world.spell;

import org.tbc.world.entity.Player;
import org.tbc.world.entity.Unit;
import org.tbc.world.net.wow8606.UpdateFields;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Player::_LoadAuras — warrior without SPELL_AURA_MOD_SHAPESHIFT casts 2457.
 * TP-SL04-020 domain unit for {@link Forms#startInBattleStance}.
 */
class SpellEngineBattleStanceTest {
    @Test
    void applyDefaultWarriorStanceWhenNullShouldNoOp() {
        Forms.startInBattleStance(new SpellEngine(), null);
    }

    @Test
    void applyDefaultWarriorStanceWhenNotWarriorShouldLeaveFormNone() {
        Player mage = new Player();
        mage.clazz = 8;
        Forms.startInBattleStance(new SpellEngine(), mage);
        assertEquals(Unit.FORM_NONE, mage.shapeshiftForm());
        assertFalse(mage.spells.contains(SpellEngine.SPELL_BATTLE_STANCE));
    }

    @Test
    void applyDefaultWarriorStanceWhenClasslessKnowsBattleStanceShouldSetForm() {
        Player hero = new Player();
        hero.clazz = Player.CLASS_CLASSLESS;
        hero.level = 1;
        hero.spells.add(SpellEngine.SPELL_BATTLE_STANCE);
        Forms.startInBattleStance(new SpellEngine(), hero);
        assertEquals(Unit.FORM_BATTLESTANCE, hero.shapeshiftForm());
        assertEquals(1, hero.spells.stream().filter(id -> id == SpellEngine.SPELL_BATTLE_STANCE).count());
    }

    @Test
    void applyDefaultWarriorStanceWhenAlreadyShapeshiftedShouldKeepForm() {
        Player p = new Player();
        p.clazz = SpellEngine.CLASS_WARRIOR;
        p.setShapeshiftForm(0x12);
        Forms.startInBattleStance(new SpellEngine(), p);
        assertEquals(0x12, p.shapeshiftForm());
        assertFalse(p.spells.contains(SpellEngine.SPELL_BATTLE_STANCE));
    }

    @Test
    void applyDefaultWarriorStanceWhenWarriorMissingSpellShouldLearnAndSetForm() {
        Player p = new Player();
        p.clazz = SpellEngine.CLASS_WARRIOR;
        p.level = 1;
        Forms.startInBattleStance(new SpellEngine(), p);
        assertTrue(p.spells.contains(SpellEngine.SPELL_BATTLE_STANCE));
        assertEquals(Unit.FORM_BATTLESTANCE, p.shapeshiftForm());
        assertEquals(SpellEngine.SPELL_BATTLE_STANCE, p.getInt(UpdateFields.UNIT_FIELD_AURA));
    }

    @Test
    void applyDefaultWarriorStanceWhenWarriorKnowsSpellShouldSetForm() {
        Player p = new Player();
        p.clazz = SpellEngine.CLASS_WARRIOR;
        p.spells.add(SpellEngine.SPELL_BATTLE_STANCE);
        Forms.startInBattleStance(new SpellEngine(), p);
        assertEquals(1, p.spells.stream().filter(id -> id == SpellEngine.SPELL_BATTLE_STANCE).count());
        assertEquals(Unit.FORM_BATTLESTANCE, p.shapeshiftForm());
    }
}
