package org.tbc.world.persist;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.util.ArrayList;
import java.util.List;
import org.tbc.world.entity.Guid;
import org.tbc.world.entity.Player;

/** The friends and ignored players of a character ({@code character_social}), for {@link CharacterSocialMail}. */
final class SocialPersist {
    private SocialPersist() {}

    static void insert(Connection c, int guid, Player.Friend row) throws Exception {
        PreparedStatement ps = c.prepareStatement(
                "INSERT INTO character_social (guid, friend, flags, note) VALUES (?,?,?,?)");
        ps.setInt(1, guid);
        ps.setInt(2, Guid.low(row.guid));
        ps.setInt(3, row.flags);
        ps.setString(4, row.note == null ? "" : row.note);
        ps.executeUpdate();
    }

    static void updateNote(Connection c, int guid, long friendGuid, String note) throws Exception {
        PreparedStatement ps = c.prepareStatement(
                "UPDATE character_social SET note = ? WHERE guid = ? AND friend = ?");
        ps.setString(1, note == null ? "" : note);
        ps.setInt(2, guid);
        ps.setInt(3, Guid.low(friendGuid));
        ps.executeUpdate();
    }

    static void delete(Connection c, int guid, long friendGuid) throws Exception {
        PreparedStatement ps = c.prepareStatement(
                "DELETE FROM character_social WHERE guid = ? AND friend = ?");
        ps.setInt(1, guid);
        ps.setInt(2, Guid.low(friendGuid));
        ps.executeUpdate();
    }

    static List<Player.Friend> load(Connection c, int guidLow) throws Exception {
        PreparedStatement ps = c.prepareStatement(
                "SELECT friend, flags, note FROM character_social WHERE guid = ?");
        ps.setInt(1, guidLow);
        ResultSet rs = ps.executeQuery();
        List<Player.Friend> rows = new ArrayList<>();
        while (rs.next()) {
            Player.Friend f = new Player.Friend();
            f.guid = Guid.player(rs.getInt("friend"));
            f.flags = rs.getInt("flags");
            f.note = rs.getString("note");
            rows.add(f);
        }
        return rows;
    }
}
