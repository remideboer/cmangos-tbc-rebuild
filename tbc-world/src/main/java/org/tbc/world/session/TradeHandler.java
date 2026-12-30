package org.tbc.world.session;

import org.tbc.common.WowBuffer;
import org.tbc.world.companion.Companion;
import org.tbc.world.companion.CompanionPartyAddon;
import org.tbc.world.companion.CompanionService;
import org.tbc.world.entity.Creature;
import org.tbc.world.entity.Entity;
import org.tbc.world.entity.Guid;
import org.tbc.world.entity.Item;
import org.tbc.world.entity.Player;
import org.tbc.world.net.wow8606.Opcodes;
import org.tbc.world.net.wow8606.UpdateBuilder;
import org.tbc.world.net.wow8606.UpdateFields;
import org.tbc.world.world.World;

import java.util.List;

/**
 * Trade between two players, or between a player and a companion: what each offers, and the exchange itself.
 *
 * <p>Changes when: what may be traded changes, or the packets of a trade do.
 * <p>Works with: {@link Item} (what is traded), {@link CompanionPartyAddon} (shows a trade with a companion),
 * {@link CompanionService} (finds that companion), {@code CharacterStore} (saves both sides together).
 */
public final class TradeHandler {
    public static final float TRADE_DISTANCE = 11.11f;
    public static final int TRADE_SLOTS = 7;
    public static final int TRADE_TRADED = 6;
    /** Addon companion deposit offer slots (not stock TradeFrame). */
    public static final int COMPANION_DEPOSIT_SLOTS = 10;
    public static final int TRADE_BUSY = 0;
    public static final int TRADE_BEGIN = 1;
    public static final int TRADE_OPEN = 2;
    public static final int TRADE_CANCELED = 3;
    public static final int TRADE_ACCEPT = 4;
    public static final int TRADE_NO_TARGET = 6;
    public static final int TRADE_COMPLETE = 8;
    public static final int TRADE_TOO_FAR = 10;
    public static final int TRADE_WRONG_FACTION = 11;

    private TradeHandler() {
    }

    public static void register(OpcodeTable t) {
        t.register(Opcodes.CMSG_INITIATE_TRADE, TradeHandler::initiateTrade)
                .register(Opcodes.CMSG_BEGIN_TRADE, (s, w, in) -> beginTrade(s))
                .register(Opcodes.CMSG_SET_TRADE_ITEM, (s, w, in) -> setTradeItem(s, in))
                .register(Opcodes.CMSG_SET_TRADE_GOLD, (s, w, in) -> setTradeGold(s, in))
                .register(Opcodes.CMSG_ACCEPT_TRADE, TradeHandler::acceptTrade)
                .register(Opcodes.CMSG_CANCEL_TRADE, (s, w, in) -> cancelTrade(s));
    }

    public static void initiateTrade(WorldSession s, World world, WowBuffer in) {
        if (in.remaining() < 8) {
            tradeStatus(s, TRADE_NO_TARGET, 0, 0);
            return;
        }
        startTrade(s, world, in.getU64());
    }

    /**
     * Open an addon deposit session with the companion CharacterStore snapshot.
     * No stock TradeFrame opcodes — offline alt GUID is not in the client ObjectMgr.
     * @return null on success, else a short status for {@code .companion trade}
     */
    public static String openCompanionTrade(WorldSession s, World world) {
        return openCompanionTrade(s, world, 0);
    }

    public static String openCompanionTrade(WorldSession s, World world, int slot) {
        Player p = s == null ? null : s.player();
        Companion c = CompanionService.companionAt(p, slot);
        if (c == null && p != null) {
            for (int i = 0; i < p.companions.length; i++) {
                if (p.companions[i] != null) {
                    c = p.companions[i];
                    break;
                }
            }
        }
        if (c == null || c.worldBody() == null) {
            return "You have no companion.";
        }
        if (!startTrade(s, world, c.worldBody().guid)) {
            return "Cannot open companion trade.";
        }
        return "Trading with companion.";
    }

    /** @return true if a trade window was opened (or BEGIN sent for live partner). */
    public static boolean startTrade(WorldSession s, World world, long guid) {
        Player p = s.player();
        if (p == null) {
            tradeStatus(s, TRADE_NO_TARGET, 0, 0);
            return false;
        }
        if (p.trade != null) {
            tradeStatus(s, TRADE_BUSY, 0, 0);
            return false;
        }
        Player t = world.maps.playerByGuid(guid);
        Entity distanceTo = t;
        boolean companionTrade = false;
        if (t == null && p.companions != null) {
            for (Companion c : p.companions) {
                if (c == null) {
                    continue;
                }
                Creature body = c.worldBody();
                if (body != null && (guid == body.guid || guid == c.sourceGuid())) {
                    t = c.snapshot();
                    distanceTo = body;
                    companionTrade = true;
                    break;
                }
            }
        }
        if (t == null || (!companionTrade && t.session == null)) {
            tradeStatus(s, TRADE_NO_TARGET, 0, 0);
            return false;
        }
        if (!companionTrade && p.team != t.team) {
            tradeStatus(s, TRADE_WRONG_FACTION, 0, 0);
            return false;
        }
        if (distanceTo == null || p.distance2d(distanceTo) > TRADE_DISTANCE) {
            tradeStatus(s, TRADE_TOO_FAR, 0, 0);
            return false;
        }
        if (t.trade != null) {
            tradeStatus(s, TRADE_BUSY, 0, 0);
            return false;
        }
        p.trade = new Player.TradeData();
        p.trade.partner = t;
        p.trade.companionTrade = companionTrade;
        t.trade = new Player.TradeData();
        t.trade.partner = p;
        t.trade.companionTrade = companionTrade;
        if (companionTrade) {
            // TradeData only — stock BEGIN/OPEN crash or cancel TradeFrame (no live player).
            CompanionPartyAddon.pushTradeUi(s, t);
        } else {
            tradeStatus(t.session, TRADE_BEGIN, p.guid, 0);
        }
        return true;
    }

    /** Owner → companion give slot (addon deposit; no stock EXTENDED). */
    public static boolean setOwnerTradeItem(WorldSession s, int bag, int slot, int tradeSlot) {
        Player p = s == null ? null : s.player();
        if (p == null || p.trade == null || !p.trade.companionTrade
                || tradeSlot < 0 || tradeSlot >= COMPANION_DEPOSIT_SLOTS) {
            return false;
        }
        Item it = p.itemAt(bag, slot);
        if (it == null) {
            return false;
        }
        // Same bag item cannot occupy two deposit slots.
        for (int i = 0; i < COMPANION_DEPOSIT_SLOTS; i++) {
            if (p.trade.slots[i] != null && Guid.low(p.trade.slots[i].guid) == Guid.low(it.guid)) {
                p.trade.slots[i] = null;
                CompanionPartyAddon.pushTradeSlot(s, i, 0, 0);
            }
        }
        p.trade.slots[tradeSlot] = it;
        p.trade.accepted = false;
        if (p.trade.partner != null && p.trade.partner.trade != null) {
            p.trade.partner.trade.accepted = false;
        }
        CompanionPartyAddon.pushTradeSlot(s, tradeSlot, it.entry, it.count);
        return true;
    }

    /** Remove an owner offer from a companion deposit slot. */
    public static boolean clearOwnerTradeItem(WorldSession s, int tradeSlot) {
        Player p = s == null ? null : s.player();
        if (p == null || p.trade == null || !p.trade.companionTrade
                || tradeSlot < 0 || tradeSlot >= COMPANION_DEPOSIT_SLOTS) {
            return false;
        }
        p.trade.slots[tradeSlot] = null;
        p.trade.accepted = false;
        if (p.trade.partner != null && p.trade.partner.trade != null) {
            p.trade.partner.trade.accepted = false;
        }
        CompanionPartyAddon.pushTradeSlot(s, tradeSlot, 0, 0);
        return true;
    }

    public static boolean setOwnerTradeGold(WorldSession s, int copper) {
        Player p = s == null ? null : s.player();
        if (p == null || p.trade == null || !p.trade.companionTrade) {
            return false;
        }
        if (copper < 0) {
            copper = 0;
        }
        if (copper > p.money) {
            copper = p.money;
        }
        p.trade.gold = copper;
        p.trade.accepted = false;
        if (p.trade.partner != null && p.trade.partner.trade != null) {
            p.trade.partner.trade.accepted = false;
        }
        return true;
    }

    public static void beginTrade(WorldSession s) {
        Player p = s.player();
        if (p.trade == null || p.trade.partner == null) {
            return;
        }
        tradeStatus(s, TRADE_OPEN, 0, 0);
        if (p.trade.partner.session != null) {
            tradeStatus(p.trade.partner.session, TRADE_OPEN, 0, 0);
        }
    }

    public static void setTradeItem(WorldSession s, WowBuffer in) {
        if (in.remaining() < 3) {
            return;
        }
        int tradeSlot = in.getU8();
        int bag = in.getU8();
        int slot = in.getU8();
        Player p = s.player();
        if (p.trade == null || tradeSlot >= TRADE_SLOTS) {
            return;
        }
        Item it = p.itemAt(bag, slot);
        if (it == null || it.soulbound && tradeSlot != TRADE_TRADED) {
            cancelTrade(s);
            return;
        }
        p.trade.slots[tradeSlot] = it;
        p.trade.accepted = false;
        if (p.trade.partner != null && p.trade.partner.trade != null) {
            p.trade.partner.trade.accepted = false;
            if (p.trade.partner.session != null) {
                sendUpdateTrade(p.trade.partner.session, p.trade, true);
            }
        }
    }

    /** TradeHandler.cpp HandleSetTradeGoldOpcode → SendUpdateTrade to the partner. */
    public static void setTradeGold(WorldSession s, WowBuffer in) {
        if (in.remaining() < 4) {
            return;
        }
        int gold = in.getU32();
        Player p = s.player();
        if (p.trade == null) {
            return;
        }
        if (p.trade.gold == gold) {
            return;
        }
        p.trade.gold = gold;
        p.trade.accepted = false;
        if (p.trade.partner != null && p.trade.partner.trade != null) {
            p.trade.partner.trade.accepted = false;
            if (p.trade.partner.session != null) {
                sendUpdateTrade(p.trade.partner.session, p.trade, true);
            }
        }
    }

    /**
     * Place an item from the companion snapshot bags into the companion trade side
     * (addon deposit — no stock TradeFrame EXTENDED).
     */
    public static boolean setCompanionTradeItem(WorldSession ownerSession, int bag, int slot, int tradeSlot) {
        Player owner = ownerSession == null ? null : ownerSession.player();
        if (owner == null || owner.companion == null || owner.trade == null || !owner.trade.companionTrade) {
            return false;
        }
        Player snap = owner.companion.snapshot();
        if (snap == null || snap.trade == null || tradeSlot < 0 || tradeSlot >= COMPANION_DEPOSIT_SLOTS) {
            return false;
        }
        Item it = snap.itemAt(bag, slot);
        if (it == null) {
            return false;
        }
        snap.trade.slots[tradeSlot] = it;
        snap.trade.accepted = false;
        owner.trade.accepted = false;
        return true;
    }

    public static boolean setCompanionTradeGold(WorldSession ownerSession, int copper) {
        Player owner = ownerSession == null ? null : ownerSession.player();
        if (owner == null || owner.companion == null || owner.trade == null || !owner.trade.companionTrade) {
            return false;
        }
        Player snap = owner.companion.snapshot();
        if (snap == null || snap.trade == null) {
            return false;
        }
        if (snap.trade.gold == copper) {
            return true;
        }
        snap.trade.gold = copper;
        snap.trade.accepted = false;
        owner.trade.accepted = false;
        return true;
    }

    public static boolean clearCompanionTradeItem(WorldSession ownerSession, int tradeSlot) {
        Player owner = ownerSession == null ? null : ownerSession.player();
        if (owner == null || owner.companion == null || owner.trade == null || !owner.trade.companionTrade) {
            return false;
        }
        Player snap = owner.companion.snapshot();
        if (snap == null || snap.trade == null || tradeSlot < 0 || tradeSlot >= COMPANION_DEPOSIT_SLOTS) {
            return false;
        }
        snap.trade.slots[tradeSlot] = null;
        snap.trade.accepted = false;
        owner.trade.accepted = false;
        return true;
    }

    public static void acceptTrade(WorldSession s, World world, WowBuffer in) {
        if (in.remaining() >= 4) {
            in.getU32();
        }
        Player p = s.player();
        if (p.trade == null || p.trade.partner == null || p.trade.partner.trade == null) {
            return;
        }
        Player o = p.trade.partner;
        p.trade.accepted = true;
        if (p.trade.companionTrade && o.session == null) {
            o.trade.accepted = true;
        }
        if (!o.trade.accepted) {
            tradeStatus(o.session, TRADE_ACCEPT, 0, 0);
            return;
        }
        Entity distanceTo = o;
        if (p.trade.companionTrade && p.trade.partner != null && p.companions != null) {
            for (Companion c : p.companions) {
                if (c != null && c.snapshot() == p.trade.partner && c.worldBody() != null) {
                    distanceTo = c.worldBody();
                    break;
                }
            }
        }
        if (p.distance2d(distanceTo) > TRADE_DISTANCE) {
            if (p.trade.companionTrade) {
                CompanionPartyAddon.pushTradeDone(s, false);
            } else {
                tradeStatus(s, TRADE_TOO_FAR, 0, 0);
                tradeStatus(o.session, TRADE_TOO_FAR, 0, 0);
            }
            clearTrade(p);
            clearTrade(o);
            return;
        }
        if (p.trade.companionTrade) {
            java.util.ArrayList<Item> leftOwner = new java.util.ArrayList<>();
            java.util.ArrayList<Integer> leftSlots = new java.util.ArrayList<>();
            java.util.ArrayList<Item> gainedOwner = new java.util.ArrayList<>();
            swapTradedCompanion(p, o, leftOwner, leftSlots, gainedOwner);
            saveTraders(world, p, o);
            syncOwnerAfterCompanionTrade(s, p, leftOwner, leftSlots, gainedOwner);
            CompanionPartyAddon.pushTradeDone(s, true);
            clearTrade(p);
            clearTrade(o);
            return;
        }
        if (!swapTraded(p, o)) {
            return;
        }
        saveTraders(world, p, o);
        tradeStatus(s, TRADE_COMPLETE, 0, 0);
        tradeStatus(o.session, TRADE_COMPLETE, 0, 0);
        clearTrade(p);
        clearTrade(o);
    }

    /** TradeHandler.cpp HandleAcceptTradeOpcode: both sides in one transaction. */
    private static void saveTraders(World world, Player a, Player b) {
        if (world == null || world.characters == null) {
            return;
        }
        world.characters.together(() -> {
            world.characters.save(a);
            world.characters.save(b);
        });
    }

    public static void cancelTrade(WorldSession s) {
        Player p = s == null ? null : s.player();
        if (p == null || p.trade == null) {
            return;
        }
        Player o = p.trade.partner;
        boolean companion = p.trade.companionTrade;
        if (companion) {
            CompanionPartyAddon.pushTradeDone(s, false);
        } else {
            tradeStatus(s, TRADE_CANCELED, 0, 0);
        }
        if (o != null) {
            if (!companion) {
                tradeStatus(o.session, TRADE_CANCELED, 0, 0);
            }
            clearTrade(o);
        }
        clearTrade(p);
    }

    /** Cancel an open companion trade when the companion is dismissed. */
    public static void cancelCompanionTrade(Player owner) {
        if (owner == null || owner.trade == null || !owner.trade.companionTrade) {
            return;
        }
        cancelTrade(owner.session);
    }

    private static boolean swapTraded(Player a, Player b) {
        Item[] fromA = new Item[TRADE_TRADED];
        Item[] fromB = new Item[TRADE_TRADED];
        int nA = 0;
        int nB = 0;
        for (int i = 0; i < TRADE_TRADED; i++) {
            if (a.trade.slots[i] != null) {
                fromA[nA++] = a.trade.slots[i];
            }
            if (b.trade.slots[i] != null) {
                fromB[nB++] = b.trade.slots[i];
            }
        }
        int freeA = countFree(a) + nA;
        int freeB = countFree(b) + nB;
        if (freeA < nB || freeB < nA) {
            return false;
        }
        for (int i = 0; i < nA; i++) {
            a.items.remove(Guid.low(fromA[i].guid));
        }
        for (int i = 0; i < nB; i++) {
            b.items.remove(Guid.low(fromB[i].guid));
        }
        for (int i = 0; i < nA; i++) {
            give(b, fromA[i]);
        }
        for (int i = 0; i < nB; i++) {
            give(a, fromB[i]);
        }
        int goldA = a.trade.gold;
        int goldB = b.trade.gold;
        a.setMoney(a.money - goldA + goldB);
        b.setMoney(b.money - goldB + goldA);
        if (goldA != 0 || goldB != 0) {
            sendCoinage(a);
            sendCoinage(b);
        }
        return true;
    }

    /**
     * Companion deposit: gold always moves (clamped); items in slot order until the
     * recipient's backpack is full — leftovers stay on the giver (TP-COMP-017).
     */
    private static void swapTradedCompanion(Player owner, Player snap,
                                            java.util.List<Item> leftOwner,
                                            java.util.List<Integer> leftSlots,
                                            java.util.List<Item> gainedOwner) {
        int goldOwner = Math.min(Math.max(0, owner.trade.gold), owner.money);
        int goldSnap = Math.min(Math.max(0, snap.trade.gold), snap.money);
        owner.setMoney(owner.money - goldOwner + goldSnap);
        snap.setMoney(snap.money - goldSnap + goldOwner);
        owner.trade.gold = 0;
        snap.trade.gold = 0;

        for (int i = 0; i < COMPANION_DEPOSIT_SLOTS; i++) {
            Item it = owner.trade.slots[i];
            if (it == null) {
                continue;
            }
            if (countFree(snap) <= 0) {
                break;
            }
            leftSlots.add(it.slot);
            owner.items.remove(Guid.low(it.guid));
            owner.trade.slots[i] = null;
            leftOwner.add(it);
            give(snap, it);
        }
        for (int i = 0; i < COMPANION_DEPOSIT_SLOTS; i++) {
            Item it = snap.trade.slots[i];
            if (it == null) {
                continue;
            }
            if (countFree(owner) <= 0) {
                break;
            }
            snap.items.remove(Guid.low(it.guid));
            snap.trade.slots[i] = null;
            give(owner, it);
            gainedOwner.add(it);
        }
    }

    private static void syncOwnerAfterCompanionTrade(WorldSession s, Player p,
                                                     java.util.List<Item> removed,
                                                     java.util.List<Integer> removedSlots,
                                                     java.util.List<Item> added) {
        if (s == null || p == null) {
            return;
        }
        for (int i = 0; i < removed.size(); i++) {
            Item it = removed.get(i);
            int invSlot = removedSlots.get(i);
            int field = UpdateFields.PLAYER_FIELD_INV_SLOT_HEAD + invSlot * 2;
            p.setGuid(field, 0);
            WowBuffer destroy = new WowBuffer(8);
            destroy.putU64(it.guid);
            s.send(Opcodes.SMSG_DESTROY_OBJECT, destroy.array());
            var clear = UpdateBuilder.maybeCompress(UpdateBuilder.values(p, field, field + 1));
            s.send(clear.opcode(), clear.payload());
        }
        for (Item it : added) {
            var pkt = UpdateBuilder.maybeCompress(UpdateBuilder.createItem(it, p.guid));
            s.send(pkt.opcode(), pkt.payload());
            int field = UpdateFields.PLAYER_FIELD_INV_SLOT_HEAD + it.slot * 2;
            p.setGuid(field, it.guid);
            var slot = UpdateBuilder.maybeCompress(UpdateBuilder.values(p, field, field + 1));
            s.send(slot.opcode(), slot.payload());
        }
        sendCoinage(p);
    }

    /** Backpack free slots for companion TradeUI. */
    public static int freeBagSlots(Player p) {
        return countFree(p);
    }

    private static int countFree(Player p) {
        int n = 0;
        for (int s = Player.INVENTORY_SLOT_ITEM_START; s < Player.INVENTORY_SLOT_ITEM_END; s++) {
            if (p.itemAt(0, s) == null) {
                n++;
            }
        }
        return n;
    }

    private static void give(Player p, Item it) {
        it.ownerGuid = Guid.low(p.guid);
        it.bag = 0;
        it.slot = p.firstFreeBagSlot();
        p.items.put(Guid.low(it.guid), it);
    }

    private static void clearTrade(Player p) {
        p.trade = null;
    }

    private static void sendUpdateTrade(WorldSession to, Player.TradeData view, boolean traderView) {
        if (to == null || view == null) {
            return;
        }
        WowBuffer b = new WowBuffer(32 + TRADE_SLOTS * (1 + 18 * 4));
        b.putU8(traderView ? 1 : 0);
        b.putU32(0);
        b.putU32(TRADE_SLOTS);
        b.putU32(TRADE_SLOTS);
        b.putU32(view.gold);
        b.putU32(0);
        for (int i = 0; i < TRADE_SLOTS; i++) {
            b.putU8(i);
            putTradeSlotPayload(b, view.slots[i]);
        }
        to.send(Opcodes.SMSG_TRADE_STATUS_EXTENDED, b.array());
    }

    /** trade.md filled slot: 18 × u32 (itemId…durability). */
    private static void putTradeSlotPayload(WowBuffer b, Item it) {
        if (it == null) {
            for (int j = 0; j < 18; j++) {
                b.putU32(0);
            }
            return;
        }
        b.putU32(it.entry);
        b.putU32(it.displayId);
        b.putU32(it.count);
        b.putU32(0);
        b.putU64(0);
        b.putU32(0);
        b.putU32(0);
        b.putU32(0);
        b.putU32(0);
        b.putU64(0);
        b.putU32(0);
        b.putU32(0);
        b.putU32(0);
        b.putU32(0);
        b.putU32(it.durability);
        b.putU32(it.durability);
    }

    private static void sendCoinage(Player p) {
        if (p.session == null) {
            return;
        }
        var pkt = UpdateBuilder.maybeCompress(UpdateBuilder.values(p, UpdateFields.PLAYER_FIELD_COINAGE));
        p.session.send(pkt.opcode(), pkt.payload());
    }

    private static void tradeStatus(WorldSession s, int status, long guid, int extra) {
        if (s == null) {
            return;
        }
        WowBuffer b = new WowBuffer(16);
        b.putU32(status);
        if (status == TRADE_BEGIN) {
            b.putU64(guid);
        } else if (status == TRADE_OPEN) {
            b.putU32(extra);
        }
        s.send(Opcodes.SMSG_TRADE_STATUS, b.array());
    }
}
