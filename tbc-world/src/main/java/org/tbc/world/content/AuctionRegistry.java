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
public final class AuctionRegistry implements Iterable<Auction> {
    private final List<Auction> listings = new ArrayList<>();
    private final AtomicInteger nextId = new AtomicInteger(2);

    public int allocateId() {
        return nextId.getAndIncrement();
    }

    public void add(Auction auction) {
        listings.add(auction);
    }

    public boolean isEmpty() {
        return listings.isEmpty();
    }

    public int size() {
        return listings.size();
    }

    public Auction get(int index) {
        return listings.get(index);
    }

    public void set(int index, Auction auction) {
        listings.set(index, auction);
    }

    public void remove(int index) {
        listings.remove(index);
    }

    public boolean removeIf(Predicate<Auction> filter) {
        return listings.removeIf(filter);
    }

    public Stream<Auction> stream() {
        return listings.stream();
    }

    @Override
    public Iterator<Auction> iterator() {
        return listings.iterator();
    }
}
