package org.tbc.world.entity;

/**
 * The wear of what a character carries: how much a blow or a death costs, and that a broken item is no use.
 *
 * <p>Changes when: gear wears out in another way.
 */
public final class Durability {
    private final Player player;

    Durability(Player player) {
        this.player = player;
    }

    /** The worn item, unless it is broken: then the slot counts as empty. */
    public Item usable(int equipmentSlot) {
        Item item = player.itemAt(0, equipmentSlot);
        return item == null || item.broken() ? null : item;
    }

    /** CMaNGOS Player::DurabilityPointsLoss — floor 0. */
    public void durabilityPointsLoss(Item item, int points) {
        if (item == null || points <= 0) {
            return;
        }
        boolean whole = !item.broken();
        item.durability = Math.max(0, item.durability - points);
        player.gearStale |= whole && item.broken();
    }

    /** CMaNGOS Player::DurabilityLoss — percent of max durability, at least 1. */
    public void durabilityLoss(Item item, double percent) {
        if (item == null || item.maxDurability <= 0 || percent <= 0) {
            return;
        }
        int loss = (int) (item.maxDurability * percent);
        if (loss < 1) {
            loss = 1;
        }
        durabilityPointsLoss(item, loss);
    }

    /**
     * CMaNGOS Player::DurabilityLossAll. Equipped always; backpack (and bags) when inventory.
     */
    public void durabilityLossAll(double percent, boolean inventory) {
        for (int s = 0; s < Player.EQUIPMENT_SLOT_END; s++) {
            Item it = player.itemAt(0, s);
            if (it != null) {
                durabilityLoss(it, percent);
            }
        }
        if (!inventory) {
            return;
        }
        for (int s = Player.INVENTORY_SLOT_ITEM_START; s < Player.INVENTORY_SLOT_ITEM_END; s++) {
            Item it = player.itemAt(0, s);
            if (it != null) {
                durabilityLoss(it, percent);
            }
        }
    }

    /**
     * CMaNGOS DurabilityPointsLossAll. Equipped always; backpack (and bags) when inventory.
     */
    public void durabilityPointsLossAll(int points, boolean inventory) {
        for (int s = 0; s < Player.EQUIPMENT_SLOT_END; s++) {
            Item it = player.itemAt(0, s);
            if (it != null) {
                durabilityPointsLoss(it, points);
            }
        }
        if (!inventory) {
            return;
        }
        for (int s = Player.INVENTORY_SLOT_ITEM_START; s < Player.INVENTORY_SLOT_ITEM_END; s++) {
            Item it = player.itemAt(0, s);
            if (it != null) {
                durabilityPointsLoss(it, points);
            }
        }
    }
}
