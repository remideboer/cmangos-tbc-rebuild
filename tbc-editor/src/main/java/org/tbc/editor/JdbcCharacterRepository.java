package org.tbc.editor;

import org.tbc.common.DbPool;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.ArrayList;
import java.util.List;

/** Lists the characters of the game database. Create, load, save and delete stay on CharacterStore. */
public final class JdbcCharacterRepository implements CharacterRepository {
    private static final String IN_PLAY = "SELECT p.id, p.account_id, n.name, p.race_id, p.class_id, p.gender, "
            + "p.level, p.map_id, p.online FROM player_character p JOIN character_name n ON n.character_id = p.id ";

    private final DbPool db;

    public JdbcCharacterRepository(DbPool db) {
        this.db = db;
    }

    @Override
    public List<CharacterSummary> listAll() {
        return query(IN_PLAY + "ORDER BY n.name", null);
    }

    @Override
    public List<CharacterSummary> listByAccount(int accountId) {
        return query(IN_PLAY + "WHERE p.account_id = ? ORDER BY n.name", accountId);
    }

    @Override
    public CharacterSummary find(long guid) {
        List<CharacterSummary> rows = query(IN_PLAY + "WHERE p.id = ?", guid);
        return rows.isEmpty() ? null : rows.get(0);
    }

    @Override
    public void put(CharacterSummary row) {
        // CharacterStore writes characters.
    }

    @Override
    public void remove(long guid) {
        // CharacterStore.delete owns the row.
    }

    private List<CharacterSummary> query(String sql, Number bind) {
        try (Connection c = db.get(); PreparedStatement ps = c.prepareStatement(sql)) {
            if (bind != null) {
                ps.setLong(1, bind.longValue());
            }
            try (ResultSet rs = ps.executeQuery()) {
                List<CharacterSummary> out = new ArrayList<>();
                while (rs.next()) {
                    out.add(new CharacterSummary(rs.getLong(1), rs.getInt(2), "", rs.getString(3), rs.getInt(4),
                            rs.getInt(5), rs.getInt(6), rs.getInt(7), rs.getInt(8), rs.getInt(9) != 0));
                }
                return out;
            }
        } catch (SQLException e) {
            throw new EditorException("Database error: " + e.getMessage(), e);
        }
    }
}
