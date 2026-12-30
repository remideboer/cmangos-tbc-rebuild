package org.tbc.world.dbscript;

import org.tbc.world.ai.DbScriptStore.Step;
import org.tbc.world.entity.Creature;
import org.tbc.world.entity.Entity;
import org.tbc.world.entity.GameObject;
import org.tbc.world.entity.Guid;
import org.tbc.world.entity.Player;
import org.tbc.world.entity.Unit;
import org.tbc.world.map.GameMap;
import org.tbc.world.net.wow8606.UpdateFields;
import org.tbc.world.spell.GameObjectUse;
import org.tbc.world.world.World;


/**
 * Steps that bring creatures and game objects into the world, take them out, or work a door or lever.
 *
 * <p>Changes when: a script has to bring in or take away something in a new way.
 * <p>Works with: {@link DbScripts} (calls it for a step), {@link Doors} (moves a door or lever), {@link ScriptSpace}
 * (shows and hides), {@code CreatureCasts}, {@code Escort} and {@code GameEventMgr} (use the same ways to summon and
 * remove).
 */
public final class SpawnCommands {
    private static final int GAMEOBJECT_TYPE_FISHINGNODE = 17;
    private static final int MIN_DOOR_RESET_SECS = 15;

    private SpawnCommands() {}

    static boolean run(World world, GameMap map, Step step, Entity source, Entity target) {
        switch (step.command()) {
            case ScriptCommand.TEMP_SPAWN_CREATURE -> {
                if (source != null) {
                    summon(world, map, step);
                }
            }
            case ScriptCommand.DESPAWN_SELF -> {
                Entity who = target instanceof Creature ? target : source;
                if (who instanceof Creature c) {
                    forcedDespawn(world, map, c, step.datalong());
                }
            }
            case ScriptCommand.RESPAWN -> {
                if (target instanceof Creature c && !c.alive()) {
                    c.respawnAtMs = world.nowMs();
                }
            }
            case ScriptCommand.RESPAWN_GAMEOBJECT -> respawn(world, map, named(map, step, source), step.datalong2());
            case ScriptCommand.OPEN_DOOR, ScriptCommand.CLOSE_DOOR -> door(world, map, step, source, target);
            case ScriptCommand.ACTIVATE_OBJECT -> {
                if (source instanceof Unit u && target instanceof GameObject go) {
                    activate(world, map, step, u, go);
                }
            }
            case ScriptCommand.GO_LOCK_STATE -> {
                if (source instanceof GameObject go) {
                    lockState(map, step.datalong(), go);
                }
            }
            case ScriptCommand.DESPAWN_GO -> {
                if (target instanceof GameObject go) {
                    later(map, go, step.datalong(), () -> despawn(world, map, go));
                }
            }
            case ScriptCommand.RESET_GO -> {
                if (target instanceof GameObject go && Doors.opens(go)) {
                    reset(map, go);
                }
            }
            default -> {
                return false;
            }
        }
        return true;
    }

    private static void later(GameMap map, Entity who, int ms, Runnable then) {
        if (ms > 0) {
            map.scriptStage.after(who.guid, ms, then);
        } else {
            then.run();
        }
    }

    /** SummonCreature: TIMED_OOC_OR_DEAD_DESPAWN, or DEAD_DESPAWN when the step has no time. */
    private static void summon(World world, GameMap map, Step step) {
        Creature c = create(world, map, step.datalong(), step.x(), step.y(), step.z(), step.o());
        if (c == null) {
            return;
        }
        if (step.dataint2() != 0) {
            c.setFaction(step.dataint2());
        }
        if (step.dataint3() != 0) {
            c.setInt(UpdateFields.UNIT_FIELD_DISPLAYID, step.dataint3());
        }
        c.active = ScriptTargets.has(step, ScriptTargets.COMMAND_ADDITIONAL);
        c.motion.running(step.dataint() == 1);
        c.waypointPath = step.datalong3() == 0 ? world.objectMgr.waypoints.pathFor(0, c.entry)
                : world.objectMgr.waypoints.scriptedPath(c.entry, step.datalong3());
        if (!c.waypointPath.isEmpty()) {
            c.movementType = org.tbc.world.ai.MotionMaster.WAYPOINT;
            c.startOocMotion();
        }
        appear(world, map, c, step.datalong2());
    }

    /** Somebody appears for {@code lifeMs} out of combat, or until it dies with 0. @return null without a template */
    public static Creature summon(World world, GameMap map, int entry, float x, float y, float z, float o, int lifeMs) {
        Creature c = create(world, map, entry, x, y, z, o);
        if (c != null) {
            appear(world, map, c, lifeMs);
        }
        return c;
    }

    private static Creature create(World world, GameMap map, int entry, float x, float y, float z, float o) {
        if (world.objectMgr.creature(entry) == null) {
            return null;
        }
        Creature c = world.objectMgr.spawnCreature(entry, map.mapId, x, y, z, o, world.scripts);
        c.temporarySummon = true;
        return c;
    }

    /** A creature of the world itself appears, without a word about how long. */
    public static void place(World world, GameMap map, Creature c) {
        map.add(c);
        ScriptSpace.reveal(map, c, world.nowMs());
    }

    /** Gone for good, for every client too. */
    public static void takeAway(GameMap map, Creature c) {
        ScriptSpace.destroy(map, c);
        map.remove(c);
    }

    public static void takeAway(GameMap map, GameObject go) {
        ScriptSpace.destroy(map, go);
        map.remove(go);
    }

    private static void appear(World world, GameMap map, Creature c, int lifeMs) {
        map.add(c);
        map.scriptStage.summoned(c, lifeMs);
        ScriptSpace.reveal(map, c, world.nowMs());
    }

    /** Creature::SetVisibility: off takes it away from every client that has it. */
    public static void setVisible(World world, GameMap map, Creature c, boolean visible) {
        if (c.invisible != visible) {
            return;
        }
        c.invisible = !visible;
        if (visible) {
            world.updateObjectVisibility(c);
        } else {
            ScriptSpace.destroy(map, c);
        }
    }

    /** Creature::ForcedDespawn: gone at once, back after its respawn time; a summoned creature stays away. */
    public static void forcedDespawn(World world, GameMap map, Creature c, int delayMs) {
        later(map, c, delayMs, () -> despawn(world, map, c));
    }

    /** Unit::RemoveGuardians: what this creature summoned, or only those of one entry, is gone. */
    public static boolean dismissSummons(World world, GameMap map, Creature summoner, int entry) {
        for (Creature c : map.scriptStage.summonsOf(summoner)) {
            if (entry == 0 || c.entry == entry) {
                despawn(world, map, c);
            }
        }
        return true;
    }

    /** Creature::ForcedDespawn at once: it leaves the map and comes back with its own timer. */
    public static void despawn(World world, GameMap map, Creature c) {
        if (map.scriptStage.isSummon(c)) {
            map.scriptStage.unsummon(map, c);
            return;
        }
        if (c.corpseRemoved || !map.creatures.containsKey(c.guid)) {
            return;
        }
        float x = c.x;
        float y = c.y;
        ScriptSpace.destroy(map, c);
        if (c.alive()) {
            c.respawnAtMs = world.nowMs() + c.respawnDelayMs;
        }
        world.combat.removeCorpse(c);
        map.reindex(c, x, y);
        c.inCombat = false;
        c.victim = 0;
        // The one that comes back hates nobody, or it would hold its old enemies in combat.
        c.threatManager.reset();
        c.threat = 0;
        c.combatStartMs = 0;
        boolean unkillable = c.unkillable;
        c.unkillable = false;
        c.setHealth(0);
        c.unkillable = unkillable;
        org.tbc.world.world.Allies.left(world, map, c);
    }

    private static GameObject named(GameMap map, Step step, Entity source) {
        if (step.datalong() != 0) {
            return map.gameObjects.get(Guid.HIGH_GAMEOBJECT | step.datalong() & 0xFFFFFFFFL);
        }
        return source instanceof GameObject go ? go : null;
    }

    /** An object that is not there appears, for so long when only scripts bring it. */
    public static void respawn(World world, GameMap map, GameObject go, int staySecs) {
        if (go == null || go.spawned || go.type == GameObjectUse.TYPE_DOOR || go.type == GAMEOBJECT_TYPE_FISHINGNODE) {
            return;
        }
        boolean scriptOnly = go.respawnAtMs <= 0;
        go.spawned = true;
        go.respawnAtMs = 0;
        go.state = GameObjectUse.STATE_READY;
        reveal(world, map, go);
        if (scriptOnly && staySecs > 0) {
            map.scriptStage.after(go.guid, staySecs * 1000, () -> hide(map, go));
        }
    }

    private static void reveal(World world, GameMap map, GameObject go) {
        for (Player p : ScriptSpace.audience(map, go, GameMap.VISIBILITY)) {
            if (p.session != null) {
                p.session.revealNearby(world);
            }
        }
    }

    private static void hide(GameMap map, GameObject go) {
        go.spawned = false;
        ScriptSpace.destroy(map, go);
    }

    public static void despawn(World world, GameMap map, GameObject go) {
        if (go.spawned) {
            hide(map, go);
            go.respawnAtMs = world.nowMs() + go.respawnDelayMs;
        }
    }

    private static void door(World world, GameMap map, Step step, Entity source, Entity target) {
        GameObject door = named(map, step, source);
        boolean open = step.command() == ScriptCommand.OPEN_DOOR;
        if (door == null || !Doors.opens(door) || open != (door.state == GameObjectUse.STATE_READY)) {
            return;
        }
        int resetMs = Math.max(MIN_DOOR_RESET_SECS, step.datalong2()) * 1000;
        Doors.swing(world, map, door, open, resetMs);
        if (target instanceof GameObject lever && lever != door && lever.type == GameObjectUse.TYPE_BUTTON
                && lever.state == GameObjectUse.STATE_READY) {
            Doors.swing(world, map, lever, open, resetMs);
        }
    }

    static void reset(GameMap map, GameObject go) {
        Doors.set(map, go, GameObjectUse.STATE_READY);
    }

    private static void activate(World world, GameMap map, Step step, Unit user, GameObject go) {
        if (ScriptTargets.has(step, ScriptTargets.COMMAND_ADDITIONAL)) {
            GameObjectUse.sendCustomAnim((op, payload) -> ScriptSpace.send(map, go, GameMap.VISIBILITY, op, payload),
                    go.guid, step.datalong());
            return;
        }
        if (!Doors.opens(go)) {
            Doors.set(map, go, GameObjectUse.STATE_ACTIVE);
            map.scriptStage.after(go.guid, MIN_DOOR_RESET_SECS * 1000,
                    () -> Doors.set(map, go, GameObjectUse.STATE_READY));
        }
        GoScripts.used(world, map, user, go);
    }

    private static void lockState(GameMap map, int change, GameObject go) {
        if ((change & 0x01) != 0) {
            go.flags |= GameObjectUse.GO_FLAG_LOCKED;
        } else if ((change & 0x02) != 0) {
            go.flags &= ~GameObjectUse.GO_FLAG_LOCKED;
        }
        if ((change & 0x04) != 0) {
            go.flags |= GameObjectUse.GO_FLAG_NO_INTERACT;
        } else if ((change & 0x08) != 0) {
            go.flags &= ~GameObjectUse.GO_FLAG_NO_INTERACT;
        }
        ScriptSpace.sendFields(map, go, UpdateFields.GAMEOBJECT_FLAGS);
    }
}
