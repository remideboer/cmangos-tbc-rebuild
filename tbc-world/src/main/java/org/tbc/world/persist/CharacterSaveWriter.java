package org.tbc.world.persist;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.tbc.common.DbPool;
import org.tbc.world.entity.Player;

import java.sql.Connection;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.LinkedBlockingQueue;

/**
 * Character saves off the world thread. The world thread hands over a detached copy (PlayerPersist.copy) of the
 * character; one writer thread runs CharacterSavePersist.writeAll on it in a transaction. Saves of the same
 * character are coalesced (the newest copy wins) and written in order. {@link #flush} blocks until everything
 * handed over so far is on disk; CharacterStore calls it before any other direct character-table access.
 */
final class CharacterSaveWriter {
    private static final Logger log = LoggerFactory.getLogger(CharacterSaveWriter.class);

    private final DbPool chars;
    private final Map<Integer, Player> pending = new ConcurrentHashMap<>();
    private final LinkedBlockingQueue<Integer> queue = new LinkedBlockingQueue<>();
    private final Object idle = new Object();
    private int inFlight;
    /** Character the writer thread is writing now, 0 = none. Guarded by {@link #idle}. */
    private int writing;
    private volatile Thread thread;

    private static final Map<DbPool, CharacterSaveWriter> BY_POOL =
            java.util.Collections.synchronizedMap(new java.util.WeakHashMap<>());

    private CharacterSaveWriter(DbPool chars) {
        this.chars = chars;
    }

    /** One writer per character database, shared by every CharacterStore on it (a new store sees queued saves). */
    static CharacterSaveWriter forPool(DbPool chars) {
        if (chars == null) {
            return new CharacterSaveWriter(null);
        }
        return BY_POOL.computeIfAbsent(chars, CharacterSaveWriter::new);
    }

    /** Queue {@code copy} (must not be touched by anyone else afterwards) for character {@code guidLow}. */
    void submit(int guidLow, Player copy) {
        if (chars == null) {
            return;
        }
        start();
        synchronized (idle) {
            if (pending.put(guidLow, copy) == null) {
                inFlight++;
                queue.add(guidLow);
            }
        }
    }

    /** Wait until every save submitted so far is written (or failed). */
    void flush() {
        long metric = org.tbc.world.world.TickMetrics.begin();
        try {
            flushAll();
        } finally {
            org.tbc.world.world.TickMetrics.end("save.flush.all", metric);
        }
    }

    private void flushAll() {
        synchronized (idle) {
            while (inFlight > 0) {
                try {
                    idle.wait(100);
                } catch (InterruptedException e) {
                    Thread.currentThread().interrupt();
                    return;
                }
            }
        }
    }

    /**
     * Only character {@code guidLow} on disk, without waiting for the rest of the queue: a queued copy is written
     * on the calling thread now; a copy the writer is busy with is waited for.
     */
    void flush(int guidLow) {
        long metric = org.tbc.world.world.TickMetrics.begin();
        try {
            flushOne(guidLow);
        } finally {
            org.tbc.world.world.TickMetrics.end("save.flush.one", metric);
        }
    }

    private void flushOne(int guidLow) {
        Player stolen;
        synchronized (idle) {
            while (writing == guidLow) {
                try {
                    idle.wait(100);
                } catch (InterruptedException e) {
                    Thread.currentThread().interrupt();
                    return;
                }
            }
            stolen = pending.remove(guidLow);
            if (stolen != null) {
                writing = guidLow; // the writer skips the stale queue entry; others wait for this write
            }
        }
        if (stolen == null) {
            return;
        }
        try {
            write(stolen);
        } finally {
            synchronized (idle) {
                writing = 0;
                inFlight--;
                idle.notifyAll();
            }
        }
    }

    int backlog() {
        synchronized (idle) {
            return inFlight;
        }
    }

    private synchronized void start() {
        if (thread != null) {
            return;
        }
        Thread t = new Thread(this::run, "CharacterSaveWriter");
        t.setDaemon(true);
        thread = t;
        t.start();
    }

    private void run() {
        while (true) {
            int guid;
            try {
                guid = queue.take();
            } catch (InterruptedException e) {
                return;
            }
            Player copy;
            synchronized (idle) {
                while (writing == guid) { // flush(guid) is writing it on another thread
                    try {
                        idle.wait(100);
                    } catch (InterruptedException e) {
                        return;
                    }
                }
                copy = pending.remove(guid);
                if (copy == null) {
                    continue; // taken by flush(guid), which also counted it down
                }
                writing = guid;
            }
            try {
                write(copy);
            } finally {
                synchronized (idle) {
                    writing = 0;
                    inFlight--;
                    idle.notifyAll();
                }
            }
        }
    }

    private void write(Player p) {
        try (Connection c = chars.get()) {
            boolean auto = c.getAutoCommit();
            c.setAutoCommit(false);
            try {
                CharacterSavePersist.writeAll(c, p);
            } catch (Exception e) {
                try {
                    c.rollback();
                } catch (Exception ignored) {
                }
                log.warn("save {}", e.getMessage());
            } finally {
                try {
                    c.setAutoCommit(auto);
                } catch (Exception ignored) {
                }
            }
        } catch (Exception e) {
            log.warn("save {}", e.getMessage());
        }
    }
}
