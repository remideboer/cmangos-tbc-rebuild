package org.tbc.world.persist;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.util.Map;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.tbc.common.DbPool;
import org.tbc.world.entity.Guid;
import org.tbc.world.entity.Player;

/** Name reads for {@link CharacterStore}: in-world, snapshot, then SQL. */
final class CharacterNameLookup {
    private static final Logger log = LoggerFactory.getLogger(CharacterNameLookup.class);

    private CharacterNameLookup() {
    }

    /** ObjectMgr::GetPlayerNameByGUID — in-world first, then snapshot, then SQL. */
    static String nameByGuid(Map<Integer, Player> inWorld, Map<Integer, Player> memory, DbPool chars, long guid) {
        int g = Guid.low(guid);
        Player live = inWorld.get(g);
        if (live != null) {
            return live.name;
        }
        Player snap = memory.get(g);
        if (snap != null) {
            return snap.name;
        }
        if (chars == null) {
            return null;
        }
        try (Connection c = chars.get()) {
            PreparedStatement ps = c.prepareStatement("SELECT name FROM characters WHERE guid = ?");
            ps.setInt(1, g);
            ResultSet rs = ps.executeQuery();
            if (rs.next()) {
                return rs.getString(1);
            }
            return null;
        } catch (Exception e) {
            log.warn("nameByGuid {}", e.getMessage());
            return null;
        }
    }

    static boolean nameInUse(Map<Integer, Player> memory, DbPool chars, String name) {
        if (chars == null) {
            return memory.values().stream().anyMatch(p -> p.name.equalsIgnoreCase(name));
        }
        try (Connection c = chars.get()) {
            PreparedStatement ps = c.prepareStatement(
                    "SELECT 1 FROM characters WHERE name = ? AND deleteDate IS NULL");
            ps.setString(1, name);
            return ps.executeQuery().next();
        } catch (Exception e) {
            return memory.values().stream().anyMatch(p -> p.name.equalsIgnoreCase(name));
        }
    }

    /** Rename availability ignores deleteDate, matching the previous CharacterStore query. */
    static boolean nameExists(Map<Integer, Player> memory, DbPool chars, String name) {
        if (chars == null) {
            return memory.values().stream().anyMatch(p -> p.name.equalsIgnoreCase(name));
        }
        try (Connection c = chars.get()) {
            PreparedStatement ps = c.prepareStatement("SELECT 1 FROM characters WHERE name = ?");
            ps.setString(1, name);
            return ps.executeQuery().next();
        } catch (Exception e) {
            return memory.values().stream().anyMatch(p -> p.name.equalsIgnoreCase(name));
        }
    }
}
