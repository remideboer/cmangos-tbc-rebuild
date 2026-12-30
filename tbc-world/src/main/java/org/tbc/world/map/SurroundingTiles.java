package org.tbc.world.map;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.PriorityBlockingQueue;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.concurrent.atomic.AtomicIntegerArray;
import java.util.concurrent.atomic.AtomicLong;
import java.util.concurrent.locks.Condition;
import java.util.concurrent.locks.ReentrantLock;

/**
 * Reads the ground, buildings and routes around players on a thread of its own, so that the world tick does not wait for
 * the disk. Who stands where they are not read yet waits; nobody is told "nothing there". Before {@link #start} every
 * place counts as read, and a question reads what it needs itself. See docs/features/building-files.md.
 */
public final class SurroundingTiles {
    public static final String THREAD = "building-files";
    /** What a player sees or strikes lies within this distance, and so does what sees or strikes the player. */
    public static final float PLAYER_YARDS = 200f;
    public static final float CREATURE_YARDS = 100f;
    private static final int SIDE = 64;
    private static final int AHEAD = 1;
    private static final int NEEDED = 2;
    private static final int READ = 3;

    /** Reads everything of one tile. */
    @FunctionalInterface
    public interface Source {
        void read(int mapId, int x, int y);
    }

    private static final Logger log = LoggerFactory.getLogger(SurroundingTiles.class);

    private final Source files;
    private final Map<Integer, AtomicIntegerArray> maps = new ConcurrentHashMap<>();
    private final PriorityBlockingQueue<Job> jobs = new PriorityBlockingQueue<>();
    private final AtomicLong order = new AtomicLong();
    /** Fair: a tick that begins comes before the next tile. */
    private final ReentrantLock routes = new ReentrantLock(true);
    private final Condition tickEnded = routes.newCondition();
    private long ticks;
    private long lastAhead;
    /** Someone waits for the tile that the reader has in hand. */
    private volatile boolean needed;
    private volatile boolean started;

    public SurroundingTiles(Source files) {
        this.files = files;
    }

    /** What {@link #start()} reads with. */
    public Source files() {
        return files;
    }

    public void start() {
        start(files);
    }

    public void start(Source source) {
        if (started) {
            throw new IllegalStateException("started before");
        }
        started = true;
        Thread reader = new Thread(() -> readOn(source), THREAD);
        reader.setDaemon(true);
        reader.start();
    }

    /** True when all within {@code yards} is read. Otherwise that comes first now; ask again later. */
    public boolean ready(int mapId, float x, float y, float yards) {
        return !started || ask(mapId, tile(x + yards), tile(x - yards), tile(y + yards), tile(y - yards), NEEDED);
    }

    /** The tile of a player and the eight around it, for when there is nothing more urgent. */
    public void ahead(int mapId, float x, float y) {
        if (started) {
            ask(mapId, tile(x) - 1, tile(x) + 1, tile(y) - 1, tile(y) + 1, AHEAD);
        }
    }

    /** The world tick has the routes to itself. It waits first for the one tile that is being loaded, if any. */
    public void duringTick(Runnable tick) {
        routes.lock();
        try {
            tick.run();
        } finally {
            ticks++;
            tickEnded.signalAll();
            routes.unlock();
        }
    }

    /**
     * For {@link Source}: loads the routes of a tile while the world does not use them. The library answers nobody during
     * that time. What lies ahead waits for the end of a tick, one tile each time; where someone waits it goes on at once.
     */
    public void betweenTicks(Runnable load) {
        routes.lock();
        try {
            while (!needed && ticks == lastAhead) {
                tickEnded.awaitUninterruptibly();
            }
            if (!needed) {
                lastAhead = ticks;
            }
            load.run();
        } finally {
            routes.unlock();
        }
    }

    private boolean ask(int mapId, int fromX, int toX, int fromY, int toY, int want) {
        AtomicIntegerArray states = maps.computeIfAbsent(mapId, k -> new AtomicIntegerArray(SIDE * SIDE));
        boolean all = true;
        List<int[]> asked = null;
        for (int x = Math.max(0, fromX); x <= Math.min(SIDE - 1, toX); x++) {
            for (int y = Math.max(0, fromY); y <= Math.min(SIDE - 1, toY); y++) {
                int state = states.get(x * SIDE + y);
                all &= state == READ;
                if (state < want && states.compareAndSet(x * SIDE + y, state, want)) {
                    asked = asked == null ? new ArrayList<>() : asked;
                    asked.add(new int[] {x, y});
                }
            }
        }
        if (asked != null) {
            Group group = new Group(mapId, want == NEEDED, asked.size(), new AtomicInteger(asked.size()), new AtomicLong());
            asked.forEach(at -> jobs.add(new Job(group, at[0], at[1], order.incrementAndGet())));
        }
        return all;
    }

    private void readOn(Source source) {
        try {
            while (true) {
                read(source, jobs.take());
            }
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
        }
    }

    private void read(Source source, Job job) {
        Group group = job.group;
        AtomicIntegerArray states = maps.get(group.mapId);
        int at = job.x * SIDE + job.y;
        long start = System.nanoTime();
        if (states.get(at) != READ) {
            needed = group.needed;
            try {
                source.read(group.mapId, job.x, job.y);
            } catch (RuntimeException | Error e) {
                log.warn("Building files: tile {},{} of map {} not read", job.x, job.y, group.mapId, e);
            } finally {
                states.set(at, READ); // whoever waits here goes on; a question reads again what failed
            }
        }
        long spent = group.nanos.addAndGet(System.nanoTime() - start);
        if (group.left.decrementAndGet() == 0) {
            log.info("Building files: map {}, {} tiles up to {},{} {}, read in {} ms by {}", group.mapId, group.tiles,
                    job.x, job.y, group.needed ? "where someone waits" : "ahead", spent / 1_000_000,
                    Thread.currentThread().getName());
        }
    }

    private static int tile(float world) {
        return (int) (32 - world / Terrain.SIZE_OF_GRIDS);
    }

    private record Group(int mapId, boolean needed, int tiles, AtomicInteger left, AtomicLong nanos) {
    }

    private record Job(Group group, int x, int y, long order) implements Comparable<Job> {
        @Override
        public int compareTo(Job o) {
            return group.needed != o.group.needed ? (group.needed ? -1 : 1) : Long.compare(order, o.order);
        }
    }
}
