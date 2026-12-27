package org.tbc;

import org.tbc.common.DbPool;

import java.sql.Connection;
import java.sql.SQLException;
import java.sql.Statement;
import java.util.List;

/** The tables of the character database that a save needs, with the keys of mangos-tbc/sql/base/characters.sql. */
final class CharacterDb {
    private static final List<String> TABLES = List.of(
            "CREATE TABLE characters (guid INT PRIMARY KEY, account INT, name VARCHAR(12), race INT, class INT, "
                    + "gender INT, level INT, xp INT, money INT, playerBytes INT, playerBytes2 INT, playerFlags INT, "
                    + "position_x FLOAT, position_y FLOAT, position_z FLOAT, map INT, dungeon_difficulty INT, "
                    + "orientation FLOAT, online INT, cinematic INT, totaltime INT, leveltime INT, "
                    + "logout_time BIGINT, is_logout_resting INT, rest_bonus FLOAT, zone INT, at_login INT, "
                    + "health INT, power1 INT, power2 INT, power3 INT, power4 INT, power5 INT, "
                    + "watchedFaction BIGINT, ammoId INT, actionBars INT, deleteDate BIGINT, "
                    + "resettalents_cost INT DEFAULT 0, resettalents_time BIGINT DEFAULT 0, stable_slots INT DEFAULT 0)",
            "CREATE TABLE item_instance (guid INT PRIMARY KEY, owner_guid INT, itemEntry INT, creatorGuid INT, "
                    + "giftCreatorGuid INT, count INT, duration INT, charges TEXT, flags INT, enchantments TEXT, "
                    + "randomPropertyId INT, durability INT, itemTextId INT)",
            "CREATE TABLE character_inventory (guid INT, bag INT, slot INT, item INT PRIMARY KEY, item_template INT)",
            "CREATE TABLE mail (id INT PRIMARY KEY, messageType INT, stationery INT, mailTemplateId INT, sender INT, "
                    + "receiver INT, subject TEXT, itemTextId INT, has_items INT, expire_time BIGINT, "
                    + "deliver_time BIGINT, money INT, cod INT, checked INT)",
            "CREATE TABLE mail_items (mail_id INT, item_guid INT, item_template INT, receiver INT, "
                    + "PRIMARY KEY (mail_id, item_guid))",
            "CREATE TABLE auction (id INT PRIMARY KEY, houseid INT, itemguid INT, item_template INT, item_count INT, "
                    + "item_randompropertyid INT, itemowner INT, buyoutprice INT, time BIGINT, buyguid INT, "
                    + "lastbid INT, startbid INT, deposit INT)",
            "CREATE TABLE item_text (id INT PRIMARY KEY, text TEXT)");

    private CharacterDb() {}

    static void create(DbPool chars) throws SQLException {
        try (Connection c = chars.get(); Statement st = c.createStatement()) {
            for (String sql : TABLES) {
                st.execute(sql);
            }
        }
    }
}
