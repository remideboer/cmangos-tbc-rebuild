package org.tbc.world.spell;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.tbc.world.entity.Unit;

import java.sql.Connection;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.util.Arrays;
import java.util.HashMap;
import java.util.Map;
import java.util.Set;

/**
 * Whether the effects of two spells may work on one unit side by side: SpellStacker::IsSpellStackableWithSpell.
 *
 * <p>Changes when: two kinds of auras have to go together, or not any more.
 * <p>Works with: {@link AuraStacking} (its only caller, which acts on the answer), {@link AuraTargets} (whether each
 * is a buff).
 */
public final class AuraPairs {
    private static final Logger log = LoggerFactory.getLogger(AuraPairs.class);

    private static final int EFFECTS = 3;
    private static final int ATTR_PASSIVE = 0x40;
    private static final int ATTR_NO_AURA_CANCEL = 0x80000000;
    private static final int ATTR_EX_CHANNELED = 0x44;
    private static final int ATTR_EX2_NOT_AN_ACTION = 0x10000000;
    private static final int ATTR_EX3_DOT_STACKING_RULE = 0x80;
    private static final int ATTR_EX4_NEVER_BOUNCES = 0x00100000;
    private static final int FAMILY_POTION = 13;
    private static final int FAMILY_SHAMAN = 11;
    private static final int FAMILY_DRUID = 7;
    private static final long REINCARNATION_AND_TWISTING_NETHER = 0x200L;
    private static final long TRANQUILITY = 0x80L;
    private static final long LIFEBLOOM = 0x1000000000L;
    /** Sunder of Grom'tor, which goes with that of a warrior. */
    private static final int GROMTORS_SUNDER = 16145;
    /** Echeyakee's Grace and Songflower Serenade go with everything. */
    private static final Set<Integer> LONE_STATS = Set.of(5320, 15366);

    /** SpellAuraDefines.h. */
    private static final int DUMMY = 4;
    private static final int PERIODIC_TRIGGER = 23;
    private static final int PERIODIC_DUMMY = 226;
    private static final int MOD_RESISTANCE = 22;
    private static final int MOD_STAT = 29;
    private static final int PROC_TRIGGER = 42;
    private static final int MOD_ATTACK_POWER = 99;
    private static final int MOD_RESISTANCE_PCT = 101;
    private static final int MOD_RATING = 189;
    /** Damage, percentage damage and mana burn over time, healing and mana over time, and Grounding Totem. */
    private static final Set<Integer> ALWAYS = Set.of(3, 89, 162, 8, 20, 21, 96);
    /** Drains of health and mana. */
    private static final Set<Integer> LEECH = Set.of(53, 64);
    /** Hunter's Mark and Expose Weakness. */
    private static final Set<Integer> ATTACKER_BONUS = Set.of(127, 165);
    /** Healing done to the unit. */
    private static final Set<Integer> HEALING_TAKEN = Set.of(118, 135);
    /** Haste and damage done: two buffs work together, a debuff does not count twice. */
    private static final Set<Integer> BUFFS_ADD_UP = Set.of(138, 140, 13, 79);
    /** Spell crit and spell hit. */
    private static final Set<Integer> SPELL_CHANCE = Set.of(57, 55);
    /** Percentages of stats and health, damage taken, speed, regeneration, not fleeing. */
    private static final Set<Integer> ONE_RANK = Set.of(137, 80, 133, 14, 87, 33, 31, 88, 92);
    /** Possession and charm, damage shields, mounts, Beast Lore, casting speed, mounted speed, detect range. */
    private static final Set<Integer> NEVER = Set.of(2, 128, 6, 177, 15, 78, 121, 65, 172, 216, 91);

    /** SpellTargetDefines.h entries that start from the caster: IsCasterSourceTarget. */
    private static final Set<Integer> FROM_CASTER = Set.of(1, 5, 20, 24, 27, 32, 33, 34, 39, 41, 42, 43, 44, 52, 87, 90);

    /**
     * One spell. {@code attributes} holds Attributes and AttributesEx to Ex5; the other arrays have a place for each
     * of its three effects.
     */
    public record Row(int[] attributes, int family, long flags, int icon, int dispel, int damageClass, int prevention,
                      int[] effects, int[] auras, int[] misc, int[] base, int[] triggers, int[] a, int[] b) {
        private boolean has(int word, int mask) {
            return (attributes[word] & mask) != 0;
        }

        /** The flags of a class, without which the family says little. */
        private boolean ofPlayer() {
            return family != 0 && flags != 0;
        }

        private boolean fits(long mask) {
            return (flags & mask) != 0;
        }

        private boolean onlyAround() {
            for (int i = 0; i < EFFECTS; i++) {
                if (effects[i] != 0 && (a[i] == 0 && b[i] == 0 || a[i] != 0 && !FROM_CASTER.contains(a[i])
                        || b[i] != 0 && !FROM_CASTER.contains(b[i]))) {
                    return false;
                }
            }
            return true;
        }
    }

    private enum Verdict {
        TOGETHER, APART, NOT_TWICE, NOTHING
    }

    private final Map<Integer, Row> rows = new HashMap<>();
    private final AuraTargets targets;

    AuraPairs(AuraTargets targets) {
        this.targets = targets;
    }

    public void put(int spell, Row row) {
        rows.put(spell, row);
    }

    boolean passive(int spell) {
        Row row = rows.get(spell);
        return row != null && row.has(0, ATTR_PASSIVE);
    }

    /** One of the two sets off the other. */
    boolean triggers(int spell, int other) {
        return sets(spell, other) || sets(other, spell);
    }

    private boolean sets(int spell, int other) {
        Row row = rows.get(spell);
        return row != null && Arrays.stream(row.triggers).anyMatch(t -> t == other);
    }

    /** IsSpellWithCasterSourceTargetsOnly: the caster gives it to itself or its party. */
    boolean onlyAround(int spell) {
        Row row = rows.get(spell);
        return row != null && row.onlyAround();
    }

    /** An aura for one chosen unit, which is refused when something stronger is there. */
    boolean canBounce(int spell) {
        Row row = rows.get(spell);
        return row != null && !row.has(4, ATTR_EX4_NEVER_BOUNCES)
                && Arrays.stream(row.effects).allMatch(e -> e == 0 || e == SpellEngine.EFFECT_APPLY_AURA)
                && !row.onlyAround();
    }

    /** {@code own}: both are of one caster. A spell without a row goes with every other. */
    boolean together(int spell, int other, boolean own, boolean sameChain, Unit target) {
        Row one = rows.get(spell);
        Row two = rows.get(other);
        if (one == null || two == null) {
            return true;
        }
        boolean separate = one.has(3, ATTR_EX3_DOT_STACKING_RULE) && two.has(3, ATTR_EX3_DOT_STACKING_RULE);
        if (!own && separate && (sameChain || spell == other)) {
            return true;
        }
        if (one.has(0, ATTR_NO_AURA_CANCEL) || two.has(0, ATTR_NO_AURA_CANCEL)
                || one.has(0, ATTR_PASSIVE) != two.has(0, ATTR_PASSIVE)) {
            return true;
        }
        for (int i = 0; i < EFFECTS; i++) {
            if (one.effects[i] != 0 && one.auras[i] != 0 && !together(spell, one, i, other, two, target)) {
                return false;
            }
        }
        return true;
    }

    /** SpellStacker::IsStackableAuraEffect. */
    private boolean together(int spell, Row one, int i, int other, Row two, Unit target) {
        boolean positive = targets.buff(spell, i);
        int j = 0;
        while (j < EFFECTS && (two.auras[j] != one.auras[i] || two.effects[j] != one.effects[i]
                || targets.buff(other, j) != positive)) {
            j++;
        }
        if (j == EFFECTS || one.family == FAMILY_POTION || two.family == FAMILY_POTION) {
            return true;
        }
        boolean ranks = one.ofPlayer() && one.family == two.family && one.flags == two.flags;
        Verdict verdict = verdict(spell, one, i, other, two, j, positive, ranks, target);
        if (verdict == Verdict.TOGETHER || verdict == Verdict.APART) {
            return verdict == Verdict.TOGETHER;
        }
        boolean channeled = one.has(1, ATTR_EX_CHANNELED) || two.has(1, ATTR_EX_CHANNELED);
        if (verdict == Verdict.NOT_TWICE && (spell == other || ranks) && !channeled) {
            return false;
        }
        return !(ranks && targets.positive(spell) && targets.positive(other));
    }

    private static Verdict verdict(int spell, Row one, int i, int other, Row two, int j, boolean positive,
                                   boolean ranks, Unit target) {
        int aura = one.auras[i];
        if (ALWAYS.contains(aura)) {
            return Verdict.TOGETHER;
        }
        if (NEVER.contains(aura)) {
            return Verdict.APART;
        }
        if (ONE_RANK.contains(aura)) {
            return Verdict.NOT_TWICE;
        }
        if (LEECH.contains(aura)) {
            return target != null && target.playerControlled() ? Verdict.APART : Verdict.NOTHING;
        }
        if (ATTACKER_BONUS.contains(aura)) {
            return one.family == two.family && one.flags == two.flags ? Verdict.APART : Verdict.TOGETHER;
        }
        if (BUFFS_ADD_UP.contains(aura)) {
            return positive ? Verdict.TOGETHER : Verdict.NOT_TWICE;
        }
        if (SPELL_CHANCE.contains(aura)) {
            return one.ofPlayer() && spell == other && one.has(0, ATTR_PASSIVE) ? Verdict.TOGETHER : Verdict.NOT_TWICE;
        }
        if (HEALING_TAKEN.contains(aura)) {
            return positive ? Verdict.NOTHING : one.misc[i] == two.misc[j] ? Verdict.TOGETHER : Verdict.APART;
        }
        return switch (aura) {
            case DUMMY, PERIODIC_DUMMY, PERIODIC_TRIGGER -> scripted(one, two, ranks);
            case MOD_ATTACK_POWER -> positive || one.base[i] >= 1 || two.base[j] >= 1 ? Verdict.NOTHING
                    : one.family == 0 && two.family == 0 ? Verdict.TOGETHER : Verdict.APART;
            case MOD_RESISTANCE -> one.misc[i] != two.misc[j] ? Verdict.NOTHING
                    : resistance(spell, one, other, two, positive, ranks);
            case MOD_RESISTANCE_PCT -> one.misc[i] != two.misc[j] ? Verdict.NOTHING
                    : positive && sameDispel(one, two) ? Verdict.APART : Verdict.NOT_TWICE;
            case MOD_STAT -> LONE_STATS.contains(spell) || LONE_STATS.contains(other) ? Verdict.TOGETHER
                    : one.misc[i] != two.misc[j] ? Verdict.NOTHING : stat(one, two, positive);
            case MOD_RATING -> one.misc[i] != two.misc[j] ? Verdict.NOTHING
                    : !sameDispel(one, two) ? Verdict.NOT_TWICE
                    : ranks && one.has(3, ATTR_EX3_DOT_STACKING_RULE) ? Verdict.TOGETHER : Verdict.APART;
            // Judgement of Light and of Wisdom have the same flags; only the icon tells them apart.
            case PROC_TRIGGER -> (spell == other || ranks) && one.icon != two.icon ? Verdict.NOTHING : Verdict.NOT_TWICE;
            default -> Verdict.NOTHING;
        };
    }

    private static boolean sameDispel(Row one, Row two) {
        return one.dispel != 0 && one.dispel == two.dispel;
    }

    private static Verdict scripted(Row one, Row two, boolean ranks) {
        if (one.family != two.family) {
            return Verdict.NOTHING;
        }
        boolean together = one.family == FAMILY_SHAMAN && one.fits(REINCARNATION_AND_TWISTING_NETHER) && ranks
                || one.family == FAMILY_DRUID && (one.fits(TRANQUILITY) && ranks || one.fits(LIFEBLOOM));
        return together ? Verdict.TOGETHER : Verdict.NOTHING;
    }

    private static Verdict resistance(int spell, Row one, int other, Row two, boolean positive, boolean ranks) {
        if (positive) {
            boolean alike = sameDispel(one, two) || one.damageClass != 0 && one.damageClass == two.damageClass;
            if (alike && one.family == 0 && two.family == 0) {
                return Verdict.APART;
            }
            return ranks && one.has(3, ATTR_EX3_DOT_STACKING_RULE) ? Verdict.TOGETHER : Verdict.NOTHING;
        }
        if (spell == GROMTORS_SUNDER || other == GROMTORS_SUNDER) {
            return Verdict.NOT_TWICE;
        }
        return one.dispel == two.dispel && one.prevention != 0 && one.prevention == two.prevention
                ? Verdict.APART : Verdict.NOTHING;
    }

    private static Verdict stat(Row one, Row two, boolean positive) {
        if (!positive) {
            return sameDispel(one, two) ? Verdict.APART : Verdict.NOT_TWICE;
        }
        if (one.family != 0 && two.family != 0) {
            return Verdict.NOTHING;
        }
        // A scroll next to the buff of a player, or next to another scroll.
        boolean fires = one.family == 0 && two.family == 0 && one.has(2, ATTR_EX2_NOT_AN_ACTION)
                && two.has(2, ATTR_EX2_NOT_AN_ACTION);
        return sameDispel(one, two) || fires ? Verdict.APART : Verdict.NOTHING;
    }

    void load(Connection c) {
        try (Statement st = c.createStatement(); ResultSet rs = st.executeQuery(
                "SELECT Id, Attributes, AttributesEx, AttributesEx2, AttributesEx3, AttributesEx4, AttributesEx5, "
                        + "SpellFamilyName, SpellFamilyFlags, SpellIconID, Dispel, DmgClass, PreventionType, "
                        + "Effect1, Effect2, Effect3, EffectApplyAuraName1, EffectApplyAuraName2, EffectApplyAuraName3, "
                        + "EffectMiscValue1, EffectMiscValue2, EffectMiscValue3, "
                        + "EffectBasePoints1, EffectBasePoints2, EffectBasePoints3, "
                        + "EffectTriggerSpell1, EffectTriggerSpell2, EffectTriggerSpell3, "
                        + "EffectImplicitTargetA1, EffectImplicitTargetA2, EffectImplicitTargetA3, "
                        + "EffectImplicitTargetB1, EffectImplicitTargetB2, EffectImplicitTargetB3 FROM spell_template "
                        + "WHERE EffectApplyAuraName1 + EffectApplyAuraName2 + EffectApplyAuraName3 > 0")) {
            while (rs.next()) {
                put(rs.getInt("Id"), read(rs));
            }
        } catch (Exception e) {
            log.warn("spells do not exclude each other, spell_template not loaded: {}", e.getMessage());
        }
    }

    private static Row read(ResultSet rs) throws SQLException {
        int[] attributes = {SpellTemplateLoader.sqlInt(rs, "Attributes"), SpellTemplateLoader.sqlInt(rs, "AttributesEx"),
                SpellTemplateLoader.sqlInt(rs, "AttributesEx2"), SpellTemplateLoader.sqlInt(rs, "AttributesEx3"),
                SpellTemplateLoader.sqlInt(rs, "AttributesEx4"), SpellTemplateLoader.sqlInt(rs, "AttributesEx5")};
        return new Row(attributes, rs.getInt("SpellFamilyName"), rs.getBigDecimal("SpellFamilyFlags").longValue(),
                rs.getInt("SpellIconID"), rs.getInt("Dispel"), rs.getInt("DmgClass"), rs.getInt("PreventionType"),
                AuraTargets.three(rs, "Effect"), AuraTargets.three(rs, "EffectApplyAuraName"),
                AuraTargets.three(rs, "EffectMiscValue"), AuraTargets.three(rs, "EffectBasePoints"),
                AuraTargets.three(rs, "EffectTriggerSpell"), AuraTargets.three(rs, "EffectImplicitTargetA"),
                AuraTargets.three(rs, "EffectImplicitTargetB"));
    }
}
