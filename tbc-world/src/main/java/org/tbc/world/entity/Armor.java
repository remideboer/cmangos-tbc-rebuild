package org.tbc.world.entity;

import org.tbc.world.net.wow8606.UpdateFields;

/**
 * The armor of a character: from its items, from agility and from buffs.
 *
 * <p>Changes when: something else counts for armor.
 */
public final class Armor {
    private final Player player;
    private int armorOfAgility;
    private int armorOfItems;
    private float itemArmorFactor = 1f;

    Armor(Player player) {
        this.player = player;
    }

    private int agilityArmor() {
        return Math.max(0, player.getInt(UpdateFields.UNIT_FIELD_STAT1)) * 2;
    }

    /** The armor that a level gives, before any gear counts. */
    void withoutItems() {
        armorOfAgility = agilityArmor();
        player.base(UpdateFields.UNIT_FIELD_RESISTANCES, armorOfAgility);
    }

    void ofItems(int armor) {
        armorOfAgility = agilityArmor();
        armorOfItems = armor;
        updateArmor();
    }

    /** Player::UpdateArmor after a buff or a curse on agility. True when the armor changed. */
    public boolean refreshArmor() {
        int now = agilityArmor();
        if (player.pools.createHealth == 0 || now == armorOfAgility) {
            return false;
        }
        armorOfAgility = now;
        updateArmor();
        return true;
    }

    /** UNIT_MOD_ARMOR BASE_PCT: Toughness and the hide of a bear multiply the armor of items, not of agility. */
    public void modifyItemArmorPercent(int amount, boolean apply) {
        float factor = (100f + amount) / 100f;
        itemArmorFactor *= apply ? factor : 1f / factor;
        updateArmor();
    }

    private void updateArmor() {
        player.base(UpdateFields.UNIT_FIELD_RESISTANCES, armorOfAgility + Math.round(armorOfItems * itemArmorFactor));
    }
}
