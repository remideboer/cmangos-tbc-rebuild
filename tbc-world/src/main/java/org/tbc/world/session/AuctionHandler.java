package org.tbc.world.session;

import org.tbc.common.WowBuffer;
import org.tbc.world.content.Auction;
import org.tbc.world.content.AuctionHouses;
import org.tbc.world.content.Content;
import org.tbc.world.content.ObjectMgr;
import org.tbc.world.content.ItemTemplate;
import org.tbc.world.entity.Creature;
import org.tbc.world.entity.Guid;
import org.tbc.world.entity.Item;
import org.tbc.world.entity.Player;
import org.tbc.world.net.wow8606.Opcodes;
import org.tbc.world.world.World;

import java.util.ArrayList;
import java.util.List;
import java.util.function.BiConsumer;
import java.util.stream.Stream;

/**
 * The auction window of an auctioneer: put up for sale, search, bid, buy out and cancel, and the three lists of the
 * client. Layout: spec/03-protocol/packets/auction.md
 *
 * <p>Changes when: what a player can do in the auction window changes, or its packets. What happens when an auction
 * ends is in {@link AuctionSales}.
 * <p>Works with: {@link AuctionHouses} (which house an auctioneer belongs to, and its cut), {@link AuctionSearch}
 * (reads and applies the search form), {@link AuctionSales} (bids and endings), {@link Auction} (one thing for sale).
 */
public final class AuctionHandler {
    public static final int AUCTION_STARTED = 0;
    public static final int AUCTION_REMOVED = 1;
    public static final int AUCTION_BID_PLACED = 2;
    public static final int AUCTION_OK = 0;
    public static final int AUCTION_ERR_INVENTORY = 1;
    public static final int AUCTION_ERR_DATABASE = 2;
    public static final int AUCTION_ERR_NOT_ENOUGH_MONEY = 3;
    public static final int AUCTION_ERR_ITEM_NOT_FOUND = 4;
    public static final int AUCTION_ERR_HIGHER_BID = 5;
    public static final int AUCTION_ERR_BID_INCREMENT = 7;
    public static final int AUCTION_ERR_BID_OWN = 10;
    /** Player.h MAX_MONEY_AMOUNT. */
    public static final int MAX_MONEY_AMOUNT = 0x7FFFFFFF - 1;
    /** AuctionHouseMgr.h MIN_AUCTION_TIME = 12 hours, in seconds. */
    public static final int MIN_AUCTION_TIME_SEC = 12 * 3600;
    /** AuctionHouseMgr.h MAX_AUCTION_ITEMS_CLIENT_UI_PAGE. */
    static final int PAGE = 50;
    public static final int ITEM_FLAG_CONJURED = 0x00000002;
    public static final int EQUIP_ERR_ITEM_NOT_FOUND = 23;
    public static final int EQUIP_ERR_CANNOT_TRADE_THAT = 79;

    private AuctionHandler() {}

    public static void register(OpcodeTable t) {
        t.register(Opcodes.CMSG_AUCTION_LIST_ITEMS, AuctionHandler::listItems)
                .register(Opcodes.CMSG_AUCTION_SELL_ITEM, PacketOperation.together(AuctionHandler::sellItem))
                .register(Opcodes.CMSG_AUCTION_PLACE_BID, PacketOperation.together(AuctionHandler::placeBid))
                .register(Opcodes.CMSG_AUCTION_LIST_OWNER_ITEMS, AuctionHandler::listOwnerItems)
                .register(Opcodes.CMSG_AUCTION_LIST_BIDDER_ITEMS, AuctionHandler::listBidderItems)
                .register(Opcodes.CMSG_AUCTION_REMOVE_ITEM, PacketOperation.together(AuctionHandler::removeItem))
                .register(Opcodes.MSG_AUCTION_HELLO, AuctionHandler::hello);
    }

    public static void hello(WorldSession s, World world, WowBuffer in) {
        long guid = in.remaining() >= 8 ? in.getU64() : 0;
        Creature auctioneer = auctioneerOf(world, s.player(), guid);
        if (auctioneer != null) {
            sendHello(auctioneer, s::send);
        }
    }

    public static void sendHello(Creature c, BiConsumer<Integer, byte[]> send) {
        WowBuffer out = new WowBuffer(12);
        out.putU64(c.guid);
        out.putU32(AuctionHouses.of(c));
        send.accept(Opcodes.MSG_AUCTION_HELLO, out.array());
    }

    public static void sellItem(WorldSession s, World world, WowBuffer in) {
        if (in.remaining() < 28) {
            return;
        }
        long auctioneer = in.getU64();
        long itemGuid = in.getU64();
        int bid = in.getU32();
        int buyout = in.getU32();
        int minutes = in.getU32();
        if (bid == 0 || minutes == 0) {
            return;
        }
        Player p = s.player();
        Creature npc = auctioneerOf(world, p, auctioneer);
        if (npc == null) {
            return;
        }
        int etimeSec = minutes * 60;
        if (etimeSec != MIN_AUCTION_TIME_SEC
                && etimeSec != 2 * MIN_AUCTION_TIME_SEC
                && etimeSec != 4 * MIN_AUCTION_TIME_SEC) {
            return;
        }
        if (itemGuid == 0) {
            return;
        }
        if (bid > MAX_MONEY_AMOUNT || buyout > MAX_MONEY_AMOUNT) {
            commandResult(s, 0, AUCTION_STARTED, AUCTION_ERR_DATABASE, 0);
            return;
        }
        for (Auction a : world.objectMgr.auctions) {
            if (a.itemGuid() == itemGuid) {
                commandResult(s, 0, AUCTION_STARTED, AUCTION_ERR_INVENTORY, EQUIP_ERR_ITEM_NOT_FOUND);
                return;
            }
        }
        Item it = p.items.get(Guid.low(itemGuid));
        if (it == null) {
            commandResult(s, 0, AUCTION_STARTED, AUCTION_ERR_INVENTORY, EQUIP_ERR_ITEM_NOT_FOUND);
            return;
        }
        ItemTemplate t = world.objectMgr.item(it.entry);
        if (it.soulbound || (it.flags & ITEM_FLAG_CONJURED) != 0
                || (t != null && ((t.flags & ITEM_FLAG_CONJURED) != 0 || t.duration != 0))) {
            commandResult(s, 0, AUCTION_STARTED, AUCTION_ERR_INVENTORY, EQUIP_ERR_CANNOT_TRADE_THAT);
            return;
        }
        int house = AuctionHouses.of(npc);
        int deposit = depositCopper(t, it.count, etimeSec, house);
        if (p.money < deposit) {
            commandResult(s, 0, AUCTION_STARTED, AUCTION_ERR_NOT_ENOUGH_MONEY, 0);
            return;
        }
        ItemHandover.money(p, -deposit);
        ItemHandover.leave(p, it);
        int id = world.objectMgr.auctions.allocateId();
        String name = t != null && t.name != null ? t.name : "";
        world.objectMgr.auctions.add(new Auction(id, it.entry, p.guid, bid, buyout,
                world.nowMs() + etimeSec * 1000L, name, it.guid, 0, 0, p.accountId, it, house, deposit));
        world.characters.save(p);
        commandResult(s, id, AUCTION_STARTED, AUCTION_OK, 0);
    }

    public static void placeBid(WorldSession s, World world, WowBuffer in) {
        if (in.remaining() < 16) {
            return;
        }
        long auctioneer = in.getU64();
        int auctionId = in.getU32();
        int price = in.getU32();
        if (auctionId == 0 || price == 0) {
            return;
        }
        Player p = s.player();
        Creature npc = auctioneerOf(world, p, auctioneer);
        if (npc == null) {
            return;
        }
        Auction auction = listing(world, npc, auctionId);
        if (auction == null || auction.owner() == p.guid
                || (auction.ownerAccount() != 0 && auction.ownerAccount() == p.accountId)) {
            commandResult(s, 0, AUCTION_BID_PLACED, AUCTION_ERR_BID_OWN, 0);
            return;
        }
        if (price <= auction.currentBid()) {
            WowBuffer data = new WowBuffer(32);
            data.putU32(auction.id());
            data.putU32(AUCTION_BID_PLACED);
            data.putU32(AUCTION_ERR_HIGHER_BID);
            data.putU64(auction.bidder());
            data.putU32(auction.currentBid());
            data.putU32(auction.outBid());
            s.send(Opcodes.SMSG_AUCTION_COMMAND_RESULT, data.array());
            return;
        }
        int minNext = auction.currentBid() + auction.outBid();
        if ((price < auction.buyout() || auction.buyout() == 0) && price < minNext) {
            commandResult(s, auction.id(), AUCTION_BID_PLACED, AUCTION_ERR_BID_INCREMENT, 0);
            return;
        }
        if (price > p.money || price < auction.startBid()) {
            return;
        }
        commandResult(s, auction.id(), AUCTION_BID_PLACED, AUCTION_OK, auction.outBid());
        AuctionSales.bid(world, p, auction, price);
    }

    /** CMSG_AUCTION_LIST_ITEMS: the search of the first tab. */
    public static void listItems(WorldSession s, World world, WowBuffer in) {
        if (in.remaining() < 13) {
            return;
        }
        Creature npc = auctioneerOf(world, s.player(), in.getU64());
        AuctionSearch search = AuctionSearch.read(world, in);
        if (npc == null || search == null) {
            return;
        }
        List<Auction> hits = search.in(world, s.player(), listings(world, npc));
        if (search.everything()) {
            sendList(s, world, Opcodes.SMSG_AUCTION_LIST_RESULT, hits, hits.size());
        } else {
            sendPage(s, world, Opcodes.SMSG_AUCTION_LIST_RESULT, hits, search.from());
        }
    }

    /** CMSG_AUCTION_LIST_OWNER_ITEMS — owner's rows only. auction.md SMSG_AUCTION_OWNER_LIST_RESULT. */
    public static void listOwnerItems(WorldSession s, World world, WowBuffer in) {
        if (in.remaining() < 12) {
            return;
        }
        Player p = s.player();
        Creature npc = auctioneerOf(world, p, in.getU64());
        int from = in.getU32();
        if (npc == null) {
            return;
        }
        sendPage(s, world, Opcodes.SMSG_AUCTION_OWNER_LIST_RESULT,
                listings(world, npc).filter(a -> a.owner() == p.guid).toList(), from);
    }

    /** CMSG_AUCTION_LIST_BIDDER_ITEMS — current bids. auction.md SMSG_AUCTION_BIDDER_LIST_RESULT. */
    public static void listBidderItems(WorldSession s, World world, WowBuffer in) {
        if (in.remaining() < 16) {
            return;
        }
        Player p = s.player();
        Creature npc = auctioneerOf(world, p, in.getU64());
        int from = in.getU32();
        int outbidCount = in.getU32();
        if (in.remaining() != outbidCount * 4) {
            outbidCount = 0;
        }
        if (npc == null) {
            return;
        }
        List<Auction> hits = new ArrayList<>();
        for (int i = 0; i < outbidCount; i++) {
            Auction lost = listing(world, npc, in.getU32());
            if (lost != null && lost.bidder() != p.guid) {
                hits.add(lost);
            }
        }
        List<Auction> bids = listings(world, npc).filter(a -> a.bidder() == p.guid).toList();
        for (int i = from; i < bids.size() && hits.size() < PAGE; i++) {
            hits.add(bids.get(i));
        }
        sendList(s, world, Opcodes.SMSG_AUCTION_BIDDER_LIST_RESULT, hits, Math.max(hits.size(), bids.size()));
    }

    /** CMSG_AUCTION_REMOVE_ITEM — owner cancel. auction.md AUCTION_REMOVED; item + bidder refund by mail. */
    public static void removeItem(WorldSession s, World world, WowBuffer in) {
        if (in.remaining() < 12) {
            return;
        }
        Player p = s.player();
        Creature npc = auctioneerOf(world, p, in.getU64());
        if (npc == null) {
            return;
        }
        Auction auction = listing(world, npc, in.getU32());
        if (auction == null || auction.owner() != p.guid) {
            commandResult(s, 0, AUCTION_REMOVED, AUCTION_ERR_DATABASE, 0);
            return;
        }
        if (auction.itemGuid() == 0 || auction.itemEntry() == 0) {
            commandResult(s, 0, AUCTION_REMOVED, AUCTION_ERR_INVENTORY, EQUIP_ERR_ITEM_NOT_FOUND);
            return;
        }
        if (p.money < auction.cut()) {
            return;
        }
        AuctionSales.cancel(world, p, auction);
        commandResult(s, auction.id(), AUCTION_REMOVED, AUCTION_OK, 0);
    }

    /** The listings that the customers of this auctioneer share. */
    private static Stream<Auction> listings(World world, Creature npc) {
        AuctionHouses.Side side = AuctionHouses.side(AuctionHouses.of(npc));
        return world.objectMgr.auctions.stream().filter(a -> AuctionHouses.side(a.house()) == side);
    }

    private static Auction listing(World world, Creature npc, int id) {
        return world.objectMgr.auctions.find(id, AuctionHouses.side(AuctionHouses.of(npc)));
    }

    private static void sendPage(WorldSession s, World world, int opcode, List<Auction> hits, int from) {
        sendList(s, world, opcode, hits.stream().skip(Integer.toUnsignedLong(from)).limit(PAGE).toList(), hits.size());
    }

    private static void sendList(WorldSession s, World world, int opcode, List<Auction> hits, int total) {
        WowBuffer out = new WowBuffer(256);
        out.putU32(hits.size());
        for (Auction a : hits) {
            putRow(out, a, world.nowMs());
        }
        out.putU32(total);
        out.putU32(Content.AUCTION_LIST_DELAY_MS);
        s.send(opcode, out.array());
    }

    /** CMaNGOS AuctionHouseObject::Update. world-loop.md WUPDATE_AUCTIONS. */
    public static void expire(World world) {
        if (world == null || world.objectMgr == null) {
            return;
        }
        AuctionSales.expire(world);
    }

    static Creature auctioneerOf(World world, Player p, long guid) {
        return world.content.npcs.find(p, world.map(p.mapId, p.instanceId), guid, Content.UNIT_NPC_FLAG_AUCTIONEER);
    }

    static int depositCopper(ItemTemplate t, int count, int etimeSec, int house) {
        int sell = t == null ? 0 : t.sellPrice;
        float deposit = (float) sell * count * (etimeSec / (float) MIN_AUCTION_TIME_SEC);
        deposit = deposit * AuctionHouses.depositPercent(house) * 3.0f / 100.0f;
        if (deposit < 0) {
            deposit = 0;
        }
        return (int) deposit;
    }

    static void commandResult(WorldSession s, int auctionId, int action, int error, int extra) {
        WowBuffer data = new WowBuffer(24);
        data.putU32(auctionId);
        data.putU32(action);
        data.putU32(error);
        if (error == AUCTION_OK && action == AUCTION_BID_PLACED) {
            data.putU32(extra);
        } else if (error == AUCTION_ERR_INVENTORY) {
            data.putU32(extra);
        }
        s.send(Opcodes.SMSG_AUCTION_COMMAND_RESULT, data.array());
    }

    static void putRow(WowBuffer out, Auction a, long nowMs) {
        Item it = a.item();
        out.putU32(a.id());
        out.putU32(a.itemEntry());
        for (int i = 0; i < 6; i++) {
            out.putU32(it == null ? 0 : it.enchantIn(i));
            out.putU32(0);
            out.putU32(0);
        }
        out.putU32(a.randomProperty());
        out.putU32(it == null ? 0 : it.propertySeed);
        out.putU32(it == null ? 1 : it.count);
        out.putU32(it == null ? 0 : it.charges[0]);
        out.putU32(0);
        out.putU64(a.owner());
        out.putU32(a.startBid());
        out.putU32(a.currentBid() == 0 ? 0 : a.outBid());
        out.putU32(a.buyout());
        out.putU32((int) Math.max(0, a.expiresMs() - nowMs));
        out.putU64(a.bidder());
        out.putU32(a.currentBid());
    }
}
