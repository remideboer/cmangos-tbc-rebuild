package org.tbc.world.persist;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.tbc.CharacterDb;
import org.tbc.common.DbPool;
import org.tbc.world.entity.Guid;
import org.tbc.world.entity.Item;
import org.tbc.world.entity.Mail;
import org.tbc.world.entity.Pet;
import org.tbc.world.entity.Player;
import org.tbc.world.entity.Unit;

import java.sql.Connection;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.util.ArrayList;
import java.util.List;
import java.util.Random;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;

/** TP-SL34-908 to 910: a save that only writes what changed leaves the same rows as one that writes everything. */
class SavedRowsTest {
    /** Everything a save writes, without the times at which it did. */
    private static final List<String> DUMPS = List.of(
            "SELECT guid, name, xp, money, level, stable_slots FROM characters ORDER BY 1",
            "SELECT * FROM item_instance ORDER BY 1", "SELECT * FROM character_inventory ORDER BY item",
            "SELECT * FROM character_action ORDER BY 1, 2", "SELECT * FROM character_spell ORDER BY 1, 2",
            "SELECT * FROM character_skills ORDER BY 1, 2", "SELECT * FROM character_spell_cooldown ORDER BY 1, 2",
            "SELECT * FROM character_queststatus ORDER BY 1, 2", "SELECT * FROM character_reputation ORDER BY 1, 2",
            "SELECT * FROM character_homebind ORDER BY 1",
            "SELECT guid, spell, stackcount, maxduration FROM character_aura ORDER BY 1, 2",
            "SELECT id, entry, level, name, slot, curhealth, abdata FROM character_pet ORDER BY 1",
            "SELECT * FROM pet_spell ORDER BY 1, 2", "SELECT * FROM mail_items ORDER BY 1, 2");
    private static final int STEPS = 150;
    private static final long HOUR_MS = 3_600_000;

    private DbPool lean;
    private DbPool full;
    private SavedRows saved;

    @BeforeEach
    void open() throws Exception {
        lean = database("lean");
        full = database("full");
        saved = new SavedRows();
    }

    @AfterEach
    void close() {
        lean.close();
        full.close();
    }

    DbPool database(String name) throws Exception {
        DbPool pool = new DbPool("jdbc:h2:mem:" + name + "_" + UUID.randomUUID().toString().replace("-", "")
                + ";MODE=MySQL;DB_CLOSE_DELAY=-1", "sa", "", name);
        CharacterDb.create(pool);
        OwnTables.CHARACTERS.update(pool);
        return pool;
    }

    /** Of a column that refers to a character or an item. */
    String numberType() {
        return "INT";
    }

    private static Player hunter(int guid) {
        Player p = new Player();
        p.guid = Guid.player(guid);
        p.name = "Hunter" + guid;
        p.race = 1;
        p.clazz = Player.CLASS_HUNTER;
        p.level = 10;
        p.bindX = 1;
        p.pet = new Pet();
        p.pet.entry = 100 + guid;
        p.pet.petType = Pet.HUNTER_PET;
        p.pet.alive = true;
        p.pet.name = "Rex";
        return p;
    }

    private void save(Player p) throws Exception {
        write((c, rows) -> CharacterSavePersist.writeAll(c, p, rows));
    }

    /** The same write into both databases; the one of {@code full} never remembers anything. */
    private void write(CharacterSaveWriter.Write write) throws Exception {
        transaction(lean, write, saved);
        transaction(full, write, new SavedRows());
    }

    private static void transaction(DbPool pool, CharacterSaveWriter.Write write, SavedRows rows) throws Exception {
        try (Connection c = pool.get()) {
            c.setAutoCommit(false);
            write.run(c, rows);
            c.commit();
            c.setAutoCommit(true);
        }
    }

    private static List<String> dump(DbPool pool) throws SQLException {
        List<String> out = new ArrayList<>();
        try (Connection c = pool.get(); Statement st = c.createStatement()) {
            for (String sql : DUMPS) {
                ResultSet rs = st.executeQuery(sql);
                while (rs.next()) {
                    StringBuilder row = new StringBuilder(sql.split(" FROM ")[1]).append(':');
                    for (int i = 1; i <= rs.getMetaData().getColumnCount(); i++) {
                        row.append(' ').append(rs.getString(i));
                    }
                    out.add(row.toString());
                }
            }
        }
        return out;
    }

    /** TP-SL34-908: two characters who learn, forget, loot, sell, trade and post, saved at arbitrary moments. */
    @ParameterizedTest
    @ValueSource(longs = {1, 2, 3, 4, 5, 6, 7, 8})
    void anythingWhenSavedInStepsShouldEqualAFullSave(long seed) throws Exception {
        Random random = new Random(seed);
        List<Player> players = List.of(hunter(1), hunter(2));
        List<Mail> post = new ArrayList<>();
        int[] nextItem = {1};
        for (Player p : players) {
            save(p);
        }
        for (int step = 0; step < STEPS; step++) {
            Player p = players.get(random.nextInt(2));
            Player other = players.get(p == players.get(0) ? 1 : 0);
            change(p, other, random, nextItem, post);
            if (random.nextInt(3) == 0) {
                save(p);
                // The other one may still have rows of what it gave away; both are right once both are saved.
                save(other);
                assertEquals(dump(full), dump(lean), "seed " + seed + ", step " + step);
            } else if (random.nextInt(3) == 0) {
                save(p);
                assertEquals(dump(full), dump(lean), "seed " + seed + ", step " + step + ", one of the two");
            }
        }
    }

    private void change(Player p, Player other, Random random, int[] nextItem, List<Mail> post) throws Exception {
        int n = random.nextInt(6);
        switch (random.nextInt(13)) {
            case 0 -> p.actionButtons[n] = random.nextInt(3);
            case 1 -> {
                if (!p.spells.remove((Integer) (100 + n))) {
                    p.spells.add(100 + n);
                }
            }
            case 2 -> p.skills.learnSkill(40 + n, 1 + random.nextInt(5), 5, 0);
            case 3 -> p.questLogId[n] = p.questLogId[n] == 0 ? 500 + n : 0;
            case 4 -> p.questLogCounts[n][random.nextInt(4)]++;
            case 5 -> p.rewardedQuests.add(500 + n);
            case 6 -> p.reputations.restore(60 + n, random.nextInt(4), 1, p.team);
            case 7, 8 -> {
                Item it = new Item(nextItem[0]++, 25);
                it.slot = 23 + n;
                p.items.put(Guid.low(it.guid), it);
            }
            case 9 -> p.items.values().stream().findAny().ifPresent(it -> {
                it.count = 1 + random.nextInt(3);
                it.durability = n;
            });
            case 10 -> p.items.values().stream().findFirst().ifPresent(it -> {
                p.items.remove(Guid.low(it.guid));
                if (n > 1) {
                    other.items.put(Guid.low(it.guid), it);
                }
            });
            case 11 -> post(p, other, post);
            default -> {
                p.pet.level = 1 + n;
                p.stableSlots = n;
                p.bindZone = random.nextInt(2);
                p.auras.clear();
                p.auras.add(new Unit.Aura(200 + n, 0, 1, 0, 0, 0, 0, p.guid));
                p.cooldowns.restoreSpell(300 + n, System.currentTimeMillis() + HOUR_MS, System.currentTimeMillis());
            }
        }
    }

    /** An item goes into the post, or what is in the post is taken out by the other one. */
    private void post(Player p, Player other, List<Mail> post) throws Exception {
        Mail m;
        if (post.isEmpty()) {
            Item it = p.items.values().stream().findFirst().orElse(null);
            if (it == null) {
                return;
            }
            p.items.remove(Guid.low(it.guid));
            m = parcel(it);
            post.add(m);
        } else {
            m = post.remove(0);
            Item it = m.items.remove(0);
            other.items.put(Guid.low(it.guid), it);
        }
        Mail now = m;
        write((c, rows) -> {
            CharacterSavePersist.writeAll(c, p, rows);
            CharacterSavePersist.writeAll(c, other, rows);
            MailPersist.write(c, now, rows);
        });
    }

    private void tamper(String sql) throws SQLException {
        try (Connection c = lean.get(); Statement st = c.createStatement()) {
            st.executeUpdate(sql);
        }
    }

    private int number(String sql) throws SQLException {
        try (Connection c = lean.get(); Statement st = c.createStatement(); ResultSet rs = st.executeQuery(sql)) {
            rs.next();
            return rs.getInt(1);
        }
    }

    private static Player withTwoItems() {
        Player p = hunter(1);
        for (int i = 1; i <= 2; i++) {
            Item it = new Item(i, 25);
            it.slot = 22 + i;
            p.items.put(i, it);
            p.spells.add(100 + i);
        }
        return p;
    }

    /** TP-SL34-909: what did not change is not written. A mark in its row, made behind the server's back, stays. */
    @Test
    void saveWhenOneItemChangedShouldNotTouchTheOtherRows() throws Exception {
        Player p = withTwoItems();
        save(p);
        tamper("UPDATE item_instance SET durability = 77");
        tamper("UPDATE character_inventory SET item_template = 77");
        tamper("UPDATE character_spell SET active = 7");
        tamper("UPDATE pet_spell SET active = 7");
        tamper("UPDATE character_pet SET savetime = 7");
        p.items.get(1).count = 5;
        p.spells.add(103);

        save(p);

        assertEquals(0, number("SELECT durability FROM item_instance WHERE guid = 1"));
        assertEquals(77, number("SELECT durability FROM item_instance WHERE guid = 2"));
        assertEquals(77, number("SELECT item_template FROM character_inventory WHERE item = 2"));
        assertEquals(2, number("SELECT COUNT(*) FROM character_spell WHERE active = 7"));
        assertEquals(3, number("SELECT COUNT(*) FROM character_spell"));
        assertEquals(7, number("SELECT savetime FROM character_pet"));
    }

    /** TP-SL34-909: after logging in everything is written once, for someone may have edited the database. */
    @Test
    void saveWhenCharacterWasLoadedShouldWriteEverything() throws Exception {
        Player p = withTwoItems();
        save(p);
        tamper("UPDATE item_instance SET durability = 77");
        tamper("DELETE FROM character_spell");
        saved.distrust(1);

        save(p);

        assertEquals(dump(full), dump(lean));
    }

    /** TP-SL34-910: a save that failed is made good by the next one, also for what did not change since. */
    @Test
    void saveWhenTheLastOneFailedShouldWriteWhatThatOneLost() throws Exception {
        CharacterStore store = new CharacterStore(lean);
        Player p = withTwoItems();
        store.save(p);
        store.flushSaves();
        p.spells.add(103);
        p.items.remove(1);
        tamper("ALTER TABLE mail RENAME TO mail_away");
        store.together(() -> {
            store.save(p);
            store.storeMail(parcel(new Item(3, 25)));
        });
        store.flushSaves();
        assertEquals(2, number("SELECT COUNT(*) FROM item_instance"), "nothing of the failed one");
        tamper("ALTER TABLE mail_away RENAME TO mail");

        store.save(p);
        store.flushSaves();

        assertEquals(1, number("SELECT COUNT(*) FROM item_instance"));
        assertEquals(1, number("SELECT COUNT(*) FROM character_spell WHERE spell = 103"));
    }

    /** TP-SL34-910: the same when only the bags could not be written. */
    @Test
    void saveWhenTheBagsFailedShouldWriteThemNextTime() throws Exception {
        CharacterStore store = new CharacterStore(lean);
        Player p = withTwoItems();
        store.save(p);
        store.flushSaves();
        p.items.get(1).slot = 30;
        tamper("ALTER TABLE character_inventory RENAME TO inventory_away");
        store.save(p);
        store.flushSaves();
        tamper("ALTER TABLE inventory_away RENAME TO character_inventory");

        store.save(p);
        store.flushSaves();

        assertEquals(30, number("SELECT slot FROM character_inventory WHERE item = 1"));
        assertEquals(24, number("SELECT slot FROM character_inventory WHERE item = 2"));
    }

    /** TP-SL34-910: what the post did to the row of an item is not mistaken for what the last save left. */
    @Test
    void itemWhenBackFromThePostShouldBeWrittenAgain() throws Exception {
        Player p = withTwoItems();
        save(p);
        write((c, rows) -> MailPersist.write(c, parcel(p.items.get(1)), rows));

        save(p);

        assertEquals(1, number("SELECT owner_guid FROM item_instance WHERE guid = 1"));
        assertEquals(dump(full), dump(lean));
    }

    /**
     * TP-SL34-1244: a save changes the row of a character, an item or a letter and never replaces it. A row that
     * belongs to it by a foreign key would go with the old one.
     */
    @Test
    void saveShouldKeepTheRowsThatBelongToWhatIsSaved() throws Exception {
        Player p = withTwoItems();
        Mail letter = parcel(new Item(3, 25));
        CharacterSaveWriter.Write everything = (c, rows) -> {
            CharacterSavePersist.writeAll(c, p, new SavedRows());
            MailPersist.write(c, letter, rows);
        };
        write(everything);
        for (String parent : List.of("characters(guid)", "item_instance(guid)", "mail(id)", "character_pet(id)")) {
            String child = "of_" + parent.substring(0, parent.indexOf('('));
            tamper("CREATE TABLE " + child + " (id " + numberType() + " PRIMARY KEY, FOREIGN KEY (id) REFERENCES " + parent
                    + " ON DELETE CASCADE)");
            tamper("INSERT INTO " + child + " VALUES (1)");
        }
        p.money = 5;
        p.pet.level = 11;
        p.items.get(1).count = 3;
        letter.money = 9;

        write(everything);

        assertEquals(5, number("SELECT money FROM characters"));
        assertEquals(3, number("SELECT count FROM item_instance WHERE guid = 1"));
        assertEquals(9, number("SELECT money FROM mail"));
        assertEquals(11, number("SELECT level FROM character_pet"));
        for (String child : List.of("of_characters", "of_item_instance", "of_mail", "of_character_pet")) {
            assertEquals(1, number("SELECT COUNT(*) FROM " + child), child);
        }
        assertEquals(dump(full), dump(lean));
    }

    /** TP-SL34-1245: the last honor that is spent is gone after a restart too, now that the old row stays. */
    @Test
    void saveWhenSomethingBecomesZeroShouldWriteTheZero() throws Exception {
        Player p = hunter(1);
        p.honorPoints = 340;
        p.talentResetCost = 10_000;
        p.stableSlots = 2;
        save(p);
        assertEquals(340, number("SELECT totalHonorPoints FROM characters"));
        p.honorPoints = 0;
        p.talentResetCost = 0;
        p.stableSlots = 0;

        save(p);

        assertEquals(0, number("SELECT totalHonorPoints + resettalents_cost + stable_slots FROM characters"));
    }

    /** TP-SL34-1247: two items that change places, a stack that is added to another, and one that is used up. */
    @Test
    void itemsWhenSwappedMergedOrUsedShouldBeSavedInTheirNewPlace() throws Exception {
        Player p = withTwoItems();
        Item arrows = new Item(3, 2512);
        arrows.slot = 25;
        p.items.put(3, arrows);
        save(p);
        p.items.get(1).slot = 24;
        p.items.get(2).slot = 23;
        save(p);
        assertEquals(24, number("SELECT slot FROM character_inventory WHERE item = 1"));
        assertEquals(23, number("SELECT slot FROM character_inventory WHERE item = 2"));
        assertEquals(dump(full), dump(lean));

        p.items.remove(3);
        p.items.get(1).count = 4;
        save(p);

        assertEquals(4, number("SELECT count FROM item_instance WHERE guid = 1"));
        assertEquals(2, number("SELECT COUNT(*) FROM item_instance"));
        assertEquals(dump(full), dump(lean));
    }

    /** TP-SL34-1248: a save that breaks off halfway leaves everything of before, in all tables. */
    @Test
    void saveWhenItBreaksOffShouldLeaveEverythingOfBefore() throws Exception {
        Player p = withTwoItems();
        p.money = 100;
        save(p);
        CharacterStore store = new CharacterStore(lean);
        List<String> before = dump(lean);
        p.money = 5;
        p.level = 11;
        p.pet.level = 11;
        p.items.get(1).slot = 30;
        p.items.remove(2);
        p.spells.clear();
        tamper("ALTER TABLE mail RENAME TO mail_away");

        store.together(() -> {
            store.save(p);
            store.storeMail(parcel(new Item(3, 25)));
        });
        store.flushSaves();

        assertEquals(before, dump(lean));
    }

    private static Mail parcel(Item it) {
        Mail m = new Mail();
        m.id = 1;
        m.receiver = 2;
        m.subject = "";
        m.items.add(it);
        return m;
    }
}
