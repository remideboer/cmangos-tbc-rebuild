package org.tbc.world.persist;

import org.tbc.common.DbPool;
import org.tbc.world.classless.ClasslessConfig;
import org.tbc.world.classless.HeroStatAllocation;
import org.tbc.world.content.LevelStats;
import org.tbc.world.content.ObjectMgr;
import org.tbc.world.entity.Player;
import org.tbc.world.net.wow8606.UpdateFields;
import org.tbc.world.world.World;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;

import java.sql.Connection;
import java.sql.Statement;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** TP-SL35-028 — Hero allocation survives in-memory snapshot and the table hero. */
class CharacterStoreHeroStatsTest {
    @AfterEach
    void reset() {
        ClasslessConfig.reset();
    }

    @Test
    void saveWhenHeroSpentShouldReloadFromMemory() {
        World world = World.inMemory();
        Player p = world.characters.create(1, "HeroMem", 1, ClasslessConfig.CLASS_CLASSLESS,
                0, 1, 1, 1, 1, 0, world.objectMgr);
        p.experience.giveXp(400, null);
        assertTrue(p.hero.spendHeroStat(HeroStatAllocation.STR, 1));
        assertTrue(p.hero.resetHeroStats());
        assertTrue(p.hero.spendHeroStat(HeroStatAllocation.STR, 1));
        int str = p.getInt(UpdateFields.UNIT_FIELD_STAT0);
        int unspent = p.hero.heroStats.unspent();
        world.characters.save(p);
        Player loaded = world.characters.load(1, p.guid, world.objectMgr);
        assertEquals(unspent, loaded.hero.heroStats.unspent());
        assertEquals(1, loaded.hero.heroStats.spent(HeroStatAllocation.STR));
        assertEquals(1, loaded.hero.heroStats.resetCount());
        assertEquals(str, loaded.getInt(UpdateFields.UNIT_FIELD_STAT0));
    }

    @Test
    void saveWhenHeroSpentShouldReloadFromSql() throws Exception {
        String url = "jdbc:h2:mem:hero_stats_" + UUID.randomUUID().toString().replace("-", "")
                + ";MODE=MySQL;DB_CLOSE_DELAY=-1";
        try (DbPool chars = new DbPool(url, "sa", "", "hero-stats-test")) {
            GameDb.create(chars);
            ObjectMgr mgr = new ObjectMgr();
            mgr.load(null, null);
            CharacterStore store = new CharacterStore(chars);
            Player p = store.create(1, "HeroSql", 1, ClasslessConfig.CLASS_CLASSLESS,
                    0, 1, 1, 1, 1, 0, mgr);
            p.experience.giveXp(400, null);
            assertTrue(p.hero.spendHeroStat(HeroStatAllocation.STR, 1));
            int str = p.getInt(UpdateFields.UNIT_FIELD_STAT0);
            int unspent = p.hero.heroStats.unspent();
            p.hero.heroTrainerTiers.open(1, 3);
            store.save(p);

            CharacterStore again = new CharacterStore(chars);
            Player loaded = again.load(1, p.guid, mgr);
            assertEquals(unspent, loaded.hero.heroStats.unspent());
            assertEquals(1, loaded.hero.heroStats.spent(HeroStatAllocation.STR));
            assertEquals(str, loaded.getInt(UpdateFields.UNIT_FIELD_STAT0));
            assertEquals(3, loaded.hero.heroTrainerTiers.bought(1));

            // A new Hero with the guid of a deleted one starts without its tiers.
            loaded.hero.heroTrainerTiers.replaceWith(java.util.Map.of());
            again.save(loaded);
            assertEquals(0, new CharacterStore(chars).load(1, p.guid, mgr).hero.heroTrainerTiers.bought(1));
        }
    }

    @Test
    void loadWhenHeroStatsRowMissingShouldBackfillUnspent() throws Exception {
        String url = "jdbc:h2:mem:hero_backfill_" + UUID.randomUUID().toString().replace("-", "")
                + ";MODE=MySQL;DB_CLOSE_DELAY=-1";
        try (DbPool chars = new DbPool(url, "sa", "", "hero-backfill-test")) {
            GameDb.create(chars);
            ObjectMgr mgr = new ObjectMgr();
            mgr.load(null, null);
            CharacterStore store = new CharacterStore(chars);
            Player p = store.create(1, "HeroOld", 1, ClasslessConfig.CLASS_CLASSLESS,
                    0, 1, 1, 1, 1, 0, mgr);
            p.experience.giveXp(400, null);
            store.save(p);
            store.flushSaves();
            try (Connection c = chars.get(); Statement st = c.createStatement()) {
                st.execute("DELETE FROM hero");
            }
            CharacterStore again = new CharacterStore(chars);
            Player loaded = again.load(1, p.guid, mgr);
            assertEquals(HeroStatAllocation.pointsForGain(LevelStats.defaults(), 1, 1, 2),
                    loaded.hero.heroStats.unspent());
            assertEquals(0, loaded.hero.heroStats.spent(HeroStatAllocation.STR));
        }
    }
}
