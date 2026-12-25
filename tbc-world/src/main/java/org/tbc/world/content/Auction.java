package org.tbc.world.content;

import org.tbc.world.entity.Item;

/** One listing of an auction house (CMaNGOS AuctionEntry). {@code expiresMs} is a moment on the world clock. */
public record Auction(int id, int itemEntry, long owner, int startBid, int buyout, long expiresMs, String name,
                      long itemGuid, long bidder, int currentBid, int ownerAccount, Item item, int house,
                      int deposit) {
    public Auction(int id, int itemEntry, long owner, int startBid, int buyout, int timeLeftMs, String name) {
        this(id, itemEntry, owner, startBid, buyout, System.currentTimeMillis() + timeLeftMs, name, 0, 0, 0, 0, null,
                AuctionHouses.STORMWIND, 0);
    }

    public Auction(int id, int itemEntry, long owner, int startBid, int buyout, int timeLeftMs, String name,
                   long itemGuid, long bidder, int currentBid, int ownerAccount) {
        this(id, itemEntry, owner, startBid, buyout, System.currentTimeMillis() + timeLeftMs, name, itemGuid, bidder,
                currentBid, ownerAccount, new Item(itemGuid, itemEntry), AuctionHouses.STORMWIND, 0);
    }

    public Auction withBid(long who, int bid) {
        return new Auction(id, itemEntry, owner, startBid, buyout, expiresMs, name, itemGuid, who, bid, ownerAccount,
                item, house, deposit);
    }

    public int randomProperty() {
        return item == null ? 0 : item.randomProperty;
    }

    /** AuctionEntry::GetAuctionOutBid: how much more the next bid must be at least. */
    public int outBid() {
        return Math.max(1, currentBid / 100 * 5);
    }

    /** AuctionEntry::GetAuctionCut. */
    public int cut() {
        return (int) ((long) AuctionHouses.cutPercent(house) * currentBid / 100);
    }

    public boolean soldFor(int price) {
        return buyout != 0 && price >= buyout;
    }
}
