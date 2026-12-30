package org.tbc.world.spell;

import org.junit.jupiter.api.Test;
import org.tbc.world.entity.Creature;
import org.tbc.world.net.wow8606.UpdateFields;

import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.SQLException;
import java.sql.Statement;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;

/** TP-SL34-1201 (D-97): levels and factors come from the world database. Rows of the Imp Minion as in TBC-DB 1.11.0. */
class SummonLevelsTest {
    private static final int SUMMON_IMP = 11939;
    private static final int IMP_MINION = 12922;

    @Test
    void loadWhenTrainerOfLevelEightCallsAnImpShouldGiveAnImpOfLevelEight() throws SQLException {
        SummonLevels levels = new SummonLevels();
        try (Connection c = DriverManager.getConnection("jdbc:h2:mem:" + UUID.randomUUID() + ";MODE=MySQL")) {
            tables(c);
            levels.load(c);
        }
        Creature imp = new Creature();
        imp.applyTemplate(IMP_MINION, "Imp Minion", 4449, 90, 166, 46);
        Creature trainer = new Creature();
        trainer.level = 8;
        levels.apply(imp, trainer, new SpellInfo(SUMMON_IMP, SpellEngine.EFFECT_SUMMON, 0, 0, 0, 0, 0, 0f, IMP_MINION), true);
        assertEquals(8, imp.getInt(UpdateFields.UNIT_FIELD_LEVEL));
        assertEquals(51, imp.maxHealth());
        assertEquals(105, imp.getInt(UpdateFields.UNIT_FIELD_MAXPOWER1));
        assertEquals(129, imp.getInt(UpdateFields.UNIT_FIELD_RESISTANCES));
    }

    @Test
    void loadWhenDatabaseLacksTheTablesShouldKeepTheTemplate() throws SQLException {
        SummonLevels levels = new SummonLevels();
        try (Connection c = DriverManager.getConnection("jdbc:h2:mem:" + UUID.randomUUID() + ";MODE=MySQL")) {
            levels.load(c);
        }
        Creature imp = new Creature();
        imp.applyTemplate(IMP_MINION, "Imp Minion", 4449, 90, 166, 46);
        levels.apply(imp, new Creature(), new SpellInfo(SUMMON_IMP, SpellEngine.EFFECT_SUMMON, 0, 0, 0, 0, 0, 0f, IMP_MINION), true);
        assertEquals(46, imp.level);
        assertEquals(166, imp.maxHealth());
    }

    static void tables(Connection c) throws SQLException {
        try (Statement st = c.createStatement()) {
            StringBuilder effects = new StringBuilder("CREATE TABLE spell_template (Id INT");
            for (int i = 1; i <= 3; i++) {
                effects.append(", Effect").append(i).append(" INT DEFAULT 0, EffectMiscValue").append(i)
                        .append(" INT DEFAULT 0, EffectMiscValueB").append(i).append(" INT DEFAULT 0, EffectMultipleValue")
                        .append(i).append(" FLOAT DEFAULT 0");
            }
            st.execute(effects + ")");
            st.execute("CREATE TABLE creature_template (Entry INT, MinLevel INT, MaxLevel INT, UnitClass INT, Expansion INT, "
                    + "MeleeBaseAttackTime INT, HealthMultiplier FLOAT, PowerMultiplier FLOAT, ArmorMultiplier FLOAT, "
                    + "DamageMultiplier FLOAT, DamageVariance FLOAT)");
            st.execute("CREATE TABLE creature_template_classlevelstats (Level INT, Class INT, BaseHealthExp0 INT, "
                    + "BaseHealthExp1 INT, BaseMana INT, BaseDamageExp0 FLOAT, BaseDamageExp1 FLOAT, "
                    + "BaseMeleeAttackPower INT, BaseArmor INT)");
            st.execute("INSERT INTO spell_template (Id, Effect1, EffectMiscValue1, EffectMiscValueB1) VALUES (11939, 28, 12922, 67)");
            st.execute("INSERT INTO creature_template VALUES (12922, 46, 46, 8, 0, 2000, 0.36, 0.33, 0.75, 1.59981, 0.4)");
            st.execute("INSERT INTO creature_template VALUES (459, 5, 5, 1, 0, 1500, 1, 1, 1, 1, 0.4)");
            st.execute("INSERT INTO creature_template_classlevelstats VALUES (8, 8, 143, 143, 319, 5.44965, 5.44965, 16, 172)");
        }
    }
}
