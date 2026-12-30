package org.tbc.world.dbscript;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.tbc.world.ai.DbScriptEngine;
import org.tbc.world.ai.DbScriptEngine.Unique;
import org.tbc.world.ai.DbScriptStore;
import org.tbc.world.ai.DbScriptStore.Step;
import org.tbc.world.entity.Creature;
import org.tbc.world.entity.Entity;
import org.tbc.world.entity.GameObject;
import org.tbc.world.entity.Player;
import org.tbc.world.map.GameMap;
import org.tbc.world.world.World;

import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Starts the dbscripts_on_* of the running world and carries out their steps (ScriptAction::HandleScriptStep).
 *
 * <p>Changes when: a new kind of step comes, or a script starts in another way. What the steps do is in the classes
 * named Commands.
 * <p>Works with: {@link DbScriptEngine} (keeps the time of the steps), {@link DbScriptStore} (the steps from the
 * database), {@link ScriptTargets} (who acts on whom), {@link FlowCommands}, {@link MoveCommands} and
 * {@link WorldCommands} (do a step, as their siblings do).
 */
public final class DbScripts {
    private static final Logger log = LoggerFactory.getLogger(DbScripts.class);
    private static final Set<Integer> REPORTED = ConcurrentHashMap.newKeySet();

    private DbScripts() {}

    /** @return false when the table has no script with this id */
    public static boolean start(World world, GameMap map, int type, int id, Entity source, Entity target) {
        if (id == 0 || map == null) {
            return false;
        }
        return map.dbScripts.start(world.objectMgr.dbScriptStore, type, id, source, target,
                unique(type, source, target), handler(world, map));
    }

    public static void process(World world, GameMap map, int diff) {
        map.dbScripts.process(diff, handler(world, map));
        map.scriptStage.tick(world, map, diff);
        map.formations.values().forEach(f -> f.tick(world, map, diff));
    }

    /** MovementInform of a scripted walk: the relay of MOVE_TO, then back to the usual motion. */
    public static void pointReached(World world, GameMap map, Creature c) {
        MoveCommands.arrived(world, map, c);
    }

    private static DbScriptEngine.StepHandler handler(World world, GameMap map) {
        return (step, source, target) -> run(world, map, step, source, target);
    }

    /** Callers in CMaNGOS: which part must be different for a second run beside the first. */
    private static Unique unique(int type, Entity source, Entity target) {
        return switch (type) {
            case DbScriptStore.QUEST_START, DbScriptStore.QUEST_END -> Unique.SOURCE;
            case DbScriptStore.GOSSIP -> source instanceof Player ? Unique.TARGET : Unique.SOURCE;
            case DbScriptStore.EVENT -> {
                if (isNpcOrObject(source)) {
                    yield Unique.SOURCE;
                }
                yield isNpcOrObject(target) ? Unique.TARGET : Unique.BOTH;
            }
            default -> Unique.NONE;
        };
    }

    private static boolean isNpcOrObject(Entity e) {
        return e instanceof Creature || e instanceof GameObject;
    }

    private static boolean run(World world, GameMap map, Step step, Entity source, Entity target) {
        if (gone(map, source) || gone(map, target)) {
            return false;
        }
        ScriptTargets.Resolved who = ScriptTargets.resolve(world, map, step, source, target);
        boolean stop = false;
        for (ScriptTargets.Pair pair : who.pairs()) {
            if (met(world, map, step.conditionId(), pair.target(), pair.source())) {
                stop |= execute(world, map, step, pair.source(), pair.target(), who.buddyFound());
            }
        }
        return stop;
    }

    /** A creature or player that left the map since the script started. */
    private static boolean gone(GameMap map, Entity e) {
        if (e instanceof Player) {
            return !map.players.containsKey(e.guid);
        }
        return e instanceof Creature ? !map.creatures.containsKey(e.guid)
                : e instanceof GameObject && !map.gameObjects.containsKey(e.guid);
    }

    public static boolean met(World world, GameMap map, int condition, Entity target, Entity source) {
        return Conditions.met(world.objectMgr.dbScriptData, condition, target, map, source, world.events::isActive);
    }

    private static boolean execute(World world, GameMap map, Step step, Entity source, Entity target, boolean found) {
        switch (step.command()) {
            case ScriptCommand.TERMINATE_SCRIPT:
                return FlowCommands.terminate(map, step, source, target, found);
            case ScriptCommand.TERMINATE_COND:
                return FlowCommands.terminateOnCondition(world, map, step, source, target);
            case ScriptCommand.START_RELAY_SCRIPT:
                FlowCommands.relay(world, map, step, source, target);
                return false;
            case ScriptCommand.SET_ACTIVEOBJECT:
                // Scripts run on every map regardless of players nearby; there is no grid to keep loaded.
                return false;
            default:
                boolean known = UnitCommands.run(world, map, step, source, target)
                        || MoveCommands.run(world, map, step, source, target)
                        || SpawnCommands.run(world, map, step, source, target)
                        || PlayerCommands.run(world, map, step, source, target)
                        || WorldCommands.run(world, map, step, source, target);
                if (!known && REPORTED.add(step.command())) {
                    log.warn("dbscript command {} is not supported (first seen in script {})", step.command(),
                            step.id());
                }
                return false;
        }
    }
}
