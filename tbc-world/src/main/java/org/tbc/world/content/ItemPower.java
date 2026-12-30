package org.tbc.world.content;

import org.tbc.world.entity.GearPower;
import org.tbc.world.entity.Item;
import org.tbc.world.entity.Player;
import org.tbc.world.spell.SpellEngine;

/**
 * What one item gives by itself, to compare it with another before somebody puts it on.
 *
 * <p>Changes when: {@link EquippedItemBonuses}, which adds it up, tells more about an item.
 *
 * @param gear   stats, armor, ratings and what the "Equip:" lines give
 * @param health health of an enchant, apart from stamina
 */
public record ItemPower(GearPower gear, int health) {

    /** {@code it} must have a template. */
    public static ItemPower of(ObjectMgr items, SpellEngine spells, Player wearer, Item it) {
        EquippedItemBonuses sums = new EquippedItemBonuses(items.items);
        sums.spells = spells;
        return sums.ofOne(wearer, it);
    }
}
