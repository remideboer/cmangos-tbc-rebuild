package org.tbc.world.session;

import org.tbc.common.WowBuffer;
import org.tbc.world.entity.Guild;
import org.tbc.world.entity.Item;
import org.tbc.world.entity.Player;
import org.tbc.world.net.wow8606.Opcodes;
import org.tbc.world.net.wow8606.UpdateBuilder;
import org.tbc.world.net.wow8606.UpdateFields;
import org.tbc.world.world.World;

/**
 * The bank of a guild: its tabs, the items and the money in them, and the text on each tab. Layout:
 * spec/03-protocol/packets/guild.md
 *
 * <p>Changes when: what a player may do with the guild bank changes, or its packets do.
 * <p>Works with: {@link Guild} (keeps the bank), {@link GuildHandler} (whether a rank may take gold),
 * {@link ItemHandover} (pays for a tab).
 */
public final class GuildBankHandler {
    public static final int GUILD_BANK_MAX_TABS = 6;
    public static final int GUILD_BANK_MAX_SLOTS = 98;
    /** Guild.h WITHDRAW_SLOT_UNLIMITED — guild master slot withdraw remaining. */
    public static final int WITHDRAW_SLOT_UNLIMITED = 0xFFFFFFFF;

    private GuildBankHandler() {
    }

    public static void register(OpcodeTable t) {
        t.register(Opcodes.CMSG_GUILD_BANKER_ACTIVATE, (s, w, in) -> bankerActivate(s, in))
                .register(Opcodes.CMSG_GUILD_BANK_QUERY_TAB, GuildBankHandler::queryTab)
                .register(Opcodes.CMSG_GUILD_BANK_UPDATE_TAB, GuildBankHandler::updateTab)
                .register(Opcodes.CMSG_GUILD_BANK_DEPOSIT_MONEY, GuildBankHandler::depositMoney)
                .register(Opcodes.CMSG_GUILD_BANK_WITHDRAW_MONEY, GuildBankHandler::withdrawMoney)
                .register(Opcodes.CMSG_GUILD_BANK_SWAP_ITEMS, (s, w, in) -> swapItems(s, in))
                .register(Opcodes.CMSG_GUILD_BANK_BUY_TAB, GuildBankHandler::buyTab)
                .register(Opcodes.MSG_GUILD_BANK_LOG_QUERY, GuildBankHandler::bankLogQuery)
                .register(Opcodes.MSG_QUERY_GUILD_BANK_TEXT, GuildBankHandler::queryBankText)
                .register(Opcodes.CMSG_SET_GUILD_BANK_TEXT, GuildBankHandler::setBankText);
    }

    public static void bankerActivate(WorldSession s, WowBuffer in) {
        if (in.remaining() >= 8) {
            in.getU64();
        }
        if (in.remaining() > 0) {
            in.getU8();
        }
        Player p = s.player();
        if (p.guildId == 0) {
            return;
        }
        WowBuffer list = new WowBuffer(32);
        list.putU64(0);
        list.putU8(0);
        list.putU32(0);
        list.putU8(1);
        list.putU8(1);
        list.putCString("Tab");
        list.putCString("");
        list.putU8(0);
        s.send(Opcodes.SMSG_GUILD_BANK_LIST, list.array());
    }

    /** HandleGuildBankQueryTab — content list, 98 slots, no tab names. */
    public static void queryTab(WorldSession s, World world, WowBuffer in) {
        if (in.remaining() < 9) {
            return;
        }
        in.getU64();
        int tabId = in.getU8() & 0xFF;
        if (in.remaining() > 0) {
            in.getU8();
        }
        Player p = s.player();
        Guild g = world.objectMgr.guilds.get(p.guildId);
        if (g == null || tabId >= g.purchasedTabs) {
            return;
        }
        sendBankContent(s, g, p, tabId);
    }

    /** HandleGuildBankUpdateTab — tab info packet, then the tab's slots. */
    public static void updateTab(WorldSession s, World world, WowBuffer in) {
        if (in.remaining() < 9) {
            return;
        }
        in.getU64();
        int tabId = in.getU8() & 0xFF;
        String name = in.remaining() > 0 ? in.getCString() : "";
        String icon = in.remaining() > 0 ? in.getCString() : "";
        if (name.isEmpty() || icon.isEmpty()) {
            return;
        }
        Player p = s.player();
        Guild g = world.objectMgr.guilds.get(p.guildId);
        if (g == null || tabId >= g.purchasedTabs || tabId >= g.tabNames.length) {
            return;
        }
        g.tabNames[tabId] = name;
        g.tabIcons[tabId] = icon;
        sendTabInfo(s, g, p);
        sendBankContent(s, g, p, tabId);
    }

    /** HandleGuildBankDepositMoney — copper moves from the player into the bank. */
    public static void depositMoney(WorldSession s, World world, WowBuffer in) {
        if (in.remaining() < 12) {
            return;
        }
        in.getU64();
        int money = in.getU32();
        if (money <= 0) {
            return;
        }
        Player p = s.player();
        if (p.money < money) {
            return;
        }
        Guild g = world.objectMgr.guilds.get(p.guildId);
        if (g == null || g.purchasedTabs == 0) {
            return;
        }
        g.bankMoney += money;
        p.setMoney(p.money - money);
        var pkt = UpdateBuilder.maybeCompress(UpdateBuilder.values(p, UpdateFields.PLAYER_FIELD_COINAGE));
        s.send(pkt.opcode(), pkt.payload());
        sendTabInfo(s, g, p);
        sendBankContent(s, g, p, 0);
        sendMoneyUpdate(world, g, p);
    }

    /** HandleGuildBankWithdrawMoney — guild master takes copper back out. */
    public static void withdrawMoney(WorldSession s, World world, WowBuffer in) {
        if (in.remaining() < 12) {
            return;
        }
        in.getU64();
        int money = in.getU32();
        if (money <= 0) {
            return;
        }
        Player p = s.player();
        Guild g = world.objectMgr.guilds.get(p.guildId);
        if (g == null || g.purchasedTabs == 0) {
            return;
        }
        if (g.bankMoney < money) {
            return;
        }
        if (!GuildHandler.hasRankRight(g, p.guildRank, GuildHandler.GR_RIGHT_WITHDRAW_GOLD)) {
            return;
        }
        g.bankMoney -= money;
        p.setMoney(p.money + money);
        var pkt = UpdateBuilder.maybeCompress(UpdateBuilder.values(p, UpdateFields.PLAYER_FIELD_COINAGE));
        s.send(pkt.opcode(), pkt.payload());
        sendTabInfo(s, g, p);
        sendBankContent(s, g, p, 0);
        sendMoneyUpdate(world, g, p);
    }

    static void sendMoneyUpdate(World world, Guild g, Player actor) {
        WowBuffer list = new WowBuffer(16);
        list.putU64(g.bankMoney);
        list.putU8(0);
        list.putU32(actor.guildRank == 0 ? WITHDRAW_SLOT_UNLIMITED : 0);
        list.putU8(0);
        list.putU8(0);
        byte[] payload = list.array();
        for (long guid : g.members) {
            Player m = world.maps.playerByGuid(guid);
            if (m != null && m.session != null) {
                m.session.send(Opcodes.SMSG_GUILD_BANK_LIST, payload);
            }
        }
    }

    static void sendTabInfo(WorldSession s, Guild g, Player p) {
        WowBuffer list = new WowBuffer(64);
        list.putU64(g.bankMoney);
        list.putU8(0);
        list.putU32(p.guildRank == 0 ? WITHDRAW_SLOT_UNLIMITED : 0);
        list.putU8(1);
        list.putU8(g.purchasedTabs);
        for (int i = 0; i < g.purchasedTabs && i < g.tabNames.length; i++) {
            list.putCString(g.tabNames[i]);
            list.putCString(g.tabIcons[i]);
        }
        list.putU8(0);
        s.send(Opcodes.SMSG_GUILD_BANK_LIST, list.array());
    }

    static void sendBankContent(WorldSession s, Guild g, Player p, int tabId) {
        WowBuffer list = new WowBuffer(16 + GUILD_BANK_MAX_SLOTS * 5);
        list.putU64(g.bankMoney);
        list.putU8(tabId);
        list.putU32(p.guildRank == 0 ? WITHDRAW_SLOT_UNLIMITED : 0);
        list.putU8(0);
        list.putU8(GUILD_BANK_MAX_SLOTS);
        for (int slot = 0; slot < GUILD_BANK_MAX_SLOTS; slot++) {
            list.putU8(slot);
            list.putU32(0);
        }
        s.send(Opcodes.SMSG_GUILD_BANK_LIST, list.array());
    }

    public static void swapItems(WorldSession s, WowBuffer in) {
        if (in.remaining() < 9) {
            return;
        }
        in.getU64();
        int bankToBank = in.getU8();
        if (bankToBank != 0 || in.remaining() < 14) {
            return;
        }
        int tab = in.getU8();
        int slot = in.getU8();
        in.getU32();
        int autoStore = in.getU8();
        if (autoStore != 0) {
            return;
        }
        int bag = in.getU8();
        int playerSlot = in.getU8();
        int toChar = in.getU8();
        Player p = s.player();
        if (toChar == 0) {
            Item it = p.itemAt(bag, playerSlot);
            if (it == null) {
                return;
            }
            p.items.remove((int) it.guid);
            p.guildBankItem = it;
            sendBankSlot(s, tab, slot, it.entry);
        } else {
            Item it = p.guildBankItem;
            if (it == null) {
                return;
            }
            p.guildBankItem = null;
            it.bag = bag;
            it.slot = playerSlot;
            p.items.put((int) it.guid, it);
            sendBankSlot(s, tab, slot, 0);
        }
    }

    static void sendBankSlot(WorldSession s, int tab, int slot, int entry) {
        WowBuffer list = new WowBuffer(48);
        list.putU64(0);
        list.putU8(tab);
        list.putU32(0);
        list.putU8(0);
        list.putU8(1);
        list.putU8(slot);
        list.putU32(entry);
        if (entry != 0) {
            list.putU32(0);
            list.putU8(1);
            list.putU32(0);
            list.putU8(0);
            list.putU8(0);
        }
        s.send(Opcodes.SMSG_GUILD_BANK_LIST, list.array());
    }

    /** Guild.h GetGuildBankTabPrice in copper: 100, 250, 500, 1000, 2500 and 5000 gold. */
    private static final int[] TAB_PRICES = {1_000_000, 2_500_000, 5_000_000, 10_000_000, 25_000_000, 50_000_000};
    public static final int TAB_PRICE = TAB_PRICES[0];

    /** HandleGuildBankBuyTab: the next tab only, and only for who can pay it. */
    public static void buyTab(WorldSession s, World world, WowBuffer in) {
        if (in.remaining() < 9) {
            return;
        }
        in.getU64();
        int tab = in.getU8() & 0xFF;
        Player p = s.player();
        Guild g = world.objectMgr.guilds.get(p.guildId);
        if (g == null || tab != g.purchasedTabs || tab >= TAB_PRICES.length || p.money < TAB_PRICES[tab]) {
            return;
        }
        ItemHandover.money(p, -TAB_PRICES[tab]);
        g.purchasedTabs++;
        sendTabInfo(s, g, p);
        WowBuffer perm = new WowBuffer(80);
        perm.putU32(0);
        perm.putU32(GuildHandler.GR_RIGHT_EMPTY);
        perm.putU32(0);
        perm.putU8(g.purchasedTabs);
        for (int t = 0; t < GUILD_BANK_MAX_TABS; t++) {
            perm.putU32(0);
            perm.putU32(0);
        }
        s.send(Opcodes.MSG_GUILD_PERMISSIONS, perm.array());
    }

    public static void bankLogQuery(WorldSession s, World world, WowBuffer in) {
        int tabId = in.remaining() > 0 ? in.getU8() : 0;
        Guild g = world.objectMgr.guilds.get(s.player().guildId);
        if (g == null) {
            return;
        }
        if (tabId >= g.purchasedTabs && tabId != GUILD_BANK_MAX_TABS) {
            return;
        }
        WowBuffer out = new WowBuffer(4);
        out.putU8(tabId);
        out.putU8(0);
        s.send(Opcodes.MSG_GUILD_BANK_LOG_QUERY, out.array());
    }

    public static void queryBankText(WorldSession s, World world, WowBuffer in) {
        int tabId = in.remaining() > 0 ? in.getU8() : 0;
        Guild g = world.objectMgr.guilds.get(s.player().guildId);
        if (g == null || tabId < 0 || tabId >= g.purchasedTabs) {
            return;
        }
        sendBankText(world, g, tabId, s);
    }

    public static void setBankText(WorldSession s, World world, WowBuffer in) {
        int tabId = in.remaining() > 0 ? in.getU8() : 0;
        String text = in.remaining() > 0 ? in.getCString() : "";
        if (text.length() > 500) {
            text = text.substring(0, 500);
        }
        Guild g = world.objectMgr.guilds.get(s.player().guildId);
        if (g == null || tabId < 0 || tabId >= g.purchasedTabs) {
            return;
        }
        if (text.equals(tabText(g, tabId))) {
            return;
        }
        g.tabTexts[tabId] = text;
        sendBankText(world, g, tabId, null);
    }

    static String tabText(Guild g, int tabId) {
        String t = g.tabTexts[tabId];
        return t == null ? "" : t;
    }

    static void sendBankText(World world, Guild g, int tabId, WorldSession only) {
        WowBuffer data = new WowBuffer(64);
        data.putU8(tabId);
        data.putCString(tabText(g, tabId));
        byte[] payload = data.array();
        if (only != null) {
            only.send(Opcodes.MSG_QUERY_GUILD_BANK_TEXT, payload);
            return;
        }
        for (long guid : g.members) {
            Player m = world.maps.playerByGuid(guid);
            if (m != null && m.session != null) {
                m.session.send(Opcodes.MSG_QUERY_GUILD_BANK_TEXT, payload);
            }
        }
    }
}
