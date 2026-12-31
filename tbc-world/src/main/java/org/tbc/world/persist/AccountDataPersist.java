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
 * Stores the settings that a client keeps on the server, per account and per character
 * ({@code account_client_setting}, {@code character_client_setting}).
 */
final class AccountDataPersist {
    private static final Logger log = LoggerFactory.getLogger(AccountDataPersist.class);
    private static final Upsert OF_ACCOUNT =
            Upsert.of("account_client_setting", "account_id", "type_id", "saved_at", "content");
    private static final Upsert OF_CHARACTER =
            Upsert.of("character_client_setting", "character_id", "type_id", "saved_at", "content");
    private final Map<Integer, Map<Integer, String>> global = new ConcurrentHashMap<>();
    private final Map<Integer, Map<Integer, String>> perChar = new ConcurrentHashMap<>();

    void save(DbPool chars, boolean isGlobal, int ownerId, int type, long time, String data) {
        if (!isGlobal && ownerId == 0) {
            return;
        }
        String blob = data == null ? "" : data;
        Map<Integer, Map<Integer, String>> mem = isGlobal ? global : perChar;
        mem.computeIfAbsent(ownerId, k -> new ConcurrentHashMap<>()).put(type, blob);
        List<Object> row = List.of(ownerId, type, time * 1000, blob.getBytes(StandardCharsets.UTF_8));
        CharacterSaveWriter.forPool(chars).submit((c, saved) -> (isGlobal ? OF_ACCOUNT : OF_CHARACTER).write(c, row),
                isGlobal ? 0 : ownerId);
    }

    List<CharacterStore.AccountDataRow> load(DbPool chars, boolean isGlobal, int ownerId) {
        List<CharacterStore.AccountDataRow> rows = new ArrayList<>();
        if (chars != null) {
            String sql = isGlobal
                    ? "SELECT type_id, saved_at, content FROM account_client_setting WHERE account_id = ?"
                    : "SELECT type_id, saved_at, content FROM character_client_setting WHERE character_id = ?";
            CharacterSaveWriter.forPool(chars).flush(isGlobal ? 0 : ownerId);
            try (Connection c = chars.get(); PreparedStatement ps = c.prepareStatement(sql)) {
                ps.setInt(1, ownerId);
                ResultSet rs = ps.executeQuery();
                while (rs.next()) {
                    rows.add(new CharacterStore.AccountDataRow(rs.getInt(1), rs.getLong(2) / 1000,
                            new String(rs.getBytes(3), StandardCharsets.UTF_8)));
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
