package org.tbc.world.spell;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.tbc.world.net.wow8606.DbcFile;

import java.nio.file.Path;
import java.sql.Connection;
import java.sql.ResultSet;
import java.sql.Statement;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;

/** What decides if a creature can cast a spell, and at which cost. A spell without a row is held back by nothing. */
public final class NpcSpellRules {
    private static final Logger log = LoggerFactory.getLogger(NpcSpellRules.class);
    /** SpellRangeFlags. */
    public static final int RANGE_MELEE = 1;
    public static final int RANGE_RANGED = 2;
    /** SpellPreventionType. */
    public static final int PREVENTED_BY_SILENCE = 1;
    public static final int PREVENTED_BY_PACIFY = 2;
    private static final int ATTR_SCALES_WITH_LEVEL = 0x00080000;
    private static final int ATTR_EX_EXCLUDE_CASTER = 0x00080000;
    /** 1 << (MECHANIC_SILENCE - 1). */
    private static final int MECHANIC_SILENCE_MASK = 1 << 8;
    private static final Row NONE = new Row(0f, 0, 0, 0, false, 0, false);

    /** {@code rangeFlags} and {@code minRange} come from SpellRange.dbc. */
    public record Row(float minRange, int rangeFlags, int prevention, int costPercent, boolean costScales,
                      int spellLevel, boolean excludesCaster) {
    }

    private final Map<Integer, Row> rows = new HashMap<>();
    private final Set<Integer> silenceImmune = new HashSet<>();
    /** gtNPCManaCostScaler.dbc, by level - 1. */
    private float[] costScale = {};

    public void put(int spell, Row row) {
        rows.put(spell, row);
    }

    public Row of(int spell) {
        return rows.getOrDefault(spell, NONE);
    }

    public void putSilenceImmune(int creatureEntry) {
        silenceImmune.add(creatureEntry);
    }

    public boolean silenceImmune(int creatureEntry) {
        return silenceImmune.contains(creatureEntry);
    }

    public void costScale(float... byLevel) {
        costScale = byLevel.clone();
    }

    /** Spell::CalculatePowerCost for a creature: flat, a part of its mana, and scaled from the spell's level to its own. */
    public int manaCost(SpellEngine.SpellInfo sp, int level, int maxMana) {
        Row row = of(sp.id());
        int cost = sp.mana() + row.costPercent() * maxMana / 100;
        if (row.costScales() && known(row.spellLevel()) && known(level) && costScale[row.spellLevel() - 1] > 0f) {
            cost = (int) (cost * (costScale[level - 1] / costScale[row.spellLevel() - 1]));
        }
        return Math.max(0, cost);
    }

    private boolean known(int level) {
        return level >= 1 && level <= costScale.length;
    }

    void load(Connection c, Path dataDir) {
        Map<Integer, int[]> ranges = new HashMap<>();
        for (int[] row : dbc(dataDir, "SpellRange.dbc")) {
            ranges.put(row[0], row);
        }
        var scale = dbc(dataDir, "gtNPCManaCostScaler.dbc");
        costScale = new float[scale.size()];
        for (int i = 0; i < costScale.length; i++) {
            costScale[i] = Float.intBitsToFloat(scale.get(i)[0]);
        }
        try (Statement st = c.createStatement()) {
            try (ResultSet rs = st.executeQuery("SELECT Id, RangeIndex, PreventionType, ManaCostPercentage, Attributes, "
                    + "AttributesEx, SpellLevel FROM spell_template")) {
                while (rs.next()) {
                    int[] range = ranges.getOrDefault(rs.getInt("RangeIndex"), new int[4]);
                    put(rs.getInt("Id"), new Row(Float.intBitsToFloat(range[1]), range[3], rs.getInt("PreventionType"),
                            rs.getInt("ManaCostPercentage"),
                            (SpellTemplateLoader.sqlInt(rs, "Attributes") & ATTR_SCALES_WITH_LEVEL) != 0,
                            rs.getInt("SpellLevel"),
                            (SpellTemplateLoader.sqlInt(rs, "AttributesEx") & ATTR_EX_EXCLUDE_CASTER) != 0));
                }
            }
            try (ResultSet rs = st.executeQuery("SELECT Entry FROM creature_template WHERE MechanicImmuneMask & "
                    + MECHANIC_SILENCE_MASK)) {
                while (rs.next()) {
                    putSilenceImmune(rs.getInt(1));
                }
            }
        } catch (Exception e) {
            log.warn("minimum range, silence and scaled mana cost of creature spells not loaded: {}", e.getMessage());
        }
    }

    private static java.util.List<int[]> dbc(Path dataDir, String file) {
        if (dataDir == null) {
            return java.util.List.of();
        }
        try {
            return DbcFile.load(dataDir.resolve("dbc").resolve(file)).records;
        } catch (Exception e) {
            log.debug("{} not read: {}", file, e.getMessage());
            return java.util.List.of();
        }
    }
}
