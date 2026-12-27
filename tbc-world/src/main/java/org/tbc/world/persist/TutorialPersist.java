package org.tbc.world.persist;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.tbc.common.DbPool;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.Statement;
import java.util.Arrays;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

/**
 * CMaNGOS {@code character_tutorial} — account-scoped tut0..tut7 (WorldSession::Load/SaveTutorialsData).
 * The columns are unsigned: with the highest bit set, the int in memory is negative and MySQL would refuse it.
 */
final class TutorialPersist {
    private static final Logger log = LoggerFactory.getLogger(TutorialPersist.class);
    private final Map<Integer, int[]> memory = new ConcurrentHashMap<>();

    void ensureSchema(DbPool chars) {
        if (chars == null) {
            return;
        }
        try (Connection c = chars.get(); Statement s = c.createStatement()) {
            s.execute("""
                    CREATE TABLE IF NOT EXISTS character_tutorial (
                      account INT UNSIGNED NOT NULL PRIMARY KEY,
                      tut0 INT UNSIGNED NOT NULL DEFAULT 0,
                      tut1 INT UNSIGNED NOT NULL DEFAULT 0,
                      tut2 INT UNSIGNED NOT NULL DEFAULT 0,
                      tut3 INT UNSIGNED NOT NULL DEFAULT 0,
                      tut4 INT UNSIGNED NOT NULL DEFAULT 0,
                      tut5 INT UNSIGNED NOT NULL DEFAULT 0,
                      tut6 INT UNSIGNED NOT NULL DEFAULT 0,
                      tut7 INT UNSIGNED NOT NULL DEFAULT 0)
                    """);
        } catch (Exception e) {
            log.warn("character_tutorial schema {}", e.getMessage());
        }
    }

    int[] load(DbPool chars, int accountId) {
        if (chars != null) {
            try (Connection c = chars.get();
                 PreparedStatement ps = c.prepareStatement(
                         "SELECT tut0,tut1,tut2,tut3,tut4,tut5,tut6,tut7 FROM character_tutorial WHERE account=?")) {
                ps.setInt(1, accountId);
                ResultSet rs = ps.executeQuery();
                if (rs.next()) {
                    int[] tut = new int[8];
                    for (int i = 0; i < 8; i++) {
                        tut[i] = (int) rs.getLong(i + 1);
                    }
                    memory.put(accountId, tut.clone());
                    return tut;
                }
            } catch (Exception e) {
                log.warn("loadTutorials {}", e.getMessage());
            }
        }
        int[] mem = memory.get(accountId);
        return mem == null ? new int[8] : mem.clone();
    }

    void save(DbPool chars, int accountId, int[] tut) {
        if (accountId == 0 || tut == null || tut.length < 8) {
            return;
        }
        int[] copy = Arrays.copyOf(tut, 8);
        memory.put(accountId, copy.clone());
        if (chars == null) {
            return;
        }
        try (Connection c = chars.get()) {
            try (PreparedStatement upd = c.prepareStatement(
                    "UPDATE character_tutorial SET tut0=?,tut1=?,tut2=?,tut3=?,tut4=?,tut5=?,tut6=?,tut7=? WHERE account=?")) {
                for (int i = 0; i < 8; i++) {
                    upd.setLong(i + 1, Integer.toUnsignedLong(copy[i]));
                }
                upd.setInt(9, accountId);
                if (upd.executeUpdate() > 0) {
                    return;
                }
            }
            try (PreparedStatement ins = c.prepareStatement(
                    "INSERT INTO character_tutorial (account,tut0,tut1,tut2,tut3,tut4,tut5,tut6,tut7) VALUES (?,?,?,?,?,?,?,?,?)")) {
                ins.setInt(1, accountId);
                for (int i = 0; i < 8; i++) {
                    ins.setLong(i + 2, Integer.toUnsignedLong(copy[i]));
                }
                ins.executeUpdate();
            }
        } catch (Exception e) {
            log.warn("saveTutorials {}", e.getMessage());
        }
    }
}
