package org.tbc.auth;

import org.tbc.common.Bn;
import org.tbc.common.DbPool;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.ArrayList;
import java.util.List;

/**
 * Reads and writes the login database: accounts, bans and the list of realms. All SQL of the login server is here.
 *
 * <p>Changes when: one of those tables changes, or the login has to know or keep something else.
 * <p>Works with: {@link AuthSession} (decides what the rows mean for a client), {@link DbPool} (the connections).
 */
final class AccountStore {
    /** What the first step of a login has to know. Verifier and salt are null when the account has none that is valid. */
    record Login(int id, int gmlevel, String token, boolean locked, String lockedIp, byte[] verifier, byte[] salt) {
    }

    /** The key of the last session, null when there is none that is valid. */
    record LastSession(byte[] key) {
    }

    /** One line of the realm list, with how many characters the account has there. */
    record Realm(String name, String address, int port, int icon, int flags, int timezone, float population,
                 int characters) {
    }

    private final DbPool db;

    AccountStore(DbPool db) {
        this.db = db;
    }

    boolean ipBanned(String ip) throws SQLException {
        try (Connection c = db.get(); PreparedStatement ps = c.prepareStatement(
                "SELECT 1 FROM ip_banned WHERE ip = ? AND (expires_at = banned_at OR expires_at > UNIX_TIMESTAMP())")) {
            ps.setString(1, ip);
            return ps.executeQuery().next();
        }
    }

    boolean accountBanned(int accountId) throws SQLException {
        try (Connection c = db.get(); PreparedStatement ps = c.prepareStatement(
                "SELECT 1 FROM account_banned WHERE account_id = ? AND active = 1 AND (expires_at = banned_at OR expires_at > UNIX_TIMESTAMP())")) {
            ps.setInt(1, accountId);
            return ps.executeQuery().next();
        }
    }

    /** Null when there is no account with that name. */
    Login login(String name) throws SQLException {
        try (Connection c = db.get(); PreparedStatement ps = c.prepareStatement(
                "SELECT id, v, s, locked, lockedIp, gmlevel, token FROM account WHERE username = ?")) {
            ps.setString(1, name);
            ResultSet rs = ps.executeQuery();
            return !rs.next() ? null : new Login(rs.getInt("id"), rs.getInt("gmlevel"), rs.getString("token"),
                    rs.getInt("locked") == 1, rs.getString("lockedIp"), Bn.beHexToLe(rs.getString("v"), 32),
                    Bn.beHexToLe(rs.getString("s"), 32));
        }
    }

    /** Null when there is no account with that name. */
    LastSession lastSession(String name) throws SQLException {
        try (Connection c = db.get(); PreparedStatement ps = c.prepareStatement(
                "SELECT sessionkey FROM account WHERE username = ?")) {
            ps.setString(1, name);
            ResultSet rs = ps.executeQuery();
            return !rs.next() ? null : new LastSession(Bn.beHexToLe(rs.getString(1), 40));
        }
    }

    /** Keeps the key and the system of the client for the world server, and the login itself. */
    void loggedIn(int accountId, byte[] sessionKey, String os, String platform, String ip) throws SQLException {
        try (Connection c = db.get(); PreparedStatement ps = c.prepareStatement(
                "UPDATE account SET sessionkey = ?, os = ?, platform = ? WHERE id = ?")) {
            ps.setString(1, Bn.leToBeHex(sessionKey));
            ps.setString(2, os);
            ps.setString(3, platform);
            ps.setInt(4, accountId);
            ps.executeUpdate();
            try (PreparedStatement logon = c.prepareStatement(
                    "INSERT INTO account_logons (accountId, ip, loginTime, loginSource) VALUES (?, ?, NOW(), 0)")) {
                logon.setInt(1, accountId);
                logon.setString(2, ip);
                logon.executeUpdate();
            }
        }
    }

    /** The realms that an account with this gmlevel may enter. */
    List<Realm> realms(int accountId, int gmlevel) throws SQLException {
        List<Realm> realms = new ArrayList<>();
        try (Connection c = db.get(); PreparedStatement ps = c.prepareStatement(
                "SELECT id, name, address, port, icon, realmflags, timezone, allowedSecurityLevel, population FROM realmlist")) {
            ResultSet rs = ps.executeQuery();
            while (rs.next()) {
                if (gmlevel >= rs.getInt("allowedSecurityLevel")) {
                    realms.add(new Realm(rs.getString("name"), rs.getString("address"), rs.getInt("port"),
                            rs.getInt("icon"), rs.getInt("realmflags"), rs.getInt("timezone"), rs.getFloat("population"),
                            characters(c, rs.getInt("id"), accountId)));
                }
            }
        }
        return realms;
    }

    private static int characters(Connection c, int realmId, int accountId) throws SQLException {
        try (PreparedStatement ps = c.prepareStatement(
                "SELECT numchars FROM realmcharacters WHERE realmid = ? AND acctid = ?")) {
            ps.setInt(1, realmId);
            ps.setInt(2, accountId);
            ResultSet rs = ps.executeQuery();
            return rs.next() ? rs.getInt(1) : 0;
        }
    }
}
