package org.tbc.world.ai;

import org.tbc.world.entity.Entity;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.PriorityQueue;

/**
 * The clock of the database scripts on one map: starts a script, runs its steps when they are due, and prevents a
 * second start while it runs. What a step does is up to its caller. CMaNGOS Map::ScriptsStart and ScriptsProcess.
 */
public final class DbScriptEngine {
    /** Runs one step (ScriptAction::ExecuteDbscriptCommand). */
    @FunctionalInterface
    public interface StepHandler {
        /** @return true when the rest of this script must not run */
        boolean run(DbScriptStore.Step step, Entity source, Entity target);
    }

    /** Map::ScriptExecutionParam: which guids make a second start of the same script a no-op while it runs. */
    public enum Unique {
        NONE, SOURCE, TARGET, BOTH
    }

    private record Scheduled(long dueMs, long seq, long run, int type, int id,
                             DbScriptStore.Step step, Entity source, Entity target) {
    }

    private long clock;
    private long nextSeq;
    private long nextRun;
    private final PriorityQueue<Scheduled> queue = new PriorityQueue<>(
            Comparator.comparingLong(Scheduled::dueMs).thenComparingLong(Scheduled::seq));

    /** @return false when no script has this id */
    public boolean start(DbScriptStore store, int type, int id, Entity source, Entity target, Unique unique,
                         StepHandler handler) {
        if (store == null) {
            return false;
        }
        List<DbScriptStore.Step> rows = new ArrayList<>(store.scriptsFor(type, id));
        if (rows.isEmpty()) {
            return false;
        }
        if (unique != Unique.NONE && queued(type, id, guid(source), guid(target), unique)) {
            return true;
        }
        rows.sort(Comparator.comparingInt(DbScriptStore.Step::delay));
        long run = nextRun++;
        int i = 0;
        for (; i < rows.size() && rows.get(i).delay() <= 0; i++) {
            if (handler.run(rows.get(i), source, target)) {
                return true;
            }
        }
        for (; i < rows.size(); i++) {
            DbScriptStore.Step step = rows.get(i);
            queue.add(new Scheduled(clock + step.delay(), nextSeq++, run, type, id, step, source, target));
        }
        return true;
    }

    public void process(int diff, StepHandler handler) {
        clock += Math.max(0, diff);
        while (!queue.isEmpty() && queue.peek().dueMs() <= clock) {
            Scheduled next = queue.poll();
            if (handler.run(next.step(), next.source(), next.target())) {
                queue.removeIf(s -> s.run() == next.run());
            }
        }
    }

    private boolean queued(int type, int id, long source, long target, Unique unique) {
        for (Scheduled s : queue) {
            if (s.type() == type && s.id() == id
                    && (unique == Unique.TARGET || guid(s.source()) == source)
                    && (unique == Unique.SOURCE || guid(s.target()) == target)) {
                return true;
            }
        }
        return false;
    }

    private static long guid(Entity e) {
        return e == null ? 0 : e.guid;
    }
}
