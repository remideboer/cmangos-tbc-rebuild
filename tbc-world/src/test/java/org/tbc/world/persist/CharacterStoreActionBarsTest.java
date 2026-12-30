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

/**
 * TP-SL04-022 — PLAYER_FIELD_BYTES action-bar toggles survive cold SQL load
 * (CMaNGOS characters.actionBars / HandleSetActionBarTogglesOpcode).
 * TP-SL34-913 — so does the reputation on the experience bar (characters.watchedFaction).
 * TP-SL34-914 — so does heroic, at level 1 too (characters.dungeon_difficulty).
 */
class CharacterStoreActionBarsTest {
    private static final int TOGGLES = 0x07;
    private static final int NO_FACTION = -1;
    private static final int HEROIC = 1;
    private static final int STORMWIND_INDEX = 19;

    @Test
    void saveWhenActionBarTogglesSetShouldReloadFromMemory() {
        CharacterStore store = new CharacterStore(null);
        ObjectMgr mgr = new ObjectMgr();
        mgr.load(null, null);
        Player p = store.create(1, "BarsMem", 1, 1, 0, 1, 1, 1, 1, 0, mgr);
        setActionBarToggles(p, TOGGLES);
        store.save(p);
        Player loaded = store.load(1, p.guid, mgr);
        assertEquals(TOGGLES, actionBarToggles(loaded));
    }

    @Test
    void saveWhenDatabaseConnectedShouldReloadActionBarsFromSql() throws Exception {
        String url = "jdbc:h2:mem:actionbars_" + UUID.randomUUID().toString().replace("-", "")
                + ";MODE=MySQL;DB_CLOSE_DELAY=-1";
        try (DbPool chars = new DbPool(url, "sa", "", "action-bars-test")) {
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
            Player p = store.create(1, "BarsSql", 1, 1, 0, 1, 1, 1, 1, 0, mgr);
            setActionBarToggles(p, TOGGLES);
            p.watchedFaction = NO_FACTION;
            p.difficulty = HEROIC;
            store.save(p);
            CharacterStore again = new CharacterStore(chars);
            Player loaded = again.load(1, p.guid, mgr);
            assertEquals(TOGGLES, actionBarToggles(loaded));
            assertEquals(HEROIC, loaded.difficulty);
            assertEquals(NO_FACTION, loaded.getInt(UpdateFields.PLAYER_FIELD_WATCHED_FACTION_INDEX));

            p.watchedFaction = STORMWIND_INDEX;
            store.save(p);
            loaded = new CharacterStore(chars).load(1, p.guid, mgr);
            assertEquals(STORMWIND_INDEX, loaded.getInt(UpdateFields.PLAYER_FIELD_WATCHED_FACTION_INDEX));
        }
    }

    private static void setActionBarToggles(Player p, int bar) {
        int shift = Player.PLAYER_FIELD_BYTES_OFFSET_ACTION_BAR_TOGGLES * 8;
        int bytes = p.getInt(UpdateFields.PLAYER_FIELD_BYTES);
        bytes = (bytes & ~(0xFF << shift)) | ((bar & 0xFF) << shift);
        p.setInt(UpdateFields.PLAYER_FIELD_BYTES, bytes);
    }

    private static int actionBarToggles(Player p) {
        return (p.getInt(UpdateFields.PLAYER_FIELD_BYTES) >>> 16) & 0xFF;
    }
}
