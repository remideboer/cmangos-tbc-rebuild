package org.tbc.world.persist;

import org.tbc.world.entity.Guid;
import org.tbc.world.entity.Player;
import org.tbc.world.entity.Rest;
import org.tbc.world.net.wow8606.UpdateFields;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Writes the {@code characters} row and the action bars of one character.
 *
 * <p>Changes when: the row gets another column, or the action bars are stored in another way.
 * <p>Works with: {@link CharacterSavePersist} (calls it as a part of one save), {@link SavedRows} (skips what did not
 * change), {@link ExploredPersist} and {@link TaxiPersist} (columns with a format of their own).
 */
final class CharacterWritePersist {
    private static final SavedRows.Table ACTIONS =
            SavedRows.Table.of("character_action", 1, "button", "action", "type");

    private CharacterWritePersist() {}

    /** The row stays the same row: nothing that points to the character has to go first. */
    static void writeCharactersRow(Connection c, Player p) throws Exception {
        long logoutSec = System.currentTimeMillis() / 1000;
        p.rest.logoutTimeSec = logoutSec;
        // Persist inn rest from live RESTING flag (SetRestType) or the logout resting bit.
        boolean logoutResting = p.rest.resting
                || (p.getInt(UpdateFields.PLAYER_FLAGS) & Rest.PLAYER_FLAGS_RESTING) != 0;
        p.rest.resting = logoutResting;
        Map<String, Object> row = new LinkedHashMap<>();
        row.put("guid", Guid.low(p.guid));
        row.put("account", p.accountId);
        row.put("name", p.name);
        row.put("race", p.race);
        row.put("class", p.clazz);
        row.put("gender", p.gender);
        row.put("level", p.level);
        row.put("xp", p.experience.xp);
        row.put("money", p.money);
        row.put("playerBytes", (p.skin & 0xFF) | ((p.face & 0xFF) << 8) | ((p.hairStyle & 0xFF) << 16)
                | ((p.hairColor & 0xFF) << 24));
        row.put("playerBytes2", p.facialHair & 0xFF);
        row.put("playerFlags", p.getInt(UpdateFields.PLAYER_FLAGS));
        row.put("position_x", p.x);
        row.put("position_y", p.y);
        row.put("position_z", p.z);
        row.put("map", p.mapId);
        row.put("dungeon_difficulty", p.difficulty);
        row.put("orientation", p.o);
        row.put("online", p.online ? 1 : 0);
        row.put("cinematic", p.cinematic);
        row.put("totaltime", 0);
        row.put("leveltime", 0);
        row.put("logout_time", logoutSec);
        row.put("is_logout_resting", logoutResting ? 1 : 0);
        row.put("rest_bonus", p.rest.restBonus);
        row.put("zone", p.zoneId);
        row.put("at_login", p.atLogin);
        row.put("health", p.health());
        row.put("power1", p.getInt(UpdateFields.UNIT_FIELD_POWER1));
        row.put("power2", 0);
        row.put("power3", 0);
        row.put("power4", p.getInt(UpdateFields.UNIT_FIELD_POWER4));
        row.put("power5", 0);
        row.put("watchedFaction", Integer.toUnsignedLong(p.watchedFaction));
        // CMaNGOS SaveToDB ammoId = GetUInt32Value(PLAYER_AMMO_ID).
        row.put("ammoId", p.getInt(UpdateFields.PLAYER_AMMO_ID));
        // CMaNGOS SaveToDB actionBars = GetByteValue(PLAYER_FIELD_BYTES, 2).
        row.put("actionBars", (p.getInt(UpdateFields.PLAYER_FIELD_BYTES) >>> 16) & 0xFF);
        row.put("resettalents_cost", p.talentResetCost);
        row.put("resettalents_time", p.talentResetSec);
        row.put("totalHonorPoints", p.honorPoints);
        row.put("exploredZones", ExploredPersist.text(p));
        row.put("taximask", TaxiPersist.text(p));
        row.put("stable_slots", p.clazz == Player.CLASS_HUNTER ? p.stableSlots : 0);
        new Upsert("characters", List.copyOf(row.keySet())).write(c, new ArrayList<>(row.values()));
    }

    static void writeOnline(Connection c, int guidLow, boolean online) throws Exception {
        try (PreparedStatement ps = c.prepareStatement("UPDATE characters SET online = ? WHERE guid = ?")) {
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
                rows.add(List.of(button, packed & 0xFFFFFF, (packed >>> 24) & 0xFF));
            }
        }
        saved.write(c, ACTIONS, Guid.low(p.guid), rows);
    }

    static int loadActions(Connection c, Player p) throws Exception {
        PreparedStatement ps = c.prepareStatement(
                "SELECT button, action, type FROM character_action WHERE guid = ? ORDER BY button");
        ps.setInt(1, Guid.low(p.guid));
        ResultSet rs = ps.executeQuery();
        int n = 0;
        while (rs.next()) {
            int button = rs.getInt("button") & 0xFF;
            if (button < 132) {
                int action = rs.getInt("action");
                int type = rs.getInt("type") & 0xFF;
                p.actionButtons[button] = (action & 0xFFFFFF) | (type << 24);
                n++;
            }
        }
        return n;
    }
}
