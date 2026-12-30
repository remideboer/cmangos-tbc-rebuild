package org.tbc.world.content;

import org.junit.jupiter.api.Test;
import org.tbc.common.DbPool;

import java.sql.Connection;
import java.sql.Statement;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** gameobject_template and page_text loaded outside ObjectMgr (refactoring plan cycle 4.2). */
class GameObjectLoaderTest {
    @Test
    void loadWhenTablesPresentShouldIndexTemplatesAndPages() throws Exception {
        String url = "jdbc:h2:mem:go_loader_" + UUID.randomUUID().toString().replace("-", "")
                + ";MODE=MySQL;DB_CLOSE_DELAY=-1";
        try (DbPool worldDb = new DbPool(url, "sa", "", "go-loader-test")) {
            try (Connection c = worldDb.get(); Statement st = c.createStatement()) {
                StringBuilder ddl = new StringBuilder("CREATE TABLE gameobject_template (entry INT, type INT, "
                        + "displayId INT, name VARCHAR(64), IconName VARCHAR(64), castBarCaption VARCHAR(64), "
                        + "faction INT, flags INT, ExtraFlags INT, size FLOAT");
                StringBuilder fire = new StringBuilder("INSERT INTO gameobject_template VALUES (2061, 6, 1, "
                        + "'Campfire', '', '', 35, 0, 1, 1");
                StringBuilder row = new StringBuilder("INSERT INTO gameobject_template VALUES (181582, 9, 7510, "
                        + "'Mailbox', '', 'Opening', 0, 0, 0, 1.5");
                StringBuilder soil = new StringBuilder("INSERT INTO gameobject_template VALUES (180921, 3, 49, "
                        + "'Tainted Soil Sample', '', 'Collecting', 0, 0, 0, 1");
                for (int i = 0; i < 24; i++) {
                    ddl.append(", data").append(i).append(" INT");
                    row.append(", ").append(i == 3 ? 42 : 0);
                    soil.append(", ").append(i == 1 ? 17809 : 0);
                    fire.append(", ").append(i == 3 ? 7897 : 0);
                }
                st.execute(ddl.append(", CustomData1 INT)").toString());
                st.execute(row.append(", 0)").toString());
                st.execute(soil.append(", 0)").toString());
                st.execute(fire.append(", 1)").toString());
                st.execute("CREATE TABLE page_text (entry INT, text VARCHAR(255), next_page INT)");
                st.execute("INSERT INTO page_text VALUES (1, 'Page one', 2)");
                st.execute("INSERT INTO page_text VALUES (2, NULL, 0)");
            }
            ObjectMgr m = new ObjectMgr();
            try (Connection c = worldDb.get()) {
                GameObjectLoader.load(m, c);
            }
            GameObjectTemplate mailbox = m.gameObjects.get(181582);
            assertEquals("Mailbox", mailbox.name);
            assertEquals(9, mailbox.type);
            assertEquals(7510, mailbox.displayId);
            assertEquals(1.5f, mailbox.size);
            assertEquals("Opening", mailbox.openingText);
            assertEquals(42, mailbox.data[3]);
            GameObjectTemplate soil = m.gameObjects.get(180921);
            assertEquals(3, soil.type);
            assertEquals(49, soil.displayId);
            assertEquals(1f, soil.size);
            assertEquals(17809, soil.data[1]);
            GameObjectTemplate fire = m.gameObjects.get(2061);
            assertEquals(35, fire.faction);
            assertEquals(GameObjectTemplate.TRIGGER_FRIENDS, fire.trigger);
            assertTrue(fire.animates);
            assertEquals(GameObjectTemplate.TRIGGER_FOES, soil.trigger);
            assertEquals(2, m.pageTexts.get(1).nextPage());
            assertEquals("", m.pageTexts.get(2).text(), "NULL text reads as empty");
        }
    }

    /** Core update s2485 renamed the column. Without the rows no chest, vein or mailbox has a name or can be used. */
    @Test
    void loadWhenTheDatabaseIsNewerShouldReadBothTexts() throws Exception {
        String url = "jdbc:h2:mem:go_loader_new_" + UUID.randomUUID().toString().replace("-", "")
                + ";MODE=MySQL;DB_CLOSE_DELAY=-1";
        try (DbPool worldDb = new DbPool(url, "sa", "", "go-loader-new-test")) {
            try (Connection c = worldDb.get(); Statement st = c.createStatement()) {
                StringBuilder ddl = new StringBuilder("CREATE TABLE gameobject_template (entry INT, type INT, "
                        + "displayId INT, name VARCHAR(64), IconName VARCHAR(64), OpeningText VARCHAR(64), "
                        + "ClosingText VARCHAR(64), faction INT, flags INT, ExtraFlags INT, size FLOAT");
                StringBuilder row = new StringBuilder("INSERT INTO gameobject_template VALUES (1731, 3, 310, "
                        + "'Copper Vein', '', 'Mining', 'Closing', 0, 4, 0, 0.5");
                for (int i = 0; i < 24; i++) {
                    ddl.append(", data").append(i).append(" INT");
                    row.append(", ").append(i == 1 ? 1502 : 0);
                }
                st.execute(ddl.append(", CustomData1 INT)").toString());
                st.execute(row.append(", 0)").toString());
            }
            ObjectMgr m = new ObjectMgr();
            try (Connection c = worldDb.get()) {
                GameObjectLoader.load(m, c);
            }
            GameObjectTemplate vein = m.gameObjects.get(1731);
            assertEquals("Copper Vein", vein.name);
            assertEquals("Mining", vein.openingText);
            assertEquals("Closing", vein.closingText);
            assertEquals(4, vein.flags);
            assertEquals(0.5f, vein.size);
            assertEquals(1502, vein.data[1]);
        }
    }

    @Test
    void loadWhenNoTablesShouldLeaveMapsEmpty() throws Exception {
        String url = "jdbc:h2:mem:go_loader_empty_" + UUID.randomUUID().toString().replace("-", "")
                + ";MODE=MySQL;DB_CLOSE_DELAY=-1";
        try (DbPool worldDb = new DbPool(url, "sa", "", "go-loader-empty-test")) {
            ObjectMgr m = new ObjectMgr();
            try (Connection c = worldDb.get()) {
                GameObjectLoader.load(m, c);
            }
            assertTrue(m.gameObjects.isEmpty());
            assertTrue(m.pageTexts.isEmpty());
        }
    }
}
