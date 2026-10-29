package org.tbc.world.persist;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.util.List;
import org.tbc.common.DbPool;
import org.tbc.world.content.ObjectMgr;
import org.tbc.world.entity.Player;

/** SQL pass for {@link CharacterStore#enumAccount} (shared by first attempt and retry). */
final class CharacterEnumPersist {
    static final String ENUM_ACCOUNT_SQL =
            "SELECT guid,name,race,class,gender,level,zone,map,position_x,position_y,position_z,playerBytes,playerBytes2,at_login,cinematic,orientation,money,health,power1,power4,playerFlags FROM characters WHERE account = ? AND deleteDate IS NULL";

    private CharacterEnumPersist() {}

    static void fill(CharacterStore store, DbPool chars, List<Player> out, int accountId, ObjectMgr mgr)
            throws Exception {
        try (Connection c = chars.get()) {
            PreparedStatement ps = c.prepareStatement(ENUM_ACCOUNT_SQL);
            ps.setInt(1, accountId);
            ResultSet rs = ps.executeQuery();
            while (rs.next()) {
                Player p = store.fromRow(rs, accountId, mgr);
                try {
                    InventoryPersist.load(c, p);
                } catch (Exception ignored) {
                }
                store.attachStartItems(p, mgr);
                out.add(p);
            }
        }
    }
}
