package org.tbc.world.persist;

import org.tbc.world.content.ObjectMgr;
import org.tbc.world.entity.Player;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;

/** Single-character SELECT row loader used by {@link CharacterStore#load}. */
final class CharacterLoadPersist {
    private CharacterLoadPersist() {}

    static Player loadRow(Connection c, int accountId, int g, ObjectMgr mgr, boolean withRest) throws Exception {
        String sql = withRest
                ? "SELECT guid,name,race,class,gender,level,xp,zone,map,position_x,position_y,position_z,playerBytes,playerBytes2,playerFlags,at_login,cinematic,orientation,money,health,power1,power4,is_logout_resting,rest_bonus,logout_time,ammoId,actionBars,watchedFaction,dungeon_difficulty FROM characters WHERE guid = ? AND account = ? AND deleteDate IS NULL"
                : "SELECT guid,name,race,class,gender,level,xp,zone,map,position_x,position_y,position_z,playerBytes,playerBytes2,playerFlags,at_login,cinematic,orientation,money,health,power1,power4,ammoId,actionBars FROM characters WHERE guid = ? AND account = ? AND deleteDate IS NULL";
        PreparedStatement ps = c.prepareStatement(sql);
        ps.setInt(1, g);
        ps.setInt(2, accountId);
        ResultSet rs = ps.executeQuery();
        if (!rs.next()) {
            return null;
        }
        return CharacterRowMapper.from(rs, accountId, mgr);
    }
}
