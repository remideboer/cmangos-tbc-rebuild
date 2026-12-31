package org.tbc.editor;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.tbc.common.DbPool;

import java.sql.Connection;
import java.sql.Statement;
import java.util.List;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class JdbcEditorRepositoryTest {
    private DbPool login;
    private DbPool chars;

    @AfterEach
    void tearDown() {
        if (login != null) {
            login.close();
        }
        if (chars != null) {
            chars.close();
        }
    }

    @Test
    void accountLookupShouldListAndFindWithoutPasswords() throws Exception {
        login = memPool("login");
        try (Connection c = login.get(); Statement s = c.createStatement()) {
            s.execute("CREATE TABLE account (id INT PRIMARY KEY, username VARCHAR(32), expansion INT)");
            s.execute("INSERT INTO account VALUES (1, 'REMI', 1), (2, 'REMI2', 0)");
        }
        JdbcAccountLookup lookup = new JdbcAccountLookup(login);
        List<AccountRef> rows = lookup.list();
        assertEquals(2, rows.size());
        assertEquals("REMI", rows.get(0).username());
        assertEquals(1, lookup.findById(1).expansion());
        assertNull(lookup.findById(9));
    }

    @Test
    void characterRepositoryShouldListWhoIsInPlayAndIgnorePutRemove() throws Exception {
        chars = memPool("chars");
        try (Connection c = chars.get(); Statement s = c.createStatement()) {
            s.execute("RUNSCRIPT FROM 'classpath:/db/game/0001_tables.sql'");
            character(s, 1, 1, "Piep", 0);
            character(s, 2, 1, "Gone", 0);
            character(s, 3, 2, "OrcOne", 1);
            s.execute("DELETE FROM character_name WHERE character_id = 2");
            s.execute("INSERT INTO archived_character VALUES (2, 'Gone', 1)");
        }
        JdbcCharacterRepository repo = new JdbcCharacterRepository(chars);
        List<CharacterSummary> all = repo.listAll();
        assertEquals(2, all.size());
        assertEquals("OrcOne", all.get(0).name());
        assertTrue(all.get(0).online());
        assertEquals(6, all.get(0).level());
        assertFalse(repo.find(1L).online());
        assertEquals(1, repo.listByAccount(1).size());
        assertNull(repo.find(2L));
        repo.put(new CharacterSummary(9L, 1, "", "Nope", 1, 1, 0, 1, 0, false));
        repo.remove(1L);
        assertEquals(2, repo.listAll().size());
        assertEquals("Piep", repo.find(1L).name());
    }

    private static void character(Statement s, int id, int account, String name, int online) throws Exception {
        s.execute("INSERT INTO owner VALUES (" + id + ", 'character')");
        s.execute("INSERT INTO player_character VALUES (" + id + ", " + account + ", 7, 1, 0, 0, 0, 0, 0, 0, 6, 0, 0, "
                + "0, 0, 12, 0, 0, 0, 0, 60, 0, 0, 0, 0, 1, 0, 0, 0, " + online + ", 0, 0, 0)");
        s.execute("INSERT INTO character_name VALUES (" + id + ", '" + name + "')");
    }

    @Test
    void characterRepositoryWhenTableMissingShouldThrow() {
        chars = memPool("empty");
        JdbcCharacterRepository repo = new JdbcCharacterRepository(chars);
        assertThrows(EditorException.class, repo::listAll);
        JdbcAccountLookup lookup = new JdbcAccountLookup(chars);
        assertThrows(EditorException.class, lookup::list);
        assertThrows(EditorException.class, () -> lookup.findById(1));
    }

    private static DbPool memPool(String name) {
        String url = "jdbc:h2:mem:ed_" + name + "_" + UUID.randomUUID() + ";MODE=MySQL;DB_CLOSE_DELAY=-1";
        return new DbPool(url, "sa", "", "editor-" + name);
    }
}
