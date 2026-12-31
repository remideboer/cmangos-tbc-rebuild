package org.tbc.world.persist;

import org.junit.jupiter.api.Test;
import org.tbc.common.DbPool;
import org.tbc.world.content.ObjectMgr;
import org.tbc.world.entity.Guid;
import org.tbc.world.entity.Player;

import java.util.List;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** Characterization for enumAccount (in-memory + SQL; retry path preserves empty-on-total-failure). */
class CharacterStoreEnumAccountTest {
    @Test
    void enumAccountWhenInMemoryShouldListLiveCharactersForAccount() {
        CharacterStore store = new CharacterStore(null);
        ObjectMgr mgr = new ObjectMgr();
        mgr.load(null, null);
        store.create(7, "EnumOne", 1, 1, 0, 1, 1, 1, 1, 0, mgr);
        store.create(7, "EnumTwo", 1, 1, 0, 1, 1, 1, 1, 0, mgr);
        store.create(8, "OtherAcct", 1, 1, 0, 1, 1, 1, 1, 0, mgr);
        List<Player> listed = store.enumAccount(7, mgr);
        assertEquals(2, listed.size());
        assertTrue(listed.stream().allMatch(p -> p.accountId == 7));
    }

    @Test
    void enumAccountWhenSqlShouldLoadRowAndSurviveRetryAfterSchemaReady() throws Exception {
        String url = "jdbc:h2:mem:enum_" + UUID.randomUUID().toString().replace("-", "")
                + ";MODE=MySQL;DB_CLOSE_DELAY=-1";
        try (DbPool chars = new DbPool(url, "sa", "", "enum-test")) {
            GameDb.create(chars);
            CharacterStore store = new CharacterStore(chars);
            ObjectMgr mgr = new ObjectMgr();
            mgr.load(null, null);
            Player created = store.create(3, "SqlEnum", 1, 1, 0, 1, 1, 1, 1, 0, mgr);
            store.save(created);
            List<Player> listed = store.enumAccount(3, mgr);
            assertEquals(1, listed.size());
            assertEquals("SqlEnum", listed.get(0).name);
            assertEquals(Guid.low(created.guid), Guid.low(listed.get(0).guid));
        }
    }

    /** TP-SL35-076: CharacterHandler.cpp ORDER BY characters.guid. */
    @Test
    void enumAccountShouldKeepTheOrderInWhichTheCharactersWereMade() throws Exception {
        String url = "jdbc:h2:mem:order_" + UUID.randomUUID().toString().replace("-", "")
                + ";MODE=MySQL;DB_CLOSE_DELAY=-1";
        try (DbPool chars = new DbPool(url, "sa", "", "enum-test")) {
            GameDb.create(chars);
            for (int id : new int[]{300, 100, 40, 17, 9}) {
                GameDb.character(chars, id, 3, "C" + id);
            }
            CharacterStore store = new CharacterStore(chars);
            ObjectMgr mgr = new ObjectMgr();
            mgr.load(null, null);
            assertEquals(List.of("C9", "C17", "C40", "C100", "C300"), names(store, mgr));
        }
    }

    /** TP-SL35-076: characters that are not in the database yet, and more than a HashMap keeps in order. */
    @Test
    void enumAccountInMemoryShouldKeepTheOrderInWhichTheCharactersWereMade() {
        CharacterStore store = new CharacterStore(null);
        ObjectMgr mgr = new ObjectMgr();
        mgr.load(null, null);
        List<String> made = new java.util.ArrayList<>();
        for (int i = 0; i < 40; i++) {
            store.create(8, "Other" + i, 1, 1, 0, 1, 1, 1, 1, 0, mgr);
            if (i % 4 == 0) {
                made.add("Mine" + i);
                store.create(3, "Mine" + i, 1, 1, 0, 1, 1, 1, 1, 0, mgr);
            }
        }
        assertEquals(made, names(store, mgr));
    }

    /** TP-SL35-076: one that is still only in memory stands between those of the database. */
    @Test
    void withMemoryShouldPutAnUnwrittenCharacterInItsPlace() {
        ObjectMgr mgr = new ObjectMgr();
        mgr.load(null, null);
        CharacterStore store = new CharacterStore(null);
        Player first = store.create(3, "First", 1, 1, 0, 1, 1, 1, 1, 0, mgr);
        Player second = store.create(3, "Second", 1, 1, 0, 1, 1, 1, 1, 0, mgr);
        Player third = store.create(3, "Third", 1, 1, 0, 1, 1, 1, 1, 0, mgr);
        List<Player> merged = CharacterEnumPersist.withMemory(List.of(third, first),
                java.util.Map.of(Guid.low(second.guid), second), 3);
        assertEquals(List.of("First", "Second", "Third"), merged.stream().map(p -> p.name).toList());
    }

    private static List<String> names(CharacterStore store, ObjectMgr mgr) {
        return store.enumAccount(3, mgr).stream().map(p -> p.name).toList();
    }
}
