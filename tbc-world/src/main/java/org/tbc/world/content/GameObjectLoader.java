package org.tbc.world.content;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.ResultSetMetaData;
import java.sql.SQLException;
import java.util.HashMap;
import java.util.Map;

/** Reads the kinds of objects, and the pages of books and signs, from the database. */
final class GameObjectLoader {
    private static final Logger log = LoggerFactory.getLogger(GameObjectLoader.class);
    private static final int CUSTOM_ANIM_ON_USE = 1;
    private final ObjectMgr m;

    private GameObjectLoader(ObjectMgr m) {
        this.m = m;
    }

    /** Same order as ObjectMgr.load. */
    static void load(ObjectMgr m, Connection c) {
        GameObjectLoader l = new GameObjectLoader(m);
        l.loadGameObjects(c);
        l.loadPageTexts(c);
    }
    private void loadGameObjects(Connection c) {
        Map<Integer, Integer> triggers = triggers(c);
        try (PreparedStatement ps = c.prepareStatement("SELECT * FROM gameobject_template");
             ResultSet rs = ps.executeQuery()) {
            boolean twoTexts = has(rs, "ClosingText");
            while (rs.next()) {
                int[] data = new int[24];
                for (int i = 0; i < 24; i++) {
                    data[i] = rs.getInt("data" + i);
                }
                int entry = rs.getInt("entry");
                m.gameObjects.put(entry, new GameObjectTemplate(entry, rs.getInt("type"), rs.getInt("displayId"),
                        rs.getString("name"), rs.getString("IconName"),
                        rs.getString(twoTexts ? "OpeningText" : "castBarCaption"),
                        twoTexts ? rs.getString("ClosingText") : "", data, rs.getFloat("size"),
                        rs.getInt("flags"), rs.getInt("faction"),
                        triggers.getOrDefault(entry, GameObjectTemplate.TRIGGER_FOES),
                        (rs.getInt("ExtraFlags") & CUSTOM_ANIM_ON_USE) != 0));
            }
        } catch (Exception e) {
            log.warn("gameobject_template load skipped: {}", e.getMessage());
        }
    }

    /** Core update s2485 renamed castBarCaption to OpeningText and added ClosingText. */
    private static boolean has(ResultSet rs, String column) throws SQLException {
        ResultSetMetaData columns = rs.getMetaData();
        for (int i = 1; i <= columns.getColumnCount(); i++) {
            if (columns.getColumnName(i).equalsIgnoreCase(column)) {
                return true;
            }
        }
        return false;
    }

    /** Own query, so a table without this column still loads. */
    private static Map<Integer, Integer> triggers(Connection c) {
        Map<Integer, Integer> triggers = new HashMap<>();
        try (PreparedStatement ps = c.prepareStatement(
                "SELECT entry, CustomData1 FROM gameobject_template WHERE type = 6 AND CustomData1 <> 0");
             ResultSet rs = ps.executeQuery()) {
            while (rs.next()) {
                triggers.put(rs.getInt(1), rs.getInt(2));
            }
        } catch (Exception e) {
            log.debug("traps for friends not loaded: {}", e.getMessage());
        }
        return triggers;
    }

    private void loadPageTexts(Connection c) {
        try (PreparedStatement ps = c.prepareStatement("SELECT entry, text, next_page FROM page_text LIMIT 20000");
             ResultSet rs = ps.executeQuery()) {
            while (rs.next()) {
                m.pageTexts.put(rs.getInt(1), new PageText(rs.getInt(1), SqlText.nz(rs.getString(2)), rs.getInt(3)));
            }
        } catch (Exception e) {
            log.debug("page_text load skipped: {}", e.getMessage());
        }
    }
}
