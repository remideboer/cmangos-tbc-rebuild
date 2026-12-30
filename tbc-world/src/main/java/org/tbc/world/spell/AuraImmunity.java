package org.tbc.world.spell;

import org.tbc.world.entity.Unit;

import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.Stream;

/**
 * What the auras on a unit protect it from, such as Divine Shield, Fear Ward and Stoneform. CMaNGOS
 * Unit::IsImmuneToSpell, Unit::IsImmuneToSpellEffect and Unit::IsImmuneToDamage.
 */
final class AuraImmunity {
    /** SPELL_ATTR_EX_IMMUNITY_TO_HOSTILE_AND_FRIENDLY_EFFECTS and SPELL_ATTR_EX2_NO_SCHOOL_IMMUNITIES. */
    static final int ATTR_EX_PIERCES = 0x00010000;
    static final int ATTR_EX2_PIERCES = 0x04000000;
    private static final int MECHANIC_BANISH = 18;
    private static final int MECHANIC_INVULNERABILITY = 25;
    private static final int MECHANIC_IMMUNE_SHIELD = 29;
    /** Nothing but SPELL_ATTR_NO_IMMUNITIES gets through these. */
    private static final Set<Integer> SOLID = Set.of(MECHANIC_BANISH, MECHANIC_INVULNERABILITY, MECHANIC_IMMUNE_SHIELD);
    private static final Set<Integer> DAMAGE = Set.of(SpellEngine.EFFECT_SCHOOL_DAMAGE,
            SpellEngine.EFFECT_ENVIRONMENTAL_DAMAGE, SpellEngine.EFFECT_HEALTH_LEECH,
            SpellEngine.EFFECT_WEAPON_DAMAGE_NOSCHOOL, SpellEngine.EFFECT_WEAPON_PERCENT_DAMAGE,
            SpellEngine.EFFECT_WEAPON_DAMAGE, SpellEngine.EFFECT_NORMALIZED_WEAPON_DMG);
    /** IsSpellEffectDamage: the auras that hurt over time. */
    private static final Set<Integer> DAMAGE_OVER_TIME = Set.of(SpellEngine.SPELL_AURA_PERIODIC_DAMAGE,
            AuraEngine.SPELL_AURA_PERIODIC_LEECH, AuraEngine.SPELL_AURA_PERIODIC_MANA_LEECH,
            AuraEngine.SPELL_AURA_PERIODIC_DAMAGE_PERCENT);

    private final SpellImmunity spells;
    private final Set<Integer> piercing = new HashSet<>();
    private final Map<Integer, Integer> dispels = new HashMap<>();

    AuraImmunity(SpellImmunity spells) {
        this.spells = spells;
    }

    void putPiercing(int spell) {
        piercing.add(spell);
    }

    void putDispel(int spell, int dispel) {
        dispels.put(spell, dispel);
    }

    int dispel(int spell) {
        return dispels.getOrDefault(spell, 0);
    }

    /** No part of the spell lands. */
    boolean toSpell(SpellEngine e, Unit target, SpellInfo sp) {
        return target.immunities.isImmuneToDispel(dispel(sp.id())) || target.immunities.isImmuneToMechanic(spells.mechanicOf(sp.id()))
                || toSchool(e, target, sp);
    }

    /** This effect does not land. A spell whose own first effect made the target immune still does the rest. */
    boolean toEffect(SpellEngine e, Unit target, SpellInfo sp) {
        return target.immunities.isImmuneToEffect(sp.effect()) || target.immunities.isImmuneToAura(sp.aura())
                || spells.mechanicsOf(sp).anyMatch(target.immunities::isImmuneToMechanic)
                || toDamage(target, sp) || !target.hasAura(sp.id()) && toSchool(e, target, sp);
    }

    private static boolean toDamage(Unit target, SpellInfo sp) {
        return (sp.aura() == 0 ? DAMAGE.contains(sp.effect()) : DAMAGE_OVER_TIME.contains(sp.aura()))
                && target.immunities.isImmuneToDamage(sp.school());
    }

    /** The tick of an aura that hurts does nothing to a unit that became immune after the aura landed. */
    boolean toTick(Unit target, SpellInfo sp) {
        return DAMAGE_OVER_TIME.contains(sp.aura()) && !spells.ignored(sp.id()) && target.immunities.isImmuneToDamage(sp.school());
    }

    private boolean toSchool(SpellEngine e, Unit target, SpellInfo sp) {
        return target.immunities.isImmuneToSchool(sp.school()) && List.copyOf(target.auras).stream()
                .filter(held -> protects(e, held.spellId(), sp.school()))
                .anyMatch(held -> !(helps(e, sp) && e.rules.auraTargets.positive(held.spellId()))
                        && !pierces(e, sp, held.spellId()));
    }

    private static boolean protects(SpellEngine e, int held, int school) {
        return effects(e, held).anyMatch(x -> x.aura() == AuraEngine.SPELL_AURA_SCHOOL_IMMUNITY && (x.misc() & school) != 0);
    }

    /** Divine Shield lets a blessing or a heal through, Banish does not. */
    private static boolean helps(SpellEngine e, SpellInfo sp) {
        return !e.rules.auraTargets.harmful(sp.id()) && e.rules.auraTargets.positive(sp.id())
                && effects(e, sp.id()).noneMatch(x -> DAMAGE.contains(x.effect()));
    }

    /** CanPierceImmuneAura. */
    private boolean pierces(SpellEngine e, SpellInfo sp, int held) {
        int shield = spells.mechanicOf(held);
        return piercing.contains(sp.id()) && !SOLID.contains(shield)
                || shield != 0 && spells.purge.ends(sp.id()) && effects(e, sp.id()).anyMatch(x ->
                        x.aura() == AuraEngine.SPELL_AURA_MECHANIC_IMMUNITY_MASK && (x.misc() & 1 << shield - 1) != 0);
    }

    private static Stream<SpellInfo> effects(SpellEngine e, int spell) {
        List<SpellInfo> more = e.catalog.extraEffectsOf(spell);
        return Stream.concat(Stream.ofNullable(e.catalog.info(spell)), more == null ? Stream.empty() : more.stream());
    }
}
