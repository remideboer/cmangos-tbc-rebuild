package org.tbc;

import org.tbc.common.DbPool;

import java.sql.Connection;
import java.sql.SQLException;
import java.sql.Statement;
import java.util.List;

/** The tables of the character database that a save writes, with the keys of mangos-tbc/sql/base/characters.sql. */
public final class CharacterDb {
    private static final List<String> TABLES = List.of(
            "CREATE TABLE characters (guid INT PRIMARY KEY, account INT, name VARCHAR(12), race INT, class INT, "
                    + "gender INT, level INT, xp INT, money INT, playerBytes INT, playerBytes2 INT, playerFlags INT, "
                    + "position_x FLOAT, position_y FLOAT, position_z FLOAT, map INT, dungeon_difficulty INT, "
                    + "orientation FLOAT, online INT, cinematic INT, totaltime INT, leveltime INT, "
                    + "logout_time BIGINT, is_logout_resting INT, rest_bonus FLOAT, zone INT, at_login INT, "
                    + "health INT, power1 INT, power2 INT, power3 INT, power4 INT, power5 INT, "
                    + "watchedFaction BIGINT, ammoId INT, actionBars INT, deleteDate BIGINT, "
                    + "resettalents_cost INT DEFAULT 0, resettalents_time BIGINT DEFAULT 0, stable_slots INT DEFAULT 0, totalHonorPoints INT DEFAULT 0, "
                    + "exploredZones TEXT, taximask TEXT)",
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
            "CREATE TABLE item_text (id INT PRIMARY KEY, text TEXT)",
            "CREATE TABLE character_action (guid INT, button INT, action INT, type INT, PRIMARY KEY (guid, button))",
            "CREATE TABLE character_aura (guid INT, caster_guid DECIMAL(20), item_guid INT, spell INT, stackcount INT, "
                    + "remaincharges INT, basepoints0 INT, basepoints1 INT, basepoints2 INT, periodictime0 INT, "
                    + "periodictime1 INT, periodictime2 INT, maxduration INT, remaintime INT, effIndexMask INT, "
                    + "PRIMARY KEY (guid, caster_guid, item_guid, spell))",
            "CREATE TABLE character_spell (guid INT, spell INT, active INT, disabled INT, PRIMARY KEY (guid, spell))",
            "CREATE TABLE character_skills (guid INT, skill INT, `value` INT, `max` INT, PRIMARY KEY (guid, skill))",
            "CREATE TABLE character_spell_cooldown (guid INT, SpellId INT, SpellExpireTime BIGINT, Category INT, "
                    + "CategoryExpireTime BIGINT, ItemId INT, PRIMARY KEY (guid, SpellId))",
            "CREATE TABLE character_queststatus (guid INT, quest INT, status INT, rewarded INT, explored INT, "
                    + "timer BIGINT, mobcount1 INT, mobcount2 INT, mobcount3 INT, mobcount4 INT, itemcount1 INT, "
                    + "itemcount2 INT, itemcount3 INT, itemcount4 INT, PRIMARY KEY (guid, quest))",
            "CREATE TABLE character_reputation (guid INT, faction INT, standing INT, flags INT, "
                    + "PRIMARY KEY (guid, faction))",
            "CREATE TABLE character_homebind (guid INT PRIMARY KEY, map INT, zone INT, position_x FLOAT, "
                    + "position_y FLOAT, position_z FLOAT)",
            "CREATE TABLE character_pet (id INT PRIMARY KEY, entry INT, owner INT, modelid INT, CreatedBySpell INT, "
                    + "PetType INT, level INT, exp INT, Reactstate INT, loyaltypoints INT, loyalty INT, "
                    + "xpForNextLoyalty INT, trainpoint INT, name VARCHAR(100), renamed INT, slot INT, curhealth INT, "
                    + "curmana INT, curhappiness INT, savetime BIGINT, resettalents_cost INT, resettalents_time BIGINT, "
                    + "abdata TEXT, teachspelldata TEXT)",
            "CREATE TABLE pet_spell (guid INT, spell INT, active INT, PRIMARY KEY (guid, spell))");

    private CharacterDb() {}

    public static void create(DbPool chars) throws SQLException {
        try (Connection c = chars.get(); Statement st = c.createStatement()) {
            for (String sql : TABLES) {
                st.execute(sql);
            }
        }
    }
}
