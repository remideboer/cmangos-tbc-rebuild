package org.tbc.world.content;

import org.tbc.world.entity.Item;

/** Runtime auction house listing (CMaNGOS auction house). */
public record Auction(int id, int itemEntry, long owner, int startBid, int buyout, int timeLeftMs, String name,
                      long itemGuid, long bidder, int currentBid, int ownerAccount, Item item) {
    public Auction(int id, int itemEntry, long owner, int startBid, int buyout, int timeLeftMs, String name) {
        this(id, itemEntry, owner, startBid, buyout, timeLeftMs, name, 0, 0, 0, 0, null);
    }

    public Auction(int id, int itemEntry, long owner, int startBid, int buyout, int timeLeftMs, String name,
                   long itemGuid, long bidder, int currentBid, int ownerAccount) {
        this(id, itemEntry, owner, startBid, buyout, timeLeftMs, name, itemGuid, bidder, currentBid, ownerAccount,
                new Item(itemGuid, itemEntry));
    }
}
