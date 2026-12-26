package org.tbc.world.spell;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.SQLException;
import java.sql.Statement;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;

/** TP-SL34-201: every rank of a talent answers the same blows as the first one. */
class ProcRulesTest {
    private static final int SWINGS = 20;
    private static final int LANDED_BY_A_BUFF = 65536;

    private final ProcRules rules = new ProcRules();
    private Connection db;

    @BeforeEach
    void tables() throws SQLException {
        db = DriverManager.getConnection("jdbc:h2:mem:procs;DATABASE_TO_UPPER=FALSE;CASE_INSENSITIVE_IDENTIFIERS=TRUE");
        run("CREATE TABLE spell_proc_event (entry INT, SchoolMask INT DEFAULT 0, SpellFamilyName INT DEFAULT 0, "
                + "SpellFamilyMask0 BIGINT DEFAULT 0, SpellFamilyMask1 BIGINT DEFAULT 0, SpellFamilyMask2 BIGINT DEFAULT 0, "
                + "procFlags INT DEFAULT 0, procEx INT, ppmRate FLOAT DEFAULT 0, CustomChance FLOAT DEFAULT 0, "
                + "Cooldown INT DEFAULT 0)");
        StringBuilder effects = new StringBuilder();
        for (int i = 1; i <= 3; i++) {
            effects.append(", EffectApplyAuraName").append(i).append(" INT DEFAULT 0, EffectTriggerSpell").append(i)
                    .append(" INT DEFAULT 0, EffectBasePoints").append(i).append(" INT DEFAULT 0, EffectBaseDice")
                    .append(i).append(" INT DEFAULT 0, EffectItemType").append(i).append(" INT DEFAULT 0");
        }
        run("CREATE TABLE spell_template (Id INT, SpellName VARCHAR(64), Rank1 VARCHAR(16), SpellFamilyName INT, "
                + "ProcFlags INT, ProcChance INT, ProcCharges INT DEFAULT 0, DmgClass INT DEFAULT 0, "
                + "Attributes INT DEFAULT 64, AttributesEx2 INT DEFAULT 0, AttributesEx3 INT DEFAULT 0, "
                + "EquippedItemClass INT DEFAULT -1, EquippedItemSubClassMask INT DEFAULT 0" + effects + ")");
    }

    @AfterEach
    void close() throws SQLException {
        db.close();
    }

    @Test
    void theHighestRankOfFlurryWaitsForACriticalHitToo() throws SQLException {
        talent(12319, "Flurry", 1, 100, 12966);
        talent(12974, "Flurry", 5, 100, 12970);
        event(12319, ProcRules.CRIT);
        rules.load(db, new SpellRules().mods);
        assertEquals(ProcRules.CRIT, rules.of(12974).event().ex());
    }

    @Test
    void theSpeedOfFlurryLosesItsChargesAlikeInEveryRank() throws SQLException {
        talent(12974, "Flurry", 5, 100, 12970);
        talent(12319, "Flurry", 1, 100, 12966);
        for (int rank : new int[] {1, 5}) {
            run("INSERT INTO spell_template (Id, SpellName, Rank1, SpellFamilyName, ProcFlags, ProcChance, ProcCharges) "
                    + "VALUES (" + (12965 + rank) + ", 'Flurry', 'Rank " + rank + "', 4, 4, 100, 3)");
        }
        event(12966, LANDED_BY_A_BUFF);
        rules.load(db, new SpellRules().mods);
        assertEquals(LANDED_BY_A_BUFF, rules.spent(12970).event().ex());
        assertEquals(3, rules.spent(12970).charges());
    }

    @Test
    void anotherClassWithATalentOfTheSameNameKeepsItsOwnChance() throws SQLException {
        talent(12284, "Mace Specialization", 1, 100, 5530);
        talent(12704, "Mace Specialization", 5, 100, 5530);
        talent(13709, "Mace Specialization", 1, 1, 5530);
        talent(13800, "Mace Specialization", 2, 2, 5530);
        event(12284, ProcRules.CRIT);
        rules.load(db, new SpellRules().mods);
        assertEquals(ProcRules.CRIT, rules.of(12704).event().ex());
        assertEquals(ProcRules.Event.NONE, rules.of(13800).event());
        assertEquals(2, rules.of(13800).chance());
    }

    /** TP-SL34-380: no proc casts these, the player does. */
    @Test
    void whatThePlayerRaisesForOneSpellOrBlowIsCountedToo() throws SQLException {
        int[] counted = {23920, AuraEngine.SPELL_AURA_REFLECT_SPELLS, 6346, AuraEngine.SPELL_AURA_MECHANIC_IMMUNITY,
                2565, AuraEngine.SPELL_AURA_MOD_BLOCK_PERCENT, 588, AuraEngine.SPELL_AURA_MOD_RESISTANCE,
                17364, AuraEngine.SPELL_AURA_MOD_DAMAGE_PERCENT_TAKEN};
        for (int i = 0; i < counted.length; i += 2) {
            charged(counted[i], counted[i + 1]);
        }
        int stealth = 1784;
        charged(stealth, AuraEngine.SPELL_AURA_MOD_SHAPESHIFT);
        rules.load(db, new SpellRules().mods);
        for (int i = 0; i < counted.length; i += 2) {
            assertEquals(1, rules.spent(counted[i]).charges(), "spell " + counted[i]);
        }
        assertNull(rules.spent(stealth), "it ends in its own way");
    }

    private void charged(int id, int aura) throws SQLException {
        run("INSERT INTO spell_template (Id, SpellName, Rank1, SpellFamilyName, ProcFlags, ProcChance, ProcCharges, "
                + "EffectApplyAuraName1) VALUES (" + id + ", 'Spell " + id + "', '', 4, 139936, 100, 1, " + aura + ")");
    }

    @Test
    void anItemWithoutRanksStandsAlone() throws SQLException {
        run("INSERT INTO spell_template (Id, SpellName, Rank1, SpellFamilyName, ProcFlags, ProcChance, "
                + "EffectApplyAuraName1, EffectTriggerSpell1) VALUES (15600, 'Hand of Justice', '', 0, 20, 100, 42, 15601)");
        rules.load(db, new SpellRules().mods);
        assertEquals(0, rules.of(15600).rank());
        assertEquals(ProcRules.Event.NONE, rules.of(15600).event());
    }

    private void talent(int id, String name, int rank, int chance, int casts) throws SQLException {
        run("INSERT INTO spell_template (Id, SpellName, Rank1, SpellFamilyName, ProcFlags, ProcChance, "
                + "EffectApplyAuraName1, EffectTriggerSpell1) VALUES (" + id + ", '" + name + "', 'Rank " + rank + "', 0, "
                + SWINGS + ", " + chance + ", 42, " + casts + ")");
    }

    private void event(int entry, int ex) throws SQLException {
        run("INSERT INTO spell_proc_event (entry, procEx) VALUES (" + entry + ", " + ex + ")");
    }

    private void run(String sql) throws SQLException {
        try (Statement st = db.createStatement()) {
            st.execute(sql);
        }
    }
}
