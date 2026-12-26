package org.tbc.world.spell;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.tbc.world.entity.Item;
import org.tbc.world.entity.Player;
import org.tbc.world.spell.SpellEngine.SpellInfo;

import java.sql.Connection;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.TreeMap;

/**
 * Passive spells a player knows, talents and racial traits, and those of worn items, gems and sets. CMaNGOS casts them on the player when they are learned and
 * at login; they have no icon. They are not among {@code Unit.auras}, so nothing saves, dispels or cancels them.
 *
 * <p>Only the effects in {@link #KINDS} are put on here. {@link Procs} and {@link ThreatModifiers} read their own from
 * the known spells.
 */
public final class Passives {
    private static final Logger log = LoggerFactory.getLogger(Passives.class);
    private static final int ATTR_PASSIVE = 0x40;
    private static final Set<Integer> KINDS = Set.of(
            AuraEngine.SPELL_AURA_MOD_STEALTH_DETECT, AuraEngine.SPELL_AURA_MOD_RESISTANCE,
            AuraEngine.SPELL_AURA_MOD_INCREASE_SPEED, AuraEngine.SPELL_AURA_MOD_INCREASE_HEALTH,
            AuraEngine.SPELL_AURA_MOD_INCREASE_ENERGY, AuraEngine.SPELL_AURA_MOD_PARRY_PERCENT,
            AuraEngine.SPELL_AURA_MOD_DODGE_PERCENT, AuraEngine.SPELL_AURA_MOD_BLOCK_PERCENT,
            AuraEngine.SPELL_AURA_MOD_CRIT_PERCENT, AuraEngine.SPELL_AURA_MOD_HIT_CHANCE,
            AuraEngine.SPELL_AURA_MOD_SPELL_HIT_CHANCE, AuraEngine.SPELL_AURA_MOD_SPELL_CRIT_CHANCE,
            AuraEngine.SPELL_AURA_MOD_SPELL_CRIT_CHANCE_SCHOOL, AuraEngine.SPELL_AURA_MOD_POWER_COST_SCHOOL_PCT,
            AuraEngine.SPELL_AURA_MOD_POWER_COST_SCHOOL, AuraEngine.SPELL_AURA_MOD_DAMAGE_PERCENT_DONE,
            AuraEngine.SPELL_AURA_MOD_PERCENT_STAT, AuraEngine.SPELL_AURA_MOD_DAMAGE_PERCENT_TAKEN,
            AuraEngine.SPELL_AURA_MOD_HEALTH_REGEN_PERCENT, AuraEngine.SPELL_AURA_MOD_SKILL_TALENT,
            AuraEngine.SPELL_AURA_MOD_SKILL,
            AuraEngine.SPELL_AURA_MOD_ATTACK_POWER, AuraEngine.SPELL_AURA_MOD_RESISTANCE_PCT,
            SpellModifiers.SPELLMOD_FLAT, SpellModifiers.SPELLMOD_PCT,
            AuraEngine.SPELL_AURA_MOD_REGEN_DURING_COMBAT, AuraEngine.SPELL_AURA_MOD_MECHANIC_RESISTANCE,
            AuraEngine.SPELL_AURA_MOD_HEALING_PCT, AuraEngine.SPELL_AURA_MOD_OFFHAND_DAMAGE_PCT,
            AuraEngine.SPELL_AURA_MOD_TARGET_RESISTANCE, AuraEngine.SPELL_AURA_MOD_RANGED_ATTACK_POWER,
            AuraEngine.SPELL_AURA_MOD_INCREASE_ENERGY_PERCENT, AuraEngine.SPELL_AURA_MOD_INCREASE_HEALTH_PERCENT,
            AuraEngine.SPELL_AURA_MOD_MANA_REGEN_INTERRUPT, AuraEngine.SPELL_AURA_MOD_HEALING_DONE,
            AuraEngine.SPELL_AURA_MOD_HEALING_DONE_PERCENT, AuraEngine.SPELL_AURA_MOD_TOTAL_STAT_PERCENTAGE,
            AuraEngine.SPELL_AURA_MOD_MELEE_HASTE, AuraEngine.SPELL_AURA_MOD_RANGED_HASTE,
            AuraEngine.SPELL_AURA_MOD_BASE_RESISTANCE_PCT, AuraEngine.SPELL_AURA_MOD_SHIELD_BLOCKVALUE_PCT,
            AuraEngine.SPELL_AURA_MOD_STEALTH_LEVEL, AuraEngine.SPELL_AURA_MOD_WATER_BREATHING,
            AuraEngine.SPELL_AURA_MOD_REPUTATION_GAIN, AuraEngine.SPELL_AURA_MOD_SHIELD_BLOCKVALUE,
            AuraEngine.SPELL_AURA_MOD_AOE_AVOIDANCE, AuraEngine.SPELL_AURA_MOD_CRIT_DAMAGE_BONUS,
            AuraEngine.SPELL_AURA_MOD_ATTACK_POWER_PCT, AuraEngine.SPELL_AURA_MOD_RANGED_ATTACK_POWER_PCT,
            AuraEngine.SPELL_AURA_MOD_DAMAGE_DONE_VERSUS, AuraEngine.SPELL_AURA_MOD_CRIT_PERCENT_VERSUS,
            AuraEngine.SPELL_AURA_MOD_MOUNTED_SPEED_NOT_STACK, AuraEngine.SPELL_AURA_MOD_SPELL_DAMAGE_OF_STAT_PERCENT,
            AuraEngine.SPELL_AURA_MOD_SPELL_HEALING_OF_STAT_PERCENT, AuraEngine.SPELL_AURA_MOD_DEBUFF_RESISTANCE,
            AuraEngine.SPELL_AURA_MOD_ATTACKER_SPELL_CRIT_CHANCE,
            AuraEngine.SPELL_AURA_MOD_RESISTANCE_OF_STAT_PERCENT,
            AuraEngine.SPELL_AURA_MOD_ATTACKER_MELEE_HIT_CHANCE, AuraEngine.SPELL_AURA_MOD_ATTACKER_RANGED_HIT_CHANCE,
            AuraEngine.SPELL_AURA_MOD_ATTACKER_SPELL_HIT_CHANCE, AuraEngine.SPELL_AURA_MOD_ATTACKER_MELEE_CRIT_CHANCE,
            AuraEngine.SPELL_AURA_MOD_ATTACKER_RANGED_CRIT_CHANCE, AuraEngine.SPELL_AURA_MOD_RATING,
            AuraEngine.SPELL_AURA_MOD_INCREASES_SPELL_PCT_TO_HIT,
            AuraEngine.SPELL_AURA_MOD_ATTACKER_MELEE_CRIT_DAMAGE, AuraEngine.SPELL_AURA_MOD_ATTACKER_RANGED_CRIT_DAMAGE,
            AuraEngine.SPELL_AURA_MOD_RANGED_ATTACK_POWER_OF_STAT_PERCENT,
            AuraEngine.SPELL_AURA_MOD_MANA_REGEN_FROM_STAT, AuraEngine.SPELL_AURA_MECHANIC_DURATION_MOD,
            AuraEngine.SPELL_AURA_MECHANIC_DURATION_MOD_NOT_STACK,
            AuraEngine.SPELL_AURA_MOD_SPELL_DAMAGE_OF_ATTACK_POWER,
            AuraEngine.SPELL_AURA_MOD_SPELL_HEALING_OF_ATTACK_POWER, AuraEngine.SPELL_AURA_MOD_EXPERTISE,
            AuraEngine.SPELL_AURA_MOD_COMBAT_RESULT_CHANCE,
            // Of druid forms.
            AuraEngine.SPELL_AURA_MOD_PACIFY, AuraEngine.SPELL_AURA_MOD_DECREASE_SPEED,
            AuraEngine.SPELL_AURA_MOD_INCREASE_SWIM_SPEED, AuraEngine.SPELL_AURA_MOD_POWER_REGEN_PERCENT,
            AuraEngine.SPELL_AURA_MOD_FLIGHT_SPEED_STACKING);
    /** Their second number is a stat. */
    private static final Set<Integer> OF_STAT = Set.of(AuraEngine.SPELL_AURA_MOD_SPELL_DAMAGE_OF_STAT_PERCENT,
            AuraEngine.SPELL_AURA_MOD_RESISTANCE_OF_STAT_PERCENT);

    /**
     * {@code line} and {@code rank} as in {@link ProcRules.Rule}; {@code stances} 0 is every form; {@code stats} is
     * EffectMiscValueB of each effect.
     */
    public record Row(String line, int rank, int itemClass, int subClasses, int stances, int... stats) {
    }

    /** EffectRealPointsPerLevel of each effect, from {@code spellLevel} up to {@code maxLevel} (0 is no limit). */
    public record Growth(int spellLevel, int maxLevel, float... perLevel) {
        private int at(int level, int effect) {
            int counted = maxLevel > 0 ? Math.min(level, maxLevel) : level;
            return effect < perLevel.length ? (int) (perLevel[effect] * Math.max(0, counted - spellLevel)) : 0;
        }
    }

    private final Map<Integer, Row> rows = new HashMap<>();
    private final Map<Integer, Growth> growth = new HashMap<>();

    public void put(int spell, Row row) {
        rows.put(spell, row);
    }

    public void grow(int spell, Growth more) {
        growth.put(spell, more);
    }

    /** What effect {@code index} of {@code spell} gains at {@code level}; {@code unknown} where that is not loaded. */
    int grown(int spell, int level, int index, int unknown) {
        Growth more = growth.get(spell);
        return more != null ? more.at(level, index) : growth.isEmpty() ? unknown : 0;
    }

    /** Puts on what the player should have now and takes off what no longer fits: a form, a weapon, a lost talent. */
    public void refresh(SpellEngine e, Player p) {
        e.rules.proficiencies.refresh(p);
        // Most effects do nothing on the dead.
        if (rows.isEmpty() || !p.alive()) {
            return;
        }
        List<Item> worn = p.items.values().stream().filter(i -> i.bag == 0 && i.slot < Player.EQUIPMENT_SLOT_END)
                .map(i -> p.usable(i.slot)).filter(Objects::nonNull).toList();
        int state = Objects.hash(p.spells, p.gear.spells, p.shapeshiftForm(), worn.stream().map(i -> i.slot << 24 ^ i.entry).sorted()
                .toList(), growth.isEmpty() ? 0 : p.level);
        if (state == p.passivesState) {
            return;
        }
        p.passivesState = state;
        Map<Integer, Integer> due = due(p, worn);
        for (int gone : List.copyOf(p.passives.keySet())) {
            if (!p.passives.get(gone).equals(due.get(gone)) || p.passivesLevel != p.level && growth.containsKey(gone)
                    || Forms.isHeartOfTheWild(gone)) {
                e.rules.sheets.touch(p);
                e.unapplyAura(p, gone);
                p.passives.remove(gone);
            }
        }
        p.passivesLevel = p.level;
        due.forEach((spell, weapons) -> {
            if (p.passives.putIfAbsent(spell, weapons) == null) {
                e.rules.sheets.touch(p);
                p.applied.begin(spell);
                effects(e, p, spell).forEach(effect -> AuraModifiers.apply(e, p, p, effect));
            }
        });
    }

    /** The spells, each with the weapons it counts for. */
    private Map<Integer, Integer> due(Player p, List<Item> worn) {
        Map<String, Integer> best = new TreeMap<>();
        for (int spell : p.spells) {
            Row row = rows.get(spell);
            if (row != null && !p.hasAura(spell) && fits(row, p, worn)) {
                best.merge(row.rank() == 0 ? "#" + spell : row.line(), spell,
                        (a, b) -> rows.get(a).rank() > rows.get(b).rank() ? a : b);
            }
        }
        Map<Integer, Integer> due = new TreeMap<>();
        best.values().forEach(spell -> due.put(spell, weapons(rows.get(spell), worn)));
        for (int spell : Forms.passives(p)) {
            if (rows.containsKey(spell)) {
                due.put(spell, 0);
            }
        }
        for (int spell : p.gear.spells) {
            if (rows.containsKey(spell) && fits(rows.get(spell), p, worn)) {
                due.put(spell, weapons(rows.get(spell), worn));
            }
        }
        return due;
    }

    private static boolean fits(Row row, Player p, List<Item> worn) {
        int form = p.shapeshiftForm();
        boolean formFits = row.stances() == 0 || form > 0 && (row.stances() & 1 << form - 1) != 0;
        return formFits && (row.itemClass() < 0 || worn.stream().anyMatch(i -> fits(row, i)));
    }

    /** Item::IsFitToSpellRequirements. */
    private static boolean fits(Row row, Item item) {
        return item.itemClass == row.itemClass()
                && (row.subClasses() == 0 || (row.subClasses() & 1 << item.subClass) != 0);
    }

    /** Player::_ApplyWeaponDependentAuraMods: one bit for each hand and the ranged weapon; 0 when it is not about them. */
    private static int weapons(Row row, List<Item> worn) {
        return row.itemClass() != Player.ITEM_CLASS_WEAPON ? 0
                : worn.stream().filter(i -> i.slot >= Player.EQUIPMENT_SLOT_MAINHAND && fits(row, i))
                        .mapToInt(i -> 1 << i.slot - Player.EQUIPMENT_SLOT_MAINHAND).sum();
    }

    /** What gear adds up by itself is left out for a spell that only gear gives. */
    private List<SpellInfo> effects(SpellEngine e, Player p, int spell) {
        boolean known = p.spells.contains(spell) || Forms.passives(p).contains(spell);
        List<SpellInfo> all = new ArrayList<>();
        Row row = rows.get(spell);
        List<SpellInfo> extras = Objects.requireNonNullElse(e.extraEffectsOf(spell), List.of());
        for (int i = 0; i <= extras.size(); i++) {
            SpellInfo sp = i == 0 ? e.info(spell) : extras.get(i - 1);
            if (sp == null || sp.effect() != SpellEngine.EFFECT_APPLY_AURA || !KINDS.contains(sp.aura())
                    || !known && EquipSpells.SUMMED.contains(sp.aura())) {
                continue;
            }
            if (growth.containsKey(spell)) {
                sp = TriggeredSpells.exactly(sp, (sp.minDmg() + sp.maxDmg()) / 2 + growth.get(spell).at(p.level, i));
            }
            if (Forms.isHeartOfTheWild(spell)) {
                sp = TriggeredSpells.exactly(sp, Forms.heartOfTheWild(e, p, spell));
            }
            sp = Forms.predatory(e, p, sp);
            all.add(sp.aura() == AuraEngine.SPELL_AURA_MOD_EXPERTISE ? sp.withMiscB(row.subClasses())
                    : OF_STAT.contains(sp.aura()) && i < row.stats().length ? sp.withMiscB(row.stats()[i]) : sp);
        }
        return all;
    }

    void load(Connection c) {
        try (Statement st = c.createStatement();
             ResultSet rs = st.executeQuery("SELECT * FROM spell_template WHERE EffectApplyAuraName1 <> 0 "
                     + "OR EffectApplyAuraName2 <> 0 OR EffectApplyAuraName3 <> 0")) {
            while (rs.next()) {
                if (gives(rs, AuraEngine.SPELL_AURA_MOD_STEALTH)) {
                    growth(rs);
                }
                if (((SpellTemplateLoader.sqlInt(rs, "Attributes") & ATTR_PASSIVE) != 0 || Forms.isHeartOfTheWild(rs.getInt("Id")))
                        && applies(rs)) {
                    put(rs.getInt("Id"), new Row(rs.getString("SpellName") + ":" + rs.getInt("SpellFamilyName"),
                            ProcRules.rank(rs.getString("Rank1")), rs.getInt("EquippedItemClass"),
                            SpellTemplateLoader.sqlInt(rs, "EquippedItemSubClassMask"),
                            SpellTemplateLoader.sqlInt(rs, "Stances"), rs.getInt("EffectMiscValueB1"),
                            rs.getInt("EffectMiscValueB2"), rs.getInt("EffectMiscValueB3")));
                    growth(rs);
                }
            }
        } catch (Exception e) {
            log.warn("passive spells not loaded, talents and racial traits do nothing: {}", e.getMessage());
        }
    }

    private void growth(ResultSet rs) throws SQLException {
        float[] perLevel = {rs.getFloat("EffectRealPointsPerLevel1"), rs.getFloat("EffectRealPointsPerLevel2"),
            rs.getFloat("EffectRealPointsPerLevel3")};
        if (perLevel[0] != 0 || perLevel[1] != 0 || perLevel[2] != 0) {
            grow(rs.getInt("Id"), new Growth(rs.getInt("SpellLevel"), rs.getInt("MaxLevel"), perLevel));
        }
    }

    private static boolean gives(ResultSet rs, int aura) throws SQLException {
        return rs.getInt("EffectApplyAuraName1") == aura || rs.getInt("EffectApplyAuraName2") == aura
                || rs.getInt("EffectApplyAuraName3") == aura;
    }

    private static boolean applies(ResultSet rs) throws SQLException {
        for (int i = 1; i <= 3; i++) {
            if (KINDS.contains(rs.getInt("EffectApplyAuraName" + i))) {
                return true;
            }
        }
        return false;
    }
}
