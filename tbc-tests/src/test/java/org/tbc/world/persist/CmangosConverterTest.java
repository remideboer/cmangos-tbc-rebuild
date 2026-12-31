package org.tbc.world.persist;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.tbc.MySqlServer;
import org.tbc.common.DbPool;
import org.tbc.world.content.ObjectMgr;
import org.tbc.world.entity.Guid;
import org.tbc.world.entity.Mail;
import org.tbc.world.entity.Pet;
import org.tbc.world.entity.Player;

import java.sql.Connection;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.util.List;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** TP-SL34-1258 to 1262: the characters of an old database, with the oddities that such a database can have. */
class CmangosConverterTest {
    private static final String ITEM =
            "INSERT INTO item_instance (guid, owner_guid, itemEntry, count, charges, flags, enchantments) VALUES ";
    private DbPool old;
    private DbPool game;

    @BeforeEach
    void open() throws Exception {
        old = MySqlServer.database("old");
        game = MySqlServer.database("game");
        MySqlServer.load(old, "/cmangos-characters.sql");
        GameDb.run(old, character(5, "Hunter", 3), character(6, "Mage", 8));
    }

    @AfterEach
    void close() {
        if (game != null) {
            old.close();
            game.close();
        }
    }

    private static String character(int guid, String name, int clazz) {
        return "INSERT INTO characters (guid, account, name, race, class, level, money, watchedFaction, playerBytes, "
                + "position_x, taximask, exploredZones, logout_time) VALUES (" + guid + ", 1, '" + name + "', 2, " + clazz
                + ", 20, 77, 4294967295, 4278255873, -237.79385, '3 2147483648', '0 5 4294967295', 1700000000)";
    }

    private List<String> convert() throws SQLException {
        return CmangosConverter.convert(game, text(old, "SELECT DATABASE()"));
    }

    private static String text(DbPool pool, String sql) throws SQLException {
        try (Connection c = pool.get(); Statement st = c.createStatement(); ResultSet rs = st.executeQuery(sql)) {
            return rs.next() ? rs.getString(1) : null;
        }
    }

    private Player load(int guid) {
        ObjectMgr mgr = new ObjectMgr();
        mgr.load(null, null);
        return new CharacterStore(game).load(1, Guid.player(guid), mgr);
    }

    private static void told(List<String> report, String... parts) {
        assertTrue(report.stream().anyMatch(line -> List.of(parts).stream().allMatch(line::contains)),
                List.of(parts) + " in " + report);
    }

    /** TP-SL34-1258: numbers that were a text, a bit or the highest number of a column. */
    @Test
    void aCharacterKeepsWhatItHad() throws Exception {
        GameDb.run(old, "INSERT INTO character_queststatus (guid, quest, status, rewarded, explored, mobcount2, itemcount4) "
                        + "VALUES (5, 100, 3, 0, 1, 8, 2), (5, 101, 1, 1, 0, 0, 0)",
                "INSERT INTO character_aura (guid, caster_guid, item_guid, spell, stackcount, remaincharges, maxduration, "
                        + "remaintime) VALUES (5, 17379390962125873153, 0, 1243, 2, 3, 600000, 300000), "
                        + "(5, 5, 0, 1244, 1, 0, 600000, 0)",
                "INSERT INTO character_pet (id, entry, owner, PetType, level, loyalty, loyaltypoints, name, slot, "
                        + "curhealth, abdata) VALUES (900, 1200, 5, 1, 12, 0, 0, 'Rex', 0, 50, "
                        + "'7 2 7 1 7 0 129 17253 0 0 0 0 0 0 6 2 6 1 6 0 '), (901, 1201, 5, 1, 9, 9, 40, '', 1, 0, '')",
                "INSERT INTO pet_spell (guid, spell, active) VALUES (900, 17253, 129)");
        convert();

        Player p = load(5);
        assertEquals(77, p.money);
        assertEquals(-1, p.watchedFaction, "none");
        assertEquals(List.of(1, 1, 1, 255), List.of(p.skin, p.face, p.hairStyle, p.hairColor));
        assertEquals(-237.79385f, p.x);
        assertEquals(3, p.taxiMask[0] & 3);
        assertEquals(1 << 31, p.taxiMask[1] & 1 << 31);
        assertEquals(-1, p.getInt(org.tbc.world.net.wow8606.UpdateFields.PLAYER_EXPLORED_ZONES_1 + 2));
        assertEquals(100, p.questLogId[0]);
        assertTrue(p.questLogEvent[0]);
        assertEquals(8, p.questLogCounts[0][1]);
        assertEquals(2, p.questLogItemCount[0][3]);
        assertEquals(Set.of(101), Set.copyOf(p.rewardedQuests));
        assertEquals(1, p.auras.size(), "without the one that ran out");
        assertEquals(Long.parseUnsignedLong("17379390962125873153"), p.auras.get(0).casterGuid());
        assertEquals(3, p.charges.get(1243).count());
        assertEquals("Rex", p.pet.name);
        assertTrue(p.pet.returns);
        assertEquals(Pet.START_LOYALTY_POINTS, p.pet.loyaltyPoints, "or it would run away at once");
        assertEquals(1, p.pet.loyalty);
        assertEquals(0x81 << 24 | 17253, p.pet.actionBar[3]);
        assertTrue(p.pet.spells.contains(17253));
        assertEquals(6, p.stabled[0].loyalty);
    }

    /** TP-SL34-1259: in a bag by the number of the bag or by its slot, two in one slot, and in two places at once. */
    @Test
    void everyItemEndsUpInOnePlace() throws Exception {
        GameDb.run(old, ITEM + "(1000, 5, 4496, 1, '', 0, ''), (1001, 5, 25, 3, '-1 0 0 0 0', 1, '241 0 0 263 90000 0'), "
                        + "(1002, 5, 25, 1, '', 0, ''), (1003, 5, 25, 1, '', 0, ''), (1004, 5, 25, 1, '', 0, ''), "
                        + "(1005, 5, 25, 1, '', 0, ''), (1006, 0, 25, 1, '', 0, ''), (1007, 5, 26, 1, '', 0, '')",
                "INSERT INTO character_inventory (guid, bag, slot, item, item_template) VALUES (5, 0, 19, 1000, 4496), "
                        + "(5, 1000, 0, 1001, 25), (5, 19, 1, 1002, 25), (5, 0, 23, 1003, 25), (5, 0, 23, 1004, 25), "
                        + "(5, 0, 24, 1999, 25)",
                "INSERT INTO mail (id, receiver, sender, subject, expire_time, itemTextId) VALUES (3, 6, 5, 'yours', 1, 8)",
                "INSERT INTO item_text VALUES (8, 'my text')",
                "INSERT INTO mail_items VALUES (3, 1005, 25, 6), (3, 1004, 25, 6)",
                "INSERT INTO auction (id, houseid, itemguid, item_template, itemowner, buyoutprice, time, startbid) "
                        + "VALUES (4, 2, 1006, 25, 5, 90, 1700000000, 10), (5, 2, 1003, 25, 5, 90, 1700000000, 10)");
        List<String> report = convert();

        Player p = load(5);
        assertEquals(Set.of(1000, 1001, 1002, 1003, 1004), p.items.keySet());
        assertEquals(List.of(19, 0), List.of(p.items.get(1001).bag, p.items.get(1001).slot));
        assertEquals(List.of(19, 1), List.of(p.items.get(1002).bag, p.items.get(1002).slot));
        assertEquals(List.of(23, 24), List.of(p.items.get(1003).slot, p.items.get(1004).slot), "it got a free slot");
        assertEquals(3, p.items.get(1001).count);
        assertEquals(-1, p.items.get(1001).charges[0]);
        assertTrue(p.items.get(1001).soulbound);
        assertEquals(241, p.items.get(1001).enchant);
        assertEquals(263, p.items.get(1001).tempEnchant);
        try (Connection c = game.get()) {
            Mail letter = MailPersist.load(c, 6).get(0);
            assertEquals("my text", letter.body);
            assertEquals(5, letter.sender);
            assertEquals(List.of(1005L), letter.items.stream().map(it -> it.guid & 0xFFFFFFFFL).toList());
            assertEquals(List.of(), CharacterRows.itemsWithoutPlace(c));
        }
        assertEquals("1006", text(game, "SELECT GROUP_CONCAT(item_id) FROM auction"));
        told(report, "not copied: items", "1007 1 of kind 26, owner 5");
        told(report, "without a slot", "character 5");
    }

    /** TP-SL34-1260: what is of nobody stays behind, and the report says so. */
    @Test
    void whatIsOfADeletedCharacterStaysBehind() throws Exception {
        GameDb.run(old, "CREATE TABLE character_achievement (guid INT)", "INSERT INTO character_achievement VALUES (5)",
                "INSERT INTO character_spell VALUES (5, 133, 1, 0), (9, 133, 1, 0), (9, 143, 1, 0)",
                "INSERT INTO character_social VALUES (5, 6, 1, 'friend'), (5, 9, 1, 'gone')",
                ITEM + "(1000, 9, 25, 1, '', 0, '')",
                "INSERT INTO character_inventory (guid, bag, slot, item, item_template) VALUES (9, 0, 23, 1000, 25)",
                "INSERT INTO guild (guildid, name) VALUES (1, 'Some guild')");
        List<String> report = convert();

        assertEquals("1", text(game, "SELECT COUNT(*) FROM character_spell"));
        assertEquals("6", text(game, "SELECT GROUP_CONCAT(contact_id) FROM character_contact"));
        told(report, "character_spell", "9 2x");
        told(report, "character_social", "friend", "9 1x");
        told(report, "not copied: items", "1000 1 of kind 25, owner 9");
        told(report, "does not use it: guild, 1 rows");
        told(report, "does not use it: character_achievement, 1 rows");
        assertEquals(2, report.stream().filter(line -> line.contains("does not use it")).count(), report.toString());
        told(report, "no worldsim_habitat");
        assertEquals("2", text(old, "SELECT COUNT(*) FROM characters"), "the old one is only read");
    }

    /** TP-SL34-1261: a name is of one character, and one that was deleted has none. */
    @Test
    void namesAreOfOneCharacter() throws Exception {
        GameDb.run(old, character(7, "MAGE", 8), character(8, "", 8),
                "UPDATE characters SET deleteDate = 1700000000, deleteInfos_Name = 'Hunter', deleteInfos_Account = 1, "
                        + "account = 0 WHERE guid = 8");
        List<String> report = convert();

        assertEquals("5,6", text(game, "SELECT GROUP_CONCAT(character_id ORDER BY 1) FROM character_name"));
        assertEquals("Hunter", text(game, "SELECT former_name FROM archived_character WHERE character_id = 8"));
        assertEquals("1", text(game, "SELECT account_id FROM player_character WHERE id = 8"));
        assertNull(load(8), "deleted");
        assertEquals(Player.AT_LOGIN_RENAME, load(7).atLogin & Player.AT_LOGIN_RENAME);
        told(report, "gets a new one at login", "1 (7)");
    }

    /** TP-SL34-1262: it never adds to characters that are already there, and half a copy is no copy. */
    @Test
    void itIsAllOrNothing() throws Exception {
        GameDb.run(old, "INSERT INTO character_reputation VALUES (5, 72, 100, 1)",
                "ALTER TABLE mail RENAME COLUMN receiver TO something");
        assertThrows(SQLException.class, this::convert);
        assertEquals("0", text(game, "SELECT COUNT(*) FROM player_character"));
        GameDb.run(old, "ALTER TABLE mail RENAME COLUMN something TO receiver");
        convert();
        assertThrows(SQLException.class, this::convert);
        assertEquals("2", text(game, "SELECT COUNT(*) FROM player_character"));
    }
}
