package org.tbc.world.spell;

import org.tbc.world.entity.Player;
import org.tbc.world.entity.Unit;
import org.tbc.world.spell.SpellEngine.SpellInfo;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.Optional;

/**
 * Spell::EffectTriggerSpell: an effect that casts a second spell, such as the stun of Intercept. That spell is a cast of
 * its own, free and without cooldown. Who sends its packets depends on the caster, so the cast in progress sets the
 * {@link Caster}.
 */
public final class TriggeredSpells {
    private static final int ATTR_EX3_REQUIRES_OFFHAND_WEAPON = 0x01000000;
    private static final int FAMILY_ROGUE = 8;
    private static final long FLAG_VANISH = 0x800L;
    private static final List<Integer> STEALTH = List.of(1784, 1785, 1786, 1787);
    /** Combustion: its bonus grows per hit and ends after three crits, which nothing here counts. */
    private static final int COMBUSTION_BONUS = 28682;

    /** Holy Nova: the half that hurts brings the half that heals, rank by rank (Spell::prepareDataForTriggerSystem). */
    private static final Map<Integer, Integer> PARTNERS = Map.of(15237, 23455, 15430, 23458, 15431, 23459,
            27799, 27803, 27800, 27804, 27801, 27805, 25331, 25329);

    /** How the cast in progress lets a second spell land. */
    @FunctionalInterface
    public interface Caster {
        /** Returns the damage. */
        int cast(Unit target, SpellInfo spell);
    }

    /** A triggered spell that lands once the first one is done. */
    public record Later(Unit target, SpellInfo spell) {
    }

    private Caster caster;

    /** Sets who casts from now on, and returns who did so far. Null: the effects land without packets. */
    public Caster castBy(Caster how) {
        Caster before = caster;
        caster = how;
        return before;
    }

    /** The spell that always goes along with {@code spell}. */
    Optional<SpellInfo> partner(SpellEngine e, int spell) {
        return Optional.ofNullable(PARTNERS.get(spell)).map(e::info);
    }

    /** The spells that {@code effects} trigger, for a caster that sends them afterwards. */
    public List<Later> collect(Runnable effects) {
        List<Later> later = new ArrayList<>();
        Caster before = castBy((target, spell) -> {
            later.add(new Later(target, spell));
            return 0;
        });
        try {
            effects.run();
        } finally {
            castBy(before);
        }
        return later;
    }

    public int trigger(SpellEngine e, Unit from, Unit target, SpellInfo by, long nowMs) {
        SpellInfo spell = e.info(by.misc());
        if (spell == null || spell.id() == by.id() || spell.id() == COMBUSTION_BONUS || !armed(e, from, spell)) {
            return 0;
        }
        int damage = cast(e, from, e.rules.auraTargets.unitFor(spell.id(), firstEffect(spell), from, target, null),
                spell, nowMs);
        if (from instanceof Player p && vanishes(e, by)) {
            stealth(e, p, nowMs);
        }
        return damage;
    }

    /** Some spells leave their first effect empty, such as the one of Vanish. */
    private static int firstEffect(SpellInfo spell) {
        return spell.effect() == 0 ? 1 : 0;
    }

    private int cast(SpellEngine e, Unit from, Unit target, SpellInfo spell, long nowMs) {
        return caster != null ? caster.cast(target, spell) : land(e, from, target, spell, nowMs);
    }

    /** Every effect of {@code spell}, without packets. */
    static int land(SpellEngine e, Unit from, Unit target, SpellInfo spell, long nowMs) {
        int damage = e.apply(from, target, spell, nowMs);
        List<SpellInfo> extras = e.extraEffectsOf(spell.id());
        for (int i = 0; extras != null && i < extras.size(); i++) {
            damage += e.apply(from, e.rules.auraTargets.unitFor(spell.id(), i + 1, from, target, null), extras.get(i),
                    nowMs);
        }
        return damage;
    }

    /** The offhand half of Mutilate, Whirlwind and Stormstrike needs a weapon in that hand. */
    private static boolean armed(SpellEngine e, Unit from, SpellInfo spell) {
        Player character = ThreatModifiers.characterOf(from);
        return character == null || character.hasOffhandWeapon()
                || (e.rules.ability(spell.id()).attributesEx3() & ATTR_EX3_REQUIRES_OFFHAND_WEAPON) == 0;
    }

    private static boolean vanishes(SpellEngine e, SpellInfo by) {
        SpellRules.Row row = e.rules.of(by.id());
        return row.family() == FAMILY_ROGUE && (row.familyFlags() & FLAG_VANISH) != 0;
    }

    /** VanishRogue::OnCast: the highest rank of Stealth the rogue knows, ready or not. */
    private void stealth(SpellEngine e, Player p, long nowMs) {
        STEALTH.stream().filter(p.spells::contains).max(Comparator.naturalOrder())
                .filter(rank -> p.auras.stream().noneMatch(a -> a.spellId() == rank))
                .map(e::info).ifPresent(rank -> cast(e, p, p, rank, nowMs));
    }
}
