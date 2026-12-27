package org.tbc.world.persist;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.Statement;
import java.util.Arrays;
import java.util.stream.Collectors;
import org.tbc.world.entity.Guid;
import org.tbc.world.entity.Item;
import org.tbc.world.entity.Player;

/** character_inventory and item_instance rows (CMaNGOS Player::_SaveInventory / _LoadInventory), with the legacy data-blob fallback. Split out of CharacterStore; CharacterStore.save/load stay the public surface. */
final class InventoryPersist {

    private static final int ENCHANT_SLOTS = Item.ENCHANT_SLOTS;
    private static final int ENCHANT_FIELDS = Item.ENCHANT_FIELDS;
    /** Place of the temporary enchant, slot 1. */
    private static final int TEMP_ENCHANT = ENCHANT_FIELDS;

    private InventoryPersist() {
    }

    static void load(Connection c, Player p) throws Exception {
        try {
            loadInventoryJoin(c, p, true);
        } catch (Exception e) {
            loadInventoryJoin(c, p, false);
        }
    }

    static void loadInventoryJoin(Connection c, Player p, boolean itemEntry) throws Exception {
        String sql = itemEntry
                ? "SELECT ci.bag, ci.slot, ci.item, ci.item_template, ii.count, ii.charges, ii.flags, ii.enchantments, ii.randomPropertyId, ii.durability FROM character_inventory ci JOIN item_instance ii ON ci.item = ii.guid WHERE ci.guid = ? ORDER BY ci.bag, ci.slot"
                : "SELECT ci.bag, ci.slot, ci.item, ci.item_template, ii.data FROM character_inventory ci JOIN item_instance ii ON ci.item = ii.guid WHERE ci.guid = ? ORDER BY ci.bag, ci.slot";
        PreparedStatement ps = c.prepareStatement(sql);
        ps.setInt(1, Guid.low(p.guid));
        ResultSet rs = ps.executeQuery();
        while (rs.next()) {
            int itemGuid = rs.getInt("item");
            int entry = rs.getInt("item_template");
            Item it = new Item(itemGuid, entry);
            it.bag = rs.getInt("bag");
            it.slot = rs.getInt("slot");
            it.ownerGuid = Guid.low(p.guid);
            if (itemEntry) {
                it.count = Math.max(1, rs.getInt("count"));
                readCharges(rs.getString("charges"), it.charges);
                it.soulbound = (rs.getInt("flags") & 1) != 0;
                readEnchants(rs.getString("enchantments"), it, System.currentTimeMillis());
                it.randomProperty = rs.getInt("randomPropertyId");
                it.durability = rs.getInt("durability");
            } else {
                String data = rs.getString("data");
                parseItemData(it, data);
            }
            p.items.put(itemGuid, it);
        }
    }

    /** item_instance.enchantments: id, milliseconds left and charges for each of the eleven enchantment slots. */
    static String enchants(Item it, long nowMs) {
        int[] slots = new int[ENCHANT_SLOTS * ENCHANT_FIELDS];
        for (int i = 0; i < ENCHANT_SLOTS; i++) {
            slots[i * ENCHANT_FIELDS] = it.enchantIn(i);
        }
        long left = it.tempEnchantUntilMs == 0 ? 0 : it.tempEnchantUntilMs - nowMs;
        if (it.tempEnchantUntilMs == 0 || left > 0) {
            slots[TEMP_ENCHANT] = it.tempEnchant;
            slots[TEMP_ENCHANT + 1] = (int) left;
        }
        return Arrays.stream(slots).mapToObj(String::valueOf).collect(Collectors.joining(" "));
    }

    static void readEnchants(String stored, Item it, long nowMs) {
        int[] slots = new int[ENCHANT_SLOTS * ENCHANT_FIELDS];
        readNumbers(stored, slots);
        it.enchant = slots[0];
        for (int i = 0; i < it.gems.length; i++) {
            it.gems[i] = slots[(Item.FIRST_SOCKET + i) * ENCHANT_FIELDS];
        }
        it.socketBonus = slots[(Item.FIRST_SOCKET + it.gems.length) * ENCHANT_FIELDS];
        it.tempEnchant = slots[TEMP_ENCHANT];
        it.tempEnchantMs = slots[TEMP_ENCHANT + 1];
        it.tempEnchantUntilMs = it.tempEnchantMs == 0 ? 0 : nowMs + it.tempEnchantMs;
    }

    /** item_instance.charges: five numbers, one per item spell. */
    static void readCharges(String stored, int[] charges) {
        readNumbers(stored, charges);
    }

    private static void readNumbers(String stored, int[] into) {
        if (stored == null || stored.isBlank()) {
            return;
        }
        String[] parts = stored.trim().split(" +");
        for (int i = 0; i < into.length && i < parts.length; i++) {
            try {
                into[i] = Integer.parseInt(parts[i]);
            } catch (NumberFormatException e) {
                into[i] = 0;
            }
        }
    }

    static void parseItemData(Item it, String data) {
        if (data == null || data.isEmpty()) {
            return;
        }
        int colon = data.indexOf(':');
        if (colon <= 0) {
            return;
        }
        try {
            it.entry = Integer.parseInt(data.substring(0, colon));
            it.count = Math.max(1, Integer.parseInt(data.substring(colon + 1)));
        } catch (NumberFormatException ignored) {
        }
    }

    static void write(Connection c, Player p) throws Exception {
        PreparedStatement delInv = c.prepareStatement("DELETE FROM character_inventory WHERE guid = ?");
        delInv.setInt(1, Guid.low(p.guid));
        delInv.executeUpdate();
        PreparedStatement delInst = c.prepareStatement("DELETE FROM item_instance WHERE owner_guid = ?");
        delInst.setInt(1, Guid.low(p.guid));
        delInst.executeUpdate();
        takeOver(c, p);
        for (Item it : p.items.values()) {
            if (!writeItemInstance(c, Guid.low(p.guid), it)) {
                continue;
            }
            PreparedStatement inv = c.prepareStatement(
                    "INSERT INTO character_inventory (guid, bag, slot, item, item_template) VALUES (?,?,?,?,?)");
            inv.setInt(1, Guid.low(p.guid));
            inv.setInt(2, it.bag);
            inv.setInt(3, it.slot);
            inv.setInt(4, Guid.low(it.guid));
            inv.setInt(5, it.entry);
            inv.executeUpdate();
        }
    }

    /**
     * An item that came from someone else may still have a row with that owner. Whoever is saved last with the item
     * has it; without this the insert would fail on the key of that row, and the item would be gone.
     */
    private static void takeOver(Connection c, Player p) throws Exception {
        if (p.items.isEmpty()) {
            return;
        }
        String guids = p.items.values().stream().map(it -> String.valueOf(Guid.low(it.guid)))
                .collect(Collectors.joining(","));
        try (Statement st = c.createStatement()) {
            st.executeUpdate("DELETE FROM character_inventory WHERE item IN (" + guids + ")");
            st.executeUpdate("DELETE FROM item_instance WHERE guid IN (" + guids + ")");
        }
    }

    static boolean writeItemInstance(Connection c, int owner, Item it) {
        try (PreparedStatement ii = c.prepareStatement(
                "INSERT INTO item_instance (guid,owner_guid,itemEntry,creatorGuid,giftCreatorGuid,count,duration,charges,flags,enchantments,randomPropertyId,durability,itemTextId) VALUES (?,?,?,?,?,?,?,?,?,?,?,?,?)")) {
            int i = 1;
            ii.setInt(i++, Guid.low(it.guid));
            ii.setInt(i++, owner);
            ii.setInt(i++, it.entry);
            ii.setInt(i++, 0);
            ii.setInt(i++, 0);
            ii.setInt(i++, Math.max(1, it.count));
            ii.setInt(i++, 0);
            ii.setString(i++, Arrays.stream(it.charges).mapToObj(String::valueOf)
                    .collect(Collectors.joining(" ")));
            ii.setInt(i++, it.soulbound ? 1 : 0);
            ii.setString(i++, enchants(it, System.currentTimeMillis()));
            ii.setInt(i++, it.randomProperty);
            ii.setInt(i++, it.durability);
            ii.setInt(i++, 0);
            ii.executeUpdate();
            return true;
        } catch (Exception e) {
            try (PreparedStatement ii = c.prepareStatement(
                    "INSERT INTO item_instance (guid,owner_guid,data) VALUES (?,?,?)")) {
                ii.setInt(1, Guid.low(it.guid));
                ii.setInt(2, owner);
                ii.setString(3, it.entry + ":" + it.count);
                ii.executeUpdate();
                return true;
            } catch (Exception e2) {
                return false;
            }
        }
    }
}
