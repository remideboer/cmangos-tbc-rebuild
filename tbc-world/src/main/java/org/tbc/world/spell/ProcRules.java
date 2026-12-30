package org.tbc.world.spell;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.sql.Connection;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeSet;

/**
 * When an aura or an "Equip:" line casts a spell of its own: the columns of spell_template, and spell_proc_event where
 * that says otherwise. Checks from CMaNGOS Unit::IsTriggeredAtSpellProcEvent, SpellMgr::IsSpellProcEventCanTriggeredBy
 * and Aura::CanProcFrom.
 *
 * <p>Changes when: the database can ask for another condition, or one is read in another way.
 * <p>Works with: {@link Procs} (asks it at every blow), {@link DummyProcs} (which rows have a script),
 * {@link SpellRules} (holds the rows).
 */
public final class ProcRules {
    private static final Logger log = LoggerFactory.getLogger(ProcRules.class);

    /** SpellMgr.h ProcFlags. */
    public static final int KILL = 0x2;
    public static final int DEAL_SWING = 0x4;
    public static final int TAKE_SWING = 0x8;
    public static final int DEAL_ABILITY = 0x10;
    public static final int TAKE_ABILITY = 0x20;
    public static final int DEAL_SHOT = 0x40;
    public static final int TAKE_SHOT = 0x80;
    public static final int DEAL_RANGED_ABILITY = 0x100;
    public static final int TAKE_RANGED_ABILITY = 0x200;
    public static final int DEAL_HELPFUL_ABILITY = 0x400;
    public static final int TAKE_HELPFUL_ABILITY = 0x800;
    public static final int DEAL_HARMFUL_ABILITY = 0x1000;
    public static final int TAKE_HARMFUL_ABILITY = 0x2000;
    public static final int DEAL_HELPFUL_SPELL = 0x4000;
    public static final int TAKE_HELPFUL_SPELL = 0x8000;
    public static final int DEAL_HARMFUL_SPELL = 0x10000;
    public static final int TAKE_HARMFUL_SPELL = 0x20000;
    /** A tick of damage or healing. */
    public static final int DEAL_PERIODIC = 0x40000;
    /** Of the Dreamwalker set for the ticks of Rejuvenation; as it is written no tick would ever fit it. */
    private static final int TICKS_AND_TAKEN = DEAL_PERIODIC | TAKE_HELPFUL_SPELL;
    public static final int TAKE_PERIODIC = 0x80000;
    public static final int TAKE_ANY_DAMAGE = 0x100000;
    public static final int MAIN_HAND = 0x400000;
    public static final int OFF_HAND = 0x800000;

    /** SpellMgr.h ProcFlagsEx. */
    public static final int HIT = 0x1;
    public static final int CRIT = 0x2;
    public static final int MISS = 0x4;
    public static final int RESIST = 0x8;
    public static final int DODGE = 0x10;
    public static final int PARRY = 0x20;
    public static final int BLOCK = 0x40;
    public static final int IMMUNE = 0x100;
    public static final int ABSORB = 0x400;
    private static final int EVEN_WITHOUT_DAMAGE = 0x10000;
    /** PROC_EX_INTERNAL_HOT: the tick heals. */
    public static final int HEALING_TICK = 0x40000;

    /** Auras that a player raises, or puts on an enemy, for a number of blows or spells. */
    private static final Set<Integer> COUNTED = Set.of(AuraEngine.SPELL_AURA_MOD_DAMAGE_TAKEN,
            AuraEngine.SPELL_AURA_MOD_RESISTANCE, AuraEngine.SPELL_AURA_REFLECT_SPELLS,
            AuraEngine.SPELL_AURA_PROC_TRIGGER_DAMAGE, AuraEngine.SPELL_AURA_MOD_BLOCK_PERCENT,
            AuraEngine.SPELL_AURA_REFLECT_SPELLS_SCHOOL, AuraEngine.SPELL_AURA_MECHANIC_IMMUNITY,
            AuraEngine.SPELL_AURA_MOD_DAMAGE_PERCENT_TAKEN);
    private static final int EFFECTS = 3;
    private static final int NORMAL_SCHOOL = 1;
    private static final int ATTR_PASSIVE = 0x40;
    private static final int ATTR_IS_ABILITY = 0x10;
    private static final int ATTR_EX2_AUTO_REPEAT = 0x20;
    private static final int ATTR_EX3_NOT_A_PROC = 0x200;
    private static final int ATTR_EX3_SUPPRESS_CASTER_PROCS = 0x10000;
    private static final int ATTR_EX3_SUPPRESS_TARGET_PROCS = 0x20000;
    private static final int ATTR_EX3_CAN_PROC_FROM_PROCS = 0x04000000;
    private static final int CLASS_MELEE = 2;
    private static final int CLASS_RANGED = 3;
    private static final int ATTR_ON_NEXT_SWING = 0x404;

    /** One effect: {@code spell} is what it casts, {@code family} the spells that set it off, 0 for all. */
    public record Effect(int aura, int spell, int amount, long family) {
        boolean casts() {
            return aura == SpellEngine.SPELL_AURA_PROC_TRIGGER_SPELL
                    || aura == AuraEngine.SPELL_AURA_PROC_TRIGGER_SPELL_WITH_VALUE;
        }

        boolean hurts() {
            return aura == AuraEngine.SPELL_AURA_PROC_TRIGGER_DAMAGE;
        }
    }

    /** spell_proc_event; every 0 leaves it to the spell. */
    public record Event(int school, int family, long[] masks, int flags, int ex, float perMinute, float chance,
                        int cooldownMs) {
        public static final Event NONE = new Event(0, 0, new long[EFFECTS], 0, 0, 0f, 0f, 0);
    }

    /**
     * {@code line} is the same for all ranks of a talent, and {@code rank} is 0 for a spell without ranks.
     * {@code itemClass} is -1 for any equipment.
     */
    public record Rule(int id, String line, int rank, boolean passive, int flags, float chance, int charges, int attributesEx3,
                       int itemClass, int subClasses, List<Effect> effects, Event event) {
        Rule with(Event other) {
            return new Rule(id, line, rank, passive, flags, chance, charges, attributesEx3, itemClass, subClasses, effects,
                    other);
        }

        int when() {
            return event.flags() != 0 ? event.flags() : flags;
        }

        /** In percent, when it does not go by procs per minute. */
        float odds() {
            return event.chance() > 0 ? event.chance() : chance;
        }

        boolean certain() {
            return event.perMinute() == 0f && odds() >= 100;
        }

        /** Any aura can answer a cast of the player itself; few answer what another proc did. */
        boolean answersProcs() {
            return (attributesEx3 & ATTR_EX3_CAN_PROC_FROM_PROCS) != 0;
        }
    }

    /** Flags of the one who casts a spell and of the one it lands on, when it harms and when it helps. */
    record Cause(int harms, int harmed, int helps, int helped, boolean notAProc) {
    }

    private final Map<Integer, Rule> rules = new HashMap<>();
    /** Buffs and debuffs that end after a number of blows or spells. */
    private final Map<Integer, Rule> spent = new HashMap<>();
    private final Map<Integer, Cause> causes = new HashMap<>();

    public void put(Rule rule) {
        rules.put(rule.id(), rule);
    }

    public void putSpent(Rule rule) {
        spent.put(rule.id(), rule);
    }

    Rule of(int spell) {
        return rules.get(spell);
    }

    /** The buffs that {@code spell} casts by itself: Flurry the talent brings Flurry the haste. */
    public List<Integer> brings(int spell) {
        Rule rule = rules.get(spell);
        return rule == null ? List.of() : rule.effects().stream().filter(Effect::casts).map(Effect::spell).toList();
    }

    /** The aura of {@code spell} loses a charge by what it answers; null for one that only time ends. */
    Rule spent(int spell) {
        return spent.get(spell);
    }

    /** Spell::PrepareMasksForProcSystem. */
    Cause cause(SpellEngine e, int spell) {
        Cause known = causes.get(spell);
        return known != null ? known : cause(e.rules.ability(spell).melee() ? CLASS_MELEE
                : e.rules.traits.ranged(spell) ? CLASS_RANGED : 0, 0, 0, 0);
    }

    static Cause cause(int damageClass, int attributes, int attributesEx2, int attributesEx3) {
        boolean ability = (attributes & ATTR_IS_ABILITY) != 0;
        int harms;
        int harmed;
        if (damageClass == CLASS_MELEE) {
            harms = DEAL_ABILITY;
            harmed = TAKE_ABILITY;
        } else if ((attributesEx2 & ATTR_EX2_AUTO_REPEAT) != 0) {
            harms = DEAL_SHOT;
            harmed = TAKE_SHOT;
        } else if (damageClass == CLASS_RANGED) {
            harms = DEAL_RANGED_ABILITY;
            harmed = TAKE_RANGED_ABILITY;
        } else {
            harms = ability ? DEAL_HARMFUL_ABILITY : DEAL_HARMFUL_SPELL;
            harmed = ability ? TAKE_HARMFUL_ABILITY : TAKE_HARMFUL_SPELL;
        }
        if ((attributes & ATTR_ON_NEXT_SWING) != 0) {
            harms |= DEAL_SWING;
            harmed |= TAKE_SWING;
        }
        int helps = damageClass == CLASS_MELEE || damageClass == CLASS_RANGED ? harms
                : ability ? DEAL_HELPFUL_ABILITY : DEAL_HELPFUL_SPELL;
        int helped = damageClass == CLASS_MELEE || damageClass == CLASS_RANGED ? harmed
                : ability ? TAKE_HELPFUL_ABILITY : TAKE_HELPFUL_SPELL;
        boolean deaf = (attributesEx3 & ATTR_EX3_SUPPRESS_TARGET_PROCS) != 0;
        boolean silent = (attributesEx3 & ATTR_EX3_SUPPRESS_CASTER_PROCS) != 0;
        return new Cause(silent ? 0 : harms, deaf ? 0 : harmed, silent ? 0 : helps, deaf ? 0 : helped, (attributesEx3 & ATTR_EX3_NOT_A_PROC) != 0);
    }

    /**
     * Effect {@code index} of {@code rule} answers this blow. {@code spell} is null for a swing; {@code family} and
     * {@code familyFlags} are those of the spell.
     */
    static boolean answers(Rule rule, int index, Procs.Blow blow, int flags, SpellRules.Row spell) {
        Event event = rule.event();
        if ((flags & rule.when()) == 0 || !hearsTick(rule.when(), blow, flags, spell)) {
            return false;
        }
        if ((rule.when() & KILL) != 0) {
            return true;
        }
        if (event.school() != 0
                && (event.school() & (blow.spell() == null ? NORMAL_SCHOOL : blow.spell().school())) == 0) {
            return false;
        }
        if (blow.spell() != null && event.family() != 0 && event.family() != spell.family()) {
            return false;
        }
        boolean landed = (blow.ex() & (HIT | CRIT)) != 0;
        if (event.ex() == 0 ? !landed : (event.ex() & (EVEN_WITHOUT_DAMAGE | blow.ex())) == 0) {
            return false;
        }
        if (blow.spell() == null) {
            return true;
        }
        if (event.masks()[index] != 0) {
            return (event.masks()[index] & spell.familyFlags()) != 0;
        }
        long own = event.school() != 0 ? 0L : rule.effects().get(index).family();
        if (own != 0) {
            return (own & spell.familyFlags()) != 0;
        }
        return (event.ex() & EVEN_WITHOUT_DAMAGE) != 0 || (event.ex() & ~(HIT | CRIT) & blow.ex()) != 0
                || blow.amount() > 0 || (blow.ex() & ABSORB) != 0;
    }

    /**
     * SpellMgr::IsSpellProcEventCanTriggeredBy: what waits for ticks and for harm hears only ticks that hurt, what waits
     * for ticks and for help only ticks that heal, and what waits for ticks alone hears both when it is the one who
     * deals them.
     */
    private static boolean hearsTick(int when, Procs.Blow blow, int flags, SpellRules.Row spell) {
        boolean heals = (blow.ex() & HEALING_TICK) != 0;
        if ((flags & when & DEAL_PERIODIC) != 0) {
            return when == DEAL_PERIODIC ? !heals || spell.family() != 0
                    : (when & (heals ? DEAL_HELPFUL_SPELL | DEAL_HELPFUL_ABILITY
                            : DEAL_HARMFUL_SPELL | DEAL_HARMFUL_ABILITY)) != 0;
        }
        if ((flags & when & TAKE_PERIODIC) != 0) {
            return when == TAKE_PERIODIC ? !heals : (when & (heals ? TAKE_HELPFUL_SPELL | TAKE_HELPFUL_ABILITY
                    : TAKE_HARMFUL_SPELL | TAKE_HARMFUL_ABILITY)) != 0;
        }
        return true;
    }

    /** Buffs in {@code mods} end after a cast, not after a blow. */
    void load(Connection c, SpellMods mods) {
        Map<Integer, Event> events = new HashMap<>();
        try (Statement st = c.createStatement(); ResultSet rs = st.executeQuery("SELECT * FROM spell_proc_event")) {
            while (rs.next()) {
                int flags = SpellTemplateLoader.sqlInt(rs, "procFlags");
                events.put(rs.getInt("entry"), new Event(rs.getInt("SchoolMask"), rs.getInt("SpellFamilyName"),
                        new long[] {mask(rs, 0), mask(rs, 1), mask(rs, 2)}, flags == TICKS_AND_TAKEN ? DEAL_PERIODIC : flags,
                        SpellTemplateLoader.sqlInt(rs, "procEx"), rs.getFloat("ppmRate"), rs.getFloat("CustomChance"),
                        rs.getInt("Cooldown") * 1000));
            }
        } catch (Exception e) {
            log.warn("spell_proc_event not loaded, procs follow spell_template alone: {}", e.getMessage());
        }
        try (Statement st = c.createStatement();
             ResultSet rs = st.executeQuery("SELECT * FROM spell_template WHERE 42 IN (EffectApplyAuraName1, "
                     + "EffectApplyAuraName2, EffectApplyAuraName3) OR 43 IN (EffectApplyAuraName1, "
                     + "EffectApplyAuraName2, EffectApplyAuraName3) OR 231 IN (EffectApplyAuraName1, "
                     + "EffectApplyAuraName2, EffectApplyAuraName3) OR Id IN (" + DummyProcs.ids() + ")")) {
            while (rs.next()) {
                put(read(rs, events));
            }
        } catch (Exception e) {
            log.warn("procs not loaded, trinkets and talents do not answer blows: {}", e.getMessage());
        }
        shareAmongRanks(rules, events);
        Set<Integer> cast = new TreeSet<>();
        rules.values().forEach(r -> r.effects().stream().filter(Effect::casts).forEach(x -> cast.add(x.spell())));
        try (Statement st = c.createStatement();
             ResultSet rs = st.executeQuery("SELECT * FROM spell_template WHERE ProcCharges > 0 AND ProcFlags <> 0")) {
            while (rs.next()) {
                Rule rule = read(rs, events);
                boolean ofOneCast = mods.knows(rule.id());
                if (!ofOneCast && (EarthShields.is(rule.id()) || cast.contains(rule.id()) || rules.containsKey(rule.id())
                        || rule.effects().stream().anyMatch(x -> COUNTED.contains(x.aura())))) {
                    putSpent(rule);
                }
            }
        } catch (Exception e) {
            log.warn("proc charges not loaded: {}", e.getMessage());
        }
        shareAmongRanks(spent, events);
        try (Statement st = c.createStatement();
             ResultSet rs = st.executeQuery("SELECT Id, DmgClass, Attributes, AttributesEx2, AttributesEx3 "
                     + "FROM spell_template")) {
            while (rs.next()) {
                causes.put(rs.getInt(1), cause(rs.getInt(2), SpellTemplateLoader.sqlInt(rs, "Attributes"),
                        SpellTemplateLoader.sqlInt(rs, "AttributesEx2"),
                        SpellTemplateLoader.sqlInt(rs, "AttributesEx3")));
            }
        } catch (Exception e) {
            log.warn("kinds of spells not loaded for procs: {}", e.getMessage());
        }
    }

    /**
     * spell_proc_event names the first rank of a class spell or talent; the others follow it. Two classes can have a
     * talent of the same name, such as Mace Specialization, so a rank follows the nearest first rank below it.
     */
    private static void shareAmongRanks(Map<Integer, Rule> rules, Map<Integer, Event> events) {
        Map<String, java.util.TreeMap<Integer, Event>> first = new HashMap<>();
        rules.values().stream().filter(r -> r.rank() == 1).forEach(r ->
                first.computeIfAbsent(talent(r), k -> new java.util.TreeMap<>()).put(r.id(), r.event()));
        rules.replaceAll((id, r) -> {
            Map.Entry<Integer, Event> head = events.containsKey(id) || r.rank() <= 1 ? null
                    : first.getOrDefault(talent(r), new java.util.TreeMap<>()).floorEntry(id);
            return head == null ? r : r.with(head.getValue());
        });
    }

    /** The second rank of Second Wind also has the flag for ticks; no other handled dummy shares its name. */
    private static String talent(Rule r) {
        return DummyProcs.handles(r.id()) ? r.line() : r.line() + r.flags();
    }

    static int rank(String text) {
        return text != null && text.matches("Rank \\d+") ? Integer.parseInt(text.substring(5)) : 0;
    }

    private static long mask(ResultSet rs, int effect) throws SQLException {
        return rs.getBigDecimal("SpellFamilyMask" + effect).longValue();
    }

    private static Rule read(ResultSet rs, Map<Integer, Event> events) throws SQLException {
        List<Effect> effects = new java.util.ArrayList<>();
        for (int i = 1; i <= EFFECTS; i++) {
            effects.add(new Effect(rs.getInt("EffectApplyAuraName" + i), rs.getInt("EffectTriggerSpell" + i),
                    SpellTemplateLoader.sqlInt(rs, "EffectBasePoints" + i)
                            + SpellTemplateLoader.sqlInt(rs, "EffectBaseDice" + i),
                    Integer.toUnsignedLong(SpellTemplateLoader.sqlInt(rs, "EffectItemType" + i))));
        }
        int id = rs.getInt("Id");
        return new Rule(id, rs.getString("SpellName") + ":" + rs.getInt("SpellFamilyName"),
                rank(rs.getString("Rank1")), (SpellTemplateLoader.sqlInt(rs, "Attributes") & ATTR_PASSIVE) != 0,
                SpellTemplateLoader.sqlInt(rs, "ProcFlags"), rs.getInt("ProcChance"), rs.getInt("ProcCharges"),
                SpellTemplateLoader.sqlInt(rs, "AttributesEx3"), rs.getInt("EquippedItemClass"),
                SpellTemplateLoader.sqlInt(rs, "EquippedItemSubClassMask"), List.copyOf(effects),
                events.getOrDefault(id, Event.NONE));
    }
}
