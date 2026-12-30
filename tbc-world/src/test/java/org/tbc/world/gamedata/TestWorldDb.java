package org.tbc.world.gamedata;

import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.SQLException;
import java.sql.Statement;
import java.util.UUID;

/** A world database in memory with every table and column that the readers of this package ask for; a test fills in rows. */
public final class TestWorldDb implements AutoCloseable {
    private static final String INT = " BIGINT DEFAULT 0";
    private static final String FLOAT = " FLOAT DEFAULT 0";
    private static final String MASK = " DECIMAL(20) DEFAULT 0";
    private static final String[] OF_A_SPELL = {"SpellIconID", "SchoolMask", "Dispel", "Mechanic", "DmgClass", "Attributes",
            "AttributesEx", "AttributesEx2", "AttributesEx3", "AttributesEx4", "AttributesEx5", "AttributesServerside",
            "CastingTimeIndex", "RangeIndex", "DurationIndex", "RecoveryTime", "StartRecoveryTime", "Category",
            "CategoryRecoveryTime", "InterruptFlags", "PreventionType", "PowerType", "ManaCost", "ManaCostPercentage",
            "ManaPerSecond", "BaseLevel", "SpellLevel", "MaxLevel", "Stances", "StancesNot", "FacingCasterFlags",
            "CasterAuraState", "CasterAuraStateNot", "TargetAuraState", "TargetAuraStateNot", "TargetCreatureType", "AreaId",
            "EquippedItemSubClassMask", "EquippedItemInventoryTypeMask", "ProcFlags", "ProcChance", "ProcCharges",
            "AuraInterruptFlags", "ChannelInterruptFlags", "StackAmount", "MaxAffectedTargets", "SpellFamilyName"};
    private static final String[] OF_AN_EFFECT = {"Effect", "EffectApplyAuraName", "EffectBasePoints", "EffectBaseDice",
            "EffectDieSides", "EffectAmplitude", "EffectMiscValue", "EffectMiscValueB", "EffectTriggerSpell",
            "EffectMechanic", "EffectImplicitTargetA", "EffectImplicitTargetB", "EffectRadiusIndex", "EffectChainTarget"};
    private static final String[] FACTORS = {"EffectRealPointsPerLevel", "EffectPointsPerComboPoint", "EffectMultipleValue",
            "DmgMultiplier", "EffectBonusCoefficient", "EffectBonusCoefficientFromAP"};

    private final Connection db;

    public TestWorldDb() throws SQLException {
        db = DriverManager.getConnection("jdbc:h2:mem:" + UUID.randomUUID() + ";MODE=MySQL");
        run("CREATE TABLE spell_template (" + spellColumns() + ")");
        run("CREATE TABLE spell_chain (spell_id INT, prev_spell INT DEFAULT 0, first_spell INT, `rank` INT DEFAULT 0, "
                + "req_spell INT DEFAULT 0)");
        run("CREATE TABLE spell_affect (entry INT, effectId INT, SpellFamilyMask" + MASK + ")");
        run("CREATE TABLE spell_threat (entry INT, Threat INT, multiplier FLOAT, ap_bonus FLOAT)");
        run("CREATE TABLE spell_learn_spell (entry INT, SpellID INT)");
        run("CREATE TABLE spell_target_position (id INT, target_map INT, target_position_x FLOAT, target_position_y FLOAT, "
                + "target_position_z FLOAT, target_orientation FLOAT)");
        run("CREATE TABLE spell_cone (Id INT, ConeDegrees INT)");
        run("CREATE TABLE spell_script_target (entry INT, type INT, targetEntry INT, inverseEffectMask INT DEFAULT 0)");
        run("CREATE TABLE spell_pet_auras (spell INT, pet INT, aura INT)");
        run("CREATE TABLE spell_proc_event (entry INT, SchoolMask INT DEFAULT 0, SpellFamilyName INT DEFAULT 0, "
                + "SpellFamilyMask0" + MASK + ", SpellFamilyMask1" + MASK + ", SpellFamilyMask2" + MASK + ", procFlags" + INT
                + ", procEx" + INT + ", ppmRate" + FLOAT + ", CustomChance" + FLOAT + ", Cooldown INT DEFAULT 0)");
        run("CREATE TABLE spell_proc_item_enchant (entry INT, ppmRate FLOAT)");
        run("CREATE TABLE spell_area (spell INT, area INT, condition_id INT DEFAULT 0, quest_start INT DEFAULT 0, "
                + "quest_start_active INT DEFAULT 0, quest_end INT DEFAULT 0, racemask INT DEFAULT 0, gender INT DEFAULT 2, "
                + "aura_spell INT DEFAULT 0, autocast INT DEFAULT 0)");
        creatures();
    }

    private void creatures() throws SQLException {
        run("CREATE TABLE creature_template (Entry INT, MinLevel INT, MaxLevel INT, UnitClass INT, Expansion INT DEFAULT 0, "
                + "MeleeBaseAttackTime INT, HealthMultiplier FLOAT DEFAULT 1, PowerMultiplier FLOAT DEFAULT 1, "
                + "ArmorMultiplier FLOAT DEFAULT 1, DamageMultiplier FLOAT DEFAULT 1, DamageVariance FLOAT DEFAULT 1, "
                + "MinRangedDmg" + FLOAT + ", MaxRangedDmg" + FLOAT + ", MechanicImmuneMask" + INT + ", SchoolImmuneMask" + INT
                + ", PetSpellDataId INT DEFAULT 0, CharmedSpellList INT DEFAULT 0, TrainerType INT DEFAULT 0, "
                + "TrainerClass INT DEFAULT 0, TrainerTemplateId INT DEFAULT 0)");
        run("CREATE TABLE creature_template_classlevelstats (Level INT, Class INT, BaseHealthExp0 INT, BaseHealthExp1 INT, "
                + "BaseMana INT, BaseDamageExp0 FLOAT, BaseDamageExp1 FLOAT, BaseMeleeAttackPower INT, BaseArmor INT)");
        run("CREATE TABLE pet_levelstats (creature_entry INT, level INT, hp INT, mana INT, armor INT, str INT, agi INT, "
                + "sta INT, inte INT, spi INT)");
        run("CREATE TABLE petcreateinfo_spell (entry INT, Spell1" + INT + ", Spell2" + INT + ", Spell3" + INT + ", Spell4"
                + INT + ")");
        StringBuilder totem = new StringBuilder("entry INT, setId INT DEFAULT 0");
        for (int i = 1; i <= 10; i++) {
            totem.append(", spell").append(i).append(INT);
        }
        run("CREATE TABLE creature_template_spells (" + totem + ")");
        run("CREATE TABLE creature_spell_list (Id INT, Position INT, SpellId INT)");
        run("CREATE TABLE creature_model_race (modelid INT, racemask INT, modelid_racial INT)");
        run("CREATE TABLE item_template (entry INT, FoodType INT DEFAULT 0, ItemLevel INT DEFAULT 0)");
        run("CREATE TABLE instance_template (map INT, mountAllowed INT DEFAULT 1)");
    }

    private static String spellColumns() {
        StringBuilder out = new StringBuilder("Id INT PRIMARY KEY, SpellName VARCHAR(64), Rank1 VARCHAR(16), "
                + "EquippedItemClass INT DEFAULT -1, SpellFamilyFlags").append(MASK);
        for (String column : OF_A_SPELL) {
            out.append(", ").append(column).append(INT);
        }
        for (int i = 1; i <= 8; i++) {
            out.append(", Reagent").append(i).append(INT).append(", ReagentCount").append(i).append(INT);
        }
        for (int i = 1; i <= SpellTemplate.EFFECTS; i++) {
            for (String column : OF_AN_EFFECT) {
                out.append(", ").append(column).append(i).append(INT);
            }
            for (String column : FACTORS) {
                out.append(", ").append(column).append(i).append(FLOAT);
            }
            out.append(", EffectItemType").append(i).append(MASK);
        }
        return out.toString();
    }

    public void run(String sql) throws SQLException {
        try (Statement st = db.createStatement()) {
            st.execute(sql);
        }
    }

    /** As in {@code spells("Id, ProcChance", "(1, 5)", "(2, 10)")}. */
    public void spells(String columns, String... rows) throws SQLException {
        run("INSERT INTO spell_template (" + columns + ") VALUES " + String.join(", ", rows));
    }

    public GameData read() {
        return GameData.read(db);
    }

    /** For a reader that asks for its own tables. */
    public Connection connection() {
        return db;
    }

    @Override
    public void close() throws SQLException {
        db.close();
    }
}
