package org.tbc.world.persist;

import java.sql.SQLException;

/** The item tables of CMaNGOS, empty, with every column that the server asks for and the defaults of TBC-DB. */
final class CmangosItemTables {
    interface Sql {
        void run(String... sql) throws SQLException;
    }

    private static final String NONE = "class subclass displayid Quality Flags BuyPrice SellPrice InventoryType ItemLevel "
            + "RequiredLevel RequiredSkill RequiredSkillRank requiredspell requiredhonorrank RequiredCityRank "
            + "RequiredReputationFaction RequiredReputationRank maxcount ContainerSlots armor holy_res fire_res nature_res "
            + "frost_res shadow_res arcane_res delay ammo_type bonding PageText LanguageID PageMaterial startquest lockid "
            + "Material sheath RandomProperty RandomSuffix block itemset MaxDurability area Map BagFamily TotemCategory "
            + "socketBonus GemProperties DisenchantID FoodType minMoneyLoot maxMoneyLoot Duration";

    private CmangosItemTables() {
    }

    static void create(Sql db) throws SQLException {
        StringBuilder columns = new StringBuilder("entry INT PRIMARY KEY, name VARCHAR(255), "
                + "description VARCHAR(255) DEFAULT '', BuyCount INT DEFAULT 1, stackable INT DEFAULT 1, "
                + "AllowableClass INT DEFAULT -1, AllowableRace INT DEFAULT -1, RequiredDisenchantSkill INT DEFAULT -1, "
                + "RangedModRange FLOAT DEFAULT 0, ArmorDamageModifier FLOAT DEFAULT 0");
        for (String column : NONE.split(" ")) {
            columns.append(", `").append(column).append("` INT DEFAULT 0");
        }
        for (int i = 1; i <= 10; i++) {
            numbered(columns, i, "INT DEFAULT 0", "stat_type", "stat_value");
        }
        for (int i = 1; i <= 5; i++) {
            numbered(columns, i, "INT DEFAULT 0", "dmg_type", "spellid_", "spelltrigger_", "spellcharges_", "spellcategory_");
            numbered(columns, i, "FLOAT DEFAULT 0", "dmg_min", "dmg_max", "spellppmRate_");
            numbered(columns, i, "INT DEFAULT -1", "spellcooldown_", "spellcategorycooldown_");
        }
        for (int i = 1; i <= 3; i++) {
            numbered(columns, i, "INT DEFAULT 0", "socketColor_", "socketContent_");
        }
        db.run("CREATE TABLE item_template (" + columns + ")",
                "CREATE TABLE item_enchantment_template (entry INT, ench INT, chance FLOAT)",
                "CREATE TABLE page_text (entry INT, text VARCHAR(255), next_page INT)");
    }

    private static void numbered(StringBuilder columns, int i, String type, String... names) {
        for (String name : names) {
            columns.append(", ").append(name).append(i).append(' ').append(type);
        }
    }
}
