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
            PreparedStatement ps = c.prepareStatement("SELECT name FROM character_name WHERE character_id = ?");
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

    /**
     * ObjectMgr::GetPlayerGuidByName for someone who is not in the world. Whoever was not loaded since the start of
     * the server comes from the database, with no more than what others need to know: who, whose and which side.
     */
    static Player byName(Map<Integer, Player> memory, DbPool chars, String name) {
        if (name == null || name.isEmpty()) {
            return null;
        }
        for (Player p : memory.values()) {
            if (p.name.equalsIgnoreCase(name)) {
                return p;
            }
        }
        if (chars == null) {
            return null;
        }
        try (Connection c = chars.get(); PreparedStatement ps = c.prepareStatement(
                "SELECT p.id, p.account_id, n.name, p.race_id, p.class_id, p.level, p.gender FROM character_name n "
                        + "JOIN player_character p ON p.id = n.character_id WHERE n.name = ?")) {
            ps.setString(1, name);
            ResultSet rs = ps.executeQuery();
            if (!rs.next()) {
                return null;
            }
            Player p = new Player();
            p.guid = Guid.player(rs.getInt(1));
            p.accountId = rs.getInt(2);
            p.name = rs.getString(3);
            p.race = rs.getInt(4);
            p.clazz = rs.getInt(5);
            p.level = rs.getInt(6);
            p.gender = rs.getInt(7);
            CharacterStore.fillRace(p);
            return p;
        } catch (Exception e) {
            log.warn("byName {}", e.getMessage());
            return null;
        }
    }

    /** In memory too: a new character can still be waiting for the database. */
    static boolean nameInUse(Map<Integer, Player> memory, DbPool chars, String name) {
        if (memory.values().stream().anyMatch(p -> p.deleteDateMs == 0 && p.name.equalsIgnoreCase(name))) {
            return true;
        }
        if (chars == null) {
            return false;
        }
        try (Connection c = chars.get();
             PreparedStatement ps = c.prepareStatement("SELECT 1 FROM character_name WHERE name = ?")) {
            ps.setString(1, name);
            return ps.executeQuery().next();
        } catch (Exception e) {
            log.warn("nameInUse {}", e.getMessage());
            return false;
        }
    }
}
