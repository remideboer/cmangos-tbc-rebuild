package org.tbc.world.entity;

import org.tbc.world.net.wow8606.UpdateFields;

/**
 * How the gear of a character looks to others: which item shows in which place, and what it holds in its hands.
 *
 * <p>Changes when: gear has to show in another way. What gear is worth is in {@link GearPower}.
 */
public final class Outfit {
    public static final int MAX_VISIBLE_ITEM_OFFSET = 16;
    private final Player player;

    Outfit(Player player) {
        this.player = player;
    }

    public void applyEquippedVisuals() {
        for (int slot = 0; slot < Player.EQUIPMENT_SLOT_END; slot++) {
            setVisibleItemSlot(slot, null);
        }
        for (Item it : player.items.values()) {
            if (it.bag != 0 || it.slot < 0) {
                continue;
            }
            player.setGuid(UpdateFields.PLAYER_FIELD_INV_SLOT_HEAD + it.slot * 2,
                    Guid.HIGH_ITEM | (Guid.low(it.guid) & 0xFFFFFFFFL));
            if (it.slot < Player.EQUIPMENT_SLOT_END) {
                setVisibleItemSlot(it.slot, it);
            }
        }
        refreshSheath();
    }

    /**
     * CMaNGOS Player::SetVisibleItemSlot — paper-doll / 3D model entry for an equipment slot.
     * Clears creator, enchantment columns, and properties (stale values corrupt client gear draw).
     * Pass {@code null} to clear (unequip).
     */
    public void setVisibleItemSlot(int slot, Item item) {
        if (slot < 0 || slot >= Player.EQUIPMENT_SLOT_END) {
            return;
        }
        int creator = UpdateFields.PLAYER_VISIBLE_ITEM_1_CREATOR + slot * MAX_VISIBLE_ITEM_OFFSET;
        player.setGuid(creator, 0);
        int base = UpdateFields.PLAYER_VISIBLE_ITEM_1_0 + slot * MAX_VISIBLE_ITEM_OFFSET;
        // VisibleBase+0 = entry; +1..+11 = inspected enchantments (CMaNGOS zeros all).
        for (int i = 0; i < 12; i++) {
            player.setInt(base + i, 0);
        }
        if (item != null) {
            player.setInt(base, item.entry);
            player.setInt(base + 1, item.enchant);
            player.setInt(base + 2, item.tempEnchant);
            for (int i = Item.FIRST_SOCKET; i < Item.ENCHANT_SLOTS; i++) {
                player.setInt(base + 1 + i, item.enchantIn(i));
            }
        }
        int props = UpdateFields.PLAYER_VISIBLE_ITEM_1_PROPERTIES + slot * MAX_VISIBLE_ITEM_OFFSET;
        // The id is the low half of its field: a suffix is negative and would fill the other half.
        player.setInt(props, item == null ? 0 : item.randomProperty & 0xFFFF);
        player.setInt(props + 1, item == null ? 0 : item.propertySeed);
    }

    /**
     * UNIT_FIELD_BYTES_2 sheath byte after equip change.
     * Do not auto-draw (SHEATH_STATE_MELEE): CMaNGOS leaves UNARMED until CMSG_SETSHEATHED.
     * Clear to UNARMED when no weapon slots are equipped.
     */
    public void refreshSheath() {
        int sheath = player.getInt(UpdateFields.UNIT_FIELD_BYTES_2) & 0xFF;
        if (player.itemAt(0, Player.EQUIPMENT_SLOT_MAINHAND) == null
                && player.itemAt(0, Player.EQUIPMENT_SLOT_OFFHAND) == null
                && player.itemAt(0, Player.EQUIPMENT_SLOT_RANGED) == null) {
            sheath = 0;
        }
        int shapeshift = player.shapeshiftForm();
        player.setInt(UpdateFields.UNIT_FIELD_BYTES_2,
                sheath | (Player.PLAYER_CONTROLLED_DEBUFF_LIMIT << 8) | (shapeshift << 24));
    }

    public static int visibleItemEntryField(int slot) {
        return UpdateFields.PLAYER_VISIBLE_ITEM_1_0 + slot * MAX_VISIBLE_ITEM_OFFSET;
    }
}
