package org.tbc.world.persist;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.util.List;
import java.util.Map;
import org.tbc.common.DbPool;
import org.tbc.world.content.ObjectMgr;
import org.tbc.world.entity.Player;

/** SQL pass for {@link CharacterStore#enumAccount} (shared by first attempt and retry). */
final class CharacterEnumPersist {
    static final String ENUM_ACCOUNT_SQL =
            "SELECT guid,name,race,class,gender,level,zone,map,position_x,position_y,position_z,playerBytes,playerBytes2,at_login,cinematic,orientation,money,health,power1,power4,playerFlags FROM characters WHERE account = ? AND deleteDate IS NULL";

    private CharacterEnumPersist() {}

    /**
     * DB rows with the in-memory snapshots laid over them. Every save puts its snapshot in memory before the
     * background write, so a snapshot is at least as new as the row: the result equals the DB after all queued
     * writes, without waiting for them. Characters only in memory (not written yet) are added; deleted ones drop.
     * In the order in which they were made, as the ORDER BY of CharacterHandler.cpp.
     */
    static List<Player> withMemory(List<Player> rows, Map<Integer, Player> memory, int accountId) {
        java.util.TreeMap<Integer, Player> byGuid = new java.util.TreeMap<>(Integer::compareUnsigned);
        for (Player row : rows) {
            byGuid.put(org.tbc.world.entity.Guid.low(row.guid), row);
        }
        for (Map.Entry<Integer, Player> e : memory.entrySet()) {
            Player snap = e.getValue();
            if (snap.accountId != accountId) {
                continue;
            }
            if (snap.deleteDateMs != 0) {
                byGuid.remove(e.getKey());
            } else {
                byGuid.put(e.getKey(), snap);
            }
        }
        return new java.util.ArrayList<>(byGuid.values());
    }

    static void fill(CharacterStore store, DbPool chars, List<Player> out, int accountId, ObjectMgr mgr)
            throws Exception {
        fill(store, chars, out, accountId, mgr, java.util.Set.of());
    }

    /** Rows whose guid is in {@code skip} (an in-memory snapshot exists, maybe newer) are not built. */
    static void fill(CharacterStore store, DbPool chars, List<Player> out, int accountId, ObjectMgr mgr,
                     java.util.Set<Integer> skip) throws Exception {
        try (Connection c = chars.get()) {
            PreparedStatement ps = c.prepareStatement(ENUM_ACCOUNT_SQL);
            ps.setInt(1, accountId);
            ResultSet rs = ps.executeQuery();
            while (rs.next()) {
                if (skip.contains(rs.getInt("guid"))) {
                    continue; // a row older than its snapshot must not reach attachStartItems / save
                }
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
