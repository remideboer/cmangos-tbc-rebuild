package org.tbc.world.persist;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.ArrayList;
import java.util.List;
import org.tbc.world.entity.Guid;
import org.tbc.world.entity.Player;

/** The friends and ignored players of a character ({@code character_contact}), for {@link CharacterSocialMail}. */
final class SocialPersist {
    private SocialPersist() {}

    private static final Upsert CONTACT = Upsert.of("character_contact", "character_id", "contact_id", "flags", "note");

    /** Also when the note or the flags changed. */
    static void write(Connection c, int guid, Player.Friend row) throws SQLException {
        CONTACT.write(c, List.of(guid, Guid.low(row.guid), row.flags, row.note == null ? "" : row.note));
    }

    static void delete(Connection c, int guid, long friendGuid) throws SQLException {
        ItemPersist.update(c, "DELETE FROM character_contact WHERE character_id = " + guid + " AND contact_id = "
                + Guid.low(friendGuid));
    }

    static List<Player.Friend> load(Connection c, int guidLow) throws SQLException {
        List<Player.Friend> rows = new ArrayList<>();
        try (PreparedStatement ps = c.prepareStatement(
                "SELECT contact_id, flags, note FROM character_contact WHERE character_id = ?")) {
            ps.setInt(1, guidLow);
            ResultSet rs = ps.executeQuery();
            while (rs.next()) {
                Player.Friend f = new Player.Friend();
                f.guid = Guid.player(rs.getInt(1));
                f.flags = rs.getInt(2);
                f.note = rs.getString(3);
                rows.add(f);
            }
        }
        return rows;
    }
}
