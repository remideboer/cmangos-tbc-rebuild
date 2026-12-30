package org.tbc.world.persist;

import org.junit.jupiter.api.Test;
import org.tbc.common.DbPool;
import org.tbc.world.content.ObjectMgr;
import org.tbc.world.entity.Player;

import java.sql.Connection;
import java.sql.ResultSet;
import java.sql.Statement;
import java.util.UUID;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.atomic.AtomicInteger;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** Character saves run on CharacterSaveWriter: detached copy, coalesced per character, flushed before reads. */
class CharacterSaveWriterTest {
    @Test
    void saveShouldWriteTheNewestCopyOffThreadAndLaterChangesShouldNotLeakIn() throws Exception {
        String url = "jdbc:h2:mem:save_writer_" + UUID.randomUUID().toString().replace("-", "")
                + ";MODE=MySQL;DB_CLOSE_DELAY=-1";
        try (DbPool chars = new DbPool(url, "sa", "", "save-writer-test")) {
            try (Connection c = chars.get(); Statement st = c.createStatement()) {
                st.execute("""
                        CREATE TABLE characters (
                          guid INT PRIMARY KEY, account INT, name VARCHAR(12), race INT, class INT, gender INT,
                          level INT, xp INT, money INT, playerBytes INT, playerBytes2 INT, playerFlags INT,
                          position_x FLOAT, position_y FLOAT, position_z FLOAT, map INT, dungeon_difficulty INT,
                          orientation FLOAT, online INT, cinematic INT, totaltime INT, leveltime INT,
                          logout_time BIGINT, is_logout_resting INT, rest_bonus FLOAT, zone INT, at_login INT,
                          health INT, power1 INT, power2 INT, power3 INT, power4 INT, power5 INT,
                          watchedFaction BIGINT, ammoId INT, actionBars TINYINT, taximask TEXT, deleteDate BIGINT, stable_slots INT DEFAULT 0, resettalents_time BIGINT DEFAULT 0, resettalents_cost INT DEFAULT 0, exploredZones TEXT, totalHonorPoints INT DEFAULT 0)
                        """);
                st.execute("CREATE TABLE item_instance (guid INT PRIMARY KEY)");
                st.execute("""
                        CREATE TABLE character_action (
                          guid INT, button INT, action INT, type INT, PRIMARY KEY (guid, button))
                        """);
                st.execute("""
                        CREATE TABLE character_queststatus (
                          guid INT, quest INT, status INT, rewarded INT, explored INT, timer BIGINT,
                          mobcount1 INT, mobcount2 INT, mobcount3 INT, mobcount4 INT,
                          itemcount1 INT, itemcount2 INT, itemcount3 INT, itemcount4 INT,
                          PRIMARY KEY (guid, quest))
                        """);
                st.execute("""
                        CREATE TABLE character_spell (
                          guid INT, spell INT, active TINYINT, disabled TINYINT,
                          PRIMARY KEY (guid, spell))
                        """);
                st.execute("""
                        CREATE TABLE character_skills (
                          guid INT, skill INT, `value` INT, `max` INT,
                          PRIMARY KEY (guid, skill))
                        """);
                st.execute("""
                        CREATE TABLE character_spell_cooldown (
                          guid INT, SpellId INT, SpellExpireTime BIGINT, Category INT,
                          CategoryExpireTime BIGINT, ItemId INT, PRIMARY KEY (guid, SpellId))
                        """);
            }
            ObjectMgr mgr = new ObjectMgr();
            mgr.load(null, null);
            CharacterStore store = new CharacterStore(chars);
            Player p = store.create(1, "Writer", 4, Player.CLASS_HUNTER, 0, 1, 1, 1, 1, 0, mgr);
            for (int money = 1; money <= 50; money++) {
                p.money = money;
                store.save(p);
            }
            p.money = 999; // after the last save: must not reach the database
            store.flushSaves();
            try (Connection c = chars.get(); Statement st = c.createStatement();
                 ResultSet rs = st.executeQuery("SELECT money FROM characters WHERE guid = " + (int) p.guid)) {
                assertTrue(rs.next());
                assertEquals(50, rs.getInt(1), "newest saved copy, not the live player");
            }
            CharacterStore again = new CharacterStore(chars);
            assertEquals(50, again.load(1, p.guid, mgr).money);

            // per-character flush: B is on disk at once, whatever else is queued
            Player b = store.create(1, "WriterB", 4, Player.CLASS_HUNTER, 0, 1, 1, 1, 1, 0, mgr);
            for (int i = 0; i < 20; i++) {
                p.money = 100 + i;
                store.save(p);
            }
            b.money = 7;
            store.save(b);
            CharacterSaveWriter.forPool(chars).flush(org.tbc.world.entity.Guid.low(b.guid));
            try (Connection c = chars.get(); Statement st = c.createStatement();
                 ResultSet rs = st.executeQuery("SELECT money FROM characters WHERE guid = " + (int) b.guid)) {
                assertTrue(rs.next());
                assertEquals(7, rs.getInt(1));
            }
            store.flushSaves();
            assertEquals(0, CharacterSaveWriter.forPool(chars).backlog());

            // enumAccount does not wait for the writer: memory snapshots are laid over the rows
            p.money = 4242;
            store.save(p);
            Player fresh = store.create(1, "WriterNew", 4, Player.CLASS_HUNTER, 0, 1, 1, 1, 1, 0, mgr);
            java.util.List<Player> listed = store.enumAccount(1, mgr);
            assertEquals(4242, listed.stream().filter(x -> x.guid == p.guid).findFirst().orElseThrow().money);
            assertTrue(listed.stream().anyMatch(x -> x.guid == fresh.guid), "created, maybe not written yet");
            store.flushSaves();

            // a newer save replaces the one that waits, but does not overtake what was handed over in between
            CharacterSaveWriter writer = CharacterSaveWriter.forPool(chars);
            CountDownLatch busy = new CountDownLatch(1);
            int guid = org.tbc.world.entity.Guid.low(p.guid);
            writer.submit((c, saved) -> busy.await(), 0);
            p.money = 5001;
            store.save(p);
            AtomicInteger seen = new AtomicInteger();
            writer.submit((c, saved) -> seen.set(money(c, guid)), 0);
            p.money = 5002;
            store.save(p);
            assertTrue(writer.backlog() <= 3, "one save of this character waits, not two");
            busy.countDown();
            store.flushSaves();
            assertEquals(4242, seen.get(), "written before the newest save");
            try (Connection c = chars.get()) {
                assertEquals(5002, money(c, guid));
            }
        }
    }

    private static int money(Connection c, int guid) throws Exception {
        try (Statement st = c.createStatement();
             ResultSet rs = st.executeQuery("SELECT money FROM characters WHERE guid = " + guid)) {
            assertTrue(rs.next());
            return rs.getInt(1);
        }
    }
}
