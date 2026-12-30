package org.tbc.world.persist;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.tbc.common.DbPool;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.Statement;
import java.util.ArrayList;
import java.util.List;

/**
 * The companion party that an account saved, one row per seat ({@code account_companion_party}, custom). Slot -1 is
 * the center.
 *
 * <p>Changes when: a seat remembers something else about its companion.
 * <p>Works with: {@code CompanionService} (saves and restores the party), {@link DbPool} (the connection).
 */
public final class CompanionPartyPersist {
    private static final Logger log = LoggerFactory.getLogger(CompanionPartyPersist.class);

    /** A character in the saved party. {@code slot} -1 is whoever was being played. */
    public record PartySeat(int slot, String name, String role) {
        public PartySeat(int slot, String name) {
            this(slot, name, "DPS");
        }

        public PartySeat {
            role = normalizeRole(role);
        }
    }

    static String normalizeRole(String raw) {
        if (raw == null || raw.isBlank()) {
            return "DPS";
        }
        return switch (raw.trim().toUpperCase()) {
            case "TANK" -> "TANK";
            case "HEALER", "HEAL" -> "HEALER";
            default -> "DPS";
        };
    }

    private CompanionPartyPersist() {}

    public static void write(DbPool chars, int accountId, List<PartySeat> seats) {
        if (chars == null || seats == null) {
            return;
        }
        try (Connection c = chars.get()) {
            ensureTable(c);
            try (PreparedStatement del = c.prepareStatement(
                    "DELETE FROM account_companion_party WHERE account=?")) {
                del.setInt(1, accountId);
                del.executeUpdate();
            }
            try (PreparedStatement ins = c.prepareStatement(
                    "INSERT INTO account_companion_party (account, slot, name, role) VALUES (?,?,?,?)")) {
                for (PartySeat seat : seats) {
                    if (seat == null || seat.name() == null || seat.name().isBlank()) {
                        continue;
                    }
                    ins.setInt(1, accountId);
                    ins.setInt(2, seat.slot());
                    ins.setString(3, seat.name());
                    ins.setString(4, seat.role());
                    ins.executeUpdate();
                }
            }
        } catch (Exception e) {
            log.warn("save companion party {}", e.getMessage());
        }
    }

    /** Null when there is no character database. Empty when the account has no saved party. */
    public static List<PartySeat> load(DbPool chars, int accountId) {
        if (chars == null) {
            return null;
        }
        List<PartySeat> seats = new ArrayList<>();
        try (Connection c = chars.get()) {
            ensureTable(c);
            try (PreparedStatement ps = c.prepareStatement(
                    "SELECT slot, name, role FROM account_companion_party WHERE account=? ORDER BY slot")) {
                ps.setInt(1, accountId);
                try (ResultSet rs = ps.executeQuery()) {
                    while (rs.next()) {
                        String name = rs.getString(2);
                        if (name != null && !name.isBlank()) {
                            seats.add(new PartySeat(rs.getInt(1), name, rs.getString(3)));
                        }
                    }
                }
            }
        } catch (Exception e) {
            log.warn("load companion party {}", e.getMessage());
            return null;
        }
        return seats;
    }

    private static void ensureTable(Connection c) throws Exception {
        try (Statement st = c.createStatement()) {
            st.execute("""
                    CREATE TABLE IF NOT EXISTS account_companion_party (
                      account INT NOT NULL,
                      slot INT NOT NULL,
                      name VARCHAR(12) NOT NULL,
                      role VARCHAR(8) NOT NULL DEFAULT 'DPS',
                      PRIMARY KEY (account, slot))
                    """);
            try {
                st.execute("ALTER TABLE account_companion_party ADD COLUMN role VARCHAR(8) NOT NULL DEFAULT 'DPS'");
            } catch (Exception ignored) {
                // Column already present on tables created before roles were saved.
            }
        }
    }
}
