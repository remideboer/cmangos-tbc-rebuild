package org.tbc.world.dbscript;

import org.tbc.world.ai.DbScriptStore.Step;
import org.tbc.world.content.CreatureTemplate;
import org.tbc.world.content.GameObjectTemplate;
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


/** Steps that bring creatures and game objects into the world, take them out, or work a door or lever. */
final class SpawnCommands {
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
                    later(map, c, step.datalong(), () -> despawn(world, map, c));
                }
            }
            case ScriptCommand.RESPAWN -> {
                if (target instanceof Creature c && !c.alive()) {
                    c.respawnAtMs = world.nowMs();
                }
            }
            case ScriptCommand.RESPAWN_GAMEOBJECT -> respawn(world, map, named(map, step, source), step.datalong2());
            case ScriptCommand.OPEN_DOOR, ScriptCommand.CLOSE_DOOR -> door(map, step, source, target);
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
                if (target instanceof GameObject go && opens(go)) {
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
        CreatureTemplate t = world.objectMgr.creature(step.datalong());
        if (t == null) {
            return;
        }
        Creature c = world.objectMgr.spawnCreature(step.datalong(), map.mapId, step.x(), step.y(), step.z(), step.o(),
                world.scripts);
        c.temporarySummon = true;
        if (step.dataint2() != 0) {
            c.setFaction(step.dataint2());
        }
        if (step.dataint3() != 0) {
            c.setInt(UpdateFields.UNIT_FIELD_DISPLAYID, step.dataint3());
        }
        c.motion.running(step.dataint() == 1);
        c.waypointPath = step.datalong3() == 0 ? world.objectMgr.waypoints.pathFor(0, c.entry)
                : world.objectMgr.waypoints.scriptedPath(c.entry, step.datalong3());
        if (!c.waypointPath.isEmpty()) {
            c.movementType = org.tbc.world.ai.MotionMaster.WAYPOINT;
            c.startOocMotion();
        }
        map.add(c);
        map.scriptStage.summoned(c, step.datalong2());
        ScriptSpace.reveal(map, c, world.nowMs());
    }

    /** Creature::ForcedDespawn: gone at once, back after its respawn time; a summoned creature stays away. */
    static void despawn(World world, GameMap map, Creature c) {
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
        c.setHealth(0);
    }

    private static GameObject named(GameMap map, Step step, Entity source) {
        if (step.datalong() != 0) {
            return map.gameObjects.get(Guid.HIGH_GAMEOBJECT | step.datalong() & 0xFFFFFFFFL);
        }
        return source instanceof GameObject go ? go : null;
    }

    private static void respawn(World world, GameMap map, GameObject go, int staySecs) {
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

    private static void despawn(World world, GameMap map, GameObject go) {
        if (go.spawned) {
            hide(map, go);
            go.respawnAtMs = world.nowMs() + go.respawnDelayMs;
        }
    }

    private static boolean opens(GameObject go) {
        return go.type == GameObjectUse.TYPE_DOOR || go.type == GameObjectUse.TYPE_BUTTON;
    }

    private static void door(GameMap map, Step step, Entity source, Entity target) {
        GameObject door = named(map, step, source);
        boolean open = step.command() == ScriptCommand.OPEN_DOOR;
        if (door == null || !opens(door) || open != (door.state == GameObjectUse.STATE_READY)) {
            return;
        }
        int resetMs = Math.max(MIN_DOOR_RESET_SECS, step.datalong2()) * 1000;
        swing(map, door, open, resetMs);
        if (target instanceof GameObject lever && lever != door && lever.type == GameObjectUse.TYPE_BUTTON) {
            swing(map, lever, open, resetMs);
        }
    }

    /** GameObject::UseOpenableObject, with the way back after the reset time. */
    private static void swing(GameMap map, GameObject go, boolean open, int resetMs) {
        set(map, go, open);
        map.scriptStage.after(go.guid, resetMs, () -> set(map, go, !open));
    }

    private static void set(GameMap map, GameObject go, boolean open) {
        go.state = open ? GameObjectUse.STATE_ACTIVE : GameObjectUse.STATE_READY;
        go.flags = open ? go.flags | GameObjectUse.GO_FLAG_IN_USE : go.flags & ~GameObjectUse.GO_FLAG_IN_USE;
        ScriptSpace.sendFields(map, go, UpdateFields.GAMEOBJECT_STATE, UpdateFields.GAMEOBJECT_FLAGS);
    }

    static void reset(GameMap map, GameObject go) {
        set(map, go, false);
    }

    private static void activate(World world, GameMap map, Step step, Unit user, GameObject go) {
        if (ScriptTargets.has(step, ScriptTargets.COMMAND_ADDITIONAL)) {
            GameObjectUse.sendCustomAnim((op, payload) -> ScriptSpace.send(map, go, GameMap.VISIBILITY, op, payload),
                    go.guid, step.datalong());
            return;
        }
        if (opens(go)) {
            if (go.state == GameObjectUse.STATE_READY) {
                GameObjectTemplate t = world.objectMgr.gameObject(go.entry);
                swing(map, go, true, autoCloseMs(t));
            }
        } else {
            set(map, go, true);
            map.scriptStage.after(go.guid, MIN_DOOR_RESET_SECS * 1000, () -> set(map, go, false));
        }
        GoScripts.used(world, map, user, go);
    }

    /** Door and button data2, autoCloseTime: seconds times 0x10000. */
    private static int autoCloseMs(GameObjectTemplate t) {
        int ms = t == null || t.data.length < 3 ? 0 : (t.data[2] >>> 16) * 1000;
        return ms > 0 ? ms : MIN_DOOR_RESET_SECS * 1000;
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
