package org.tbc.world.persist;

import org.tbc.world.entity.Guid;
import org.tbc.world.entity.Player;
import org.tbc.world.entity.Rest;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.util.ArrayList;
import java.util.List;

/**
 * Writes the {@code characters} row and the action bars of one character.
 *
 * <p>Changes when: the row gets another column, or the action bars are stored in another way.
 * <p>Works with: {@link CharacterSavePersist} (calls it as a part of one save), {@link SavedRows} (skips what did not
 * change), {@link TalentResetPersist}, {@link HonorPersist}, {@link ExploredPersist} and {@link TaxiPersist} (columns
 * with a format of their own).
 */
final class CharacterWritePersist {
    private static final SavedRows.Table ACTIONS =
            SavedRows.Table.of("character_action", 1, "button", "action", "type");

    private CharacterWritePersist() {}

    static void writeCharactersRow(Connection c, Player p) throws Exception {
        PreparedStatement del = c.prepareStatement("DELETE FROM characters WHERE guid = ?");
        del.setInt(1, Guid.low(p.guid));
        del.executeUpdate();
        PreparedStatement ins = c.prepareStatement(
                "INSERT INTO characters (guid,account,name,race,class,gender,level,xp,money,playerBytes,playerBytes2,playerFlags,position_x,position_y,position_z,map,dungeon_difficulty,orientation,online,cinematic,totaltime,leveltime,logout_time,is_logout_resting,rest_bonus,zone,at_login,health,power1,power2,power3,power4,power5,watchedFaction,ammoId,actionBars) VALUES (?,?,?,?,?,?,?,?,?,?,?,?,?,?,?,?,?,?,?,?,?,?,?,?,?,?,?,?,?,?,?,?,?,?,?,?)");
        int i = 1;
        ins.setInt(i++, Guid.low(p.guid));
        ins.setInt(i++, p.accountId);
        ins.setString(i++, p.name);
        ins.setInt(i++, p.race);
        ins.setInt(i++, p.clazz);
        ins.setInt(i++, p.gender);
        ins.setInt(i++, p.level);
        ins.setInt(i++, p.experience.xp);
        ins.setInt(i++, p.money);
        int pb = (p.skin & 0xFF) | ((p.face & 0xFF) << 8) | ((p.hairStyle & 0xFF) << 16) | ((p.hairColor & 0xFF) << 24);
        ins.setInt(i++, pb);
        ins.setInt(i++, p.facialHair & 0xFF);
        ins.setInt(i++, p.getInt(org.tbc.world.net.wow8606.UpdateFields.PLAYER_FLAGS));
        ins.setFloat(i++, p.x);
        ins.setFloat(i++, p.y);
        ins.setFloat(i++, p.z);
        ins.setInt(i++, p.mapId);
        ins.setInt(i++, p.difficulty);
        ins.setFloat(i++, p.o);
        ins.setInt(i++, p.online ? 1 : 0);
        ins.setInt(i++, p.cinematic);
        ins.setInt(i++, 0);
        ins.setInt(i++, 0);
        long logoutSec = System.currentTimeMillis() / 1000;
        p.rest.logoutTimeSec = logoutSec;
        ins.setLong(i++, logoutSec);
        // Persist inn rest from live RESTING flag (SetRestType) or the logout resting bit.
        boolean logoutResting = p.rest.resting
                || (p.getInt(org.tbc.world.net.wow8606.UpdateFields.PLAYER_FLAGS) & Rest.PLAYER_FLAGS_RESTING) != 0;
        p.rest.resting = logoutResting;
        ins.setInt(i++, logoutResting ? 1 : 0);
        ins.setFloat(i++, p.rest.restBonus);
        ins.setInt(i++, p.zoneId);
        ins.setInt(i++, p.atLogin);
        ins.setInt(i++, p.health());
        ins.setInt(i++, p.getInt(org.tbc.world.net.wow8606.UpdateFields.UNIT_FIELD_POWER1));
        ins.setInt(i++, 0);
        ins.setInt(i++, 0);
        ins.setInt(i++, p.getInt(org.tbc.world.net.wow8606.UpdateFields.UNIT_FIELD_POWER4));
        ins.setInt(i++, 0);
        ins.setLong(i++, Integer.toUnsignedLong(p.watchedFaction));
        // CMaNGOS SaveToDB ammoId = GetUInt32Value(PLAYER_AMMO_ID).
        ins.setInt(i++, p.getInt(org.tbc.world.net.wow8606.UpdateFields.PLAYER_AMMO_ID));
        // CMaNGOS SaveToDB actionBars = GetByteValue(PLAYER_FIELD_BYTES, 2).
        ins.setInt(i++, (p.getInt(org.tbc.world.net.wow8606.UpdateFields.PLAYER_FIELD_BYTES) >>> 16) & 0xFF);
        ins.executeUpdate();
        TalentResetPersist.write(c, p);
        HonorPersist.write(c, p);
        ExploredPersist.write(c, p);
        TaxiPersist.write(c, p);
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
