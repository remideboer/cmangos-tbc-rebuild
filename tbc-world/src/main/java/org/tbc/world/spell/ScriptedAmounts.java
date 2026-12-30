package org.tbc.world.spell;

import org.tbc.world.combat.MeleeTable;
import org.tbc.world.entity.Player;
import org.tbc.world.entity.Unit;
import org.tbc.world.net.wow8606.UpdateFields;
import org.tbc.world.spell.SpellEngine.SpellInfo;

import java.util.List;
import java.util.Objects;
import java.util.Set;

/**
 * Amounts that spell_template cannot express: they follow the caster, or what is already on the victim. CMaNGOS
 * Spell::EffectSchoolDMG and EffectWeaponDmg, and OnAuraValueCalculate and OnDamageCalculate of its class scripts.
 *
 * <p>Changes when: an amount of this kind is added or corrected.
 * <p>Works with: {@link MeleeAbility} and {@link PeriodicAuraTicks} (ask it for blows and ticks), {@link DummyProcs}
 * (numbers that belong together), {@link TriggeredSpells} (what an effect is worth), {@link MeleeTable} (the block
 * value of a shield).
 */
final class ScriptedAmounts {
    private static final int WARRIOR = 4;
    private static final int DRUID = 7;
    private static final int ROGUE = 8;
    private static final int EXPOSE_WEAKNESS = 34501;
    private static final int HOLY_STRENGTH = 20007;
    static final int BERSERKING_HASTE = 26635;
    static final int ENRAGE_ARMOR = 25503;
    private static final int DIRE_BEAR_FORM = 9634;
    private static final Set<Integer> HEROIC_STRIKE_ON_DAZED = Set.of(29707, 30324);
    private static final Set<Integer> DEVASTATE = Set.of(20243, 30016, 30022);
    /** The effect of Devastate that counts for each Sunder Armor. */
    private static final int PER_SUNDER = 2;
    static final int MOST_SUNDERS = 5;
    private static final long SUNDER_ARMOR = 0x4000L;
    private static final long SHIELD_SLAM = 0x100000000L;
    private static final long MUTILATE = 0x600000000L;
    private static final long SHRED = 0x8000L;
    static final long MANGLE_CAT = 0x40000000000L;
    private static final long MANGLE = MANGLE_CAT | 0x4000000000L;
    private static final int WARLOCK = 5;
    private static final long CORRUPTION = 0x2L;
    private static final long IMMOLATE = 0x4L;
    static final int WORSE_CORRUPTION = 37401;
    static final int WORSE_IMMOLATE = 37402;
    /** Vial of the Sunwell: every heal stores a little, and its use lets all of it go. */
    static final int VESSEL_OF_THE_NAARU = 45064;
    static final int HOLY_ENERGY = 45062;
    private static final int PER_HOLY_ENERGY = 100;
    private static final int BLEEDS = 1 << 15 - 1;
    private static final int POISON = 4;

    private ScriptedAmounts() {
    }

    /** {@code sp}, effect {@code index}, with the amount it has for this caster. */
    static SpellInfo ofCaster(Unit caster, SpellInfo sp, int index) {
        return switch (sp.id()) {
            case EXPOSE_WEAKNESS -> exactly(sp, caster.getInt(UpdateFields.UNIT_FIELD_STAT1) * worth(sp) / 100);
            case BERSERKING_HASTE -> exactly(sp, haste(caster));
            case ENRAGE_ARMOR -> index == 1 ? exactly(sp, caster.hasAura(DIRE_BEAR_FORM) ? -16 : -27) : sp;
            case VESSEL_OF_THE_NAARU -> exactly(sp, PER_HOLY_ENERGY * caster.auras.stream()
                    .filter(a -> a.spellId() == HOLY_ENERGY).mapToInt(a -> Math.max(1, a.stacks())).sum());
            // Crusader was made for level 60 and loses 4% with every level after it.
            case HOLY_STRENGTH -> caster.level <= 60 ? sp : SpellMods.withAmount(sp, faded(caster, sp.minDmg()),
                    faded(caster, sp.maxDmg()));
            default -> sp;
        };
    }

    private static int faded(Unit caster, int amount) {
        return amount * (100 - (caster.level - 60) * 4) / 100;
    }

    /** Berserking: 10% for a troll in good health, up to 30% from 40% health down. */
    private static int haste(Unit caster) {
        int health = (int) (100L * caster.health() / Math.max(1, caster.maxHealth()));
        return health <= 40 ? 30 : 10 + (100 - health) / 3;
    }

    /** What effect {@code index} of a strike does when its template says {@code amount}. */
    static int ofStrike(SpellEngine e, Unit caster, Unit target, SpellInfo sp, int index, int amount) {
        if (is(e, sp.id(), WARRIOR, SHIELD_SLAM)) {
            Player character = Procs.character(caster);
            return amount + MeleeTable.shieldBlock(character == null ? caster : character);
        }
        if (HEROIC_STRIKE_ON_DAZED.contains(sp.id()) && e.rules.shots.dazed(target)) {
            return amount + worth(sp) - 1;
        }
        return index == PER_SUNDER && devastate(sp.id()) ? amount * Math.max(1, sundersAfter(e, target)) : amount;
    }

    static boolean devastate(int spell) {
        return DEVASTATE.contains(spell);
    }

    /** How many Sunder Armors a Devastate counts, with the one it adds itself. None when it adds the first. */
    private static int sundersAfter(SpellEngine e, Unit target) {
        return target.auras.stream().filter(a -> is(e, a.spellId(), WARRIOR, SUNDER_ARMOR))
                .mapToInt(a -> Math.min(MOST_SUNDERS, Math.max(1, a.stacks()) + 1)).max().orElse(0);
    }

    /** The whole of a strike: Mutilate on a poisoned victim, and Shred and whatever makes a mangled one bleed. */
    static int onVictim(SpellEngine e, Unit target, SpellInfo sp, int amount) {
        if (is(e, sp.id(), ROGUE, MUTILATE)
                && target.auras.stream().anyMatch(a -> e.rules.immunity.dispelOf(a.spellId()) == POISON)) {
            return amount * 3 / 2;
        }
        return mangled(e, target, sp, amount);
    }

    /** Also for each tick: a Mangle helps the bleeds that were there before it. */
    static int mangled(SpellEngine e, Unit target, SpellInfo sp, int amount) {
        if (!is(e, sp.id(), DRUID, SHRED) && !e.rules.immunity.has(sp.id(), BLEEDS)) {
            return amount;
        }
        int percent = target.auras.stream().filter(a -> is(e, a.spellId(), DRUID, MANGLE))
                .map(a -> target.applied.of(a.spellId())).filter(Objects::nonNull)
                .flatMap(List::stream).mapToInt(ScriptedAmounts::worth).max().orElse(0);
        return amount * (100 + percent) / 100;
    }

    /** A tick of Corruption or Immolate on a victim that the raid set of its warlock left open to it. */
    static int worsened(SpellEngine e, Unit caster, Unit target, SpellInfo sp, int amount) {
        int by = is(e, sp.id(), WARLOCK, CORRUPTION) ? WORSE_CORRUPTION
                : is(e, sp.id(), WARLOCK, IMMOLATE) ? WORSE_IMMOLATE : 0;
        return by == 0 || target.auras.stream().noneMatch(a -> a.spellId() == by && a.casterGuid() == caster.guid)
                ? amount : amount * (100 + worth(e.info(by))) / 100;
    }

    static boolean is(SpellEngine e, int spell, int family, long flags) {
        SpellRules.Row row = e.rules.of(spell);
        return row.family() == family && (row.familyFlags() & flags) != 0;
    }

    private static int worth(SpellInfo sp) {
        return TriggeredSpells.worth(sp);
    }

    private static SpellInfo exactly(SpellInfo sp, int amount) {
        return TriggeredSpells.exactly(sp, amount);
    }
}
