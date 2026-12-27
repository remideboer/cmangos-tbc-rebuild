package org.tbc.world.dbscript;

import org.tbc.world.ai.DbScriptStore;
import org.tbc.world.ai.DbScriptStore.Step;
import org.tbc.world.ai.MotionMaster;
import org.tbc.world.entity.Creature;
import org.tbc.world.entity.Entity;
import org.tbc.world.entity.GameObject;
import org.tbc.world.entity.Player;
import org.tbc.world.map.GameMap;
import org.tbc.world.world.Broadcaster;
import org.tbc.world.world.World;

import java.util.List;

/** Steps that decide whether and which script goes on. */
final class FlowCommands {
    private FlowCommands() {}

    static void relay(World world, GameMap map, Step step, Entity source, Entity target) {
        int id = step.datalong2() == 0 ? step.datalong()
                : world.objectMgr.dbScriptData.pickTemplate(DbScriptData.TEMPLATE_RELAY, step.datalong2());
        DbScripts.start(world, map, DbScriptStore.RELAY, id, source, target);
    }

    /** Stop when the searched creature is missing; with COMMAND_ADDITIONAL stop when it is there. */
    static boolean terminate(GameMap map, Step step, Entity source, Entity target, boolean buddyFound) {
        boolean found = buddyFound;
        if (ScriptTargets.has(step, ScriptTargets.BUDDY_BY_GUID)) {
            // resolve() put the creature with this guid in place, when it is on the map
            found = buddyFound && target != null && lives(target);
        } else if (step.datalong() != 0) {
            Entity from = source == null || source instanceof Player && target != null && !(target instanceof Player)
                    ? target : source;
            found = from != null && nearby(map, step, from);
        }
        if (found != ScriptTargets.has(step, ScriptTargets.COMMAND_ADDITIONAL)) {
            return false;
        }
        if (step.dataint() != 0 && source instanceof Creature c && c.motion.type() == MotionMaster.WAYPOINT) {
            c.motion.addWaypointWait(step.dataint());
        }
        return true;
    }

    private static boolean nearby(GameMap map, Step step, Entity from) {
        if (ScriptTargets.wantsGameObject(step)) {
            return map.gameObjects.values().stream().anyMatch(go -> go.entry == step.datalong() && go.spawned
                    && ScriptSpace.distance(go, from) <= step.datalong2());
        }
        return map.creatures.values().stream().anyMatch(c -> c.entry == step.datalong() && c != from && c.alive()
                && ScriptSpace.distance(c, from) <= step.datalong2());
    }

    private static boolean lives(Entity e) {
        return e instanceof Creature c ? c.alive() : !(e instanceof GameObject go) || go.spawned;
    }

    static boolean terminateOnCondition(World world, GameMap map, Step step, Entity source, Entity target) {
        Player p = target instanceof Player t ? t : source instanceof Player s ? s : null;
        Entity other = p != null && p == source ? target : source;
        boolean stop = DbScripts.met(world, map, step.datalong(), p, other)
                != ScriptTargets.has(step, ScriptTargets.COMMAND_ADDITIONAL);
        if (stop && step.datalong2() != 0 && p != null) {
            for (Player member : p.group == null ? List.of(p) : List.copyOf(p.group.members)) {
                if (questOpen(member, step.datalong2())) {
                    world.content.scriptedQuests.decide(member, map, step.datalong2(), false, Broadcaster.sink(member));
                }
            }
        }
        return stop;
    }

    private static boolean questOpen(Player p, int questId) {
        for (int i = 0; i < p.questLogId.length; i++) {
            if (p.questLogId[i] == questId) {
                return p.questLogState[i] == 0;
            }
        }
        return false;
    }
}
