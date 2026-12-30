package org.tbc.world.spell;

import org.junit.jupiter.api.Test;
import org.tbc.world.entity.Creature;
import org.tbc.world.gamedata.TestWorldDb;
import org.tbc.world.net.wow8606.UpdateFields;

import java.sql.SQLException;

import static org.junit.jupiter.api.Assertions.assertEquals;

/** TP-SL34-1201 (D-97): levels and factors come from the world database. Rows of the Imp Minion as in TBC-DB 1.11.0. */
class SummonLevelsTest {
    private static final int SUMMON_IMP = 11939;
    private static final int IMP_MINION = 12922;

    @Test
    void loadWhenTrainerOfLevelEightCallsAnImpShouldGiveAnImpOfLevelEight() throws SQLException {
        SummonLevels levels = new SummonLevels();
        try (TestWorldDb db = new TestWorldDb()) {
            db.spells("Id, Effect1, EffectMiscValue1, EffectMiscValueB1", "(11939, 28, 12922, 67)");
            db.run("INSERT INTO creature_template (Entry, MinLevel, MaxLevel, UnitClass, MeleeBaseAttackTime, HealthMultiplier, "
                    + "PowerMultiplier, ArmorMultiplier, DamageMultiplier, DamageVariance) VALUES "
                    + "(12922, 46, 46, 8, 2000, 0.36, 0.33, 0.75, 1.59981, 0.4), (459, 5, 5, 1, 1500, 1, 1, 1, 1, 0.4)");
            db.run("INSERT INTO creature_template_classlevelstats VALUES (8, 8, 143, 143, 319, 5.44965, 5.44965, 16, 172)");
            levels.load(db.read());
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
        try (TestWorldDb db = new TestWorldDb()) {
            db.run("DROP TABLE creature_template");
            db.run("DROP TABLE creature_template_classlevelstats");
            levels.load(db.read());
        }
        Creature imp = new Creature();
        imp.applyTemplate(IMP_MINION, "Imp Minion", 4449, 90, 166, 46);
        levels.apply(imp, new Creature(), new SpellInfo(SUMMON_IMP, SpellEngine.EFFECT_SUMMON, 0, 0, 0, 0, 0, 0f, IMP_MINION), true);
        assertEquals(46, imp.level);
        assertEquals(166, imp.maxHealth());
    }

}
