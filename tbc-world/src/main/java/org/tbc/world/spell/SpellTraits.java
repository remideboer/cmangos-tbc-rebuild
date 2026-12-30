package org.tbc.world.spell;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.tbc.world.combat.CritRules;
import org.tbc.world.combat.Versus;
import org.tbc.world.entity.Creature;
import org.tbc.world.entity.Player;
import org.tbc.world.entity.Unit;
import org.tbc.world.net.wow8606.UpdateFields;
import org.tbc.world.training.FreeEquipment;
import org.tbc.world.training.TravelDonkey;

import java.sql.Connection;
import java.sql.ResultSet;
import java.sql.Statement;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;

/**
 * Whether a spell can crit and how haste works on it, by its damage class and attributes in spell_template.
 *
 * <p>Changes when: spells crit or speed up in another way.
 * <p>Works with: {@link CritRules} (chance and damage), {@link SpellMods} (talents), {@link MeleeAbility},
 * {@link Reflection} and {@link SpellResists} (ask it), {@link FreeEquipment} (untrained gear lowers the chance).
 */
public final class SpellTraits {
    private static final Logger log = LoggerFactory.getLogger(SpellTraits.class);

    /** SpellDmgClass. */
    public static final int MAGIC = 1;
    public static final int MELEE = 2;
    public static final int RANGED = 3;
    private static final int ATTR_USES_RANGED_SLOT = 0x2;
    private static final int ATTR_IS_ABILITY = 0x10;
    private static final int ATTR_IS_TRADESKILL = 0x20;
    private static final int ATTR_EX2_CANT_CRIT = 0x20000000;
    private static final int ATTR_EX2_KEEPS_SWING_TIMERS = 0x20000;
    private static final int ATTR_EX5_HASTE_AFFECTS_PERIODIC = 0x2000;
    private static final int ATTR_EX3_IGNORE_CASTER_MODIFIERS = 0x20000000;
    /** Base crit chance of a creature that fights for a player. */
    static final float CREATURE_CRIT = 5f;
    /** Hunter Ranged spells need cast time + 0.5s to reflect tooltips. */
    private static final int AIM_MS = 500;
    private static final int SCHOOLS = 7;
    private static final int GCD_MS = 1500;
    private static final int MIN_GCD_MS = 1000;

    public record Trait(int damageClass, int attributes, int attributesEx2, int attributesEx3) {
        private boolean has(int attribute) {
            return (attributes & attribute) != 0;
        }
    }

    /** For an engine without spell_template. */
    private static final Trait PLAIN = new Trait(MAGIC, 0, 0, 0);

    private final Map<Integer, Trait> traits = new HashMap<>(
            Map.of(TravelDonkey.SPELL, new Trait(0, TravelDonkey.ATTRIBUTES, 0, 0)));
    /** SPELL_ATTR_EX5_SPELL_HASTE_AFFECTS_PERIODIC: Arcane Missiles, Mind Flay, Drain Life. */
    private final Set<Integer> hasted = new HashSet<>();
    private boolean crit;

    public void put(int spellId, Trait trait) {
        traits.put(spellId, trait);
    }

    public void putHasted(int spellId) {
        hasted.add(spellId);
    }

    /** The time between two ticks: haste shortens that of a channel, and a talent that of Fire Nova Totem. */
    int periodMs(Unit caster, SpellEngine.SpellInfo sp) {
        Unit owner = caster instanceof Creature c && c.totemOf != null ? c.totemOf : caster;
        return hastedMs(caster, sp.id(),
                SpellMods.apply(owner, sp.id(), SpellModifiers.SPELLMOD_ACTIVATION_TIME, sp.amplitudeMs()));
    }

    /** {@code ms} of a channel at the casting speed of {@code caster}; of another spell it stays as it is. */
    int hastedMs(Unit caster, int spellId, int ms) {
        return ThreatModifiers.characterOf(caster) == null || !hasted.contains(spellId) ? ms
                : (int) (ms * caster.getFloat(UpdateFields.UNIT_MOD_CAST_SPEED));
    }

    int attributes(int spellId) {
        return of(spellId).attributes();
    }

    private Trait of(int spellId) {
        return traits.getOrDefault(spellId, PLAIN);
    }

    void load(Connection c) {
        try (Statement st = c.createStatement();
             ResultSet rs = st.executeQuery(
                     "SELECT Id, DmgClass, Attributes, AttributesEx2, AttributesEx3, AttributesEx5 FROM spell_template")) {
            while (rs.next()) {
                put(rs.getInt("Id"), new Trait(rs.getInt("DmgClass"), SpellTemplateLoader.sqlInt(rs, "Attributes"),
                        SpellTemplateLoader.sqlInt(rs, "AttributesEx2"),
                        SpellTemplateLoader.sqlInt(rs, "AttributesEx3")));
                if ((SpellTemplateLoader.sqlInt(rs, "AttributesEx5") & ATTR_EX5_HASTE_AFFECTS_PERIODIC) != 0) {
                    putHasted(rs.getInt("Id"));
                }
            }
        } catch (Exception e) {
            log.warn("spell_template damage classes not loaded, every spell counts as magic: {}", e.getMessage());
        }
    }

    boolean magic(int spellId) {
        return of(spellId).damageClass() == MAGIC;
    }

    /** SPELL_ATTR_IS_ABILITY: not a spell, such as First Aid. */
    boolean isAbility(int spellId) {
        return (of(spellId).attributes() & ATTR_IS_ABILITY) != 0;
    }

    boolean ranged(int spellId) {
        return of(spellId).damageClass() == RANGED;
    }

    /** SPELL_ATTR_USES_RANGED_SLOT: a shot or throw, also one that only places a sting. */
    boolean usesRangedSlot(int spellId) {
        return of(spellId).has(ATTR_USES_RANGED_SLOT);
    }

    /** True when a spell did a critical hit since the last call. */
    public boolean takeCrit() {
        boolean was = crit;
        crit = false;
        return was;
    }

    void keepCrit(boolean was) {
        crit = was;
    }

    /** SPELL_ATTR_EX3_IGNORE_CASTER_MODIFIERS. */
    boolean ignoresCaster(int spellId) {
        return (of(spellId).attributesEx3() & ATTR_EX3_IGNORE_CASTER_MODIFIERS) != 0;
    }

    /** Unit::RollSpellCritOutcome and CalculateCritAmount. Returns {@code base} with the talents of the caster, or more after a critical hit. */
    int damage(SpellEngine engine, Unit caster, Unit victim, SpellEngine.SpellInfo sp, int base) {
        int damage = engine.rules.watchers.damage(engine, caster, victim, sp,
                SpellMods.apply(caster, sp.id(), SpellModifiers.SPELLMOD_DAMAGE, base));
        damage = caster == null ? damage : (int) (damage * Versus.multiplier(caster, victim, sp.school()));
        CritRules.Blow blow = ranged(sp.id()) ? CritRules.Blow.RANGED : CritRules.Blow.SPELL;
        float chance = chance(caster, sp);
        if (chance <= 0f) {
            return damage;
        }
        chance += CritRules.chance(victim, blow, sp.school()) + engine.rules.watchers.crit(engine, caster, victim, sp);
        if (blow == CritRules.Blow.RANGED) {
            chance += caster.level - victim.level;
        }
        if (engine.missRoll.getAsDouble() * 100 >= chance) {
            return damage;
        }
        crit = true;
        return CritRules.damage(caster, victim, damage, 
                SpellMods.critMultiplier(caster, sp.id(), blow == CritRules.Blow.RANGED ? 2f : 1.5f), blow, sp.school());
    }

    /** Unit::GetCritChance: only players and what fights for them crit with spells. 0 when this spell never does. */
    float chance(Unit caster, SpellEngine.SpellInfo sp) {
        Trait trait = of(sp.id());
        if (caster == null || (trait.attributesEx2() & ATTR_EX2_CANT_CRIT) != 0
                || trait.damageClass() != MAGIC && trait.damageClass() != RANGED) {
            return 0f;
        }
        if (caster instanceof Creature c && c.totemOf != null) {
            return chance(c.totemOf, sp);
        }
        Player player = caster.holder();
        if (player == null) {
            return caster.playerControlled() ? CREATURE_CRIT + schoolCrit(caster, sp)
                    + (float) SpellMods.crit(caster, sp.id()) : 0f;
        }
        if (trait.damageClass() == RANGED) {
            return player.getFloat(UpdateFields.PLAYER_RANGED_CRIT_PERCENTAGE)
                    + ((float) SpellMods.crit(caster, sp.id()) + (caster == player ? 0f : caster.critChanceBonus()))
                    * FreeEquipment.crit(player, Unit.RANGED_ATTACK);
        }
        float best = 0f;
        for (int school = 0; school < SCHOOLS; school++) {
            if ((sp.school() & 1 << school) != 0) {
                best = Math.max(best, player.getFloat(UpdateFields.PLAYER_SPELL_CRIT_PERCENTAGE1 + school));
            }
        }
        return best + ((float) SpellMods.crit(caster, sp.id()) + (caster == player ? 0f : schoolCrit(caster, sp)))
                * FreeEquipment.crit(player);
    }

    /** Aura 57 on a pet or companion, such as Demonic Tactics. */
    private static float schoolCrit(Unit caster, SpellEngine.SpellInfo sp) {
        float best = 0f;
        for (int school = 0; school < SCHOOLS; school++) {
            if ((sp.school() & 1 << school) != 0) {
                best = Math.max(best, caster.spellCritChance(school));
            }
        }
        return best;
    }

    /** Player::AddCooldown: a shot or throw also waits for the weapon, unless it leaves the swing timers alone. */
    int weaponWaitMs(Player caster, SpellEngine.SpellInfo sp) {
        Trait trait = of(sp.id());
        return trait.has(ATTR_USES_RANGED_SLOT) && (trait.attributesEx2() & ATTR_EX2_KEEPS_SWING_TIMERS) == 0
                ? caster.getInt(UpdateFields.UNIT_FIELD_RANGEDATTACKTIME) : 0;
    }

    /** GetSpellCastTime: haste and slows change the time of a spell; a shot goes with the speed of the bow. */
    public int castMs(Unit caster, SpellEngine.SpellInfo sp) {
        Trait trait = of(sp.id());
        int base = SpellMods.apply(caster, sp.id(), SpellModifiers.SPELLMOD_CASTING_TIME,
                sp.castTimeMs() + (trait.has(ATTR_USES_RANGED_SLOT) ? AIM_MS : 0));
        if (!trait.has(ATTR_IS_ABILITY | ATTR_IS_TRADESKILL)
                && (trait.attributesEx3() & ATTR_EX3_IGNORE_CASTER_MODIFIERS) == 0) {
            return Math.max(0, (int) (base * caster.getFloat(UpdateFields.UNIT_MOD_CAST_SPEED)));
        }
        if (trait.has(ATTR_USES_RANGED_SLOT) && caster.holder() != null) {
            return Math.max(0, (int) (base * caster.holder().attackTimes.factor(Unit.RANGED_ATTACK)));
        }
        return Math.max(0, base);
    }

    /** Player::AddGCD: haste shortens the wait after a spell to one second at least. */
    int gcdMs(Player caster, SpellEngine.SpellInfo sp) {
        Trait trait = of(sp.id());
        if (sp.gcdMs() != GCD_MS || trait.damageClass() == MELEE || trait.damageClass() == RANGED
                || trait.has(ATTR_USES_RANGED_SLOT | ATTR_IS_ABILITY)) {
            return sp.gcdMs();
        }
        int hasted = (int) (GCD_MS * caster.getFloat(UpdateFields.UNIT_MOD_CAST_SPEED));
        return Math.min(GCD_MS, Math.max(MIN_GCD_MS, hasted));
    }
}
