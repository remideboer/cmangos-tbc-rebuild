package org.tbc.world.persist;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.tbc.world.entity.Guid;
import org.tbc.world.entity.Player;
import org.tbc.world.entity.Rest;
import org.tbc.world.net.wow8606.UpdateFields;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Savepoint;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Writes the row of one character with what only some characters have, and the action bars.
 *
 * <p>Changes when: the row gets another column, or the action bars are stored in another way.
 * <p>Works with: {@link CharacterSavePersist} (calls it as a part of one save), {@link SavedRows} (skips what did not
 * change), {@link CharacterRowMapper} (reads the same row).
 */
final class CharacterWritePersist {
    private static final Logger log = LoggerFactory.getLogger(CharacterWritePersist.class);
    private static final SavedRows.Table ACTIONS =
            SavedRows.Table.of("character_action_button", 1, "button", "action_type", "action_id");
    private static final Upsert OWNER = Upsert.of("owner", "id", "kind");
    private static final String NAME = "character_name";
    private static final SavedRows.Table AMMO = SavedRows.Table.of("character_ammo", 0, "item_kind_id");
    private static final SavedRows.Table WATCHED = SavedRows.Table.of("character_watched_faction", 0, "list_index");
    private static final SavedRows.Table TALENT_RESET =
            SavedRows.Table.of("character_talent_reset", 0, "cost", "reset_at");
    /** What the client sends to watch no faction. */
    static final int NO_FACTION = -1;

    private CharacterWritePersist() {}

    /** The row stays the same row: nothing that points to the character has to go first. */
    static void writeCharacter(Connection c, Player p, SavedRows saved) throws SQLException {
        long nowMs = System.currentTimeMillis();
        p.rest.logoutTimeSec = nowMs / 1000;
        // Persist inn rest from live RESTING flag (SetRestType) or the logout resting bit.
        p.rest.resting |= (p.getInt(UpdateFields.PLAYER_FLAGS) & Rest.PLAYER_FLAGS_RESTING) != 0;
        int id = Guid.low(p.guid);
        if (saved.take(id, OWNER.table()) == null) {
            OWNER.write(c, List.of(id, "character"));
        }
        saved.remember(id, OWNER.table(), true);
        Map<String, Object> row = new LinkedHashMap<>();
        row.put("id", id);
        row.put("account_id", p.accountId);
        row.put("race_id", p.race);
        row.put("class_id", p.clazz);
        row.put("gender", p.gender);
        row.put("skin", p.skin);
        row.put("face", p.face);
        row.put("hair_style", p.hairStyle);
        row.put("hair_color", p.hairColor);
        row.put("facial_hair", p.facialHair);
        row.put("level", p.level);
        row.put("xp", p.experience.xp);
        row.put("money", p.money);
        row.put("honor", p.honorPoints);
        row.put("map_id", p.mapId);
        row.put("area_id", p.zoneId);
        row.put("x", p.x);
        row.put("y", p.y);
        row.put("z", p.z);
        row.put("facing", p.o);
        row.put("health", p.health());
        row.put("mana", p.getInt(UpdateFields.UNIT_FIELD_POWER1));
        row.put("energy", p.getInt(UpdateFields.UNIT_FIELD_POWER4));
        row.put("flags", p.getInt(UpdateFields.PLAYER_FLAGS));
        row.put("login_tasks", p.atLogin);
        row.put("intro_seen", p.cinematic);
        row.put("heroic", p.difficulty);
        row.put("action_bars", (p.getInt(UpdateFields.PLAYER_FIELD_BYTES) >>> 16) & 0xFF);
        row.put("stable_stalls", p.clazz == Player.CLASS_HUNTER ? p.stableSlots : 0);
        row.put("online", p.online ? 1 : 0);
        row.put("resting", p.rest.resting ? 1 : 0);
        row.put("rested_xp", p.rest.restBonus);
        row.put("logged_out_at", nowMs);
        new Upsert("player_character", List.copyOf(row.keySet())).write(c, new ArrayList<>(row.values()));
        writeName(c, id, p.name, saved);
        int ammo = p.getInt(UpdateFields.PLAYER_AMMO_ID);
        saved.write(c, AMMO, id, ammo == 0 ? List.of() : List.of(List.of(ammo)));
        saved.write(c, WATCHED, id,
                p.watchedFaction == NO_FACTION ? List.of() : List.of(List.of(p.watchedFaction)));
        saved.write(c, TALENT_RESET, id, p.talentResetCost == 0 && p.talentResetSec == 0 ? List.of()
                : List.of(List.of(p.talentResetCost, p.talentResetSec * 1000)));
    }

    /** @return false when no new name was asked of this character */
    static boolean renameAtLogin(Connection c, int accountId, int id, String name) throws SQLException {
        c.setAutoCommit(false);
        try (PreparedStatement ps = c.prepareStatement(
                "UPDATE player_character SET login_tasks = login_tasks - ? WHERE id = ? AND account_id = ? "
                        + "AND MOD(FLOOR(login_tasks / ?), 2) = 1")) {
            ps.setInt(1, Player.AT_LOGIN_RENAME);
            ps.setInt(2, id);
            ps.setInt(3, accountId);
            ps.setInt(4, Player.AT_LOGIN_RENAME);
            boolean asked = ps.executeUpdate() > 0;
            if (asked) {
                rename(c, id, name);
            }
            c.commit();
            return asked;
        } catch (SQLException e) {
            c.rollback();
            throw e;
        } finally {
            c.setAutoCommit(true);
        }
    }

    private static void rename(Connection c, int id, String name) throws SQLException {
        ItemPersist.update(c, "DELETE FROM character_name WHERE character_id = " + id);
        try (PreparedStatement ps = c.prepareStatement(
                "INSERT INTO character_name (character_id, name) VALUES (?, ?)")) {
            ps.setInt(1, id);
            ps.setString(2, name);
            ps.executeUpdate();
        }
    }

    /** No {@link Upsert}: that would take the name from another character that has it. */
    private static void writeName(Connection c, int id, String name, SavedRows saved) throws SQLException {
        if (name.equals(saved.take(id, NAME))) {
            saved.remember(id, NAME, name);
            return;
        }
        Savepoint before = c.setSavepoint();
        try {
            rename(c, id, name);
            saved.remember(id, NAME, name);
        } catch (SQLException e) {
            c.rollback(before);
            log.error("character {} cannot be called {}: {}", id, name, e.getMessage());
        }
    }

    static void writeOnline(Connection c, int guidLow, boolean online) throws Exception {
        try (PreparedStatement ps = c.prepareStatement("UPDATE player_character SET online = ? WHERE id = ?")) {
            ps.setInt(1, online ? 1 : 0);
            ps.setInt(2, guidLow);
            ps.executeUpdate();
        }
    }

    static void writeActions(Connection c, Player p, SavedRows saved) throws Exception {
        List<List<Object>> rows = new ArrayList<>();
        for (int button = 0; button < 132; button++) {
            int packed = p.actionButtons[button];
            if (packed != 0) {
                rows.add(List.of(button, (packed >>> 24) & 0xFF, packed & 0xFFFFFF));
            }
        }
        saved.write(c, ACTIONS, Guid.low(p.guid), rows);
    }

    static int loadActions(Connection c, Player p) throws Exception {
        PreparedStatement ps = c.prepareStatement(
                "SELECT button, action_id, action_type FROM character_action_button WHERE character_id = ? ORDER BY button");
        ps.setInt(1, Guid.low(p.guid));
        ResultSet rs = ps.executeQuery();
        int n = 0;
        while (rs.next()) {
            int button = rs.getInt("button") & 0xFF;
            if (button < 132) {
                int action = rs.getInt("action_id");
                int type = rs.getInt("action_type") & 0xFF;
                p.actionButtons[button] = (action & 0xFFFFFF) | (type << 24);
                n++;
            }
        }
        return n;
    }
}
