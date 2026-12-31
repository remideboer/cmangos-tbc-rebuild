package org.tbc.world.persist;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.tbc.common.DbPool;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/**
 * The companion party that an account saved, one row per seat ({@code companion_seat}). Slot -1 is
 * the center.
 *
 * <p>Changes when: a seat remembers something else about its companion.
 * <p>Works with: {@code CompanionService} (saves and restores the party), {@link CharacterSaveWriter} (writes
 * it after the characters that are still waiting).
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
        List<PartySeat> copy = List.copyOf(seats);
        CharacterSaveWriter.forPool(chars).submit((c, saved) -> {
            ItemPersist.update(c, "DELETE FROM companion_seat WHERE account_id = " + accountId);
            // A name without a character gives no row.
            try (PreparedStatement ins = c.prepareStatement("INSERT INTO companion_seat (account_id, slot, "
                    + "character_id, role) SELECT ?, ?, character_id, ? FROM character_name WHERE name = ?")) {
                for (PartySeat seat : copy) {
                    ins.setInt(1, accountId);
                    ins.setInt(2, seat.slot());
                    ins.setString(3, seat.role().toLowerCase(Locale.ROOT));
                    ins.setString(4, seat.name());
                    ins.executeUpdate();
                }
            }
        }, 0);
    }

    /** Null when there is no character database. Empty when the account has no saved party. */
    public static List<PartySeat> load(DbPool chars, int accountId) {
        if (chars == null) {
            return null;
        }
        CharacterSaveWriter.forPool(chars).flush();
        List<PartySeat> seats = new ArrayList<>();
        try (Connection c = chars.get()) {
            try (PreparedStatement ps = c.prepareStatement(
                    "SELECT s.slot, n.name, s.role FROM companion_seat s JOIN character_name n "
                            + "ON n.character_id = s.character_id WHERE s.account_id = ? ORDER BY s.slot")) {
                ps.setInt(1, accountId);
                try (ResultSet rs = ps.executeQuery()) {
                    while (rs.next()) {
                        seats.add(new PartySeat(rs.getInt(1), rs.getString(2), rs.getString(3)));
                    }
                }
            }
        } catch (Exception e) {
            log.warn("load companion party {}", e.getMessage());
            return null;
        }
        return seats;
    }
}
