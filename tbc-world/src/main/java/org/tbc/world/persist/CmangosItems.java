package org.tbc.world.persist;

import org.tbc.world.content.Auction;
import org.tbc.world.entity.Guid;
import org.tbc.world.entity.Item;
import org.tbc.world.entity.Mail;
import org.tbc.world.entity.Player;

import java.sql.Connection;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeSet;

/**
 * The items of {@link CmangosConverter}, and the letters and auctions that hold some. They are read into the objects
 * of the game and written as in the game, because an item has to end up in one place.
 *
 * <p>Changes when: an old database has an item somewhere that this does not know.
 * <p>Works with: {@link InventoryPersist}, {@link MailPersist} and {@link AuctionPersist} (write them).
 */
final class CmangosItems {
    /** item_instance.enchantments: id, milliseconds left and charges for each slot. */
    private static final int ENCHANT_FIELDS = 3;
    private static final int TEMPORARY = 1;
    private static final long SECOND_MS = 1000;
    private static final String ITEM = "ii.guid AS item_guid, ii.itemEntry, ii.count, ii.charges, ii.flags, ii.enchantments, "
            + "ii.randomPropertyId, ii.durability";

    private final Connection c;
    private final String old;
    private final List<String> report;
    private final SavedRows nothing = new SavedRows();
    private final Set<Integer> placed = new TreeSet<>();
    private final long nowMs = System.currentTimeMillis();

    private CmangosItems(Connection c, String old, List<String> report) {
        this.c = c;
        this.old = old;
        this.report = report;
    }

    /** An item in two places goes to the first of: its owner, a letter, an auction. */
    static void copy(Connection c, String old, List<String> report) throws SQLException {
        CmangosItems items = new CmangosItems(c, old, report);
        items.bags();
        items.letters();
        items.auctions();
    }

    private interface Row {
        void read(ResultSet rs) throws SQLException;
    }

    private void each(String sql, Row row) throws SQLException {
        try (Statement st = c.createStatement(); ResultSet rs = st.executeQuery(sql)) {
            while (rs.next()) {
                row.read(rs);
            }
        }
    }

    private void bags() throws SQLException {
        Map<Integer, Player> owners = new LinkedHashMap<>();
        each("SELECT ci.guid, ci.bag, ci.slot, " + ITEM + " FROM " + old + ".character_inventory ci JOIN " + old
                + ".item_instance ii ON ii.guid = ci.item JOIN player_character p ON p.id = ci.guid "
                + "ORDER BY ci.guid, ci.bag, ci.slot, ci.item", rs -> {
                    Player owner = owners.computeIfAbsent(rs.getInt(1), id -> {
                        Player p = new Player();
                        p.guid = Guid.player(id);
                        p.name = "character " + id;
                        return p;
                    });
                    Item it = item(rs);
                    it.bag = rs.getInt(2);
                    it.slot = rs.getInt(3);
                    owner.items.put(Guid.low(it.guid), it);
                    placed.add(Guid.low(it.guid));
                });
        for (Player owner : owners.values()) {
            bySlot(owner);
            InventoryPersist.write(c, owner, nothing);
        }
        each("SELECT owner_id, COUNT(*) FROM item_carried WHERE slot >= " + InventoryPersist.NO_ROOM
                + " GROUP BY owner_id", rs -> report.add("without a slot of their own, they get one at login: "
                + rs.getInt(2) + " items of character " + rs.getInt(1)));
    }

    /** This server wrote the slot of the bag, CMaNGOS itself the number of the bag. */
    private static void bySlot(Player owner) {
        for (Item it : owner.items.values()) {
            boolean slot = owner.items.values().stream().anyMatch(bag -> bag.bag == 0 && bag.slot == it.bag);
            Item bag = owner.items.get(it.bag);
            if (it.bag != 0 && !slot && bag != null) {
                it.bag = bag.slot;
            }
        }
    }

    private void letters() throws SQLException {
        Map<Integer, Mail> letters = new LinkedHashMap<>();
        each("SELECT m.*, t.text FROM " + old + ".mail m JOIN player_character p ON p.id = m.receiver LEFT JOIN " + old
                + ".item_text t ON t.id = m.itemTextId ORDER BY m.id", rs -> {
                    Mail m = new Mail();
                    m.id = rs.getInt("id");
                    m.messageType = rs.getInt("messageType") == 1 ? Mail.MAIL_NORMAL : rs.getInt("messageType");
                    m.stationery = rs.getInt("stationery");
                    m.templateId = rs.getInt("mailTemplateId");
                    m.sender = rs.getInt("sender");
                    m.receiver = rs.getInt("receiver");
                    m.subject = rs.getString("subject");
                    m.body = rs.getString("text");
                    m.expireTime = rs.getLong("expire_time");
                    m.deliverTime = rs.getLong("deliver_time");
                    m.money = rs.getInt("money");
                    m.cod = rs.getInt("cod");
                    m.checked = rs.getInt("checked");
                    letters.put(m.id, m);
                });
        each("SELECT mi.mail_id, " + ITEM + " FROM " + old + ".mail_items mi JOIN " + old + ".item_instance ii "
                + "ON ii.guid = mi.item_guid ORDER BY mi.mail_id, mi.item_guid", rs -> {
                    Mail m = letters.get(rs.getInt(1));
                    if (m != null && placed.add(rs.getInt("item_guid"))) {
                        m.items.add(item(rs));
                    }
                });
        for (Mail m : letters.values()) {
            MailPersist.write(c, m, nothing);
        }
    }

    private void auctions() throws SQLException {
        List<Auction> auctions = new ArrayList<>();
        each("SELECT a.*, " + ITEM + " FROM " + old + ".auction a JOIN " + old + ".item_instance ii "
                + "ON ii.guid = a.itemguid ORDER BY a.id", rs -> {
                    if (!placed.add(rs.getInt("item_guid"))) {
                        return;
                    }
                    Item it = item(rs);
                    auctions.add(new Auction(rs.getInt("id"), it.entry, Guid.player(rs.getInt("itemowner")),
                            rs.getInt("startbid"), rs.getInt("buyoutprice"), rs.getLong("time") * SECOND_MS, "", it.guid,
                            Guid.player(rs.getInt("buyguid")), rs.getInt("lastbid"), 0, it, rs.getInt("houseid"),
                            rs.getInt("deposit")));
                });
        for (Auction a : auctions) {
            AuctionPersist.write(c, a, a.item(), nothing);
        }
    }

    private Item item(ResultSet rs) throws SQLException {
        Item it = new Item(rs.getInt("item_guid"), rs.getInt("itemEntry"));
        it.count = Math.max(1, rs.getInt("count"));
        it.soulbound = (rs.getInt("flags") & 1) != 0;
        it.randomProperty = rs.getInt("randomPropertyId");
        it.durability = rs.getInt("durability");
        long[] charges = CmangosConverter.numbers(rs.getString("charges"));
        for (int i = 0; i < Math.min(charges.length, it.charges.length); i++) {
            it.charges[i] = (int) charges[i];
        }
        long[] enchants = CmangosConverter.numbers(rs.getString("enchantments"));
        for (int slot = 0; slot * ENCHANT_FIELDS + 1 < enchants.length; slot++) {
            enchant(it, slot, (int) enchants[slot * ENCHANT_FIELDS], enchants[slot * ENCHANT_FIELDS + 1]);
        }
        return it;
    }

    private void enchant(Item it, int slot, int enchantment, long leftMs) {
        int gem = slot - Item.FIRST_SOCKET;
        if (slot == 0) {
            it.enchant = enchantment;
        } else if (slot == TEMPORARY) {
            it.tempEnchant = enchantment;
            it.tempEnchantUntilMs = leftMs == 0 ? 0 : nowMs + leftMs;
        } else if (gem >= 0 && gem < it.gems.length) {
            it.gems[gem] = enchantment;
        } else if (gem == it.gems.length) {
            it.socketBonus = enchantment;
        }
    }
}
