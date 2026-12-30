package org.tbc.world.spell;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.tbc.world.combat.AbilityTable;
import org.tbc.world.combat.Resistance;
import org.tbc.world.entity.Creature;
import org.tbc.world.entity.Unit;
import org.tbc.world.spell.SpellEngine.SpellInfo;

import java.sql.Connection;
import java.sql.ResultSet;
import java.sql.Statement;
import java.util.HashMap;
import java.util.Map;
import java.util.Set;
import java.util.function.IntUnaryOperator;
import java.util.stream.IntStream;

/**
 * Spells that a target resists: all of it (Unit::MagicSpellHitResult, one roll for miss, resistance and talents
 * against it), or a part of the damage (Unit::CalculateDamageAbsorbAndResist).
 *
 * <p>Changes when: a spell misses or is resisted in another way.
 * <p>Works with: {@link SpellRules} (asks it at a hit), {@link Resistance} (how much a resistance stops),
 * {@link SpellTraits} (magic or not), {@link SpellMods} (talents), {@link AbilityTable} (the chance to miss with a
 * shot).
 */
public final class SpellResists {
    private static final Logger log = LoggerFactory.getLogger(SpellResists.class);
    private static final int EX3_NO_AVOIDANCE = 0x40;
    private static final int EX3_NORMAL_RANGED_ATTACK = 0x8000;
    private static final int EX3_ALWAYS_HIT = 0x40000;
    private static final int EX5_NO_PARTIAL_RESISTS = 0x00800000;
    private static final int EX5_ADD_MELEE_HIT_RATING = 0x80000000;
    private static final float BASE_MISS = 4f;
    private static final float LEAST_MISS = 1f;
    /** Every level above this one weighs more. */
    private static final int LEVELS_AT_ONE_PERCENT = 2;
    private static final int PER_LEVEL_CREATURE = 11;
    private static final int PER_LEVEL_PLAYER = 7;
    private static final int EFFECT_DUMMY = 3;
    private static final int EFFECT_PERSISTENT_AREA_AURA = 27;
    private static final Set<Integer> TRIGGERS = Set.of(32, 64, 142, 151);
    /** School and environmental damage, leech and the four weapon effects. */
    private static final Set<Integer> DAMAGE = Set.of(2, 7, 9, 17, 31, 58, 121);
    private static final Set<Integer> DUMMY_AURAS = Set.of(4, 226);
    /** Damage, leech, mana leech and damage by percent over time. */
    private static final Set<Integer> DAMAGE_AURAS = Set.of(3, 53, 64, 89);

    /** One effect: {@code a} and {@code b} say whom it lands on. */
    public record Effect(int effect, int aura, int a, int b, int mechanic) {
        private boolean counts() {
            return effect != 0 && (aura != 0 ? !DUMMY_AURAS.contains(aura)
                    : effect != EFFECT_DUMMY && !TRIGGERS.contains(effect));
        }

        private boolean direct() {
            return aura == 0 && DAMAGE.contains(effect);
        }

        private boolean damages() {
            return aura != 0 ? DAMAGE_AURAS.contains(aura) : DAMAGE.contains(effect);
        }
    }

    /** {@code whole} is IsBinarySpell: the spell lands or fails as one. */
    private record Row(int damageClass, int dispel, int mechanic, int ex3, int ex5, boolean whole, boolean ground,
                       int[] mechanics) {
    }

    /** For an engine without spell_template. */
    private static final Row BOLT = new Row(SpellTraits.MAGIC, 0, 0, 0, 0, false, false, new int[0]);

    private final Map<Integer, Row> rows = new HashMap<>();
    private int last;
    private Unit refusedBy;
    private int refused;

    public void put(int spell, int damageClass, int dispel, int mechanic, int ex3, int ex5, Effect... effects) {
        rows.put(spell, new Row(damageClass, dispel, mechanic, ex3, ex5, whole(effects),
                effects.length > 0 && effects[0].effect == EFFECT_PERSISTENT_AREA_AURA,
                IntStream.range(0, effects.length).map(i -> effects[i].mechanic).filter(m -> m != 0).toArray()));
    }

    /** IsBinarySpell: Frostbolt slows whom it hurts, so it is one; Fireball is not. */
    private static boolean whole(Effect... effects) {
        boolean direct = false;
        for (Effect x : effects) {
            if (!x.counts() || !x.direct()) {
                continue;
            }
            direct = true;
            for (Effect y : effects) {
                if (y.counts() && !y.damages() && y.a == x.a && y.b == x.b) {
                    return true;
                }
            }
        }
        return !direct && IntStream.range(0, effects.length).anyMatch(i -> effects[i].counts());
    }

    private Row of(SpellInfo sp) {
        return rows.getOrDefault(sp.id(), sp.effect() == SpellEngine.EFFECT_SCHOOL_DAMAGE ? BOLT : null);
    }

    /** One roll for the whole spell. True: nothing of it reaches the target, and the client shows "Resist". */
    public boolean whole(SpellEngine e, Unit caster, Unit target, SpellInfo sp) {
        if (sp == null || caster == null || target == null || caster == target || !target.alive()
                || e.rules.auraTargets.known(sp.id()) && !e.rules.auraTargets.harmful(sp.id())) {
            return false;
        }
        Row row = of(sp);
        if (row == null || row.damageClass != SpellTraits.MAGIC || row.ground || (row.ex3 & EX3_NO_AVOIDANCE) != 0) {
            return false;
        }
        boolean resisted = e.missRoll.getAsDouble() * 100 < chance(caster, target, sp, row);
        refusedBy = resisted ? target : null;
        refused = sp.id();
        return resisted;
    }

    /** {@code spell} did not reach {@code target}, for another reason than resistance. */
    void refuse(Unit target, int spell) {
        refusedBy = target;
        refused = spell;
    }

    /** {@code target} resisted or reflected {@code spell} when it was last cast. */
    public boolean refused(Unit target, int spell) {
        return refusedBy == target && refused == spell;
    }

    /** Unit::CalculateSpellResistChance. */
    float chance(Unit caster, Unit target, SpellInfo sp) {
        return chance(caster, target, sp, of(sp));
    }

    private static float chance(Unit caster, Unit target, SpellInfo sp, Row row) {
        float chance = miss(caster, target, sp, row);
        float percent = Resistance.percent(caster, target, sp.school(), row.whole);
        if (row.whole) {
            chance += Math.max(percent, 0f);
        } else if (caster.playerControlled()) {
            chance += Resistance.allChance(percent);
        }
        return chance + byKind(target, row);
    }

    /** What the target resists of poison, stuns and the like, in percent. */
    private static float byKind(Unit target, Row row) {
        float chance = 0f;
        if (row.dispel != 0) {
            chance += target.debuffResistanceBonus(row.dispel);
        }
        if (row.mechanic != 0) {
            chance += target.mechanicResistanceBonus(row.mechanic);
        }
        return chance + IntStream.of(row.mechanics).map(target::mechanicResistanceBonus).filter(x -> x > 0).max().orElse(0);
    }

    /** The chance, from 0 to 1, that {@code target} resists a melee ability or a shot. Armor and magic do not count. */
    double ability(Unit target, SpellInfo sp) {
        Row row = rows.get(sp.id());
        return row == null ? 0 : Math.max(0f, byKind(target, row)) / 100;
    }

    /** SPELL_ATTR_EX3_NO_AVOIDANCE: there is no roll at all. */
    boolean unavoidable(int spell) {
        Row row = rows.get(spell);
        return row != null && (row.ex3 & EX3_NO_AVOIDANCE) != 0;
    }

    /** Unit::CalculateSpellMissChance. */
    private static float miss(Unit caster, Unit target, SpellInfo sp, Row row) {
        if ((row.ex3 & EX3_ALWAYS_HIT) != 0) {
            return 0f;
        }
        if ((row.ex3 & EX3_NORMAL_RANGED_ATTACK) != 0) {
            return (float) AbilityTable.shotMissChance(caster, target) * 100f;
        }
        if (target instanceof Creature c && c.totem) {
            return 0f;
        }
        boolean melee = (row.ex5 & EX5_ADD_MELEE_HIT_RATING) != 0;
        int above = Resistance.level(target, caster) - Resistance.level(caster, target);
        float chance = (melee ? BASE_MISS + 1f : BASE_MISS) + Math.min(above, LEVELS_AT_ONE_PERCENT)
                + Math.max(above - LEVELS_AT_ONE_PERCENT, 0)
                * (target.playerControlled() ? PER_LEVEL_PLAYER : PER_LEVEL_CREATURE);
        chance -= melee ? caster.weaponHitChance(Unit.BASE_ATTACK)
                : caster.spellHitChance() + target.attackerSpellHitChanceBonus(sp.school())
                + caster.increasesSpellPctToHitBonus(sp.school())
                + (float) SpellMods.apply(caster, sp.id(), SpellModifiers.SPELLMOD_RESIST_MISS_CHANCE, 0.0);
        return Math.max(LEAST_MISS, Math.min(chance, 100f));
    }

    /** What the target resists of the damage of this spell. {@code tick}: damage over time. */
    IntUnaryOperator part(SpellEngine e, Unit caster, Unit target, SpellInfo sp, boolean tick) {
        Row row = of(sp);
        if (row != null && (row.damageClass == 0 || (row.ex5 & EX5_NO_PARTIAL_RESISTS) != 0 || row.whole && !tick)) {
            return damage -> last = 0;
        }
        return damage -> last = part(e, caster, target, sp.school(), damage,
                !tick || caster != null && !caster.playerControlled());
    }

    private static int part(SpellEngine e, Unit caster, Unit target, int school, int damage, boolean direct) {
        float percent = Resistance.percent(caster, target, school, false);
        return percent == 0f ? 0 : Resistance.resisted(percent, damage, 1 - e.missRoll.getAsDouble(), direct);
    }

    /** What the last damage lost to resistance, for its line in the log. */
    public int last() {
        return last;
    }

    public void last(int amount) {
        last = amount;
    }

    void load(Connection c) {
        try (Statement st = c.createStatement(); ResultSet rs = st.executeQuery(
                "SELECT Id, DmgClass, Dispel, Mechanic, AttributesEx3, AttributesEx5, Effect1, Effect2, Effect3, "
                        + "EffectApplyAuraName1, EffectApplyAuraName2, EffectApplyAuraName3, EffectImplicitTargetA1, "
                        + "EffectImplicitTargetA2, EffectImplicitTargetA3, EffectImplicitTargetB1, "
                        + "EffectImplicitTargetB2, EffectImplicitTargetB3, EffectMechanic1, EffectMechanic2, "
                        + "EffectMechanic3 FROM spell_template")) {
            while (rs.next()) {
                Effect[] effects = new Effect[3];
                for (int i = 0; i < effects.length; i++) {
                    int n = i + 1;
                    effects[i] = new Effect(rs.getInt("Effect" + n), rs.getInt("EffectApplyAuraName" + n),
                            rs.getInt("EffectImplicitTargetA" + n), rs.getInt("EffectImplicitTargetB" + n),
                            rs.getInt("EffectMechanic" + n));
                }
                put(rs.getInt("Id"), rs.getInt("DmgClass"), rs.getInt("Dispel"), rs.getInt("Mechanic"),
                        SpellTemplateLoader.sqlInt(rs, "AttributesEx3"),
                        SpellTemplateLoader.sqlInt(rs, "AttributesEx5"), effects);
            }
        } catch (Exception e) {
            log.warn("spell resistance not loaded, only plain damage spells can be resisted: {}", e.getMessage());
        }
    }
}
