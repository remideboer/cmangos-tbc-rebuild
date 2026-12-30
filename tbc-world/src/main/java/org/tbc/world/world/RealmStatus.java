package org.tbc.world.world;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.tbc.common.DbPool;
import org.tbc.common.Srp6;

import java.sql.Connection;
import java.sql.PreparedStatement;

/**
 * Tells the realm list whether this world is up, so that the client shows the realm as online or offline.
 *
 * <p>Changes when: the realm list wants to know something else about a world.
 * <p>Works with: {@link World} (sets it at the start and at the end).
 */
final class RealmStatus {
    private static final Logger log = LoggerFactory.getLogger(RealmStatus.class);
    private static final int REALM_FLAG_OFFLINE = 0x02;

    private RealmStatus() {
    }

    static void set(DbPool login, int realmId, boolean offline) {
        if (login == null) {
            return;
        }
        String sql = offline
                ? "UPDATE realmlist SET realmflags = realmflags | ? WHERE id = ?"
                : "UPDATE realmlist SET realmflags = realmflags & ~?, population = 0, realmbuilds = ? WHERE id = ?";
        try (Connection c = login.get(); PreparedStatement ps = c.prepareStatement(sql)) {
            ps.setInt(1, REALM_FLAG_OFFLINE);
            if (offline) {
                ps.setInt(2, realmId);
            } else {
                ps.setString(2, Integer.toString(Srp6.BUILD_8606));
                ps.setInt(3, realmId);
            }
            ps.executeUpdate();
            log.info("realm {} {}", realmId, offline ? "offline" : "online");
        } catch (Exception e) {
            log.warn("realmflags {}", e.getMessage());
        }
    }
}
