package org.tbc.world.session;

import org.tbc.common.WowBuffer;
import org.tbc.world.content.Auction;
import org.tbc.world.content.AuctionRegistry;
import org.tbc.world.entity.Guid;
import org.tbc.world.entity.Item;
import org.tbc.world.entity.Mail;
import org.tbc.world.entity.Player;
import org.tbc.world.net.wow8606.Opcodes;
import org.tbc.world.world.World;

import java.time.Instant;
import java.time.ZoneId;
import java.time.ZonedDateTime;
import java.util.List;

/**
 * How an auction ends and who hears about it (CMaNGOS AuctionEntry::UpdateBid, AuctionBidWinning,
 * AuctionHouseObject::Update and the mails of AuctionHouseMgr). Packets: spec/03-protocol/packets/auction.md
 *
 * <p>Changes when: money, items or mail go another way when somebody bids, wins, sells or cancels.
 * <p>Works with: {@link AuctionRegistry} (all that is for sale), {@link Mail} (how money and items get to their
 * owner), {@link ItemHandover} (tells a client in the game).
 */
final class AuctionSales {
    private static final long HOUR_SEC = 3600;
    private static final long MAIL_KEPT_SEC = 30L * 24 * HOUR_SEC;

    private AuctionSales() {}

    /** The price is accepted: the money moves, whoever held the bid gets it back, and a buyout ends the auction. */
    static void bid(World world, Player who, Auction auction, int price) {
        int paid = auction.buyout() != 0 ? Math.min(price, auction.buyout()) : price;
        if (auction.bidder() == who.guid) {
            ItemHandover.money(who, auction.currentBid() - paid);
        } else {
            ItemHandover.money(who, -paid);
            if (auction.bidder() != 0) {
                notifyBidder(world, auction, false);
                mail(world, auction, auction.bidder(), Mail.AUCTION_OUTBIDDED, "", auction.currentBid(), null, 0);
            }
        }
        Auction now = auction.withBid(who.guid, paid);
        if (now.soldFor(paid)) {
            won(world, now);
        } else {
            world.objectMgr.auctions.replace(now);
            notifyOwner(world, now, false);
        }
        world.characters.save(who);
    }

    /** AuctionHouseObject::Update, once a minute: the highest bidder wins, or the item goes home. */
    static void expire(World world) {
        AuctionRegistry auctions = world.objectMgr.auctions;
        for (Auction a : List.copyOf(auctions.stream().filter(a -> a.expiresMs() <= world.nowMs()).toList())) {
            world.characters.together(() -> expire(world, a));
        }
    }

    private static void expire(World world, Auction a) {
        if (a.currentBid() != 0) {
            won(world, a);
            return;
        }
        if (a.item() != null) {
            notifyOwner(world, a, false);
            mail(world, a, a.owner(), Mail.AUCTION_EXPIRED, "", 0, a.item(), 0);
        }
        world.objectMgr.auctions.remove(a);
    }

    /** The item is on its way to the bidder at once, the money to the seller an hour later. */
    private static void won(World world, Auction a) {
        if (a.owner() != 0) {
            String invoice = person(a.bidder()) + ":" + a.currentBid() + ":" + a.buyout() + ":" + a.deposit() + ":"
                    + a.cut();
            mail(world, a, a.owner(), Mail.AUCTION_SALE_PENDING,
                    invoice + ":0:" + timeBits(world.nowMs() / 1000 + HOUR_SEC), 0, null, 0);
            notifyOwner(world, a, true);
            mail(world, a, a.owner(), Mail.AUCTION_SUCCESSFUL, invoice, a.currentBid() + a.deposit() - a.cut(), null,
                    HOUR_SEC);
        }
        notifyBidder(world, a, true);
        mail(world, a, a.bidder(), Mail.AUCTION_WON, person(a.owner()) + ":" + a.currentBid() + ":" + a.buyout(), 0,
                a.item(), 0);
        world.objectMgr.auctions.remove(a);
    }

    /** The owner takes the item back; the bidder gets the money back and the owner pays the cut. */
    static void cancel(World world, Player owner, Auction a) {
        if (a.currentBid() != 0) {
            Player bidder = world.maps.playerByGuid(a.bidder());
            if (bidder != null && bidder.session != null) {
                WowBuffer data = new WowBuffer(12);
                data.putU32(a.id());
                data.putU32(a.itemEntry());
                data.putU32(a.randomProperty());
                bidder.session.send(Opcodes.SMSG_AUCTION_REMOVED_NOTIFICATION, data.array());
            }
            mail(world, a, a.bidder(), Mail.AUCTION_CANCELLED_TO_BIDDER, "", a.currentBid(), null, 0);
            ItemHandover.money(owner, -a.cut());
        }
        mail(world, a, owner.guid, Mail.AUCTION_CANCELED, "", 0, a.item(), 0);
        world.objectMgr.auctions.remove(a);
        world.characters.save(owner);
    }

    private static void mail(World world, Auction a, long receiver, int answer, String body, int money, Item item,
                             long delaySec) {
        Mail m = new Mail();
        m.id = world.characters.nextMailId();
        m.messageType = Mail.MAIL_AUCTION;
        m.sender = a.house();
        m.receiver = Guid.low(receiver);
        m.subject = a.itemEntry() + ":" + a.randomProperty() + ":" + answer;
        m.body = body;
        m.money = money;
        m.checked = Mail.MAIL_CHECK_MASK_COPIED;
        m.stationery = Mail.MAIL_STATIONERY_AUCTION;
        m.deliverTime = world.nowMs() / 1000 + delaySec;
        m.expireTime = m.deliverTime + MAIL_KEPT_SEC;
        if (item != null) {
            m.items.add(item);
        }
        world.characters.storeMail(m);
        Player live = world.maps.playerByGuid(receiver);
        if (delaySec == 0 && live != null && live.session != null) {
            WowBuffer z = new WowBuffer(4);
            z.putU32(0);
            live.session.send(Opcodes.SMSG_RECEIVED_MAIL, z.array());
        }
    }

    /** "You have been outbid" or, without an amount, "You won an auction". */
    private static void notifyBidder(World world, Auction a, boolean won) {
        Player bidder = world.maps.playerByGuid(a.bidder());
        if (bidder == null || bidder.session == null) {
            return;
        }
        WowBuffer data = new WowBuffer(32);
        data.putU32(a.house());
        data.putU32(a.id());
        data.putU64(a.bidder());
        data.putU32(won ? 0 : a.currentBid());
        data.putU32(a.outBid());
        data.putU32(a.itemEntry());
        data.putU32(a.randomProperty());
        bidder.session.send(Opcodes.SMSG_AUCTION_BIDDER_NOTIFICATION, data.array());
    }

    /** Without a bidder the client says that the auction sold or, without an amount, that it expired. */
    private static void notifyOwner(World world, Auction a, boolean sold) {
        Player owner = world.maps.playerByGuid(a.owner());
        if (owner == null || owner.session == null) {
            return;
        }
        WowBuffer data = new WowBuffer(28);
        data.putU32(a.id());
        data.putU32(a.currentBid());
        data.putU32(a.outBid());
        data.putU64(sold ? 0 : a.bidder());
        data.putU32(a.itemEntry());
        data.putU32(a.randomProperty());
        owner.session.send(Opcodes.SMSG_AUCTION_OWNER_NOTIFICATION, data.array());
    }

    /** The invoice names people by the low half of their guid: sixteen wide, hexadecimal. */
    private static String person(long guid) {
        return String.format("%16x", Guid.low(guid));
    }

    /** Util.cpp secsToTimeBitFields. */
    static int timeBits(long unixSec) {
        ZonedDateTime t = Instant.ofEpochSecond(unixSec).atZone(ZoneId.systemDefault());
        return (t.getYear() - 2000) << 24 | (t.getMonthValue() - 1) << 20 | (t.getDayOfMonth() - 1) << 14
                | (t.getDayOfWeek().getValue() % 7) << 11 | t.getHour() << 6 | t.getMinute();
    }
}
