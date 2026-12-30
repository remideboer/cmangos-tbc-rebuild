package org.tbc.world.dbscript;

import org.tbc.world.ai.DbScriptStore.Step;
import org.tbc.world.content.SpawnGroups;
import org.tbc.world.entity.Creature;
import org.tbc.world.entity.Entity;
import org.tbc.world.entity.GameObject;
import org.tbc.world.entity.Guid;
import org.tbc.world.entity.Player;
import org.tbc.world.map.GameMap;
import org.tbc.world.world.World;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Set;

/**
 * ScriptAction::GetScriptProcessTargets: who acts and on whom, after the buddy search and the data flags.
 *
 * <p>Changes when: the database can name the parties of a step in a new way.
 * <p>Works with: {@link DbScripts} (asks it before every step), {@code DbScriptStore} (the step with its flags),
 * {@link SpawnGroups} (a buddy from a group), {@link ScriptSpace} (how far a buddy may be).
 */
final class ScriptTargets {
    static final int BUDDY_AS_TARGET = 0x001;
    static final int REVERSE_DIRECTION = 0x002;
    static final int SOURCE_TARGETS_SELF = 0x004;
    static final int COMMAND_ADDITIONAL = 0x008;
    static final int BUDDY_BY_GUID = 0x010;
    static final int BUDDY_IS_DESPAWNED = 0x040;
    static final int BUDDY_BY_POOL = 0x080;
    static final int BUDDY_BY_SPAWN_GROUP = 0x100;
    static final int ALL_ELIGIBLE_BUDDIES = 0x200;
    static final int BUDDY_BY_GO = 0x400;
    static final int BUDDY_BY_STRING_ID = 0x800;
    /** Commands whose buddy is a game object without BUDDY_BY_GO. */
    private static final Set<Integer> GO_COMMANDS = Set.of(ScriptCommand.RESPAWN_GAMEOBJECT, ScriptCommand.OPEN_DOOR,
            ScriptCommand.CLOSE_DOOR, ScriptCommand.ACTIVATE_OBJECT, ScriptCommand.GO_LOCK_STATE,
            ScriptCommand.DESPAWN_GO, ScriptCommand.RESET_GO);

    record Pair(Entity source, Entity target) {
    }

    /** @param buddyFound false when the step names a buddy that is not there */
    record Resolved(List<Pair> pairs, boolean buddyFound) {
    }

    private ScriptTargets() {}

    static Resolved resolve(World world, GameMap map, Step step, Entity source, Entity target) {
        List<Entity> sources = new ArrayList<>();
        List<Entity> targets = new ArrayList<>();
        if (source != null) {
            sources.add(source);
        }
        if (target != null) {
            targets.add(target);
        }
        boolean found = true;
        if (namesBuddy(step)) {
            List<Entity> buddies = buddies(world, map, step, source, target);
            found = !buddies.isEmpty();
            if (found) {
                List<Entity> side = has(step, BUDDY_AS_TARGET) ? targets : sources;
                side.clear();
                side.addAll(buddies);
            } else if (step.command() != ScriptCommand.TERMINATE_SCRIPT) {
                return new Resolved(List.of(), false);
            }
        }
        if (has(step, REVERSE_DIRECTION)) {
            List<Entity> swap = sources;
            sources = targets;
            targets = swap;
        }
        if (has(step, SOURCE_TARGETS_SELF)) {
            targets = sources;
        }
        return new Resolved(pairs(sources, targets), found);
    }

    static boolean has(Step step, int flag) {
        return (step.dataFlags() & flag) != 0;
    }

    private static List<Pair> pairs(List<Entity> sources, List<Entity> targets) {
        List<Pair> out = new ArrayList<>();
        if (sources.isEmpty()) {
            targets.forEach(t -> out.add(new Pair(null, t)));
        }
        for (Entity s : sources) {
            if (targets.isEmpty()) {
                out.add(new Pair(s, null));
            }
            targets.forEach(t -> out.add(new Pair(s, t)));
        }
        return out;
    }

    private static boolean namesBuddy(Step step) {
        return step.buddyEntry() != 0
                || has(step, BUDDY_BY_GUID | BUDDY_BY_POOL | BUDDY_BY_SPAWN_GROUP | BUDDY_BY_STRING_ID);
    }

    static boolean wantsGameObject(Step step) {
        return has(step, BUDDY_BY_GO) || GO_COMMANDS.contains(step.command());
    }

    private static List<Entity> buddies(World world, GameMap map, Step step, Entity source, Entity target) {
        boolean go = wantsGameObject(step);
        if (has(step, BUDDY_BY_GUID)) {
            Entity one = go ? map.gameObjects.get(Guid.HIGH_GAMEOBJECT | step.searchRadius() & 0xFFFFFFFFL)
                    : map.creatures.get(Guid.HIGH_CREATURE | step.searchRadius() & 0xFFFFFFFFL);
            boolean fits = one != null && (step.command() == ScriptCommand.TERMINATE_SCRIPT || lifeFits(step, one));
            return fits ? List.of(one) : List.of();
        }
        Entity from = source == null || source instanceof Player && target != null && !(target instanceof Player)
                ? target : source;
        if (from == null || has(step, BUDDY_BY_POOL)) {
            return List.of();
        }
        List<Entity> near = new ArrayList<>();
        for (Entity e : go ? map.gameObjects.values() : map.creatures.values()) {
            if (isBuddy(world, step, e) && lifeFits(step, e)
                    && (step.searchRadius() == 0 || ScriptSpace.distance(e, from) <= step.searchRadius())) {
                near.add(e);
            }
        }
        if (has(step, ALL_ELIGIBLE_BUDDIES)) {
            return near;
        }
        near.remove(from);
        near.sort(Comparator.comparingDouble(e -> ScriptSpace.distance(e, from)));
        return near.isEmpty() ? near : List.of(near.get(0));
    }

    private static boolean isBuddy(World world, Step step, Entity e) {
        if (has(step, BUDDY_BY_SPAWN_GROUP)) {
            SpawnGroups.Group group = world.objectMgr.spawnGroups.group(step.buddyEntry());
            return group != null && group.guids.contains(Guid.low(e.guid));
        }
        if (has(step, BUDDY_BY_STRING_ID)) {
            return e.hasStringId(step.buddyEntry());
        }
        return e instanceof Creature c ? c.entry == step.buddyEntry() : ((GameObject) e).entry == step.buddyEntry();
    }

    /** Living creatures, or with BUDDY_IS_DESPAWNED also dead and removed ones. */
    private static boolean lifeFits(Step step, Entity e) {
        if (has(step, BUDDY_IS_DESPAWNED)) {
            return true;
        }
        return e instanceof Creature c ? c.alive() && !c.corpseRemoved
                : ((GameObject) e).spawned || step.command() == ScriptCommand.RESPAWN_GAMEOBJECT;
    }
}
