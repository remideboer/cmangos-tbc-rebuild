package org.tbc.world.spell;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.tbc.common.DbPool;
import org.tbc.world.entity.Creature;
import org.tbc.world.entity.Player;
import org.tbc.world.entity.Unit;

import java.sql.Connection;
import java.sql.Statement;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;

/** The threat rows of spell_template and spell_affect, with the values of tbc-db. */
class ThreatModifiersTest {
    private static final int PHYSICAL = 1;
    private static final int HOLY = 2;
    private static final int SHADOW = 32;
    private static final int DEFIANCE = 12789;
    private static final int TACTICAL_MASTERY = 12677;
    private static final int SHADOW_AFFINITY = 15320;
    private static final int BLOODTHIRST = 30335;
    private static final int MIND_BLAST = 25375;
    private static final int FANATICISM = 31883;
    private static final int TIER_THREE = 28808;

    private final SpellRules rules = new SpellRules();
    private final Player player = new Player();
    private DbPool db;

    @BeforeEach
    void load() throws Exception {
        db = new DbPool("jdbc:h2:mem:threat_" + UUID.randomUUID().toString().replace("-", "")
                + ";MODE=MySQL;DB_CLOSE_DELAY=-1", "sa", "", "threat");
        StringBuilder columns = new StringBuilder("Id INT, SpellName VARCHAR(60), SpellFamilyName INT, Attributes BIGINT, "
                + "Stances BIGINT");
        for (int i = 1; i <= 3; i++) {
            columns.append(", EffectApplyAuraName").append(i).append(" INT, EffectMiscValue").append(i)
                    .append(" INT, EffectBasePoints").append(i).append(" INT, EffectBaseDice").append(i)
                    .append(" INT, EffectItemType").append(i).append(" BIGINT");
        }
        try (Connection c = db.get(); Statement st = c.createStatement()) {
            st.execute("CREATE TABLE spell_template (" + columns + ")");
            row(st, "12303, 'Defiance', 4, 64, 0", "10, 127, 4, 1, 0", NOTHING, NOTHING);
            row(st, "12789, 'Defiance', 4, 64, 0", "10, 127, 14, 1, 0", NOTHING, NOTHING);
            row(st, "12295, 'Tactical Mastery', 4, 64, 131072", NOTHING, NOTHING, "108, 2, 20, 1, 0");
            row(st, "12677, 'Tactical Mastery', 4, 64, 131072", NOTHING, NOTHING, "108, 2, 62, 1, 0");
            row(st, "15318, 'Shadow Affinity', 6, 64, 0", "108, 2, -9, 1, 0", NOTHING, NOTHING);
            row(st, "15320, 'Shadow Affinity', 6, 64, 0", "108, 2, -26, 1, 0", NOTHING, NOTHING);
            row(st, "31883, 'Fanaticism', 10, 64, 0", "107, 7, 14, 1, 0", "10, 127, -31, 1, 0", NOTHING);
            row(st, "28808, 'Reduced Threat', 6, 0, 0", "107, 2, -11, 1, 8192", NOTHING, NOTHING);
            row(st, "25780, 'Righteous Fury', 10, 0, 0", "10, 2, 59, 1, 0", NOTHING, NOTHING);
            st.execute("CREATE TABLE spell_affect (entry INT, effectId INT, SpellFamilyMask DECIMAL(20))");
            st.execute("INSERT INTO spell_affect VALUES (12303, 1, 18446744073709551615), (12295, 2, 4398046511104), (15318, 0, 8192)");
            rules.threatModifiers.load(c);
        }
        rules.put(BLOODTHIRST, new SpellRules.Row(4, 0x40000000000L, 0, 1f, 0f, 70, 0));
        rules.put(MIND_BLAST, new SpellRules.Row(6, 0x2000L, 0, 1f, 0f, 70, 0));
    }

    @AfterEach
    void close() {
        db.close();
    }

    private static final String NOTHING = "0, 0, 0, 0, 0";

    private static void row(Statement st, String head, String first, String second, String third) throws Exception {
        st.execute("INSERT INTO spell_template VALUES (" + String.join(", ", head, first, second, third) + ")");
    }

    @Test
    void warriorTalentsNeedDefensiveStance() {
        player.spells.add(DEFIANCE);
        player.spells.add(TACTICAL_MASTERY);
        player.setShapeshiftForm(Unit.FORM_BATTLESTANCE);
        assertEquals(80f, threat(PHYSICAL, 0), 0.01f);
        assertEquals(80f, threat(PHYSICAL, BLOODTHIRST), 0.01f);
        player.setShapeshiftForm(Unit.FORM_DEFENSIVESTANCE);
        assertEquals(149.5f, threat(PHYSICAL, 0), 0.01f);
        assertEquals(149.5f * 1.63f, threat(PHYSICAL, BLOODTHIRST), 0.01f, "rank 3 uses the spells of rank 1");
        assertEquals(149.5f, threat(PHYSICAL, MIND_BLAST), 0.01f);
    }

    @Test
    void aSpellModifierCountsFromATalentAndFromAWornSetBonus() {
        player.spells.add(SHADOW_AFFINITY);
        assertEquals(75f, threat(SHADOW, MIND_BLAST), 0.01f);
        assertEquals(100f, threat(SHADOW, BLOODTHIRST), 0.01f);
        player.auras.add(new Unit.Aura(TIER_THREE, 0, 1));
        assertEquals(67.5f, threat(SHADOW, MIND_BLAST), 0.01f, "10 less, then a quarter less");
        player.spells.remove((Integer) SHADOW_AFFINITY);
        player.spells.add(TIER_THREE);
        assertEquals(90f, threat(SHADOW, MIND_BLAST), 0.01f, "worn and known counts once");
        player.auras.clear();
        assertEquals(100f, threat(SHADOW, MIND_BLAST), 0.01f, "a buff does nothing by being known");
    }

    /** Whoever applies passives as auras later must not make them count twice. */
    @Test
    void aPassiveThatIsAnAuraCountsOnce() {
        player.spells.add(FANATICISM);
        assertEquals(70f, threat(HOLY, 0), 0.01f);
        player.auras.add(new Unit.Aura(FANATICISM, 0, 1));
        player.threatMods.applyThreatPercentMod(1, -30, true);
        assertEquals(70f, threat(HOLY, 0), 0.01f);
        player.auras.clear();
        player.spells.clear();
        player.threatMods.applyThreatPercentMod(1, -30, false);
        player.setShapeshiftForm(Unit.FORM_DEFENSIVESTANCE);
        player.auras.add(new Unit.Aura(7376, 0, 1));
        assertEquals(100f, threat(HOLY, 0), 0.01f);
    }

    @Test
    void formsAndClassesHaveTheirOwnShare() {
        player.setShapeshiftForm(Unit.FORM_BEAR);
        assertEquals(130f, threat(PHYSICAL, 0), 0.01f);
        player.setShapeshiftForm(Unit.FORM_DIREBEAR);
        assertEquals(130f, threat(PHYSICAL, 0), 0.01f);
        player.setShapeshiftForm(Unit.FORM_CAT);
        assertEquals(71f, threat(PHYSICAL, 0), 0.01f);
        player.setShapeshiftForm(Unit.FORM_BERSERKERSTANCE);
        assertEquals(80f, threat(PHYSICAL, 0), 0.01f);
        assertEquals(100f, threat(0, 0), 0.01f, "without a school no aura counts");
        player.setShapeshiftForm(Unit.FORM_NONE);
        player.clazz = 4;
        rules.threatModifiers.putPassive(21184, java.util.List.of(ThreatModifiers.Effect.percent(-29, 127)));
        assertEquals(71f, threat(PHYSICAL, 0), 0.01f);
    }

    @Test
    void anOrdinaryCreatureHasOnlyItsAuras() {
        Creature creature = new Creature();
        assertEquals(100f, rules.threatModifiers.scale(creature, 100f, PHYSICAL, 0), 0.01f);
        creature.threatMods.applyThreatPercentMod(0, 50, true);
        assertEquals(150f, rules.threatModifiers.scale(creature, 100f, PHYSICAL, 0), 0.01f);
        creature.representedCharacter = player;
        player.setShapeshiftForm(Unit.FORM_DEFENSIVESTANCE);
        assertEquals(195f, rules.threatModifiers.scale(creature, 100f, PHYSICAL, 0), 0.01f, "stance of the character");
    }

    private float threat(int school, int spell) {
        return rules.threatModifiers.scale(player, 100f, school, spell);
    }
}
