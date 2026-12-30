package org.tbc.world.ai;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.sql.Connection;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeMap;

/**
 * The routes that creatures walk, from the tables creature_movement and creature_movement_template. The route of a
 * single spawn goes before that of its entry. A route that holds a point 0 is skipped. CMaNGOS WaypointManager.
 *
 * <p>Changes when: routes come from another table, or are chosen in another way.
 * <p>Works with: {@link WaypointNode} (one point), {@code CreatureSpawner} (gives a creature its route),
 * {@code EscortPlan} (the route of an escort).
 */
public final class WaypointStore {
    private static final Logger log = LoggerFactory.getLogger(WaypointStore.class);

    private final Map<Integer, List<WaypointNode>> byGuid = new HashMap<>();
    private final Map<Integer, List<WaypointNode>> byEntry = new HashMap<>();
    /** creature_movement_template with PathId > 0: entry, then path. Only scripts start these. */
    private final Map<Integer, Map<Integer, List<WaypointNode>>> scripted = new HashMap<>();
    /** waypoint_path: not tied to a creature. */
    private final Map<Integer, List<WaypointNode>> shared = new HashMap<>();
    /** script_waypoint with PathId 0: the way of an escorted NPC, by entry. */
    private final Map<Integer, List<WaypointNode>> escorts = new HashMap<>();

    /** Path for a spawn; empty when neither table has one. */
    public List<WaypointNode> pathFor(int spawnGuid, int entry) {
        List<WaypointNode> path = byGuid.get(spawnGuid);
        if (path == null) {
            path = byEntry.get(entry);
        }
        return path == null ? List.of() : path;
    }

    public void putGuidPath(int spawnGuid, List<WaypointNode> path) {
        byGuid.put(spawnGuid, List.copyOf(path));
    }

    public void putEntryPath(int entry, List<WaypointNode> path) {
        byEntry.put(entry, List.copyOf(path));
    }

    /** creature_movement_template path of a script; empty when it does not exist. */
    public List<WaypointNode> scriptedPath(int entry, int pathId) {
        return scripted.getOrDefault(entry, Map.of()).getOrDefault(pathId, List.of());
    }

    public void putScriptedPath(int entry, int pathId, List<WaypointNode> path) {
        scripted.computeIfAbsent(entry, k -> new HashMap<>()).put(pathId, List.copyOf(path));
    }

    /** waypoint_path row set; empty when it does not exist. */
    public List<WaypointNode> sharedPath(int pathId) {
        return shared.getOrDefault(pathId, List.of());
    }

    public void putSharedPath(int pathId, List<WaypointNode> path) {
        shared.put(pathId, List.copyOf(path));
    }

    /** script_waypoint of an escorted NPC; empty when it does not exist. */
    public List<WaypointNode> escortPath(int entry) {
        return escorts.getOrDefault(entry, List.of());
    }

    public void putEscortPath(int entry, List<WaypointNode> path) {
        escorts.put(entry, List.copyOf(path));
    }

    public int guidPaths() {
        return byGuid.size();
    }

    public int entryPaths() {
        return byEntry.size();
    }

    public void load(Connection conn) {
        byGuid.clear();
        byEntry.clear();
        scripted.clear();
        shared.clear();
        escorts.clear();
        if (conn == null) {
            return;
        }
        int guidPoints = read(conn, "SELECT Id, Point, PositionX, PositionY, PositionZ, Orientation, WaitTime, "
                + "ScriptId FROM creature_movement", byGuid);
        int entryPoints = read(conn, "SELECT Entry, Point, PositionX, PositionY, PositionZ, Orientation, WaitTime, "
                + "ScriptId FROM creature_movement_template WHERE PathId = 0", byEntry);
        Map<Integer, List<WaypointNode>> numbered = new HashMap<>();
        for (int pathId : pathIds(conn)) {
            numbered.clear();
            read(conn, "SELECT Entry, Point, PositionX, PositionY, PositionZ, Orientation, WaitTime, "
                    + "ScriptId FROM creature_movement_template WHERE PathId = " + pathId, numbered);
            numbered.forEach((entry, path) -> putScriptedPath(entry, pathId, path));
        }
        read(conn, "SELECT PathId, Point, PositionX, PositionY, PositionZ, Orientation, WaitTime, "
                + "ScriptId FROM waypoint_path", shared);
        // This table holds 0 where the others hold 100 for no facing.
        read(conn, "SELECT Entry, Point, PositionX, PositionY, PositionZ, "
                + "CASE WHEN Orientation = 0 THEN 100 ELSE Orientation END, WaitTime, 0 "
                + "FROM script_waypoint WHERE PathId = 0", escorts);
        log.info("loaded {} creature_movement paths ({} points), {} creature_movement_template paths ({} points)",
                byGuid.size(), guidPoints, byEntry.size(), entryPoints);
    }

    private static List<Integer> pathIds(Connection conn) {
        List<Integer> ids = new ArrayList<>();
        try (Statement st = conn.createStatement();
             ResultSet rs = st.executeQuery("SELECT DISTINCT PathId FROM creature_movement_template WHERE PathId > 0")) {
            while (rs.next()) {
                ids.add(rs.getInt(1));
            }
        } catch (SQLException e) {
            log.warn("scripted waypoint paths skipped: {}", e.getMessage());
        }
        return ids;
    }

    private int read(Connection conn, String sql, Map<Integer, List<WaypointNode>> into) {
        Map<Integer, TreeMap<Integer, WaypointNode>> paths = new HashMap<>();
        Set<Integer> invalid = new HashSet<>();
        int points = 0;
        try (Statement st = conn.createStatement(); ResultSet rs = st.executeQuery(sql)) {
            while (rs.next()) {
                int id = rs.getInt(1);
                int point = rs.getInt(2);
                if (point == 0) {
                    invalid.add(id);
                }
                float ori = rs.getFloat(6);
                WaypointNode node = new WaypointNode(rs.getFloat(3), rs.getFloat(4), rs.getFloat(5),
                        ori == WaypointNode.NO_ORIENTATION_DB ? Float.NaN : ori,
                        Math.max(0, rs.getInt(7)), rs.getInt(8));
                paths.computeIfAbsent(id, k -> new TreeMap<>()).put(point, node);
                points++;
            }
        } catch (SQLException e) {
            log.warn("waypoint load skipped ({}): {}", sql.substring(sql.indexOf("FROM") + 5), e.getMessage());
            return 0;
        }
        for (Map.Entry<Integer, TreeMap<Integer, WaypointNode>> e : paths.entrySet()) {
            if (invalid.contains(e.getKey())) {
                log.debug("waypoint path {} has point 0, skipped", e.getKey());
                continue;
            }
            into.put(e.getKey(), Collections.unmodifiableList(
                    into == shared ? numbered(e.getValue()) : new ArrayList<>(e.getValue().values())));
        }
        return points;
    }

    /** Scripts name points by number, and some paths leave a number out: there the creature is where it was. */
    static List<WaypointNode> numbered(TreeMap<Integer, WaypointNode> points) {
        List<WaypointNode> path = new ArrayList<>();
        boolean sparse = points.lastKey() - points.firstKey() >= 2 * points.size();
        for (Map.Entry<Integer, WaypointNode> e : points.entrySet()) {
            while (!sparse && !path.isEmpty() && path.size() < e.getKey() - points.firstKey()) {
                WaypointNode last = path.get(path.size() - 1);
                path.add(new WaypointNode(last.x(), last.y(), last.z(), Float.NaN, 0, 0));
            }
            path.add(e.getValue());
        }
        return path;
    }
}
