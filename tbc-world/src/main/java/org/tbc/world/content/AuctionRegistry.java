package org.tbc.world.content;

import java.util.ArrayList;
import java.util.Iterator;
import java.util.List;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.stream.Stream;

/**
 * Runtime auction house listings (separate from static item/creature catalogs).
 * Owns allocation of auction ids and list mutation used by {@code AuctionHandler}. What changes goes to the
 * {@link Store} at once, so that a listing and its item survive a restart.
 */
public final class AuctionRegistry implements Iterable<Auction> {
    /** Where listings are kept while the server is down. */
    public interface Store {
        void save(Auction auction);

        void delete(int id);
    }

    private static final Store NOWHERE = new Store() {
        @Override
        public void save(Auction auction) {
            // In-memory worlds keep nothing.
        }

        @Override
        public void delete(int id) {
            // In-memory worlds keep nothing.
        }
    };

    private final List<Auction> listings = new ArrayList<>();
    private final AtomicInteger nextId = new AtomicInteger(2);
    private Store store = NOWHERE;

    /** From now on every change is kept in {@code where}; {@code kept} is what it still had. */
    public void restore(Store where, List<Auction> kept) {
        store = where;
        listings.addAll(kept);
        kept.forEach(a -> nextId.accumulateAndGet(a.id() + 1, Math::max));
    }

    public int allocateId() {
        return nextId.getAndIncrement();
    }

    public void add(Auction auction) {
        listings.add(auction);
        store.save(auction);
    }

    public boolean isEmpty() {
        return listings.isEmpty();
    }

    public int size() {
        return listings.size();
    }

    /** The listing with this id in the houses of one side, or null. */
    public Auction find(int id, AuctionHouses.Side side) {
        return stream().filter(a -> a.id() == id && AuctionHouses.side(a.house()) == side).findFirst().orElse(null);
    }

    /** The same listing with a new bid. */
    public void replace(Auction auction) {
        listings.replaceAll(a -> a.id() == auction.id() ? auction : a);
        store.save(auction);
    }

    public void remove(Auction auction) {
        listings.removeIf(a -> a.id() == auction.id());
        store.delete(auction.id());
    }

    public Stream<Auction> stream() {
        return listings.stream();
    }

    @Override
    public Iterator<Auction> iterator() {
        return listings.iterator();
    }
}
