package org.tbc.world.world;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.util.Arrays;
import java.util.LinkedHashMap;
import java.util.Map;

/**
 * World tick diagnostics (conf {@code TickMetrics = 1}): per tick the total and a breakdown by
 * {@link WorldTicker} step plus nested sections (companion AI, character saves, packet log); a warning with the
 * breakdown for a tick over {@code TickMetrics.WarnMs} (default 100 ms); every {@code TickMetrics.ReportSec}
 * (default 60 s) p50 / p95 / p99 / max of the tick and the section totals. World thread only; off = one branch.
 *
 * <p>Changes when: something else about the speed of the server has to be measured or reported.
 * <p>Works with: {@link WorldTicker} (marks the steps of a tick), {@code CharacterSaveWriter} and
 * {@code OutboundPacketTrace} (sections within them), {@link WorldBootstrap} (switches it on).
 */
public final class TickMetrics {
    private static final Logger log = LoggerFactory.getLogger(TickMetrics.class);
    private static final int WINDOW = 4096;

    private static volatile boolean enabled;
    private static int warnMs = 100;
    private static long reportNs = 60_000_000_000L;

    private static long tickStart;
    /** Tick sections are world-thread state; other threads go to {@link #background}. */
    private static volatile Thread worldThread;
    private static final java.util.concurrent.ConcurrentHashMap<String, java.util.concurrent.atomic.AtomicLongArray>
            background = new java.util.concurrent.ConcurrentHashMap<>();
    private static final Map<String, long[]> tickSections = new LinkedHashMap<>();
    private static final Map<String, long[]> windowSections = new LinkedHashMap<>();
    private static final long[] durations = new long[WINDOW];
    private static int count;
    private static long windowStart;
    private static long slowTicks;
    private static int ticksSincePublish;
    /** Last published state for other threads (debug MCP); rebuilt on the world thread about once a second. */
    private static volatile String published = "{\"enabled\":false}";
    private static volatile String lastWindow = "null";
    private static final java.util.ArrayDeque<String> recentSlow = new java.util.ArrayDeque<>();
    private static final int RECENT_SLOW = 20;

    private TickMetrics() {
    }

    public static void configure(boolean on, int warnMillis, int reportSeconds) {
        enabled = on;
        warnMs = warnMillis > 0 ? warnMillis : 100;
        reportNs = (reportSeconds > 0 ? reportSeconds : 60) * 1_000_000_000L;
        reset();
        if (on) {
            log.info("tick metrics on: warn > {} ms, report every {} s", warnMs, reportNs / 1_000_000_000L);
        }
    }

    public static boolean enabled() {
        return enabled;
    }

    /** @return a start stamp for {@link #end}, 0 when off. */
    public static long begin() {
        return enabled ? System.nanoTime() : 0L;
    }

    /** Adds the time since {@code start} to section {@code name} of the current tick (count + ns). */
    public static void end(String name, long start) {
        if (start == 0L || !enabled) {
            return;
        }
        long ns = System.nanoTime() - start;
        if (Thread.currentThread() != worldThread) {
            // count, total ns, max ns — e.g. CharacterSaveWriter's DB writes; before the first tick: boot
            String key = worldThread == null ? "boot." + name : name;
            java.util.concurrent.atomic.AtomicLongArray b =
                    background.computeIfAbsent(key, k -> new java.util.concurrent.atomic.AtomicLongArray(3));
            b.incrementAndGet(0);
            b.addAndGet(1, ns);
            b.accumulateAndGet(2, ns, Math::max);
            return;
        }
        long[] s = tickSections.computeIfAbsent(name, k -> new long[2]);
        s[0]++;
        s[1] += ns;
    }

    static void tickBegin() {
        if (enabled) {
            worldThread = Thread.currentThread();
            tickStart = System.nanoTime();
            tickSections.clear();
            if (windowStart == 0L) {
                windowStart = tickStart;
            }
        }
    }

    static void tickEnd() {
        if (!enabled || tickStart == 0L) {
            return;
        }
        long now = System.nanoTime();
        long total = now - tickStart;
        durations[count % WINDOW] = total;
        count++;
        for (Map.Entry<String, long[]> e : tickSections.entrySet()) {
            long[] w = windowSections.computeIfAbsent(e.getKey(), k -> new long[3]);
            w[0] += e.getValue()[0];
            w[1] += e.getValue()[1];
            w[2] = Math.max(w[2], e.getValue()[1]);
        }
        if (total > warnMs * 1_000_000L) {
            slowTicks++;
            String line = breakdown(tickSections);
            log.warn("slow tick {} ms: {}", ms(total), line);
            if (recentSlow.size() == RECENT_SLOW) {
                recentSlow.removeFirst();
            }
            recentSlow.addLast(java.time.LocalTime.now().withNano(0) + " " + ms(total) + " ms: " + line);
        }
        if (++ticksSincePublish >= 20) {
            publish(now);
        }
        if (now - windowStart >= reportNs) {
            publish(now);
            lastWindow = published;
            report();
            windowStart = now;
        }
    }

    /** p50, p95, p99, max of the ticks in the window, in ns. */
    static long[] percentiles() {
        int n = Math.min(count, WINDOW);
        if (n == 0) {
            return new long[4];
        }
        long[] d = Arrays.copyOf(durations, n);
        Arrays.sort(d);
        return new long[] {d[(int) (n * 0.50)], d[Math.min(n - 1, (int) (n * 0.95))],
                d[Math.min(n - 1, (int) (n * 0.99))], d[n - 1]};
    }

    private static void publish(long now) {
        ticksSincePublish = 0;
        long[] p = percentiles();
        StringBuilder b = new StringBuilder(512);
        b.append("{\"enabled\":true,\"windowSec\":").append((now - windowStart) / 1_000_000_000L)
                .append(",\"ticks\":").append(Math.min(count, WINDOW))
                .append(",\"p50Ms\":").append(ms(p[0])).append(",\"p95Ms\":").append(ms(p[1]))
                .append(",\"p99Ms\":").append(ms(p[2])).append(",\"maxMs\":").append(ms(p[3]))
                .append(",\"slowTicks\":").append(slowTicks).append(",\"warnMs\":").append(warnMs)
                .append(",\"sections\":{");
        boolean first = true;
        for (Map.Entry<String, long[]> e : windowSections.entrySet()) {
            if (!first) {
                b.append(',');
            }
            first = false;
            long[] w = e.getValue();
            b.append('"').append(e.getKey()).append("\":{\"count\":").append(w[0]).append(",\"totalMs\":")
                    .append(ms(w[1])).append(",\"maxTickMs\":").append(ms(w[2])).append('}');
        }
        b.append("},\"background\":{");
        first = true;
        for (Map.Entry<String, java.util.concurrent.atomic.AtomicLongArray> e : background.entrySet()) {
            if (!first) {
                b.append(',');
            }
            first = false;
            java.util.concurrent.atomic.AtomicLongArray w = e.getValue();
            b.append('"').append(e.getKey()).append("\":{\"count\":").append(w.get(0)).append(",\"totalMs\":")
                    .append(ms(w.get(1))).append(",\"maxMs\":").append(ms(w.get(2))).append('}');
        }
        b.append("},\"recentSlow\":[");
        first = true;
        for (String r : recentSlow) {
            if (!first) {
                b.append(',');
            }
            first = false;
            b.append('"').append(r.replace("\\", "\\\\").replace("\"", "\\\"")).append('"');
        }
        b.append("]}");
        published = b.toString();
    }

    /** Thread-safe: the state published by the world thread (JSON). */
    public static String snapshotJson() {
        if (!enabled) {
            return "{\"enabled\":false,\"hint\":\"set TickMetrics = 1 and restart the world\"}";
        }
        return "{\"current\":" + published + ",\"lastWindow\":" + lastWindow + "}";
    }

    private static void report() {
        long[] p = percentiles();
        StringBuilder sb = new StringBuilder();
        for (Map.Entry<String, long[]> e : windowSections.entrySet()) {
            long[] w = e.getValue();
            sb.append(e.getKey()).append('=').append(ms(w[1])).append("ms/").append(w[0])
                    .append("x(max ").append(ms(w[2])).append("ms) ");
        }
        log.info("tick report: {} ticks, p50 {} p95 {} p99 {} max {} ms, slow {}; {}", Math.min(count, WINDOW),
                ms(p[0]), ms(p[1]), ms(p[2]), ms(p[3]), slowTicks, sb.toString().trim());
        count = 0;
        slowTicks = 0;
        windowSections.clear();
    }

    private static String breakdown(Map<String, long[]> sections) {
        StringBuilder sb = new StringBuilder();
        for (Map.Entry<String, long[]> e : sections.entrySet()) {
            if (sb.length() > 0) {
                sb.append(", ");
            }
            sb.append(e.getKey()).append(' ').append(ms(e.getValue()[1]));
            if (e.getValue()[0] > 1) {
                sb.append(" (").append(e.getValue()[0]).append("x)");
            }
        }
        return sb.toString();
    }

    private static String ms(long ns) {
        return String.format(java.util.Locale.ROOT, "%.1f", ns / 1_000_000.0);
    }

    static void reset() {
        tickStart = 0L;
        worldThread = null;
        tickSections.clear();
        windowSections.clear();
        count = 0;
        slowTicks = 0;
        windowStart = 0L;
        ticksSincePublish = 0;
        recentSlow.clear();
        background.clear();
        published = "{\"enabled\":" + enabled + "}";
        lastWindow = "null";
    }

    /** Names recorded off the world thread (tests). */
    static java.util.Set<String> backgroundNames() {
        return java.util.Set.copyOf(background.keySet());
    }

    /** Section totals of the last tick (tests / benchmarks): name → {count, ns}. */
    public static Map<String, long[]> lastTick() {
        return Map.copyOf(tickSections);
    }
}
