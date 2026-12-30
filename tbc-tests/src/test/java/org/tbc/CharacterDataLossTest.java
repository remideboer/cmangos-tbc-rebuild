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
import org.tbc.world.world.Account;
import org.tbc.world.world.World;

import java.sql.Connection;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.util.List;
import java.util.UUID;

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
        chars = new DbPool("jdbc:h2:mem:loss_" + UUID.randomUUID().toString().replace("-", "")
                + ";MODE=MySQL;DB_CLOSE_DELAY=-1", "sa", "", "loss-test");
        CharacterDb.create(chars);
        run("CREATE TABLE character_social (guid INT, friend INT, flags INT, note VARCHAR(48))");
        restart();
    }

    @AfterEach
    void close() {
        chars.close();
    }

    private void restart() {
        if (world != null) {
            world.characters.flushSaves();
        }
        world = new World(null, null, null, chars);
    }

    private void run(String sql) throws SQLException {
        try (Connection c = chars.get(); Statement st = c.createStatement()) {
            st.execute(sql);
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

    private void parcel(Player receiver, int cod) {
        Mail m = new Mail();
        m.id = world.characters.nextMailId();
        m.receiver = Guid.low(receiver.guid);
        m.subject = "parcel";
        m.cod = cod;
        m.expireTime = System.currentTimeMillis() / 1000 + 86_400;
        m.items.add(new Item(world.nextItemGuid(), Content.ITEM_WORN_SHORTSWORD));
        world.characters.storeMail(m);
    }

    /** TP-SL34-1164: refused while the table cannot be read, and complete again after that. */
    @ParameterizedTest
    @CsvSource({"character_inventory, bag", "character_queststatus, explored", "character_spell, disabled",
            "character_skills, skill", "character_action, button", "character_reputation, standing"})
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

        run("ALTER TABLE " + table + " ALTER COLUMN " + column + " RENAME TO gone_");
        WowClientDouble client = atCharacterList();
        assertEquals(LOGIN_FAILED,
                answer(client, Opcodes.CMSG_PLAYER_LOGIN, Opcodes.SMSG_CHARACTER_LOGIN_FAILED, p.guid));
        world.characters.flushSaves();
        run("ALTER TABLE " + table + " ALTER COLUMN gone_ RENAME TO " + column);

        assertEquals(before, count(table), "after the refusal");
        Player back = world.characters.load(ACCOUNT, p.guid, world.objectMgr);
        world.characters.save(back);
        world.characters.flushSaves();
        assertEquals(before, count(table));
    }

    /** TP-SL34-1165: a database without the table has nothing to lose. */
    @Test
    void loginWhenATableDoesNotExistShouldSucceed() throws Exception {
        Player p = create("Owner");
        restart();
        run("DROP TABLE character_reputation");
        assertEquals("Owner", world.characters.load(ACCOUNT, p.guid, world.objectMgr).name);
    }

    /** TP-SL34-1166: only the rows of the deleted character go. */
    @Test
    void deleteShouldRemoveEveryRowOfThatCharacterAndNoOther() throws Exception {
        Player kept = create("Kept");
        Player gone = create("Gone");
        parcel(kept, 0);
        parcel(gone, 0);
        run("INSERT INTO character_social VALUES (" + Guid.low(gone.guid) + ", 77, 1, ''), (77, "
                + Guid.low(gone.guid) + ", 1, ''), (77, " + Guid.low(kept.guid) + ", 1, '')");
        world.characters.flushSaves();
        int spells = count("character_spell WHERE guid = " + Guid.low(kept.guid));

        assertEquals(Codes.CHAR_DELETE_SUCCESS,
                answer(atCharacterList(), Opcodes.CMSG_CHAR_DELETE, Opcodes.SMSG_CHAR_DELETE, gone.guid));

        int g = Guid.low(gone.guid);
        for (String rows : List.of("characters WHERE guid", "character_spell WHERE guid", "character_skills WHERE guid",
                "character_action WHERE guid", "character_inventory WHERE guid", "item_instance WHERE owner_guid",
                "mail WHERE receiver", "mail_items WHERE receiver", "character_social WHERE guid",
                "character_social WHERE friend")) {
            assertEquals(0, count(rows + " = " + g), rows);
        }
        assertEquals(spells, count("character_spell WHERE guid = " + Guid.low(kept.guid)));
        assertEquals(1, count("mail"));
        assertEquals(1, count("item_instance WHERE owner_guid = 0"), "the item in the other parcel");
        assertEquals(1, count("character_social"));
    }

    /** TP-SL34-1167: what was left behind earlier, or still waits for payment, goes to nobody. */
    @Test
    void newCharacterWhenRowsOfAnOldOneRemainShouldGetAnotherNumber() throws Exception {
        create("Kept");
        Player gone = create("Gone");
        parcel(gone, 50);
        world.characters.flushSaves();
        assertEquals(Codes.CHAR_DELETE_SUCCESS,
                answer(atCharacterList(), Opcodes.CMSG_CHAR_DELETE, Opcodes.SMSG_CHAR_DELETE, gone.guid));
        assertEquals(1, count("mail_items"), "whoever sent it still owns it");

        restart();
        Player fresh = create("Fresh");
        assertNotEquals(gone.guid, fresh.guid);
        restart();
        world.characters.load(ACCOUNT, fresh.guid, world.objectMgr);
        assertTrue(world.characters.inbox(Guid.low(fresh.guid), System.currentTimeMillis() / 1000).isEmpty());
    }

    /** TP-SL34-1168: half deleted is worse than not deleted. */
    @Test
    void deleteWhenATableRefusesShouldSayFailedAndChangeNothing() throws Exception {
        Player p = create("Owner");
        restart();
        int spells = count("character_spell");
        run("ALTER TABLE character_spell_cooldown ALTER COLUMN guid RENAME TO gone_");

        assertEquals(Codes.CHAR_DELETE_FAILED,
                answer(atCharacterList(), Opcodes.CMSG_CHAR_DELETE, Opcodes.SMSG_CHAR_DELETE, p.guid));

        assertEquals(1, count("characters"));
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
        assertEquals(1, count("characters"));
    }
}
