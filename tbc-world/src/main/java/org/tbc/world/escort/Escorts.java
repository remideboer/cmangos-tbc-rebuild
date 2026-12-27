package org.tbc.world.escort;

import org.tbc.world.ai.WaypointNode;
import org.tbc.world.entity.Creature;
import org.tbc.world.entity.GameObject;
import org.tbc.world.entity.Player;
import org.tbc.world.entity.Unit;
import org.tbc.world.map.GameMap;
import org.tbc.world.world.World;

import java.util.HashMap;
import java.util.List;
import java.util.Map;

/** The NPCs of one map that are on their way with a player. */
public final class Escorts {
    /** Twice INTERACTION_DISTANCE. */
    private static final double OBJECT_RANGE = 10;

    private static final double START_RANGE = 20;

    private final Map<Long, Escort> running = new HashMap<>();

    /** A quest was accepted from this NPC. In the middle of a fight it sets off once that is over. */
    public static void accepted(World world, GameMap map, Creature npc, Player p, int quest) {
        if (npc == null || !npc.alive() || map.escorts.running.containsKey(npc.guid)) {
            return;
        }
        for (EscortPlan plan : EscortBook.of(quest)) {
            List<WaypointNode> way = plan.way(world.objectMgr.waypoints, npc.entry);
            if (plan.goal != null || !way.isEmpty() && (!plan.nearStart || starts(npc, way.get(0)))) {
                Escort e = new Escort(world, map, npc, p, plan, way);
                map.escorts.running.put(npc.guid, e);
                e.begin();
                return;
            }
        }
    }

    /** Is it the NPC that decides whether this quest is done? Some rows of quest_template do not say so. */
    public static boolean decides(int quest) {
        return !EscortBook.of(quest).isEmpty();
    }

    /** How an NPC waits for somebody to take its quest, where the database does not say so. */
    public static void pose(Creature npc) {
        if (npc.entry == Followers.RINGO) {
            npc.applyStandState(Unit.UNIT_STAND_STATE_DEAD);
        }
    }

    private static boolean starts(Creature npc, WaypointNode first) {
        return Math.hypot(npc.x - first.x(), npc.y - first.y()) <= START_RANGE;
    }

    /** A player used an object: the one an escort waits for? */
    public static void used(GameMap map, GameObject go) {
        for (Escort e : List.copyOf(map.escorts.running.values())) {
            if (e.plan.usedObject == go.entry && e.npc.distance2d(go) <= OBJECT_RANGE) {
                e.plan.used.run(e);
            }
        }
    }

    /** A spell of a player reached this NPC: the one that wakes it? */
    public static void hit(GameMap map, Creature npc, int spell) {
        Escort e = map.escorts.running.get(npc.guid);
        if (e != null && e.plan.hitBySpell == spell) {
            e.plan.hit.run(e);
        }
    }

    public Escort of(Creature npc) {
        return running.get(npc.guid);
    }

    public void tick(int diff) {
        for (Escort e : List.copyOf(running.values())) {
            if (!e.tick(diff)) {
                running.remove(e.npc.guid);
            }
        }
    }
}
