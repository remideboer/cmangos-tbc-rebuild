package org.tbc.world.spell;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.tbc.world.entity.Player;

import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.SQLException;
import java.sql.Statement;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** TP-SL34-205: which spells a talent covers, as the database has it. */
class SpellModsLoadTest {
    private static final int FLAT = SpellModifiers.SPELLMOD_FLAT;
    private static final int MAGE = 3;
    private static final int WARRIOR = 4;
    private static final int FIREBALL = 133;
    private static final int FROSTBOLT = 116;
    private static final int HEROIC_STRIKE = 78;
    private static final int IGNORES = 0x20000000;

    private final SpellRules rules = new SpellRules();
    private final Player player = new Player();
    private Connection db;

    @BeforeEach
    void tables() throws SQLException {
        db = DriverManager.getConnection("jdbc:h2:mem:mods;DATABASE_TO_UPPER=FALSE;CASE_INSENSITIVE_IDENTIFIERS=TRUE");
        run("CREATE TABLE spell_affect (entry INT, effectId INT, SpellFamilyMask DECIMAL(20))");
        run("CREATE TABLE spell_template (Id INT, SpellName VARCHAR(64), Rank1 VARCHAR(16), SpellFamilyName INT, "
                + "ProcCharges INT DEFAULT 0, EffectApplyAuraName1 INT DEFAULT 0, EffectApplyAuraName2 INT DEFAULT 0, "
                + "EffectApplyAuraName3 INT DEFAULT 0, EffectItemType1 BIGINT DEFAULT 0, "
                + "EffectItemType2 BIGINT DEFAULT 0, EffectItemType3 BIGINT DEFAULT 0)");
        rules.put(FIREBALL, new SpellRules.Row(MAGE, 1, 0, 1f, 0f, 1, 0));
        rules.put(FROSTBOLT, new SpellRules.Row(MAGE, 32, 0, 1f, 0f, 1, 0));
        rules.put(HEROIC_STRIKE, new SpellRules.Row(WARRIOR, 1, 0, 1f, 0f, 1, 0));
    }

    @AfterEach
    void close() throws SQLException {
        db.close();
    }

    @Test
    void everyRankCoversWhatTheFirstOneDoes() throws SQLException {
        talent(11069, "Improved Fireball", 1, 0, 0);
        talent(12341, "Improved Fireball", 5, 0, 0);
        run("INSERT INTO spell_affect VALUES (11069, 0, 1)");
        rules.mods.load(db);
        add(12341, 0);
        assertEquals(3_000, castMs(FIREBALL));
        assertEquals(3_500, castMs(FROSTBOLT));
        assertEquals(3_500, castMs(HEROIC_STRIKE), "same flag, another class");
    }

    @Test
    void eachEffectHasItsOwnSpells() throws SQLException {
        talent(500, "Two Things", 1, 1, 32);
        rules.mods.load(db);
        add(500, 1);
        assertEquals(3_500, castMs(FIREBALL));
        assertEquals(3_000, castMs(FROSTBOLT));
    }

    @Test
    void aTalentWithoutSpellsInTheDatabaseChangesNone() throws SQLException {
        talent(500, "Nothing", 1, 0, 0);
        rules.mods.load(db);
        add(500, 0);
        assertEquals(3_500, castMs(FIREBALL));
    }

    @Test
    void aSpellThatIgnoresItsCasterStaysAsItIs() throws SQLException {
        talent(500, "Quick", 1, 1, 0);
        rules.mods.load(db);
        rules.traits.put(FIREBALL, new SpellTraits.Trait(SpellTraits.MAGIC, 0, 0, IGNORES));
        add(500, 0);
        assertEquals(3_500, castMs(FIREBALL));
    }

    @Test
    void tenSecondsStayTenSecondsUnderPresenceOfMind() {
        player.spellMods().add(new SpellModifiers.SpellModifier(SpellModifiers.SPELLMOD_CASTING_TIME,
                SpellModifiers.SPELLMOD_PCT, -100, 12043, SpellModifiers.AFFECT_ALL), true);
        assertEquals(0, castMs(FIREBALL));
        assertEquals(10_000, SpellMods.apply(player, FIREBALL, SpellModifiers.SPELLMOD_CASTING_TIME, 10_000));
    }

    @Test
    void withoutTheTablesNothingBreaks() throws SQLException {
        run("DROP TABLE spell_affect");
        run("DROP TABLE spell_template");
        rules.mods.load(db);
        rules.passives.load(db);
        assertFalse(rules.mods.knows(500));
    }

    @Test
    void aBuffForOneCastIsKnownWithItsCharges() throws SQLException {
        run("INSERT INTO spell_template (Id, SpellName, Rank1, SpellFamilyName, ProcCharges, EffectApplyAuraName1, "
                + "EffectItemType1) VALUES (12536, 'Clearcasting', '', 3, 1, 108, 1)");
        rules.mods.load(db);
        assertTrue(rules.mods.knows(12536));
        assertTrue(rules.mods.used(player, FIREBALL).isEmpty());
    }

    private int castMs(int spell) {
        return SpellMods.apply(player, spell, SpellModifiers.SPELLMOD_CASTING_TIME, 3_500);
    }

    /** Puts on effect {@code index} of a talent, half a second off. */
    private void add(int talent, int index) {
        rules.mods.prepare(player, new SpellEngine.SpellInfo(talent, 6, FLAT, 0, 0, -500, -500, 0f), index);
        player.spellMods().add(new SpellModifiers.SpellModifier(SpellModifiers.SPELLMOD_CASTING_TIME, FLAT, -500, talent,
                SpellModifiers.AFFECT_ALL), true);
    }

    private void talent(int id, String name, int rank, long first, long second) throws SQLException {
        rules.put(id, new SpellRules.Row(MAGE, 0, 0, 1f, 0f, 1, 0));
        run("INSERT INTO spell_template (Id, SpellName, Rank1, SpellFamilyName, EffectApplyAuraName1, "
                + "EffectApplyAuraName2, EffectItemType1, EffectItemType2) VALUES (" + id + ", '" + name + "', 'Rank " + rank
                + "', 3, 107, 107, " + first + ", " + second + ")");
    }

    private void run(String sql) throws SQLException {
        try (Statement st = db.createStatement()) {
            st.execute(sql);
        }
    }
}
