package org.tbc.world.persist;

import org.tbc.world.classless.HeroStatAllocation;
import org.tbc.world.content.ObjectMgr;
import org.tbc.world.entity.Guid;
import org.tbc.world.entity.Player;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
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
        saved.write(c, STATS, guid, List.of(List.of(p.hero.heroStats.unspent(),
                p.hero.heroStats.spent(HeroStatAllocation.STR), p.hero.heroStats.spent(HeroStatAllocation.AGI),
                p.hero.heroStats.spent(HeroStatAllocation.STA), p.hero.heroStats.spent(HeroStatAllocation.INTELLECT),
                p.hero.heroStats.spent(HeroStatAllocation.SPI), p.hero.heroStats.resetCount())));
    }

    static void load(Connection c, Player p, ObjectMgr mgr) throws Exception {
        if (!org.tbc.world.classless.ClasslessCharacterPolicy.isClassless(p)) {
            return;
        }
        org.tbc.world.content.LevelStats ls = mgr != null && mgr.levelStats != null
                ? mgr.levelStats : org.tbc.world.content.LevelStats.defaults();
        try (PreparedStatement ps = c.prepareStatement(
                "SELECT unspent, str, agi, sta, inte, spi, reset_count FROM character_hero_stats WHERE guid = ?")) {
            ps.setInt(1, Guid.low(p.guid));
            try (ResultSet rs = ps.executeQuery()) {
                if (rs.next()) {
                    p.hero.heroStats.load(rs.getInt("unspent"), rs.getInt("str"), rs.getInt("agi"),
                            rs.getInt("sta"), rs.getInt("inte"), rs.getInt("spi"), rs.getInt("reset_count"));
                } else {
                    p.hero.heroStats.backfillUnspent(ls, p.race, p.level);
                }
            }
        }
        org.tbc.world.classless.ClasslessCharacterPolicy.applyStartingStats(p, ls);
    }
}
