package org.tbc.world.ai;

import org.tbc.world.ai.DbScriptEngine.Unique;
import org.tbc.world.entity.Creature;
import org.tbc.world.entity.Player;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class DbScriptEngineTest {
    @Test
    void startWhenDelayZeroCastShouldInvokeCast7164() {
        DbScriptStore store = new DbScriptStore();
        store.add(DbScriptStore.castSpell(DbScriptStore.CREATURE_DEATH, 6, 0, 7164));
        DbScriptEngine engine = new DbScriptEngine();
        List<Integer> casts = new ArrayList<>();
        engine.start(store, DbScriptStore.CREATURE_DEATH, 6, creature(), player(),
                Unique.BOTH, casting(casts));
        assertEquals(List.of(7164), casts);
    }

    @Test
    void processWhenDelay500ShouldCastAfterDue() {
        DbScriptStore store = new DbScriptStore();
        store.add(DbScriptStore.castSpell(DbScriptStore.CREATURE_DEATH, 6, 500, 7164));
        DbScriptEngine engine = new DbScriptEngine();
        List<Integer> casts = new ArrayList<>();
        DbScriptEngine.StepHandler sink = casting(casts);
        engine.start(store, DbScriptStore.CREATURE_DEATH, 6, creature(), player(), Unique.BOTH, sink);
        assertTrue(casts.isEmpty());
        engine.process(499, sink);
        assertTrue(casts.isEmpty());
        engine.process(1, sink);
        assertEquals(List.of(7164), casts);
    }

    @Test
    void startWhenTerminateShouldDropLaterCast() {
        DbScriptStore store = new DbScriptStore();
        store.add(DbScriptStore.terminate(DbScriptStore.CREATURE_DEATH, 6, 0));
        store.add(DbScriptStore.castSpell(DbScriptStore.CREATURE_DEATH, 6, 0, 7164));
        store.add(DbScriptStore.castSpell(DbScriptStore.CREATURE_DEATH, 6, 500, 7164));
        DbScriptEngine engine = new DbScriptEngine();
        List<Integer> casts = new ArrayList<>();
        DbScriptEngine.StepHandler sink = casting(casts);
        engine.start(store, DbScriptStore.CREATURE_DEATH, 6, creature(), player(), Unique.BOTH, sink);
        engine.process(500, sink);
        assertTrue(casts.isEmpty());
    }

    @Test
    void startWhenQueuedShouldSkipSecondStart() {
        DbScriptStore store = new DbScriptStore();
        store.add(DbScriptStore.castSpell(DbScriptStore.CREATURE_DEATH, 6, 500, 7164));
        DbScriptEngine engine = new DbScriptEngine();
        List<Integer> casts = new ArrayList<>();
        DbScriptEngine.StepHandler sink = casting(casts);
        Creature src = creature();
        Player tgt = player();
        engine.start(store, DbScriptStore.CREATURE_DEATH, 6, src, tgt, Unique.BOTH, sink);
        engine.start(store, DbScriptStore.CREATURE_DEATH, 6, src, tgt, Unique.BOTH, sink);
        engine.process(500, sink);
        assertEquals(List.of(7164), casts);
    }

    @Test
    void startWhenQueuedForOtherTargetShouldRunBesideTheFirst() {
        DbScriptStore store = new DbScriptStore();
        store.add(DbScriptStore.castSpell(DbScriptStore.RELAY, 6, 500, 7164));
        DbScriptEngine engine = new DbScriptEngine();
        List<Integer> casts = new ArrayList<>();
        Creature src = creature();
        Player other = player();
        other.guid = 9;
        engine.start(store, DbScriptStore.RELAY, 6, src, player(), Unique.TARGET, casting(casts));
        engine.start(store, DbScriptStore.RELAY, 6, src, other, Unique.TARGET, casting(casts));
        engine.start(store, DbScriptStore.RELAY, 6, src, other, Unique.SOURCE, casting(casts));
        engine.start(store, DbScriptStore.RELAY, 6, src, other, Unique.NONE, casting(casts));
        engine.process(500, casting(casts));
        assertEquals(List.of(7164, 7164, 7164), casts);
    }

    /** One run that terminates leaves a second run of the same script alone. */
    @Test
    void processWhenOneRunTerminatesShouldKeepTheOther() {
        DbScriptStore store = new DbScriptStore();
        store.add(DbScriptStore.terminate(DbScriptStore.RELAY, 6, 500));
        store.add(DbScriptStore.castSpell(DbScriptStore.RELAY, 6, 600, 7164));
        DbScriptEngine engine = new DbScriptEngine();
        List<Long> casters = new ArrayList<>();
        DbScriptEngine.StepHandler handler = (step, src, tgt) -> {
            if (step.command() == DbScriptStore.COMMAND_TERMINATE_SCRIPT) {
                return tgt.guid == 9;
            }
            casters.add(tgt.guid);
            return false;
        };
        Player other = player();
        other.guid = 9;
        engine.start(store, DbScriptStore.RELAY, 6, creature(), other, Unique.NONE, handler);
        engine.start(store, DbScriptStore.RELAY, 6, creature(), player(), Unique.NONE, handler);
        engine.process(600, handler);
        assertEquals(List.of(1L), casters);
    }

    private static DbScriptEngine.StepHandler casting(List<Integer> casts) {
        return (step, src, tgt) -> {
            if (step.command() == DbScriptStore.COMMAND_CAST_SPELL) {
                casts.add(step.datalong());
            }
            return step.command() == DbScriptStore.COMMAND_TERMINATE_SCRIPT;
        };
    }

    private static Creature creature() {
        Creature c = new Creature();
        c.guid = 2;
        c.applyTemplate(6, "Kobold Vermin", 1, 7, 42, 1);
        return c;
    }

    private static Player player() {
        Player p = new Player();
        p.guid = 1;
        return p;
    }
}
