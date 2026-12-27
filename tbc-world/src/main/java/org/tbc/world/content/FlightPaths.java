package org.tbc.world.content;

import org.tbc.world.Deviation;
import org.tbc.world.entity.Creature;
import org.tbc.world.entity.Player;
import org.tbc.world.entity.ReputationMgr;

import java.util.Collection;
import java.util.Set;

/**
 * Where a character can fly to: the nodes that it has discovered, and with {@link Deviation#ALL_FLIGHT_PATHS} every node
 * with a flight master of its own side or a neutral one. docs/features/all-flight-paths.md
 */
public final class FlightPaths {
    /** DBCStructure.h TaxiMaskSize. */
    public static final int WORDS = 16;
    /** The distance squared at which a flight still starts; every flight master stands within ten yards of its node. */
    private static final float REACH_SQUARED = 1000f;
    private static final int THRALLMAR = 99;
    private static final int HONOR_HOLD = 100;
    private static final int SHATTERED_SUN = 213;

    private FlightPaths() {
    }

    /** The node of this flight master for that side, 0 when it only serves the other one. */
    public static int stop(ObjectMgr mgr, Creature master, int team) {
        return stop(mgr, master.x, master.y, master.z, master.mapId, team);
    }

    private static int stop(ObjectMgr mgr, float x, float y, float z, int map, int team) {
        TaxiNode node = mgr.taxiNodes.get(mgr.nearestTaxiNode(x, y, z, map, team));
        if (node == null) {
            return 0;
        }
        float dx = node.x() - x;
        float dy = node.y() - y;
        float dz = node.z() - z;
        return dx * dx + dy * dy + dz * dz > REACH_SQUARED ? 0 : node.id();
    }

    public static boolean known(ObjectMgr mgr, Player p, int node) {
        return p.taxiKnown(node) || Deviation.ALL_FLIGHT_PATHS.on() && node > 0 && node <= WORDS * 32
                && (served(mgr, p.team)[(node - 1) / 32] & 1 << (node - 1) % 32) != 0;
    }

    /** What the flight map gets. The character itself keeps only what it has discovered. */
    public static int[] mask(ObjectMgr mgr, Player p) {
        int[] mask = p.taxiMask.clone();
        if (Deviation.ALL_FLIGHT_PATHS.on()) {
            int[] served = served(mgr, p.team);
            for (int i = 0; i < WORDS; i++) {
                mask[i] |= served[i];
            }
        }
        return mask;
    }

    /** The nodes with a flight master for that side. Nodes of quests, ships and tests have none. */
    private static int[] served(ObjectMgr mgr, int team) {
        return mgr.taxiRoutes.served.computeIfAbsent(team, side -> {
            int[] mask = new int[WORDS];
            for (Spawn s : mgr.creatureSpawns()) {
                CreatureTemplate t = mgr.creature(s.entry());
                if (t == null || (t.npcFlags() & Content.UNIT_NPC_FLAG_FLIGHTMASTER) == 0) {
                    continue;
                }
                int node = stop(mgr, s.x(), s.y(), s.z(), s.map(), side);
                if (node > 0 && node <= WORDS * 32) {
                    mask[(node - 1) / 32] |= 1 << (node - 1) % 32;
                }
            }
            return mask;
        });
    }

    /** PlayerTaxi::InitTaxiNodesForLevel: what every character of this race knows, also one from before these were kept. */
    public static void giveStartingNodes(Player p) {
        for (int node : home(p.race)) {
            p.learnTaxi(node);
        }
        p.learnTaxi(p.team == ReputationMgr.TEAM_ALLIANCE ? HONOR_HOLD : THRALLMAR);
        p.learnTaxi(SHATTERED_SUN);
    }

    private static int[] home(int race) {
        return switch (race) {
            case 1 -> new int[] {2};
            case 2, 8 -> new int[] {23};
            case 3, 7 -> new int[] {6};
            case 4 -> new int[] {26, 27};
            case 5 -> new int[] {11};
            case 6 -> new int[] {22};
            case 10 -> new int[] {82};
            case 11 -> new int[] {94};
            default -> new int[0];
        };
    }

    /**
     * DBCStores.cpp sTaxiNodesMask: a node from which only spells fly is no part of the network. Without this the flight
     * master of Area 52 stands nearest to the start of a quest flight, for the Horde.
     */
    public static void leaveOutSpellFlights(ObjectMgr mgr, Set<Integer> pathsOfSpells) {
        mgr.taxiNodes.replaceAll((id, node) -> {
            Collection<Integer> paths = mgr.taxiRoutes.pathsFrom(id);
            return paths.isEmpty() || !pathsOfSpells.containsAll(paths) ? node
                    : new TaxiNode(id, node.mapId(), node.x(), node.y(), node.z(), false, false);
        });
        mgr.taxiRoutes.served.clear();
    }
}
