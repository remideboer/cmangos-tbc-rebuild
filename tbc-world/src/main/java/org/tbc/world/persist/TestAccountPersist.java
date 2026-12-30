package org.tbc.world.persist;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.tbc.common.Bn;
import org.tbc.common.DbPool;
import org.tbc.common.Srp6;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.SQLException;

/** SQL of the local test account: the login row. */
public final class TestAccountPersist {
    private static final Logger log = LoggerFactory.getLogger(TestAccountPersist.class);
    private static final int EXPANSION_TBC = 1;

    private TestAccountPersist() {}

    /** Creates the account as a normal player, or sets its password back. Other columns are left alone. */
    public static void ensureAccount(DbPool login, String username, String password) {
        if (login == null) {
            return;
        }
        Srp6.Verifier v = Srp6.makeVerifier(username, password);
        String verifier = Bn.leToBeHex(v.vLe());
        String salt = Bn.leToBeHex(v.salt());
        try (Connection c = login.get()) {
            try (PreparedStatement ps = c.prepareStatement("UPDATE account SET v = ?, s = ? WHERE username = ?")) {
                ps.setString(1, verifier);
                ps.setString(2, salt);
                ps.setString(3, username);
                if (ps.executeUpdate() > 0) {
                    return;
                }
            }
            try (PreparedStatement ps = c.prepareStatement("INSERT INTO account (username, v, s, joindate, "
                    + "expansion, gmlevel) VALUES (?, ?, ?, NOW(), ?, 0)")) {
                ps.setString(1, username);
                ps.setString(2, verifier);
                ps.setString(3, salt);
                ps.setInt(4, EXPANSION_TBC);
                ps.executeUpdate();
            }
        } catch (SQLException e) {
            log.warn("test account {}: {}", username, e.getMessage());
        }
    }
}
