package org.tbc.world.content;

import java.util.ArrayList;
import java.util.Iterator;
import java.util.List;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.function.Predicate;
import java.util.stream.Stream;

/**
 * Runtime auction house listings (separate from static item/creature catalogs).
 * Owns allocation of auction ids and list mutation used by {@code AuctionHandler}.
 */
public final class AuctionRegistry implements Iterable<ObjectMgr.Auction> {
    private final List<ObjectMgr.Auction> listings = new ArrayList<>();
    private final AtomicInteger nextId = new AtomicInteger(2);

    public int allocateId() {
        return nextId.getAndIncrement();
    }

    public void add(ObjectMgr.Auction auction) {
        listings.add(auction);
    }

    public boolean isEmpty() {
        return listings.isEmpty();
    }

    public int size() {
        return listings.size();
    }

    public ObjectMgr.Auction get(int index) {
        return listings.get(index);
    }

    public void set(int index, ObjectMgr.Auction auction) {
        listings.set(index, auction);
    }

    public void remove(int index) {
        listings.remove(index);
    }

    public boolean removeIf(Predicate<ObjectMgr.Auction> filter) {
        return listings.removeIf(filter);
    }

    public Stream<ObjectMgr.Auction> stream() {
        return listings.stream();
    }

    @Override
    public Iterator<ObjectMgr.Auction> iterator() {
        return listings.iterator();
    }
}
