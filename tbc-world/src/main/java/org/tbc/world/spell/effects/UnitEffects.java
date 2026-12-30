package org.tbc.world.spell.effects;

import static org.tbc.world.spell.SpellEngine.EFFECT_ADD_COMBO_POINTS;
import static org.tbc.world.spell.SpellEngine.EFFECT_ADD_EXTRA_ATTACKS;
import static org.tbc.world.spell.SpellEngine.EFFECT_DISPEL;
import static org.tbc.world.spell.SpellEngine.EFFECT_DISPEL_MECHANIC;
import static org.tbc.world.spell.SpellEngine.EFFECT_DISTRACT;
import static org.tbc.world.spell.SpellEngine.EFFECT_ENERGIZE;
import static org.tbc.world.spell.SpellEngine.EFFECT_ENERGIZE_PCT;
import static org.tbc.world.spell.SpellEngine.EFFECT_ENVIRONMENTAL_DAMAGE;
import static org.tbc.world.spell.SpellEngine.EFFECT_HEALTH_LEECH;
import static org.tbc.world.spell.SpellEngine.EFFECT_HEAL_MAX_HEALTH;
import static org.tbc.world.spell.SpellEngine.EFFECT_HEAL_MECHANICAL;
import static org.tbc.world.spell.SpellEngine.EFFECT_HEAL_PCT;
import static org.tbc.world.spell.SpellEngine.EFFECT_INSTAKILL;
import static org.tbc.world.spell.SpellEngine.EFFECT_INTERRUPT_CAST;
import static org.tbc.world.spell.SpellEngine.EFFECT_NORMALIZED_WEAPON_DMG;
import static org.tbc.world.spell.SpellEngine.EFFECT_POWER_BURN;
import static org.tbc.world.spell.SpellEngine.EFFECT_POWER_DRAIN;
import static org.tbc.world.spell.SpellEngine.EFFECT_RESURRECT;
import static org.tbc.world.spell.SpellEngine.EFFECT_RESURRECT_NEW;
import static org.tbc.world.spell.SpellEngine.EFFECT_SELF_RESURRECT;
import static org.tbc.world.spell.SpellEngine.EFFECT_SPIRIT_HEAL;
import static org.tbc.world.spell.SpellEngine.EFFECT_STEAL_BENEFICIAL_BUFF;
import static org.tbc.world.spell.SpellEngine.EFFECT_WEAPON_PERCENT_DAMAGE;

import org.tbc.world.entity.Player;
import org.tbc.world.entity.Unit;
import org.tbc.world.net.wow8606.UpdateFields;
import org.tbc.world.spell.AuraEngine;
import org.tbc.world.spell.ComboPoints;
import org.tbc.world.spell.ItemUses;
import org.tbc.world.spell.Rebirth;
import org.tbc.world.spell.SpellDispel;
import org.tbc.world.spell.SpellEngine;
import org.tbc.world.spell.SpellEngine.SpellInfo;

/**
 * Effects on the life and power of a unit, on its weapon blows, and on the auras and casts that it loses.
 *
 * <p>Changes when: another effect that works on a unit gets a class of its own, or one of these works in another way.
 * <p>Works with: {@link EffectTable} (finds the class for an effect), {@link SpellDispel} (dispels and steals),
 * {@link Rebirth} (brings back to life).
 */
public final class UnitEffects {

    private UnitEffects() {
    }

    static void register(EffectTable t) {
        t.register(EFFECT_INSTAKILL, (e, caster, target, sp, now) -> {
            instakill(target);
            return 0;
        });
        t.register(EFFECT_HEALTH_LEECH, (e, caster, target, sp, now) -> e.rules.drains.health(e, caster, target, sp));
        t.register(EFFECT_POWER_DRAIN, (e, caster, target, sp, now) -> {
            e.rules.drains.power(e, caster, target, sp);
            return 0;
        });
        t.register(EFFECT_ADD_COMBO_POINTS, (e, caster, target, sp, now) -> {
            addComboPoints(caster, target, EffectAmount.of(sp));
            return 0;
        });
        t.register(EFFECT_INTERRUPT_CAST, (e, caster, target, sp, now) -> {
            e.rules.interrupts.interrupt(e, target, sp, now);
            return 0;
        });
        t.register(EFFECT_ADD_EXTRA_ATTACKS, (e, caster, target, sp, now) -> {
            addExtraAttacks(target, EffectAmount.of(sp));
            return 0;
        });
        t.register(EFFECT_RESURRECT, (e, caster, target, sp, now) -> {
            Rebirth.offer(e, caster, target, sp, EffectAmount.of(sp));
            return 0;
        });
        t.register(EFFECT_RESURRECT_NEW, (e, caster, target, sp, now) -> {
            Rebirth.offer(e, caster, target, sp, EffectAmount.of(sp));
            return 0;
        });
        t.register(EFFECT_SPIRIT_HEAL, (e, caster, target, sp, now) -> {
            spiritHeal(target, sp.id());
            return 0;
        });
        t.register(EFFECT_ENVIRONMENTAL_DAMAGE,
                (e, caster, target, sp, now) -> environmentalDamage(caster, EffectAmount.of(sp)));
        t.register(EFFECT_POWER_BURN, (e, caster, target, sp, now) -> e.rules.drains.burn(e, caster, target, sp));
        t.register(EFFECT_HEAL_PCT, (e, caster, target, sp, now) -> {
            healPct(e, caster, target, sp, EffectAmount.of(sp));
            return 0;
        });
        t.register(EFFECT_ENERGIZE_PCT, (e, caster, target, sp, now) -> {
            energizePct(target, EffectAmount.of(sp), sp.misc());
            return 0;
        });
        t.register(EFFECT_SELF_RESURRECT, (e, caster, target, sp, now) -> {
            Rebirth.self(e, caster, sp);
            return 0;
        });
        t.register(EFFECT_HEAL_MECHANICAL, (e, caster, target, sp, now) -> {
            healMechanical(e, caster, target, sp, EffectAmount.of(sp));
            return 0;
        });
        t.register(EFFECT_WEAPON_PERCENT_DAMAGE,
                (e, caster, target, sp, now) -> weaponPercentDamage(caster, target, EffectAmount.of(sp)));
        t.register(EFFECT_NORMALIZED_WEAPON_DMG,
                (e, caster, target, sp, now) -> normalizedWeaponDamage(caster, target));
        t.register(EFFECT_DISTRACT, (e, caster, target, sp, now) -> {
            float destX = caster != null ? caster.x : target.x;
            float destY = caster != null ? caster.y : target.y;
            distract(target, destX, destY);
            return 0;
        });
        t.register(EFFECT_DISPEL, (e, caster, target, sp, now) -> {
            SpellDispel.cast(e, caster, target, sp, now);
            return 0;
        });
        t.register(EFFECT_DISPEL_MECHANIC, (e, caster, target, sp, now) -> {
            SpellDispel.mechanic(e, caster, target, sp, now);
            return 0;
        });
        t.register(EFFECT_STEAL_BENEFICIAL_BUFF, (e, caster, target, sp, now) -> {
            SpellDispel.steal(e, caster, target, sp, now);
            return 0;
        });
        t.register(EFFECT_HEAL_MAX_HEALTH, (e, caster, target, sp, now) -> {
            // CMaNGOS EffectHealMaxHealth: Lay on Hands is worth the caster's own maximum health.
            healMechanical(e, caster, target, sp, caster.maxHealth());
            return 0;
        });
        t.register(EFFECT_ENERGIZE, (e, caster, target, sp, now) -> {
            energize(target, ItemUses.potion(e, caster, sp, Math.max(1, (sp.minDmg() + sp.maxDmg()) / 2)), sp.misc());
            return 0;
        });
    }

    /** Effect 1 — SPELL_EFFECT_INSTAKILL. CMaNGOS EffectInstaKill: skip if dead, DealDamage INSTAKILL. */
    public static void instakill(Unit target) {
        if (target == null || !target.alive()) {
            return;
        }
        target.setHealth(0);
    }

    /** Effect 80 — SPELL_EFFECT_ADD_COMBO_POINTS. CMaNGOS EffectAddComboPoints. */
    public static void addComboPoints(Unit caster, Unit target, int count) {
        ComboPoints.add(caster, target, count);
    }

    /** Effect 19 — SPELL_EFFECT_ADD_EXTRA_ATTACKS. CMaNGOS m_extraAttacks += damage, cap 5. */
    public static void addExtraAttacks(Unit target, int count) {
        if (target == null) {
            return;
        }
        target.addExtraAttacks(count);
    }

    /**
     * Effect 117 — SPELL_EFFECT_SPIRIT_HEAL. CMaNGOS ResurrectPlayer(1.0f). Spirit Heal
     * 22012 requires Waiting to Resurrect 2584. Hunter/warlock pet restore is later.
     */
    public static void spiritHeal(Unit target, int spellId) {
        if (!(target instanceof Player p)) {
            return;
        }
        if (p.alive()) {
            return;
        }
        if (spellId == 22012 && !p.hasAura(2584)) {
            return;
        }
        p.setGhost(false);
        p.setHealth(p.maxHealth());
    }

    /**
     * Effect 7 — SPELL_EFFECT_ENVIRONMENTAL_DAMAGE. CMaNGOS damages the player caster (GO fire).
     */
    public static int environmentalDamage(Unit caster, int amount) {
        if (!(caster instanceof Player p) || !p.alive() || amount <= 0) {
            return 0;
        }
        int dealt = Math.min(amount, p.health());
        p.setHealth(p.health() - dealt);
        return dealt;
    }

    /** Effect 136 — SPELL_EFFECT_HEAL_PCT. CMaNGOS: living target, maxHealth * damage / 100. */
    public static void healPct(SpellEngine e, Unit caster, Unit target, SpellInfo sp, int pct) {
        if (target == null || !target.alive() || pct <= 0) {
            return;
        }
        e.rules.healThreat.land(caster, target, target.maxHealth() * pct / 100, false, sp);
    }

    /** Effect 137 — SPELL_EFFECT_ENERGIZE_PCT. CMaNGOS: matching power, gain = damage * max / 100. */
    public static void energizePct(Unit target, int pct, int powerType) {
        if (target == null || !target.alive() || pct <= 0) {
            return;
        }
        if (powerType >= 0 && powerType < AuraEngine.MAX_POWERS) {
            energize(target, target.getInt(UpdateFields.UNIT_FIELD_MAXPOWER1 + powerType) * pct / 100, powerType);
        }
    }

    /**
     * Effect 75 — SPELL_EFFECT_HEAL_MECHANICAL. CMaNGOS EffectHealMechanical: living
     * unitTarget, heal by damage (creature type is targeting). Mechanical Patch Kit 15057.
     */
    public static void healMechanical(SpellEngine e, Unit caster, Unit target, SpellInfo sp, int amount) {
        if (target == null || !target.alive() || amount <= 0) {
            return;
        }
        e.rules.healThreat.land(caster, target, amount, false, sp);
    }

    /**
     * Effect 31 — SPELL_EFFECT_WEAPON_PERCENT_DAMAGE. CMaNGOS CalculateDamage × (damage/100).
     * Backstab 53 Rank 1 is 150% of weapon average.
     */
    public static int weaponPercentDamage(Unit caster, Unit target, int pct) {
        if (caster == null || target == null || !target.alive() || pct <= 0) {
            return 0;
        }
        float min = caster.getFloat(UpdateFields.UNIT_FIELD_MINDAMAGE);
        float max = caster.getFloat(UpdateFields.UNIT_FIELD_MAXDAMAGE);
        int weapon = Math.max(1, (int) ((min + max) / 2f));
        int dmg = org.tbc.world.combat.Armor.reduce(caster, target, Math.max(1, weapon * pct / 100));
        target.setHealth(target.health() - dmg);
        return dmg;
    }

    /**
     * Effect 121 — SPELL_EFFECT_NORMALIZED_WEAPON_DMG. CMaNGOS CalculateDamage(normalized).
     * Without weapon DBC swing times this is the weapon average. Sinister Strike 1752 Rank 1.
     */
    public static int normalizedWeaponDamage(Unit caster, Unit target) {
        return weaponPercentDamage(caster, target, 100);
    }

    /**
     * Effect 69 — SPELL_EFFECT_DISTRACT. CMaNGOS skip in-combat; SetFacingTo dest.
     * Apply uses caster xy as dest until spell targets carry a ground dest. Distract 1725.
     */
    public static void distract(Unit target, float destX, float destY) {
        if (target == null || target.inCombat) {
            return;
        }
        target.setFacingTo(destX, destY);
    }

    /** Effect 30: Unit::ModifyPower of the power that the spell names, whatever bar the target shows. */
    public static void energize(Unit target, int amount, int powerType) {
        if (target == null || !target.alive() || amount <= 0 || powerType < 0 || powerType >= AuraEngine.MAX_POWERS) {
            return;
        }
        int field = UpdateFields.UNIT_FIELD_POWER1 + powerType;
        int max = target.getInt(UpdateFields.UNIT_FIELD_MAXPOWER1 + powerType);
        target.setInt(field, Math.max(target.getInt(field), Math.min(max, target.getInt(field) + amount)));
    }
}
