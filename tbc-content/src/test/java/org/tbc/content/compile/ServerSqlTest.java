package org.tbc.content.compile;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.tbc.content.ContentMain;

import java.nio.file.Files;
import java.nio.file.Path;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** TP-DEP-005: the changes of this server to the world database, without the DBC files that {@code compile} needs. */
class ServerSqlTest {
    @TempDir
    Path out;

    @Test
    void sqlCommandShouldWriteEveryServerChangeOfTheContentTree() throws Exception {
        Path content = Path.of("..", "content");
        Path file = out.resolve("server-changes.sql");

        ContentMain.main(new String[] {"sql", "--content", content.toString(), "--out", file.toString()});

        String sql = Files.readString(file);
        long spells = YamlDeltaLoader.loadTree(content).stream()
                .filter(d -> "spell".equals(d.kind()) && !d.server().isEmpty()).count();
        assertEquals(spells, sql.lines().filter(l -> l.startsWith("UPDATE `spell_template`")).count());
        assertTrue(sql.contains("UPDATE `spell_template` SET `DurationIndex`=30 WHERE `Id`=20154;"), "a seal");
        assertTrue(sql.contains("UPDATE `spell_template` SET `DurationIndex`=30 WHERE `Id`=19740;"), "a blessing");
        assertFalse(sql.contains("templateId"), "a class delta has no column in spell_template");
        assertTrue(sql.contains("UPDATE `player_xp_for_level` SET `xp_for_next_level` = 1000;"), "1000 XP per level");
        for (String npc : new String[] {"Grandmaster''s Training Dummy", "Advanced Training Dummy", "Beginner Training Dummy",
                "Dual Specialization Crystal", "Magister Stellaria", "Highlord Boosterian", "Shav Cutiss"}) {
            assertTrue(sql.contains("'" + npc + "'"), npc);
        }
        assertTrue(sql.contains("(300000, 2, 132,") && sql.contains("(713, 300000)"), "the quest and who gives it");
    }
}
