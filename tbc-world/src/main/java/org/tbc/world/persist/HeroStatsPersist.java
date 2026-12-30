package org.tbc.world.persist;

import org.tbc.world.classless.HeroStatAllocation;
import org.tbc.world.content.ObjectMgr;
import org.tbc.world.entity.Guid;
import org.tbc.world.entity.Player;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.util.List;

/**
 * The points that a Hero put into stats ({@code character_hero_stats}, custom).
 *
 * <p>Changes when: a Hero can put points into something else.
 * <p>Works with: {@link HeroStatAllocation} (the points), {@code ClasslessCharacterPolicy} (what a Hero starts with),
 * {@link SavedRows} (skips what did not change).
 */
final class HeroStatsPersist {
    private static final SavedRows.Table STATS =
            SavedRows.Table.of("character_hero_stats", 0, "unspent", "str", "agi", "sta", "inte", "spi", "reset_count");

    private HeroStatsPersist() {}

    static void write(Connection c, Player p, SavedRows saved) throws Exception {
        if (!org.tbc.world.classless.ClasslessCharacterPolicy.isClassless(p)) {
            return;
        }
        int guid = Guid.low(p.guid);
        if (!saved.knows(guid, STATS.name())) {
            ensureTable(c);
        }
        saved.write(c, STATS, guid, List.of(List.of(p.hero.heroStats.unspent(),
                p.hero.heroStats.spent(HeroStatAllocation.STR), p.hero.heroStats.spent(HeroStatAllocation.AGI),
                p.hero.heroStats.spent(HeroStatAllocation.STA), p.hero.heroStats.spent(HeroStatAllocation.INTELLECT),
                p.hero.heroStats.spent(HeroStatAllocation.SPI), p.hero.heroStats.resetCount())));
    }

    /** CREATE and ALTER TABLE commit the open transaction in MySQL, so only when something is really missing. */
    private static void ensureTable(Connection c) throws Exception {
        try (Statement st = c.createStatement();
             ResultSet rs = st.executeQuery("SELECT reset_count FROM character_hero_stats WHERE guid = 0")) {
            return;
        } catch (SQLException missing) {
            // made below
        }
        try (Statement st = c.createStatement()) {
            st.execute("""
                    CREATE TABLE IF NOT EXISTS character_hero_stats (
                      guid INT PRIMARY KEY,
                      unspent INT NOT NULL,
                      str INT NOT NULL,
                      agi INT NOT NULL,
                      sta INT NOT NULL,
                      inte INT NOT NULL,
                      spi INT NOT NULL,
                      reset_count INT NOT NULL DEFAULT 0)
                    """);
            try {
                st.execute("ALTER TABLE character_hero_stats ADD COLUMN reset_count INT NOT NULL DEFAULT 0");
            } catch (Exception ignored) {
                // column already present
            }
        }
    }

    static void load(Connection c, Player p, ObjectMgr mgr) throws Exception {
        if (!org.tbc.world.classless.ClasslessCharacterPolicy.isClassless(p)) {
            return;
        }
        org.tbc.world.content.LevelStats ls = mgr != null && mgr.levelStats != null
                ? mgr.levelStats : org.tbc.world.content.LevelStats.defaults();
        PreparedStatement ps = c.prepareStatement(
                "SELECT unspent, str, agi, sta, inte, spi, reset_count FROM character_hero_stats WHERE guid = ?");
        ResultSet rs;
        try {
            ps.setInt(1, Guid.low(p.guid));
            rs = ps.executeQuery();
        } catch (Exception e) {
            // Legacy rows without reset_count — fall back to 6-column select.
            try {
                ps.close();
            } catch (Exception ignored) {
            }
            ps = c.prepareStatement(
                    "SELECT unspent, str, agi, sta, inte, spi FROM character_hero_stats WHERE guid = ?");
            try {
                ps.setInt(1, Guid.low(p.guid));
                rs = ps.executeQuery();
            } catch (Exception e2) {
                if (!MissingTable.is(e2)) {
                    throw e2;
                }
                p.hero.heroStats.backfillUnspent(ls, p.race, p.level);
                org.tbc.world.classless.ClasslessCharacterPolicy.applyStartingStats(p, ls);
                return;
            }
            if (!rs.next()) {
                p.hero.heroStats.backfillUnspent(ls, p.race, p.level);
            } else {
                p.hero.heroStats.load(rs.getInt("unspent"), rs.getInt("str"), rs.getInt("agi"),
                        rs.getInt("sta"), rs.getInt("inte"), rs.getInt("spi"), 0);
            }
            org.tbc.world.classless.ClasslessCharacterPolicy.applyStartingStats(p, ls);
            return;
        }
        if (!rs.next()) {
            p.hero.heroStats.backfillUnspent(ls, p.race, p.level);
        } else {
            int resets = 0;
            try {
                resets = rs.getInt("reset_count");
            } catch (Exception ignored) {
            }
            p.hero.heroStats.load(rs.getInt("unspent"), rs.getInt("str"), rs.getInt("agi"),
                    rs.getInt("sta"), rs.getInt("inte"), rs.getInt("spi"), resets);
        }
        org.tbc.world.classless.ClasslessCharacterPolicy.applyStartingStats(p, ls);
    }
}
