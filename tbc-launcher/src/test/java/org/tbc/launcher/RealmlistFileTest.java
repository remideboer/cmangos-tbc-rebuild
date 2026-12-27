package org.tbc.launcher;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class RealmlistFileTest {
    @TempDir
    Path client;
    private RealmlistFile file;

    @BeforeEach
    void setUp() {
        file = RealmlistFile.besideClient(client.resolve("Wow.exe"));
    }

    @Test
    void sitsBesideTheClientExe() {
        assertEquals(client.resolve("realmlist.wtf").toAbsolutePath().normalize(), file.path());
    }

    @Test
    void noFileReadsAsEmpty() throws Exception {
        assertTrue(file.read().isEmpty());
    }

    @Test
    void readsHostWithTheDefaultAuthPort() throws Exception {
        content("set realmlist 127.0.0.1\r\n\r\n");
        assertEquals(new Realmlist("127.0.0.1", 3724), file.read().orElseThrow());
    }

    @Test
    void readsQuotedHostWithPort() throws Exception {
        content("SET realmList \"wow.example.org:3725\"\r\n");
        assertEquals(new Realmlist("wow.example.org", 3725), file.read().orElseThrow());
    }

    @Test
    void readsTheFirstLineBehindAByteOrderMark() throws Exception {
        content("\uFEFFset realmlist 10.0.0.5");
        assertEquals("10.0.0.5", file.read().orElseThrow().host());
    }

    /** The client runs every SET line in order, so the last one decides. */
    @Test
    void theLastLineDecides() throws Exception {
        content("set realmlist first.example\nset realmlist second.example\n");
        assertEquals("second.example", file.read().orElseThrow().host());
    }

    /** The client only runs lines that begin with SET. */
    @Test
    void aLineTheClientSkipsDoesNotCount() throws Exception {
        content("#set realmlist off.example\n set realmlist indented.example\n");
        assertTrue(file.read().isEmpty());
    }

    @ParameterizedTest
    @ValueSource(strings = {"host:abc", "host:0", "host:70000", ":3724"})
    void aValueNobodyCanConnectToReadsAsEmpty(String value) throws Exception {
        content("set realmlist " + value + "\n");
        assertTrue(file.read().isEmpty());
    }

    @Test
    void writesANewFileWithoutTheDefaultPort() throws Exception {
        file.write(new Realmlist("192.168.1.20", 3724));
        assertEquals("set realmlist 192.168.1.20\r\n", text());
    }

    @Test
    void writesAnotherPortBehindTheHost() throws Exception {
        content("set realmlist 127.0.0.1\r\n\r\n");
        file.write(new Realmlist("localhost", 3725));
        assertEquals("set realmlist localhost:3725\r\n\r\n", text());
        assertEquals(new Realmlist("localhost", 3725), file.read().orElseThrow());
    }

    @Test
    void keepsEveryOtherByte() throws Exception {
        byte[] before = "\uFEFF# caf\u00e9\r\nset realmlist old.example\nset realmname \"X\"\r\nset realmlist last.example"
                .getBytes(StandardCharsets.UTF_8);
        Files.write(file.path(), before);
        file.write(new Realmlist("new.example", 3724));
        assertArrayEquals(
                "\uFEFF# caf\u00e9\r\nset realmlist old.example\nset realmname \"X\"\r\nset realmlist new.example"
                        .getBytes(StandardCharsets.UTF_8),
                Files.readAllBytes(file.path()));
    }

    @Test
    void addsALineOfItsOwnWhenNoneIsThere() throws Exception {
        content("set realmname \"X\"");
        file.write(new Realmlist("new.example", 3724));
        assertEquals("set realmname \"X\"\r\nset realmlist new.example\r\n", text());
    }

    @Test
    void parsesTheFieldsOfTheSettingsTab() {
        assertEquals(new Realmlist("wow.example.org", 3725), Realmlist.parse(" wow.example.org ", " 3725 "));
        assertEquals(new Realmlist("localhost", 3724), Realmlist.parse("localhost", ""));
    }

    @ParameterizedTest
    @ValueSource(strings = {"", "  ", "two words", "a\"b", "host:3724", "http://host", "line\nbreak", "::1"})
    void refusesAHostTheClientCannotUse(String host) {
        assertThrows(IllegalArgumentException.class, () -> Realmlist.parse(host, "3724"));
    }

    @ParameterizedTest
    @ValueSource(strings = {"0", "65536", "-1", "abc", "99999999999"})
    void refusesAPortThatDoesNotExist(String port) {
        assertThrows(IllegalArgumentException.class, () -> Realmlist.parse("localhost", port));
    }

    private void content(String text) throws Exception {
        Files.writeString(file.path(), text);
    }

    private String text() throws Exception {
        return Files.readString(file.path());
    }
}
