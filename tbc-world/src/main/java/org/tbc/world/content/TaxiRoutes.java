package org.tbc.world.content;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.tbc.world.net.wow8606.DbcFile;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/** The lines that flights follow, from TaxiPath.dbc and TaxiPathNode.dbc, and the mount of each start. */
public final class TaxiRoutes {
    private static final Logger log = LoggerFactory.getLogger(TaxiRoutes.class);
    /** TaxiNodes.dbc: MountCreatureID[2], first the Horde and then the Alliance. */
    private static final int NODE_MOUNT_HORDE = 22;
    private static final int NODE_MOUNT_ALLIANCE = 23;

    /** One TaxiPath.dbc row. */
    public record Route(int id, int from, int to, int price) {
    }

    /** One TaxiPathNode.dbc row. */
    public record Point(int index, int mapId, float x, float y, float z) {
    }

    private final Map<Integer, Route> routes = new HashMap<>();
    private final Map<Long, Route> byEnds = new HashMap<>();
    private final Map<Integer, List<Point>> points = new HashMap<>();
    private final Map<Integer, int[]> mounts = new HashMap<>();
    /** By team, the nodes with a flight master; {@link FlightPaths} fills it at the first question. */
    final Map<Integer, int[]> served = new HashMap<>();

    public void put(Route route, List<Point> line) {
        routes.put(route.id(), route);
        byEnds.put(ObjectMgr.taxiKey(route.from(), route.to()), route);
        points.put(route.id(), new ArrayList<>(line));
    }

    /** Creature entries whose look the flight from {@code node} gives; 0 = that side has no mount here. */
    public void mounts(int node, int horde, int alliance) {
        mounts.put(node, new int[] {horde, alliance});
    }

    public Route route(int id) {
        return routes.get(id);
    }

    public Route between(int from, int to) {
        return byEnds.get(ObjectMgr.taxiKey(from, to));
    }

    /** The rows of TaxiPath.dbc that start at {@code node}. */
    List<Integer> pathsFrom(int node) {
        return routes.values().stream().filter(r -> r.from() == node).map(Route::id).toList();
    }

    public List<Point> line(int routeId) {
        return points.getOrDefault(routeId, List.of());
    }

    /** ObjectMgr::GetTaxiMountDisplayId: the mount of the own side, else that of the other. */
    public int mountCreature(int node, boolean alliance) {
        int[] both = mounts.getOrDefault(node, new int[2]);
        int own = both[alliance ? 1 : 0];
        return own != 0 ? own : both[alliance ? 0 : 1];
    }

    void load(Path dataDir, Map<Integer, TaxiNode> nodes) {
        Path dbc = dataDir == null ? null : dataDir.resolve("dbc");
        if (dbc == null || !Files.isRegularFile(dbc.resolve("TaxiPathNode.dbc"))) {
            return;
        }
        try {
            for (int[] r : DbcFile.load(dbc.resolve("TaxiNodes.dbc")).records) {
                int horde = r[NODE_MOUNT_HORDE];
                int alliance = r[NODE_MOUNT_ALLIANCE];
                nodes.put(r[0], new TaxiNode(r[0], r[1], real(r[2]), real(r[3]), real(r[4]), alliance != 0, horde != 0));
                mounts(r[0], horde, alliance);
            }
            Map<Integer, List<Point>> lines = new HashMap<>();
            for (int[] r : DbcFile.load(dbc.resolve("TaxiPathNode.dbc")).records) {
                lines.computeIfAbsent(r[1], k -> new ArrayList<>())
                        .add(new Point(r[2], r[3], real(r[4]), real(r[5]), real(r[6])));
            }
            lines.values().forEach(l -> l.sort(Comparator.comparingInt(Point::index)));
            for (int[] r : DbcFile.load(dbc.resolve("TaxiPath.dbc")).records) {
                put(new Route(r[0], r[1], r[2], r[3]), lines.getOrDefault(r[0], List.of()));
            }
            log.info("loaded {} taxi routes, {} taxi nodes", routes.size(), nodes.size());
        } catch (Exception e) {
            log.warn("taxi DBC files skipped: {}", e.getMessage());
        }
    }

    private static float real(int bits) {
        return Float.intBitsToFloat(bits);
    }
}
