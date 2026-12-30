package org.tbc.world.persist;

import org.tbc.common.DbPool;
import org.tbc.world.content.ObjectMgr;
import org.tbc.world.entity.Player;
import org.tbc.world.net.wow8606.UpdateFields;
import org.junit.jupiter.api.Test;

import java.sql.Connection;
import java.sql.Statement;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** What the last talent reset cost, and when, survives a restart of the server. */
class CharacterStoreTalentResetTest {
    private static final int LEARNED = 5_176;
    /** With gear and talents; the level alone gives far less. */
    private static final int FULL_MANA = 5_000;

    @Test
    void thePaidPriceShouldReloadFromSql() throws Exception {
        String url = "jdbc:h2:mem:reset_" + UUID.randomUUID().toString().replace("-", "")
                + ";MODE=MySQL;DB_CLOSE_DELAY=-1";
        try (DbPool chars = new DbPool(url, "sa", "", "reset-test")) {
            try (Connection c = chars.get(); Statement st = c.createStatement()) {
                st.execute("""
                        CREATE TABLE characters (
                          guid INT PRIMARY KEY, account INT, name VARCHAR(12), race INT, class INT, gender INT,
                          level INT, xp INT, money INT, playerBytes INT, playerBytes2 INT, playerFlags INT,
                          position_x FLOAT, position_y FLOAT, position_z FLOAT, map INT, dungeon_difficulty INT,
                          orientation FLOAT, online INT, cinematic INT, totaltime INT, leveltime INT,
                          logout_time BIGINT, is_logout_resting INT, rest_bonus FLOAT, zone INT, at_login INT,
                          health INT, power1 INT, power2 INT, power3 INT, power4 INT, power5 INT,
                          watchedFaction BIGINT, ammoId INT, actionBars TINYINT, taximask TEXT, deleteDate BIGINT, stable_slots INT DEFAULT 0, exploredZones TEXT, totalHonorPoints INT DEFAULT 0,
                          resettalents_cost INT DEFAULT 0 NOT NULL, resettalents_time BIGINT DEFAULT 0 NOT NULL)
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
            Player p = store.create(1, "Respec", 4, Player.CLASS_HUNTER, 0, 1, 1, 1, 1, 0, mgr);
            p.talentResetCost = 150_000;
            p.talentResetSec = 1_766_000_000L;
            p.items.clear();
            p.spells.add(LEARNED);
            p.setInt(UpdateFields.UNIT_FIELD_POWER1, FULL_MANA);
            store.save(p);
            store.flushSaves();
            CharacterStore again = new CharacterStore(chars);
            again.enumAccount(1, mgr);
            again.flushSaves();
            Player loaded = again.load(1, p.guid, mgr);
            assertEquals(150_000, loaded.talentResetCost);
            assertEquals(1_766_000_000L, loaded.talentResetSec);
            assertTrue(loaded.spells.contains(LEARNED), "the character list must not save a half loaded character");
            loaded.setInt(UpdateFields.UNIT_FIELD_MAXPOWER1, FULL_MANA + 1);
            loaded.pools.restorePools();
            assertEquals(FULL_MANA, loaded.getInt(UpdateFields.UNIT_FIELD_POWER1), "mana above what the level gives");
            again.flushSaves();
            assertTrue(new CharacterStore(chars).load(1, p.guid, mgr).spells.contains(LEARNED));
        }
    }
}
