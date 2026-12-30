package org.tbc.world.world;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.tbc.common.Bn;
import org.tbc.common.DbPool;
import org.tbc.common.Sha1;
import org.tbc.common.WowBuffer;

import java.nio.charset.StandardCharsets;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

/**
 * The accounts of the login database, as far as the world has to know them: finds one by name, and checks whether a
 * client that knocks on the door really has the key of that account and runs on a system that is let in.
 *
 * <p>Changes when: what an account row holds, or the proof that a client has to give, changes. Logging in itself
 * belongs to the realm server ({@code tbc-auth}).
 * <p>Works with: {@code WorldSession} (asks during CMSG_AUTH_SESSION), {@code TestAccountService} (which test accounts
 * exist).
 */
public final class Accounts {
    private static final Logger log = LoggerFactory.getLogger(Accounts.class);
    private final DbPool login;
    /** Accounts that a test puts here by name; they go before the database. */
    public final Map<String, Account> testAccounts = new ConcurrentHashMap<>();

    Accounts(DbPool login) {
        this.login = login;
    }

    public Account lookupAccount(String username) {
        Account test = testAccounts.get(username.toUpperCase());
        if (test != null) {
            return test;
        }
        if (login == null) {
            return null;
        }
        try (Connection c = login.get()) {
            PreparedStatement ps = c.prepareStatement(
                    "SELECT id, sessionkey, gmlevel, expansion, os, platform, locked, lockedIp FROM account WHERE username = ?");
            ps.setString(1, username.toUpperCase());
            ResultSet rs = ps.executeQuery();
            if (!rs.next()) {
                return null;
            }
            byte[] k = Bn.beHexToLe(rs.getString("sessionkey"), 40);
            return new Account(rs.getInt("id"), username.toUpperCase(), k, rs.getInt("gmlevel"),
                    rs.getInt("expansion"), rs.getString("os"), rs.getString("platform"));
        } catch (Exception e) {
            log.warn("account {}", e.getMessage());
            return null;
        }
    }

    public boolean verifyDigest(Account acc, int clientSeed, int serverSeed, byte[] digest) {
        if (acc == null || acc.sessionKey() == null) {
            return false;
        }
        WowBuffer b = new WowBuffer(acc.username().length() + 4 + 4 + 4 + 40);
        b.putBytes(acc.username().getBytes(StandardCharsets.US_ASCII));
        b.putU32(0);
        b.putU32(clientSeed);
        b.putU32(serverSeed);
        b.putBytes(acc.sessionKey());
        return Bn.equal(Sha1.hash(b.array()), digest);
    }

    public boolean osAllowed(String os, String platform) {
        if (os == null) {
            return false;
        }
        if (!os.equals("Win") && !os.equals("OSX")) {
            return false;
        }
        if (platform == null) {
            return true;
        }
        if (platform.equals("x86")) {
            return true;
        }
        return platform.equals("PPC") && os.equals("OSX");
    }
}
