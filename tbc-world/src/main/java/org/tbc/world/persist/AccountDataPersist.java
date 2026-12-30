package org.tbc.world.persist;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.tbc.common.DbPool;

import java.nio.charset.StandardCharsets;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Stores the settings that a client keeps on the server, per account and per character (CMaNGOS account_data,
 * character_account_data).
 */
final class AccountDataPersist {
    private static final Logger log = LoggerFactory.getLogger(AccountDataPersist.class);
    private final Map<Integer, Map<Integer, String>> global = new ConcurrentHashMap<>();
    private final Map<Integer, Map<Integer, String>> perChar = new ConcurrentHashMap<>();

    void save(DbPool chars, boolean isGlobal, int ownerId, int type, long time, String data) {
        if (!isGlobal && ownerId == 0) {
            return;
        }
        String blob = data == null ? "" : data;
        Map<Integer, Map<Integer, String>> mem = isGlobal ? global : perChar;
        mem.computeIfAbsent(ownerId, k -> new ConcurrentHashMap<>()).put(type, blob);
        if (chars == null) {
            return;
        }
        String delSql = isGlobal
                ? "DELETE FROM account_data WHERE account=? AND type=?"
                : "DELETE FROM character_account_data WHERE guid=? AND type=?";
        String insSql = isGlobal
                ? "INSERT INTO account_data (account, type, time, data) VALUES (?,?,?,?)"
                : "INSERT INTO character_account_data (guid, type, time, data) VALUES (?,?,?,?)";
        try (Connection c = chars.get()) {
            boolean auto = c.getAutoCommit();
            c.setAutoCommit(false);
            try {
                try (PreparedStatement del = c.prepareStatement(delSql)) {
                    del.setInt(1, ownerId);
                    del.setInt(2, type);
                    del.executeUpdate();
                }
                try (PreparedStatement ins = c.prepareStatement(insSql)) {
                    ins.setInt(1, ownerId);
                    ins.setInt(2, type);
                    ins.setLong(3, time);
                    ins.setBytes(4, blob.getBytes(StandardCharsets.UTF_8));
                    ins.executeUpdate();
                }
                c.commit();
            } catch (Exception e) {
                try {
                    c.rollback();
                } catch (Exception ignored) {
                }
                log.warn("saveAccountData {}", e.getMessage());
            } finally {
                try {
                    c.setAutoCommit(auto);
                } catch (Exception ignored) {
                }
            }
        } catch (Exception e) {
            log.warn("saveAccountData {}", e.getMessage());
        }
    }

    List<CharacterStore.AccountDataRow> load(DbPool chars, boolean isGlobal, int ownerId) {
        List<CharacterStore.AccountDataRow> rows = new ArrayList<>();
        if (chars != null) {
            String sql = isGlobal
                    ? "SELECT type, time, data FROM account_data WHERE account=?"
                    : "SELECT type, time, data FROM character_account_data WHERE guid=?";
            try (Connection c = chars.get(); PreparedStatement ps = c.prepareStatement(sql)) {
                ps.setInt(1, ownerId);
                ResultSet rs = ps.executeQuery();
                while (rs.next()) {
                    byte[] raw = rs.getBytes(3);
                    String data = raw == null ? "" : new String(raw, StandardCharsets.UTF_8);
                    rows.add(new CharacterStore.AccountDataRow(rs.getInt(1), rs.getLong(2), data));
                }
                return rows;
            } catch (Exception e) {
                log.warn("loadAccountData {}", e.getMessage());
            }
        }
        Map<Integer, String> mem = (isGlobal ? global : perChar).get(ownerId);
        if (mem != null) {
            for (var e : mem.entrySet()) {
                rows.add(new CharacterStore.AccountDataRow(e.getKey(), 0L, e.getValue()));
            }
        }
        return rows;
    }
}
