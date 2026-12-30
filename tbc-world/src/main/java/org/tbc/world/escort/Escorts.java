package org.tbc.world.escort;

import org.tbc.world.ai.WaypointNode;
import org.tbc.world.entity.Creature;
import org.tbc.world.entity.GameObject;
import org.tbc.world.entity.Player;
import org.tbc.world.entity.Posture;
import org.tbc.world.map.GameMap;
import org.tbc.world.world.World;

import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/** The NPCs of one map that are on their way with a player. */
public final class Escorts {
    private static final double START_RANGE = 20;
    /** How far the one a quest is about can be from the one who gives it. */
    private static final double PERFORMER_RANGE = 25;

    private final Map<Long, Escort> running = new HashMap<>();

    /** Someone whom this player escorts is running. */
    public boolean hurry(Player p) {
        return !running.isEmpty() && running.values().stream().anyMatch(e -> e.hurries(p));
    }

    /** This NPC is on its way with a player, or follows one. */
    public boolean leads(Creature c) {
        return running.containsKey(c.guid);
    }

    /** A quest was accepted from this NPC. In the middle of a fight it sets off once that is over. */
    public static void accepted(World world, GameMap map, Creature giver, Player p, int quest) {
        if (giver == null) {
            return;
        }
        for (EscortPlan plan : EscortBook.of(quest)) {
            Creature npc = plan.performer == 0 ? giver : performer(map, giver, plan.performer);
            if (npc == null || !npc.alive() || map.escorts.running.containsKey(npc.guid)) {
                return;
            }
            List<WaypointNode> way = plan.way(world.objectMgr.waypoints, npc.entry);
            if (plan.goal != null || plan.stays || !way.isEmpty() && (!plan.nearStart || starts(npc, way.get(0)))) {
                Escort e = new Escort(world, map, npc, p, plan, way);
                map.escorts.running.put(npc.guid, e);
                e.begin();
                return;
            }
        }
    }

    /** Is it the NPC that decides whether this quest is done? Some rows of quest_template do not say so. */
    public static boolean decides(int quest) {
        return EscortBook.of(quest).stream().anyMatch(plan -> !plan.aside);
    }

    /** How an NPC waits for somebody to take its quest, where the database does not say so. */
    public static void pose(Creature npc) {
        if (npc.entry == Followers.RINGO) {
            npc.posture.applyStandState(Posture.UNIT_STAND_STATE_DEAD);
        }
    }

    private static Creature performer(GameMap map, Creature giver, int entry) {
        return map.nearbyCreatures(giver, PERFORMER_RANGE).stream().filter(c -> c.entry == entry && c.alive())
                .min(Comparator.comparingDouble(giver::distance2d)).orElse(null);
    }

    private static boolean starts(Creature npc, WaypointNode first) {
        return Math.hypot(npc.x - first.x(), npc.y - first.y()) <= START_RANGE;
    }

    /** A player used an object: the one an escort waits for? */
    public static void used(GameMap map, GameObject go) {
        for (Escort e : List.copyOf(map.escorts.running.values())) {
            if (e.npc.distance2d(go) <= e.plan.objectRange) {
                e.plan.used(go.entry).run(e);
            }
        }
    }

    /** A spell reached this NPC: the one it, or whoever called it, waits for? */
    public static void hit(GameMap map, Creature npc, int spell) {
        Escort e = map.escorts.running.get(npc.guid);
        if (e != null && e.plan.hitBySpell == spell) {
            e.plan.hit.run(e);
        }
        if (npc.temporarySummon) {
            List.copyOf(map.escorts.running.values()).forEach(x -> x.hitCompany(npc, spell));
        }
    }

    public Escort of(Creature npc) {
        return running.get(npc.guid);
    }

    public void tick(int diff) {
        for (Escort e : List.copyOf(running.values())) {
            if (!e.tick(diff)) {
                running.remove(e.npc.guid);
                e.ended();
            }
        }
    }
}
