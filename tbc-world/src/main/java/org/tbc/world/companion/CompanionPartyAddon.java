package org.tbc.world.companion;

import org.tbc.common.WowBuffer;
import org.tbc.world.entity.Player;
import org.tbc.world.net.wow8606.Opcodes;
import org.tbc.world.session.PetHandler;
import org.tbc.world.session.SocialHandler;
import org.tbc.world.session.WorldSession;
import org.tbc.world.world.World;

import java.util.List;

/** LANG_ADDON bridge for the companion-only party-level control bar. */
public final class CompanionPartyAddon {
    /** TBC SendAddonMessage limits wire prefixes to 16 characters. */
    public static final String PREFIX = "CompanionBar";
    public static final int LANG_ADDON = 0xFFFFFFFF;
    private static final int CHAT_MSG_WHISPER = 0x07;
    private static final int CHAT_MSG_SYSTEM = 0x00;

    private CompanionPartyAddon() {
    }

    public static boolean handleInbound(WorldSession session, World world, String message) {
        if (session == null || message == null) {
            return false;
        }
        int tab = message.indexOf('\t');
        if (tab <= 0 || !PREFIX.equals(message.substring(0, tab))) {
            return false;
        }
        String body = message.substring(tab + 1);
        if ("enable".equals(body)) {
            session.setCompanionPartyAddonEnabled(true);
            pushState(session);
            pushRoster(session, world);
        } else if ("Roster".equals(body)) {
            pushRoster(session, world);
        } else if (body.startsWith("Summon;")) {
            summon(session, world, body);
        } else if ("Dismiss".equals(body)) {
            dismiss(session, world);
        } else if ("Trade".equals(body)) {
            tradeOpen(session, world);
        } else if (body.startsWith("GiveItem;")) {
            giveItem(session, body);
        } else if (body.startsWith("GiveClear;")) {
            giveClear(session, body);
        } else if (body.startsWith("GiveGold;")) {
            giveGold(session, body);
        } else if ("TradeAccept".equals(body)) {
            tradeAccept(session, world);
        } else if ("TradeCancel".equals(body)) {
            // Allowed without enable so .companion trade sessions can cancel from the UI.
            SocialHandler.cancelTrade(session);
        } else if (body.startsWith("TradeOffer;")) {
            tradeOffer(session, body);
        } else if (body.startsWith("TradeGold;")) {
            tradeGold(session, body);
        } else if (body.startsWith("TradeClear;")) {
            tradeClear(session, body);
        } else if (body.startsWith("Action;")) {
            action(session, world, body);
        } else if (body.startsWith("Autocast;")) {
            autocast(session, world, body);
        }
        return true;
    }

    private static void summon(WorldSession session, World world, String body) {
        if (!session.companionPartyAddonEnabled() || world == null) {
            return;
        }
        String[] fields = body.split(";", -1);
        if (fields.length != 2 || fields[1].isBlank()) {
            return;
        }
        Player owner = session.player();
        if (owner == null) {
            return;
        }
        String result = world.companions.summon(world, owner, fields[1]);
        system(session, result);
        pushState(session);
        pushRoster(session, world);
    }

    private static void dismiss(WorldSession session, World world) {
        if (!session.companionPartyAddonEnabled() || world == null) {
            return;
        }
        Player owner = session.player();
        if (owner == null) {
            return;
        }
        String result = world.companions.dismiss(world, owner);
        system(session, result);
        pushState(session);
        pushRoster(session, world);
    }

    private static void tradeOpen(WorldSession session, World world) {
        if (!session.companionPartyAddonEnabled()) {
            return;
        }
        SocialHandler.openCompanionTrade(session, world);
    }

    /** Outbound: {@code TradeUI;<companionMoney>;<freeBagSlots>}. */
    public static void pushTradeUi(WorldSession session, Player snap) {
        if (session == null || snap == null) {
            return;
        }
        send(session, "TradeUI;" + snap.money + ";" + SocialHandler.freeBagSlots(snap));
    }

    /** Outbound: {@code TradeDone;1} success or {@code TradeDone;0} cancel/fail. */
    public static void pushTradeDone(WorldSession session, boolean ok) {
        if (session == null) {
            return;
        }
        send(session, "TradeDone;" + (ok ? "1" : "0"));
    }

    /** Outbound: {@code TradeSlot;<tradeSlot>;<entry>;<count>} — entry 0 clears the UI slot. */
    public static void pushTradeSlot(WorldSession session, int tradeSlot, int entry, int count) {
        if (session == null) {
            return;
        }
        send(session, "TradeSlot;" + tradeSlot + ";" + entry + ";" + count);
    }

    private static void giveItem(WorldSession session, String body) {
        String[] fields = body.split(";", -1);
        if (fields.length != 4) {
            return;
        }
        try {
            int bag = Integer.parseInt(fields[1]);
            int slot = Integer.parseInt(fields[2]);
            int tradeSlot = Integer.parseInt(fields[3]);
            SocialHandler.setOwnerTradeItem(session, bag, slot, tradeSlot);
        } catch (NumberFormatException ignored) {
            // malformed addon payload
        }
    }

    private static void giveClear(WorldSession session, String body) {
        String[] fields = body.split(";", -1);
        if (fields.length != 2) {
            return;
        }
        try {
            SocialHandler.clearOwnerTradeItem(session, Integer.parseInt(fields[1]));
        } catch (NumberFormatException ignored) {
            // malformed addon payload
        }
    }

    private static void giveGold(WorldSession session, String body) {
        String[] fields = body.split(";", -1);
        if (fields.length != 2) {
            return;
        }
        try {
            SocialHandler.setOwnerTradeGold(session, Integer.parseInt(fields[1]));
        } catch (NumberFormatException ignored) {
            // malformed addon payload
        }
    }

    private static void tradeAccept(WorldSession session, World world) {
        SocialHandler.acceptTrade(session, world, new WowBuffer(0));
    }

    private static void tradeOffer(WorldSession session, String body) {
        if (!session.companionPartyAddonEnabled()) {
            return;
        }
        String[] fields = body.split(";", -1);
        if (fields.length != 4) {
            return;
        }
        try {
            int bag = Integer.parseInt(fields[1]);
            int slot = Integer.parseInt(fields[2]);
            int tradeSlot = Integer.parseInt(fields[3]);
            SocialHandler.setCompanionTradeItem(session, bag, slot, tradeSlot);
        } catch (NumberFormatException ignored) {
            // malformed addon payload
        }
    }

    private static void tradeGold(WorldSession session, String body) {
        if (!session.companionPartyAddonEnabled()) {
            return;
        }
        String[] fields = body.split(";", -1);
        if (fields.length != 2) {
            return;
        }
        try {
            SocialHandler.setCompanionTradeGold(session, Integer.parseInt(fields[1]));
        } catch (NumberFormatException ignored) {
            // malformed addon payload
        }
    }

    private static void tradeClear(WorldSession session, String body) {
        if (!session.companionPartyAddonEnabled()) {
            return;
        }
        String[] fields = body.split(";", -1);
        if (fields.length != 2) {
            return;
        }
        try {
            SocialHandler.clearCompanionTradeItem(session, Integer.parseInt(fields[1]));
        } catch (NumberFormatException ignored) {
            // malformed addon payload
        }
    }

    public static void pushState(WorldSession session) {
        if (session == null || !session.companionPartyAddonEnabled()) {
            return;
        }
        Player owner = session.player();
        if (owner == null || owner.companion == null || owner.pet == null) {
            send(session, "State;0");
            return;
        }
        StringBuilder body = new StringBuilder("State;1;").append(owner.pet.name);
        for (int packed : owner.pet.actionBar) {
            body.append(';').append(packed & 0xFFFFFF)
                    .append(',').append((packed >>> 24) & 0xFF);
        }
        send(session, body.toString());
    }

    /** Outbound roster: {@code Roster;n;name,race,class,gender,level;...}. */
    public static void pushRoster(WorldSession session, World world) {
        if (session == null || !session.companionPartyAddonEnabled() || world == null) {
            return;
        }
        Player owner = session.player();
        if (owner == null) {
            return;
        }
        List<CompanionService.SummonableAlt> alts = world.companions.listSummonable(world, owner);
        StringBuilder body = new StringBuilder("Roster;").append(alts.size());
        for (CompanionService.SummonableAlt alt : alts) {
            body.append(';').append(alt.name()).append(',')
                    .append(alt.race()).append(',')
                    .append(alt.clazz()).append(',')
                    .append(alt.gender()).append(',')
                    .append(alt.level());
        }
        send(session, body.toString());
    }

    private static void action(WorldSession session, World world, String body) {
        Player owner = session.player();
        if (!session.companionPartyAddonEnabled()
                || owner == null || owner.companion == null || owner.pet == null) {
            return;
        }
        String[] fields = body.split(";", -1);
        if (fields.length != 3) {
            return;
        }
        int slot;
        long target;
        try {
            slot = Integer.parseInt(fields[1]);
            target = parseGuid(fields[2]);
        } catch (NumberFormatException e) {
            return;
        }
        if (slot < 1 || slot > owner.pet.actionBar.length) {
            return;
        }
        int packed = owner.pet.actionBar[slot - 1];
        WowBuffer packet = new WowBuffer(20);
        packet.putU64(owner.pet.guid);
        packet.putU32(packed);
        packet.putU64(target);
        PetHandler.action(session, world, packet);
        pushState(session);
    }

    /** Right-click on a spell slot: same path as CMSG_PET_SPELL_AUTOCAST (pet.md, u64 pet, u32 spell, u8 state). */
    private static void autocast(WorldSession session, World world, String body) {
        Player owner = session.player();
        if (!session.companionPartyAddonEnabled()
                || owner == null || owner.companion == null || owner.pet == null) {
            return;
        }
        String[] fields = body.split(";", -1);
        if (fields.length != 2) {
            return;
        }
        int slot;
        try {
            slot = Integer.parseInt(fields[1]);
        } catch (NumberFormatException e) {
            return;
        }
        if (slot < 1 || slot > owner.pet.actionBar.length) {
            return;
        }
        int packed = owner.pet.actionBar[slot - 1];
        int act = (packed >>> 24) & 0xFF;
        int spellId = packed & 0xFFFFFF;
        if (spellId == 0 || (act != PetHandler.ACT_ENABLED && act != PetHandler.ACT_DISABLED)) {
            return;
        }
        WowBuffer packet = new WowBuffer(13);
        packet.putU64(owner.pet.guid);
        packet.putU32(spellId);
        packet.putU8(act == PetHandler.ACT_DISABLED ? 1 : 0);
        PetHandler.spellAutocast(session, packet);
        world.companions.onPetBarChanged(owner);
    }

    private static long parseGuid(String value) {
        if (value.startsWith("0x") || value.startsWith("0X")) {
            return Long.parseUnsignedLong(value.substring(2), 16);
        }
        return Long.parseUnsignedLong(value);
    }

    private static void system(WorldSession session, String msg) {
        if (session == null || msg == null || msg.isEmpty()) {
            return;
        }
        session.send(Opcodes.SMSG_MESSAGECHAT,
                WorldSession.chatPacket(CHAT_MSG_SYSTEM, 0, 0, 0, msg, 0));
    }

    private static void send(WorldSession session, String body) {
        Player player = session.player();
        if (player == null) {
            return;
        }
        String message = PREFIX + "\t" + body;
        session.send(Opcodes.SMSG_MESSAGECHAT,
                WorldSession.chatPacket(CHAT_MSG_WHISPER, LANG_ADDON,
                        player.guid, player.guid, message, 0));
    }
}
