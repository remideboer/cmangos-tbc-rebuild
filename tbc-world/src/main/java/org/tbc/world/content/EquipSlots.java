package org.tbc.world.content;

import org.tbc.world.entity.Player;

/** Where an item can be worn. CMaNGOS Player::ViableEquipSlots. */
public final class EquipSlots {
    private static final int WEAPON = 13;
    private static final int OFF_HAND = 16;

    private EquipSlots() {}

    /** InventoryType → equipment or bag slots, without what Dual Wield adds. */
    public static int[] of(int inventoryType) {
        return switch (inventoryType) {
            case 1 -> new int[]{0};
            case 2 -> new int[]{1};
            case 3 -> new int[]{2};
            case 4 -> new int[]{3};
            case 5, 20 -> new int[]{4};
            case 6 -> new int[]{5};
            case 7 -> new int[]{6};
            case 8 -> new int[]{7};
            case 9 -> new int[]{8};
            case 10 -> new int[]{9};
            case 11 -> new int[]{10, 11};
            case 12 -> new int[]{12, 13};
            case WEAPON, 17, 21 -> new int[]{15};
            case 14, 22, 23 -> new int[]{OFF_HAND};
            case 15, 25, 26, 28 -> new int[]{17};
            case 16 -> new int[]{14};
            case 18 -> new int[]{19, 20, 21, 22};
            case 19 -> new int[]{18};
            default -> new int[0];
        };
    }

    /** A one-handed weapon goes in the off hand of whoever has Dual Wield. */
    public static boolean fits(Player p, int inventoryType, int slot) {
        if (inventoryType == WEAPON && slot == OFF_HAND) {
            return p.canDualWield();
        }
        for (int each : of(inventoryType)) {
            if (each == slot) {
                return true;
            }
        }
        return false;
    }
}
