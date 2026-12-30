package org.tbc.world.map;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.tbc.common.DbPool;
import org.tbc.world.session.DeathHandler;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * To which graveyard a dead player goes: the closest one of the zone that is open to the faction. CMaNGOS
 * GraveyardManager.
 *
 * <p>Changes when: the choice of a graveyard changes, or the table it comes from.
 * <p>Works with: {@link AreaTable} (the zone of an area), {@code DeathHandler} (sends the ghost there).
 */
public final class GraveyardManager {
    private static final Logger log = LoggerFactory.getLogger(GraveyardManager.class);
    public static final int TEAM_BOTH = 0;
    public static final int HORDE = 67;
    public static final int ALLIANCE = 469;
    public static final int AREALINK = 0;
    public static final int MAPLINK = 1;
    public static final int DEFAULT_ALLIANCE = 4;
    public static final int DEFAULT_HORDE = 10;

    public record Loc(int id, int map, float x, float y, float z, float o) {}

    private record Link(int locId, int team) {}

    private final Map<Integer, Loc> locs = new HashMap<>();
    private final Map<Integer, List<Link>> links = new HashMap<>();

    public static GraveyardManager seeded() {
        GraveyardManager g = new GraveyardManager();
        g.addLoc(new Loc(DEFAULT_ALLIANCE, DeathHandler.GY_ELWYNN_MAP, DeathHandler.GY_ELWYNN_X,
                DeathHandler.GY_ELWYNN_Y, DeathHandler.GY_ELWYNN_Z, 0f));
        g.addLoc(new Loc(DEFAULT_HORDE, 1, -618.518f, -4251.67f, 38.718f, 0f));
        g.addLink(DEFAULT_ALLIANCE, 0, MAPLINK, ALLIANCE);
        g.addLink(DEFAULT_HORDE, 1, MAPLINK, HORDE);
        g.addLoc(new Loc(100, 0, -6220f, 330f, 383f, 0f));
        g.addLink(100, 0, MAPLINK, ALLIANCE);
        g.addLink(100, AreaTable.DUN_MOROGH, AREALINK, TEAM_BOTH);
        // tbc-db world_safe_locs + game_graveyard_zone Elwynn Forest (zone 12).
        g.addLoc(new Loc(105, 0, -8935.33f, -188.646f, 80.4165f, 2.72271f));
        g.addLoc(new Loc(106, 0, -9339.46f, 171.408f, 61.5618f, 4.57276f));
        g.addLoc(new Loc(854, 0, -9552.46f, -1374.05f, 51.2332f, 1.76278f));
        g.addLink(105, AreaTable.ELWYNN_FOREST, AREALINK, ALLIANCE);
        g.addLink(106, AreaTable.ELWYNN_FOREST, AREALINK, ALLIANCE);
        g.addLink(854, AreaTable.ELWYNN_FOREST, AREALINK, TEAM_BOTH);
        // tbc-db Eversong Woods (3430): Sunstrider Isle GY 912 is nearest for createinfo zone 3431.
        g.addLoc(new Loc(912, 530, 10458.5f, -6364.61f, 39.7907f, 5.49779f));
        g.addLoc(new Loc(914, 530, 8936.56f, -7439.9f, 82.0856f, 5.49779f));
        g.addLoc(new Loc(921, 530, 9407f, -6847.67f, 16f, 5.70723f));
        g.addLoc(new Loc(922, 530, 8709.46f, -6671.76f, 70.336f, 3.14159f));
        g.addLink(912, AreaTable.EVERSONG_WOODS, AREALINK, TEAM_BOTH);
        // tbc-db has no 3431 row; CMaNGOS uses parent zone. Seed the area so a missed parent
        // still ports to Sunstrider GY 912 instead of Horde default (map 1 / void).
        g.addLink(912, AreaTable.SUNSTRIDER_ISLE, AREALINK, TEAM_BOTH);
        g.addLink(914, AreaTable.EVERSONG_WOODS, AREALINK, TEAM_BOTH);
        g.addLink(921, AreaTable.EVERSONG_WOODS, AREALINK, TEAM_BOTH);
        g.addLink(921, 3487, AREALINK, TEAM_BOTH); // Silvermoon City
        g.addLink(922, AreaTable.EVERSONG_WOODS, AREALINK, TEAM_BOTH);
        // Horde map-530 safety: stay on Eversong, not Barrens default / void.
        g.addLink(912, 530, MAPLINK, HORDE);
        // tbc-db Azuremyst (3524): Ammen Vale GY 918; no DB row for createinfo area 3526.
        g.addLoc(new Loc(918, 530, -4123.14f, -13660.1f, 74.6f, 5.49779f));
        g.addLoc(new Loc(923, 530, -4312.77f, -12441f, 17.1903f, 3.66519f));
        g.addLink(918, AreaTable.AMMEN_VALE, AREALINK, TEAM_BOTH);
        g.addLink(918, AreaTable.AZUREMYST, AREALINK, TEAM_BOTH);
        g.addLink(923, AreaTable.AZUREMYST, AREALINK, TEAM_BOTH);
        // Alliance map-530 safety: stay on Azuremyst, not Elwynn default / void.
        g.addLink(918, 530, MAPLINK, ALLIANCE);
        // tbc-db Teldrassil (141): Aldrassil GY 93 is nearest for Shadowglen createinfo spawn.
        g.addLoc(new Loc(90, 1, 10054.3f, 2117.12f, 1329.63f, 2.40855f));
        g.addLoc(new Loc(91, 1, 9701.25f, 945.62f, 1291.35f, 2.72271f));
        g.addLoc(new Loc(93, 1, 10384.8f, 811.531f, 1317.54f, 1.11701f));
        g.addLoc(new Loc(129, 1, 8706f, 965f, 13.27f, 0f));
        g.addLink(90, AreaTable.TELDRASSIL, AREALINK, ALLIANCE);
        g.addLink(91, AreaTable.TELDRASSIL, AREALINK, TEAM_BOTH);
        g.addLink(93, AreaTable.TELDRASSIL, AREALINK, ALLIANCE);
        g.addLink(93, AreaTable.SHADOWGLEN, AREALINK, ALLIANCE);
        g.addLink(129, AreaTable.TELDRASSIL, AREALINK, ALLIANCE);
        // Alliance map fallback: stay on Kalimdor (Aldrassil) instead of Elwynn void.
        g.addLink(93, 1, MAPLINK, ALLIANCE);
        // Horde starters (in-memory; tbc-db has these AREALINKs when SQL loads).
        g.addLoc(new Loc(94, 0, 1882.94f, 1629.11f, 94.4175f, 4.64258f));
        g.addLoc(new Loc(709, 1, -634.635f, -4296.03f, 40.5254f, 4.11898f));
        g.addLoc(new Loc(34, 1, -2944.56f, -153.215f, 65.786f, 1.88496f));
        g.addLink(94, AreaTable.TIRISFAL, AREALINK, HORDE);
        g.addLink(709, AreaTable.DUROTAR, AREALINK, HORDE);
        g.addLink(34, AreaTable.MULGORE, AREALINK, HORDE);
        // EK Horde map safety: Deathknell instead of Barrens default / void.
        g.addLink(94, 0, MAPLINK, HORDE);
        g.applyStormwindSpiritHealers();
        return g;
    }

    public void addLoc(Loc loc) {
        locs.put(loc.id, loc);
    }

    public void addLink(int locId, int ghostLoc, int linkKind, int team) {
        links.computeIfAbsent(key(ghostLoc, linkKind), k -> new ArrayList<>()).add(new Link(locId, team));
    }

    public void load(DbPool world) {
        if (world == null) {
            return;
        }
        try (Connection c = world.get()) {
            try (PreparedStatement ps = c.prepareStatement("SELECT id, map, x, y, z, o FROM world_safe_locs");
                    ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    addLoc(new Loc(rs.getInt(1), rs.getInt(2), rs.getFloat(3), rs.getFloat(4), rs.getFloat(5),
                            rs.getFloat(6)));
                }
            }
            try (PreparedStatement ps = c.prepareStatement(
                    "SELECT id, ghost_loc, link_kind, faction FROM game_graveyard_zone");
                    ResultSet rs = ps.executeQuery()) {
                int n = 0;
                while (rs.next()) {
                    addLink(rs.getInt(1), rs.getInt(2), rs.getInt(3), rs.getInt(4));
                    n++;
                }
                // Merge (do not clear seeds): tbc-db has no map-1 Alliance MAPLINK, so wiping
                // seeds sent Kalimdor ghosts to Elwynn / void when area/zone resolution missed.
                if (n > 0) {
                    log.info("loaded {} game_graveyard_zone rows", n);
                }
            }
        } catch (Exception e) {
            log.warn("graveyard load failed: {}", e.getMessage());
        }
        ensureSunstriderSafety();
        applyStormwindSpiritHealers();
    }

    /**
     * tbc-db links Stormwind City 1519 to world_safe_locs 107, outside the gates, and
     * no spirit healer is spawned there. Alliance ghosts use the nearest Elwynn healer
     * instead: 105 Northshire, 106 Goldshire, 854 Eastvale.
     */
    void applyStormwindSpiritHealers() {
        removeLink(107, AreaTable.STORMWIND, AREALINK);
        addLink(105, AreaTable.STORMWIND, AREALINK, ALLIANCE);
        addLink(106, AreaTable.STORMWIND, AREALINK, ALLIANCE);
        addLink(854, AreaTable.STORMWIND, AREALINK, ALLIANCE);
    }

    private void removeLink(int locId, int ghostLoc, int linkKind) {
        List<Link> list = links.get(key(ghostLoc, linkKind));
        if (list == null) {
            return;
        }
        list.removeIf(link -> link.locId == locId);
    }

    /** tbc-db has no 3431 AREALINK; keep Isle GY 912 after SQL overlay. */
    private void ensureSunstriderSafety() {
        addLoc(new Loc(912, 530, 10458.5f, -6364.61f, 39.7907f, 5.49779f));
        addLink(912, AreaTable.EVERSONG_WOODS, AREALINK, TEAM_BOTH);
        addLink(912, AreaTable.SUNSTRIDER_ISLE, AREALINK, TEAM_BOTH);
        addLink(912, 530, MAPLINK, HORDE);
    }

    public Loc closest(int mapId, float x, float y, float z, int team, int areaId) {
        return closest(mapId, x, y, z, team, areaId, 0);
    }

    /**
     * CMaNGOS GraveyardManager::GetClosestGraveYard: area AREALINK, then zone
     * AREALINK, then map MAPLINK, then default Alliance 4 / Horde 10.
     */
    public Loc closest(int mapId, float x, float y, float z, int team, int areaId, int zoneId) {
        Loc found = null;
        if (areaId != 0) {
            found = closestIn(key(areaId, AREALINK), x, y, z, mapId, team);
        }
        if (found == null && zoneId != 0) {
            found = closestIn(key(zoneId, AREALINK), x, y, z, mapId, team);
        }
        if (found == null) {
            found = closestIn(key(mapId, MAPLINK), x, y, z, mapId, team);
        }
        if (found == null) {
            found = locs.get(team == HORDE ? DEFAULT_HORDE : DEFAULT_ALLIANCE);
        }
        return found;
    }

    private Loc closestIn(int linkKey, float x, float y, float z, int mapId, int team) {
        List<Link> list = links.get(linkKey);
        if (list == null) {
            return null;
        }
        Loc near = null;
        double nearDist = Double.MAX_VALUE;
        Loc far = null;
        for (Link link : list) {
            if (link.team != TEAM_BOTH && link.team != team && team != TEAM_BOTH) {
                continue;
            }
            Loc entry = locs.get(link.locId);
            if (entry == null) {
                continue;
            }
            if (entry.map != mapId) {
                if (far == null) {
                    far = entry;
                }
                continue;
            }
            double d = dist2(entry.x - x, entry.y - y, entry.z - z);
            if (d < nearDist) {
                nearDist = d;
                near = entry;
            }
        }
        return near != null ? near : far;
    }

    private static double dist2(float dx, float dy, float dz) {
        return dx * dx + dy * dy + dz * dz;
    }

    private static int key(int locationId, int linkKind) {
        return locationId | (linkKind << 31);
    }
}
