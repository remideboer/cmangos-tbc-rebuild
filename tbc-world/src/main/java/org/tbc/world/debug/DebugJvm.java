package org.tbc.world.debug;

import java.lang.management.GarbageCollectorMXBean;
import java.lang.management.ManagementFactory;
import java.lang.management.MemoryUsage;
import java.lang.management.ThreadInfo;
import java.lang.management.ThreadMXBean;
import java.util.Locale;

/** Read-only JVM snapshot for the lab debug MCP: heap, GC, threads, world-thread CPU. */
final class DebugJvm {
    static final String WORLD_THREAD = "WorldRunnable";

    private DebugJvm() {
    }

    static String status() {
        StringBuilder b = new StringBuilder(512);
        var rt = ManagementFactory.getRuntimeMXBean();
        MemoryUsage heap = ManagementFactory.getMemoryMXBean().getHeapMemoryUsage();
        MemoryUsage nonHeap = ManagementFactory.getMemoryMXBean().getNonHeapMemoryUsage();
        b.append("{\"uptimeSec\":").append(rt.getUptime() / 1000)
                .append(",\"pid\":").append(ProcessHandle.current().pid())
                .append(",\"vm\":").append(DebugJson.quote(rt.getVmName() + " " + rt.getVmVersion()))
                .append(",\"heapUsedMb\":").append(mb(heap.getUsed()))
                .append(",\"heapCommittedMb\":").append(mb(heap.getCommitted()))
                .append(",\"heapMaxMb\":").append(mb(heap.getMax()))
                .append(",\"nonHeapUsedMb\":").append(mb(nonHeap.getUsed()))
                .append(",\"gc\":[");
        boolean first = true;
        for (GarbageCollectorMXBean gc : ManagementFactory.getGarbageCollectorMXBeans()) {
            if (!first) {
                b.append(',');
            }
            first = false;
            b.append("{\"name\":").append(DebugJson.quote(gc.getName()))
                    .append(",\"count\":").append(gc.getCollectionCount())
                    .append(",\"timeMs\":").append(gc.getCollectionTime()).append('}');
        }
        ThreadMXBean threads = ManagementFactory.getThreadMXBean();
        b.append("],\"threads\":").append(threads.getThreadCount())
                .append(",\"peakThreads\":").append(threads.getPeakThreadCount());
        for (ThreadInfo t : threads.dumpAllThreads(false, false, 0)) {
            if (t != null && WORLD_THREAD.equals(t.getThreadName())) {
                long cpu = threads.isThreadCpuTimeSupported() ? threads.getThreadCpuTime(t.getThreadId()) : -1;
                b.append(",\"worldThread\":{\"state\":").append(DebugJson.quote(t.getThreadState().name()))
                        .append(",\"cpuSec\":").append(cpu < 0 ? "null"
                                : String.format(Locale.ROOT, "%.1f", cpu / 1e9))
                        .append(",\"blockedCount\":").append(t.getBlockedCount())
                        .append(",\"waitedCount\":").append(t.getWaitedCount()).append('}');
            }
        }
        var os = ManagementFactory.getOperatingSystemMXBean();
        if (os instanceof com.sun.management.OperatingSystemMXBean sun) {
            b.append(",\"processCpuLoad\":").append(String.format(Locale.ROOT, "%.2f", sun.getProcessCpuLoad()));
        }
        b.append(",\"tickMetrics\":").append(org.tbc.world.world.TickMetrics.enabled()).append('}');
        return b.toString();
    }

    private static long mb(long bytes) {
        return bytes < 0 ? -1 : bytes / (1024 * 1024);
    }
}
