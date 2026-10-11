package org.tbc.world.spell;

import org.tbc.world.entity.Item;
import org.tbc.world.entity.Player;
import org.tbc.world.net.wow8606.UpdateFields;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * TP-SL26-339 — SPELL_AURA_MOD_EXPERTISE with EquippedItemClass ≠ −1.
 * CMaNGOS UpdateExpertise: amount only when GetWeaponForAttack fits IsFitToSpellRequirements.
 */
class AuraEngineWeaponExpertiseTest {
    /** Weapon class 2, any subclass (miscB 0). */
    private static final SpellEngine.SpellInfo WEAPON_EXP_5 = new SpellEngine.SpellInfo(
            999339, SpellEngine.EFFECT_APPLY_AURA, AuraEngine.SPELL_AURA_MOD_EXPERTISE,
            0, 0, 5, 5, 0f, 0, Player.ITEM_CLASS_WEAPON);

    @Test
    void applyWhenWeaponExpertiseWithMatchingMainhandShouldRaiseExpertise() {
        SpellEngine eng = new SpellEngine();
        Player player = new Player();
        equipMainhand(player, Player.ITEM_CLASS_WEAPON, 0);
        eng.apply(player, player, WEAPON_EXP_5);
        assertTrue(player.hasAura(999339));
        assertEquals(5, player.getInt(UpdateFields.PLAYER_EXPERTISE));
        assertEquals(0, player.getInt(UpdateFields.PLAYER_OFFHAND_EXPERTISE));
    }

    @Test
    void applyWhenWeaponExpertiseWithoutWeaponShouldLeaveFieldsZero() {
        SpellEngine eng = new SpellEngine();
        Player player = new Player();
        eng.apply(player, player, WEAPON_EXP_5);
        assertEquals(0, player.getInt(UpdateFields.PLAYER_EXPERTISE));
        assertEquals(0, player.getInt(UpdateFields.PLAYER_OFFHAND_EXPERTISE));
    }

    @Test
    void applyWhenWeaponExpertiseWithArmorEquippedShouldLeaveFieldsZero() {
        SpellEngine eng = new SpellEngine();
        Player player = new Player();
        equipMainhand(player, Player.ITEM_CLASS_ARMOR, 0);
        eng.apply(player, player, WEAPON_EXP_5);
        assertEquals(0, player.getInt(UpdateFields.PLAYER_EXPERTISE));
    }

    @Test
    void updateExpertiseWhenEquipAfterAuraShouldRaiseThenUnequipClears() {
        SpellEngine eng = new SpellEngine();
        Player player = new Player();
        eng.apply(player, player, WEAPON_EXP_5);
        assertEquals(0, player.getInt(UpdateFields.PLAYER_EXPERTISE));
        Item sword = equipMainhand(player, Player.ITEM_CLASS_WEAPON, 7); // sword subclass
        player.updateExpertise();
        assertEquals(5, player.getInt(UpdateFields.PLAYER_EXPERTISE));
        player.items.remove((int) sword.guid);
        player.updateExpertise();
        assertEquals(0, player.getInt(UpdateFields.PLAYER_EXPERTISE));
    }

    @Test
    void applyWhenSubclassMaskMismatchShouldNotApply() {
        SpellEngine eng = new SpellEngine();
        Player player = new Player();
        equipMainhand(player, Player.ITEM_CLASS_WEAPON, 0); // axe
        SpellEngine.SpellInfo swordsOnly = WEAPON_EXP_5.withMiscB(1 << 7); // swords
        eng.apply(player, player, swordsOnly);
        assertEquals(0, player.getInt(UpdateFields.PLAYER_EXPERTISE));
    }

    @Test
    void applyWhenOffhandWeaponFitsShouldRaiseOffhandOnly() {
        SpellEngine eng = new SpellEngine();
        Player player = new Player();
        Item oh = new Item(2, 26);
        oh.bag = 0;
        oh.slot = Player.EQUIPMENT_SLOT_OFFHAND;
        oh.itemClass = Player.ITEM_CLASS_WEAPON;
        oh.subClass = 0;
        player.items.put(2, oh);
        eng.apply(player, player, WEAPON_EXP_5);
        assertEquals(0, player.getInt(UpdateFields.PLAYER_EXPERTISE));
        assertEquals(5, player.getInt(UpdateFields.PLAYER_OFFHAND_EXPERTISE));
    }

    private static Item equipMainhand(Player player, int itemClass, int subClass) {
        Item it = new Item(1, 25);
        it.bag = 0;
        it.slot = Player.EQUIPMENT_SLOT_MAINHAND;
        it.itemClass = itemClass;
        it.subClass = subClass;
        player.items.put(1, it);
        return it;
    }
}
