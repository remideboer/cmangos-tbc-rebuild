package org.tbc.world.gamedata;

import org.junit.jupiter.api.Test;
import org.tbc.common.DbPool;

import java.sql.SQLException;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** Rows of the world database arrive with the value that the game works with, whatever the type of the column. */
class GameDataTest {
    private static final int SEAL_OF_THE_CRUSADER = 21082;

    @Test
    void readWhenAFlagUsesTheHighestBitShouldKeepThatSpellAndTheNext() throws SQLException {
        try (TestWorldDb db = new TestWorldDb()) {
            db.spells("Id, AttributesEx2", "(128, 2147483648)", "(21082, 0)");
            SpellTemplates spells = db.read().spells();
            assertEquals(2, spells.size());
            assertEquals(Integer.MIN_VALUE, spells.find(128).attributes().ex2());
            assertEquals(0, spells.find(SEAL_OF_THE_CRUSADER).attributes().ex2());
            assertNull(spells.find(1));
        }
    }

    @Test
    void readWhenAFamilyFlagUsesBitSixtyFourShouldKeepIt() throws SQLException {
        try (TestWorldDb db = new TestWorldDb()) {
            db.spells("Id, SpellFamilyName, SpellFamilyFlags", "(1, 4, 9223372036854775808)", "(2, 4, NULL)");
            SpellTemplates spells = db.read().spells();
            assertEquals(new SpellTemplate.Family(4, Long.MIN_VALUE), spells.find(1).family());
            assertEquals(0L, spells.find(2).family().flags());
        }
    }

    @Test
    void readWhenASpellHasGapsShouldKeepEveryEffectInItsPlaceAndOnlyRealReagents() throws SQLException {
        try (TestWorldDb db = new TestWorldDb()) {
            db.spells("Id, Effect1, Effect3, EffectApplyAuraName3, EffectBasePoints3, EffectBaseDice3, Reagent2, ReagentCount2",
                    "(1, 2, 6, 107, 9, 1, 4470, 3)");
            SpellTemplate spell = db.read().spells().find(1);
            assertArrayEquals(new int[] {2, 0, 6}, spell.each(SpellEffect::kind));
            assertEquals(10, spell.effect(2).amount());
            assertTrue(spell.hasEffect(6));
            assertFalse(spell.hasEffect(3));
            assertTrue(spell.hasAura(107));
            assertEquals(List.of(new SpellTemplate.Reagent(4470, 3)), spell.cost().reagents());
        }
    }

    /** Level 10 of a creature with its own factors: damage is base by variance, and 14 attack power is 1 damage a second. */
    @Test
    void readWhenASpellCallsACreatureShouldWorkOutItsLevels() throws SQLException {
        try (TestWorldDb db = new TestWorldDb()) {
            db.spells("Id, Effect2, EffectMiscValue2", "(1, 28, 500)");
            db.run("INSERT INTO creature_template (Entry, MinLevel, MaxLevel, UnitClass, Expansion, MeleeBaseAttackTime, "
                    + "HealthMultiplier, DamageMultiplier, DamageVariance) VALUES (500, 10, 11, 1, 1, 2000, 3, 2, 0.5), "
                    + "(501, 10, 11, 1, 0, 2000, 1, 1, 1)");
            db.run("INSERT INTO creature_template_classlevelstats VALUES (9, 1, 1, 1, 1, 1, 1, 1, 1), "
                    + "(10, 1, 100, 200, 50, 4, 8, 28, 70), (11, 1, 110, 220, 55, 5, 10, 28, 80)");
            db.run("INSERT INTO pet_levelstats VALUES (501, 10, 300, 40, 90, 1, 2, 3, 4, 5)");
            CreatureTables creatures = db.read().creatures();
            assertEquals(List.of(new CreatureTables.PetLevel(500, 10, 2000, 600, 50, 70, 16f, List.of()),
                    new CreatureTables.PetLevel(500, 11, 2000, 660, 55, 80, 18f, List.of())), creatures.guardianLevels());
            assertEquals(List.of(new CreatureTables.PetLevel(501, 10, 0, 300, 40, 90, 8f, List.of(1, 2, 3, 4, 5))),
                    creatures.petLevels());
            assertEquals(2, creatures.kinds().size());
            assertEquals(3, creatures.classLevels().size());
        }
    }

    @Test
    void readWhenCreaturesKnowSpellsShouldSkipEmptyPlacesAndOtherSets() throws SQLException {
        try (TestWorldDb db = new TestWorldDb()) {
            db.run("INSERT INTO petcreateinfo_spell VALUES (417, 0, 19505, 0, 19736)");
            db.run("INSERT INTO creature_template_spells (entry, setId, spell10) VALUES (2523, 0, 3606), (2523, 1, 99)");
            db.run("INSERT INTO creature_template (Entry, CharmedSpellList) VALUES (30, 7), (31, 0)");
            db.run("INSERT INTO creature_spell_list VALUES (7, 1, 201), (7, 0, 200), (8, 0, 300)");
            CreatureTables creatures = db.read().creatures();
            assertEquals(List.of(new CreatureTables.Knows(417, 19505), new CreatureTables.Knows(417, 19736)),
                    creatures.petSpells());
            assertEquals(List.of(new CreatureTables.Knows(2523, 3606)), creatures.totemSpells());
            assertEquals(List.of(new CreatureTables.Knows(30, 200), new CreatureTables.Knows(30, 201)),
                    creatures.charmedSpells());
        }
    }

    @Test
    void readWhenRowsSayNothingShouldLeaveThemOut() throws SQLException {
        try (TestWorldDb db = new TestWorldDb()) {
            db.run("INSERT INTO creature_model_race VALUES (892, 8, 2281), (892, 32, 0)");
            db.run("INSERT INTO item_template VALUES (4541, 4, 5), (25, 0, 2)");
            db.run("INSERT INTO instance_template VALUES (36, 0), (309, 1)");
            CreatureTables creatures = db.read().creatures();
            assertEquals(List.of(new CreatureTables.RacialModel(892, 8, 2281)), creatures.racialModels());
            assertEquals(List.of(new CreatureTables.Food(4541, 4, 5)), creatures.food());
            assertEquals(List.of(36), creatures.mapsOnFoot());
        }
    }

    @Test
    void readWhenTheSmallTablesHaveRowsShouldKeepEachOfThem() throws SQLException {
        try (TestWorldDb db = new TestWorldDb()) {
            db.run("INSERT INTO spell_chain VALUES (143, 133, 132, 2, 7)");
            db.run("INSERT INTO spell_affect VALUES (12303, 1, 18446744073709551615)");
            db.run("INSERT INTO spell_threat VALUES (78, 20, 1.5, 0.25)");
            db.run("INSERT INTO spell_learn_spell VALUES (17002, 24867)");
            db.run("INSERT INTO spell_target_position VALUES (3561, 0, -9003.5, 870, 30, 1.5)");
            db.run("INSERT INTO spell_cone VALUES (120, 90)");
            db.run("INSERT INTO spell_script_target VALUES (8283, 1, 1200, 4)");
            db.run("INSERT INTO spell_pet_auras VALUES (19028, 416, 25228)");
            db.run("INSERT INTO spell_proc_event (entry, SpellFamilyMask1, procFlags, procEx, ppmRate, Cooldown) "
                    + "VALUES (12319, 5, 4294967295, 2, 1.5, 6)");
            db.run("INSERT INTO spell_proc_item_enchant VALUES (803, 6)");
            db.run("INSERT INTO spell_area (spell, area, quest_start, quest_start_active, autocast) VALUES (40214, 3759, 11013, 1, 1)");
            db.run("CREATE TABLE spell_group (Id INT, Rule INT)");
            db.run("CREATE TABLE spell_group_spell (Id INT, SpellId INT)");
            db.run("INSERT INTO spell_group VALUES (1, 2)");
            db.run("INSERT INTO spell_group_spell VALUES (1, 17538), (9, 5)");
            SpellTables tables = db.read().tables();
            assertEquals(List.of(new SpellTables.Rank(143, 133, 132, 2, 7)), tables.ranks());
            assertEquals(List.of(new SpellTables.Affected(12303, 1, -1L)), tables.affected());
            assertEquals(List.of(new SpellTables.Threat(78, 20, 1.5f, 0.25f)), tables.threats());
            assertEquals(List.of(new SpellTables.Taught(17002, 24867)), tables.taught());
            assertEquals(List.of(new SpellTables.Place(3561, 0, -9003.5f, 870f, 30f, 1.5f)), tables.places());
            assertEquals(List.of(new SpellTables.Cone(120, 90)), tables.cones());
            assertEquals(List.of(new SpellTables.Named(8283, 1, 1200, 4)), tables.named());
            assertEquals(List.of(new SpellTables.PetAura(19028, 416, 25228)), tables.petAuras());
            assertEquals(List.of(new SpellTables.ProcEvent(12319, 0, 0, List.of(0L, 5L, 0L), -1, 2, 1.5f, 0f, 6)),
                    tables.procEvents());
            assertEquals(List.of(new SpellTables.EnchantProc(803, 6f)), tables.enchantProcs());
            assertEquals(List.of(new SpellTables.AreaAura(40214, 3759, 0, 11013, true, 0, 0, 2, 0, true)), tables.areaAuras());
            assertEquals(List.of(new SpellTables.Grouped(1, 2, 17538)), tables.groups());
        }
    }

    @Test
    void readWhenTheDatabaseIsEmptyShouldGiveNoSpells() throws SQLException {
        try (DbPool world = new DbPool("jdbc:h2:mem:nothing;MODE=MySQL", "sa", "", "nothing")) {
            GameData data = GameData.read(world);
            assertEquals(0, data.spells().size());
            assertTrue(data.tables().groups().isEmpty());
        }
        assertSame(GameData.NONE, GameData.read((DbPool) null));
    }
}
