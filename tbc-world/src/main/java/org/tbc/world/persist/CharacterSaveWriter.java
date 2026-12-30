package org.tbc.world.persist;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.tbc.common.DbPool;
import org.tbc.world.entity.Player;

import java.sql.Connection;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Deque;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Writes to the character database off the world thread, as the async transactions of CMaNGOS. One writer thread
 * does the jobs in the order in which they were handed over, each in its own transaction. A job holds everything
 * that belongs together (see {@link #together}): all of it reaches the disk, or nothing. Whoever hands over a job
 * passes copies; nobody may touch them afterwards.
 *
 * <p>A character that is saved again before its turn is written once: the older save is dropped and the newer one
 * joins the end of the queue, so that it never overtakes a mail or an auction that was handed over earlier.
 * Of a character only the rows that changed since its last save are written, see {@link SavedRows}.
 *
 * <p>Changes when: the guarantee changes about what reaches the disk together, or in which order.
 * <p>Works with: {@link CharacterStore} (hands over a character), {@link CharacterSavePersist} (writes it),
 * {@link SavedRows} (what is on the disk already), {@link DbPool} (the connection), {@code TickMetrics} (how long it
 * took).
 */
final class CharacterSaveWriter {
    private static final Logger log = LoggerFactory.getLogger(CharacterSaveWriter.class);
    private static final int ATTEMPTS = 2;

    /** One or more statements on the connection of the transaction. {@code saved} must stay true to the tables. */
    interface Write {
        void run(Connection c, SavedRows saved) throws Exception;
    }

    /** What one transaction writes. */
    private static final class Job {
        /** In the order of handing over; a save sits under the number of its character, the rest under a new object. */
        final Map<Object, Write> writes = new LinkedHashMap<>();
        /** Characters whose rows or mail this job changes. */
        final List<Integer> touches = new ArrayList<>();
        long number;

        /** Only a save of one character: a newer save makes it superfluous. */
        boolean onlySaves(int guidLow) {
            return writes.size() == 1 && writes.containsKey(guidLow);
        }
    }

    private final DbPool chars;
    private final SavedRows saved = new SavedRows();
    /** Guards {@link #queue}, {@link #saves}, {@link #handedOver}, {@link #written} and {@link #running}. */
    private final Object lock = new Object();
    private final Deque<Job> queue = new ArrayDeque<>();
    /** Queued jobs that only save this character. */
    private final Map<Integer, Job> saves = new HashMap<>();
    private Job running;
    private long handedOver;
    private long written;
    private Thread thread;
    /** The job that {@link #together} is filling on this thread. */
    private final ThreadLocal<Job> open = new ThreadLocal<>();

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

    /** Queue a save of character {@code guidLow}. */
    void submit(int guidLow, Player copy) {
        add(guidLow, (c, saved) -> CharacterSavePersist.writeAll(c, copy, saved), guidLow);
    }

    /** Queue another write that changes rows or mail of character {@code guidLow} (0 = of nobody in particular). */
    void submit(Write write, int guidLow) {
        add(new Object(), write, guidLow);
    }

    /** The next save of this character writes all of it: its rows may have been changed by someone else. */
    void distrust(int guidLow) {
        saved.distrust(guidLow);
    }

    /** Everything that {@code work} hands over on this thread goes into one transaction. */
    void together(Runnable work) {
        if (chars == null || open.get() != null) {
            work.run();
            return;
        }
        Job job = new Job();
        open.set(job);
        try {
            work.run();
        } finally {
            open.remove();
            if (!job.writes.isEmpty()) {
                enqueue(job);
            }
        }
    }

    private void add(Object key, Write write, int guidLow) {
        if (chars == null) {
            return;
        }
        Job job = open.get();
        boolean alone = job == null;
        if (alone) {
            job = new Job();
        }
        job.writes.remove(key); // the newest copy, in the newest place
        job.writes.put(key, write);
        job.touches.add(guidLow);
        if (alone) {
            enqueue(job);
        }
    }

    private void enqueue(Job job) {
        synchronized (lock) {
            job.number = ++handedOver;
            queue.add(job);
            int only = job.touches.get(0);
            if (job.onlySaves(only)) {
                Job older = saves.put(only, job);
                if (older != null) {
                    queue.remove(older);
                }
            }
            if (thread == null) {
                thread = new Thread(this::run, "CharacterSaveWriter");
                thread.setDaemon(true);
                thread.start();
            }
            lock.notifyAll();
        }
    }

    /** Wait until everything handed over so far is written (or failed). */
    void flush() {
        long metric = org.tbc.world.world.TickMetrics.begin();
        try {
            synchronized (lock) {
                await(handedOver);
            }
        } finally {
            org.tbc.world.world.TickMetrics.end("save.flush.all", metric);
        }
    }

    /** Wait until everything handed over so far about character {@code guidLow} is written (or failed). */
    void flush(int guidLow) {
        long metric = org.tbc.world.world.TickMetrics.begin();
        try {
            synchronized (lock) {
                long last = running != null && running.touches.contains(guidLow) ? running.number : 0;
                for (Job job : queue) {
                    if (job.touches.contains(guidLow)) {
                        last = job.number;
                    }
                }
                await(last);
            }
        } finally {
            org.tbc.world.world.TickMetrics.end("save.flush.one", metric);
        }
    }

    /** Until job {@code number} and all before it are done. Call with {@link #lock} held. */
    private void await(long number) {
        while (written < number) {
            try {
                lock.wait();
            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
                return;
            }
        }
    }

    /** Jobs that are not written yet. */
    int backlog() {
        synchronized (lock) {
            return queue.size() + (running == null ? 0 : 1);
        }
    }

    private void run() {
        while (true) {
            Job job;
            synchronized (lock) {
                while (queue.isEmpty()) {
                    try {
                        lock.wait();
                    } catch (InterruptedException e) {
                        return;
                    }
                }
                job = queue.remove();
                saves.values().remove(job);
                running = job;
            }
            try {
                write(job);
            } finally {
                synchronized (lock) {
                    running = null;
                    written = job.number;
                    lock.notifyAll();
                }
            }
        }
    }

    /** A second attempt helps against a deadlock or a dropped connection. */
    private void write(Job job) {
        for (int attempt = 1; attempt <= ATTEMPTS; attempt++) {
            try {
                transaction(job);
                return;
            } catch (Exception e) {
                if (attempt == ATTEMPTS) {
                    log.warn("save of characters {} lost: {}", job.touches, e.getMessage());
                }
            }
        }
    }

    private void transaction(Job job) throws Exception {
        try (Connection c = chars.get()) {
            boolean auto = c.getAutoCommit();
            c.setAutoCommit(false);
            try {
                for (Write write : job.writes.values()) {
                    write.run(c, saved);
                }
                c.commit();
            } catch (Exception e) {
                saved.clear(); // first, for the rollback can fail too
                c.rollback();
                throw e;
            } finally {
                c.setAutoCommit(auto);
            }
        }
    }
}
