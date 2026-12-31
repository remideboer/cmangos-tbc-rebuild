package org.tbc;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.tbc.bdd.WowClientDouble;
import org.tbc.common.Codes;
import org.tbc.common.DbPool;
import org.tbc.common.WowBuffer;
import org.tbc.world.content.Content;
import org.tbc.world.entity.Guid;
import org.tbc.world.entity.Item;
import org.tbc.world.entity.Mail;
import org.tbc.world.entity.Player;
import org.tbc.world.net.wow8606.Opcodes;
import org.tbc.world.persist.GameDb;
import org.tbc.world.world.Account;
import org.tbc.world.world.World;

import java.sql.Connection;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** TP-SL34-1164 to 1169: a failed read does not cost a character anything, and a deleted one leaves nothing behind. */
class CharacterDataLossTest {
    private static final int ACCOUNT = 1;
    private static final int QUEST = 783;
    private static final int LOGIN_FAILED = 0x08;

    private DbPool chars;
    private World world;

    @BeforeEach
    void open() throws Exception {
        chars = database();
        restart();
    }

    DbPool database() throws Exception {
        return GameDb.h2("loss");
    }

    @AfterEach
    void close() {
        if (chars != null) { // null without a mysqld, where the test is skipped
            chars.close();
        }
    }

    private void restart() {
        if (world != null) {
            world.characters.flushSaves();
        }
        world = new World(null, null, null, chars);
    }

    private void run(String... sql) throws SQLException {
        try (Connection c = chars.get(); Statement st = c.createStatement()) {
            for (String one : sql) {
                st.execute(one);
            }
        }
    }

    private int count(String from) throws SQLException {
        try (Connection c = chars.get(); Statement st = c.createStatement();
             ResultSet rs = st.executeQuery("SELECT COUNT(*) FROM " + from)) {
            rs.next();
            return rs.getInt(1);
        }
    }

    private Player create(String name) {
        Player p = world.characters.create(ACCOUNT, name, 1, 1, 0, 1, 1, 1, 1, 0, world.objectMgr);
        world.characters.save(p);
        return p;
    }

    private WowClientDouble atCharacterList() {
        WowClientDouble c = new WowClientDouble();
        c.connect(new Account(ACCOUNT, "ACCOUNT", new byte[40], 0, 1, "Win", "x86"));
        return c;
    }

    private int answer(WowClientDouble c, int request, int reply, long guid) {
        WowBuffer packet = new WowBuffer(8);
        packet.putU64(guid);
        c.session().handle(world, request, packet.array());
        return c.payload(reply)[0] & 0xFF;
    }

    private void parcel(Player receiver, int cod, Player sender) {
        Mail m = new Mail();
        m.id = world.characters.nextMailId();
        m.receiver = Guid.low(receiver.guid);
        m.sender = Guid.low(sender.guid);
        m.subject = "parcel";
        m.cod = cod;
        m.expireTime = System.currentTimeMillis() / 1000 + 86_400;
        m.items.add(new Item(world.nextItemGuid(), Content.ITEM_WORN_SHORTSWORD));
        world.characters.storeMail(m);
    }

    /** TP-SL34-1164: refused while the table cannot be read, and complete again after that. */
    @ParameterizedTest
    @CsvSource({"item_carried, slot", "character_finished_quest, quest_id", "character_spell, spell_id",
            "character_skill, maximum", "character_action_button, button", "character_reputation, standing"})
    void loginWhenAPartCannotBeReadShouldBeRefusedAndLoseNothing(String table, String column) throws Exception {
        Player p = create("Owner");
        Item sword = new Item(world.nextItemGuid(), Content.ITEM_WORN_SHORTSWORD);
        sword.slot = p.firstFreeBagSlot();
        sword.ownerGuid = Guid.low(p.guid);
        p.items.put(Guid.low(sword.guid), sword);
        p.rewardedQuests.add(QUEST);
        p.reputations.restore(72, 100, 1, p.team);
        world.characters.save(p);
        restart();
        int before = count(table);
        assertTrue(before > 0, table);

        run("ALTER TABLE " + table + " RENAME COLUMN " + column + " TO gone_");
        WowClientDouble client = atCharacterList();
        assertEquals(LOGIN_FAILED,
                answer(client, Opcodes.CMSG_PLAYER_LOGIN, Opcodes.SMSG_CHARACTER_LOGIN_FAILED, p.guid));
        world.characters.flushSaves();
        run("ALTER TABLE " + table + " RENAME COLUMN gone_ TO " + column);

        assertEquals(before, count(table), "after the refusal");
        Player back = world.characters.load(ACCOUNT, p.guid, world.objectMgr);
        world.characters.save(back);
        world.characters.flushSaves();
        assertEquals(before, count(table));
    }

    /** TP-SL34-1166: only the rows of the deleted character go. */
    @Test
    void deleteShouldRemoveEveryRowOfThatCharacterAndNoOther() throws Exception {
        Player kept = create("Kept");
        Player gone = create("Gone");
        parcel(kept, 0, gone);
        parcel(gone, 0, kept);
        world.characters.flushSaves();
        int g = Guid.low(gone.guid);
        int k = Guid.low(kept.guid);
        run("INSERT INTO character_contact VALUES (" + g + ", " + k + ", 1, ''), (" + k + ", " + g + ", 1, '')");
        int spells = count("character_spell WHERE character_id = " + k);

        assertEquals(Codes.CHAR_DELETE_SUCCESS,
                answer(atCharacterList(), Opcodes.CMSG_CHAR_DELETE, Opcodes.SMSG_CHAR_DELETE, gone.guid));

        for (String rows : List.of("owner WHERE id", "player_character WHERE id", "character_name WHERE character_id",
                "character_spell WHERE character_id", "character_skill WHERE character_id",
                "character_action_button WHERE character_id", "item_carried WHERE owner_id", "item WHERE owner_id",
                "mail WHERE owner_id", "mail_item WHERE owner_id", "character_contact WHERE character_id",
                "character_contact WHERE contact_id")) {
            assertEquals(0, count(rows + " = " + g), rows);
        }
        assertEquals(spells, count("character_spell WHERE character_id = " + k));
        assertEquals(1, count("mail"));
        assertEquals(0, count("mail_from_character"), "the one who sent it is gone");
        assertEquals(1, count("mail_item WHERE owner_id = " + k), "but what it sent stays");
    }

    /** TP-SL34-1167: a parcel that waits for payment stays, for its sender; it is of nobody who comes later. */
    @Test
    void aNewCharacterShouldGetNothingOfAnOldOne() throws Exception {
        Player kept = create("Kept");
        Player gone = create("Gone");
        parcel(gone, 50, kept);
        world.characters.flushSaves();
        assertEquals(Codes.CHAR_DELETE_SUCCESS,
                answer(atCharacterList(), Opcodes.CMSG_CHAR_DELETE, Opcodes.SMSG_CHAR_DELETE, gone.guid));
        assertEquals(1, count("mail_item"), "whoever sent it still owns it");

        restart();
        Player fresh = create("Fresh");
        restart();
        world.characters.load(ACCOUNT, fresh.guid, world.objectMgr);
        assertTrue(world.characters.inbox(Guid.low(fresh.guid), System.currentTimeMillis() / 1000).isEmpty());
        assertEquals(1, count("mail_item"));
    }

    /** TP-SL34-1168: half deleted is worse than not deleted. */
    @Test
    void deleteWhenATableRefusesShouldSayFailedAndChangeNothing() throws Exception {
        Player p = create("Owner");
        restart();
        int spells = count("character_spell");
        run("CREATE TABLE refuses (character_id INT PRIMARY KEY, FOREIGN KEY (character_id) "
                + "REFERENCES player_character(id))", "INSERT INTO refuses VALUES (" + Guid.low(p.guid) + ")");

        assertEquals(Codes.CHAR_DELETE_FAILED,
                answer(atCharacterList(), Opcodes.CMSG_CHAR_DELETE, Opcodes.SMSG_CHAR_DELETE, p.guid));

        assertEquals(1, count("player_character"));
        assertEquals(spells, count("character_spell"));
    }

    /** TP-SL34-1169: the number in the packet comes from the client. */
    @Test
    void deleteOfACharacterOfAnotherAccountShouldChangeNothing() throws Exception {
        Player other = world.characters.create(2, "Other", 1, 1, 0, 1, 1, 1, 1, 0, world.objectMgr);
        world.characters.save(other);
        restart();
        int spells = count("character_spell");

        assertNotEquals(Codes.CHAR_DELETE_SUCCESS,
                answer(atCharacterList(), Opcodes.CMSG_CHAR_DELETE, Opcodes.SMSG_CHAR_DELETE, other.guid));

        assertFalse(spells == 0);
        assertEquals(spells, count("character_spell"));
        assertEquals(1, count("player_character"));
    }
}
