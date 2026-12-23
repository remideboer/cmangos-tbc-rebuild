package org.tbc.world.persist;

import org.junit.jupiter.api.Test;
import org.tbc.common.Bn;
import org.tbc.common.DbPool;
import org.tbc.common.Srp6;

import java.sql.Connection;
import java.sql.ResultSet;
import java.sql.Statement;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class TestAccountPersistTest {

    @Test
    void ensureAccountWhenMissingShouldAcceptTheClientPassword() throws Exception {
        try (DbPool login = db()) {
            accountTable(login);
            TestAccountPersist.ensureAccount(login, "TESTER", "1234");
            assertTrue(loginProof(login, "1234"));
            assertFalse(loginProof(login, "12345"));
            assertEquals(0, number(login, "SELECT gmlevel FROM account WHERE username = 'TESTER'"));
            assertEquals(1, number(login, "SELECT expansion FROM account WHERE username = 'TESTER'"));
        }
    }

    @Test
    void ensureAccountWhenPresentShouldResetOnlyItsPassword() throws Exception {
        try (DbPool login = db()) {
            accountTable(login);
            TestAccountPersist.ensureAccount(login, "TESTER", "forgotten");
            TestAccountPersist.ensureAccount(login, "PLAYER", "secret");
            run(login, "UPDATE account SET gmlevel = 3 WHERE username = 'TESTER'");
            String otherVerifier = text(login, "SELECT v FROM account WHERE username = 'PLAYER'");

            TestAccountPersist.ensureAccount(login, "TESTER", "1234");

            assertTrue(loginProof(login, "1234"));
            assertEquals(3, number(login, "SELECT gmlevel FROM account WHERE username = 'TESTER'"));
            assertEquals(2, number(login, "SELECT COUNT(*) FROM account"));
            assertEquals(otherVerifier, text(login, "SELECT v FROM account WHERE username = 'PLAYER'"));
        }
    }

    /** The other tables of the purge do not exist here: a smaller database must not stop it. */
    @Test
    void purgeCharacterShouldRemoveOnlyRowsOfThatCharacter() throws Exception {
        try (DbPool chars = db()) {
            run(chars, "CREATE TABLE character_queststatus (guid INT, quest INT)");
            run(chars, "CREATE TABLE item_instance (guid INT, owner_guid INT)");
            run(chars, "CREATE TABLE character_pet (id INT, owner INT)");
            run(chars, "CREATE TABLE pet_spell (guid INT, spell INT)");
            run(chars, "INSERT INTO character_queststatus VALUES (5, 166), (6, 166)");
            run(chars, "INSERT INTO item_instance VALUES (50, 5), (60, 6)");
            run(chars, "INSERT INTO character_pet VALUES (500, 5), (600, 6)");
            run(chars, "INSERT INTO pet_spell VALUES (500, 1), (600, 1)");

            TestAccountPersist.purgeCharacter(chars, 5);

            assertEquals(6, onlyRow(chars, "guid", "character_queststatus"));
            assertEquals(60, onlyRow(chars, "guid", "item_instance"));
            assertEquals(600, onlyRow(chars, "id", "character_pet"));
            assertEquals(600, onlyRow(chars, "guid", "pet_spell"));
        }
    }

    /** The logon exchange: a client with this password against the stored verifier and salt. */
    private static boolean loginProof(DbPool login, String password) throws Exception {
        byte[] salt = Bn.beHexToLe(text(login, "SELECT s FROM account WHERE username = 'TESTER'"), 32);
        byte[] verifier = Bn.beHexToLe(text(login, "SELECT v FROM account WHERE username = 'TESTER'"), 32);
        Srp6.Session server = Srp6.serverChallenge(salt, verifier);
        Srp6.Client client = Srp6.clientRespond("TESTER", password, salt, server.bPubLe);
        return Srp6.serverSessionKey(server, client.aPubLe) && Srp6.proofM1(server, "TESTER", client.m1);
    }

    private static DbPool db() {
        return new DbPool("jdbc:h2:mem:tester_" + UUID.randomUUID().toString().replace("-", "")
                + ";MODE=MySQL;DB_CLOSE_DELAY=-1", "sa", "", "test-account");
    }

    private static void accountTable(DbPool login) throws Exception {
        run(login, "CREATE TABLE account (id INT AUTO_INCREMENT PRIMARY KEY, username VARCHAR(32), v TEXT, s TEXT, "
                + "joindate DATETIME, expansion INT, gmlevel INT)");
    }

    private static void run(DbPool db, String sql) throws Exception {
        try (Connection c = db.get(); Statement s = c.createStatement()) {
            s.execute(sql);
        }
    }

    private static int onlyRow(DbPool db, String column, String table) throws Exception {
        assertEquals(1, number(db, "SELECT COUNT(*) FROM " + table));
        return number(db, "SELECT " + column + " FROM " + table);
    }

    private static int number(DbPool db, String sql) throws Exception {
        return Integer.parseInt(text(db, sql));
    }

    private static String text(DbPool db, String sql) throws Exception {
        try (Connection c = db.get(); Statement s = c.createStatement(); ResultSet rs = s.executeQuery(sql)) {
            rs.next();
            return rs.getString(1);
        }
    }
}
