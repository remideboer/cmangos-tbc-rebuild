package org.tbc.world.spell;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.tbc.world.entity.Creature;
import org.tbc.world.entity.Unit;
import org.tbc.world.gamedata.GameData;
import org.tbc.world.gamedata.SpellTemplate;
import org.tbc.world.training.TravelDonkey;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.stream.IntStream;
import java.util.stream.Stream;

/**
 * What a unit is immune to: by its auras, see {@link AuraImmunity}, and a creature by the MechanicImmuneMask and
 * SchoolImmuneMask of its template. CMaNGOS
 * Creature::IsImmuneToSpell stops a whole spell, Creature::IsImmuneToSpellEffect only the effect with that mechanic.
 *
 * <p>Changes when: something else makes a unit immune, or a spell goes through it.
 * <p>Works with: {@link SpellRules} (asks it at a hit), {@link AuraImmunity} (the auras), {@link ImmunityPurge} (what
 * an immunity ends), {@link Diminishing} (kinds of loss of control), {@link Totems} (what a totem does not feel).
 */
public final class SpellImmunity {
    private static final Logger log = LoggerFactory.getLogger(SpellImmunity.class);
    public static final int MECHANIC_SILENCE = 9;
    public static final int MECHANIC_MOUNT = 21;
    /** SPELL_ATTR_NO_IMMUNITIES. */
    private static final int ATTR_NO_IMMUNITIES = 0x20000000;
    private static final Template NOTHING = new Template(0, 0);
    private static final Row PLAIN = new Row(false, 0, List.of());

    private record Template(int mechanics, int schools) {
    }

    /** The mechanic of one effect of a spell. */
    public record Effect(int effect, int aura, int mechanic) {
    }

    private record Row(boolean ignored, int mechanic, List<Effect> effects) {
    }

    private final Map<Integer, Template> creatures = new HashMap<>();
    /** The travel donkey is custom, so spell_template does not say that it is a mount. */
    private final Map<Integer, Row> spells = new HashMap<>(Map.of(TravelDonkey.SPELL, new Row(false, MECHANIC_MOUNT, List.of())));
    final ImmunityPurge purge = new ImmunityPurge();
    final AuraImmunity auras = new AuraImmunity(this);

    /** Both masks have bit n-1 for mechanic n, and the school mask as in spell_template. */
    public void putCreature(int entry, int mechanicMask, int schoolMask) {
        creatures.put(entry, new Template(mechanicMask, schoolMask));
    }

    public void putSpell(int spell, boolean ignoresImmunity, int mechanic, Effect... effects) {
        spells.put(spell, new Row(ignoresImmunity, mechanic, List.of(effects)));
    }

    public boolean mechanic(int creatureEntry, int mechanic) {
        return mechanic > 0 && (creatures.getOrDefault(creatureEntry, NOTHING).mechanics() & 1 << mechanic - 1) != 0;
    }

    /** No immunity stops this spell. */
    boolean ignored(int spell) {
        return spells.getOrDefault(spell, PLAIN).ignored();
    }

    int mechanicOf(int spell) {
        return spells.getOrDefault(spell, PLAIN).mechanic();
    }

    /** The mechanics of this one effect. */
    IntStream mechanicsOf(SpellInfo sp) {
        return spells.getOrDefault(sp.id(), PLAIN).effects().stream()
                .filter(x -> x.effect() == sp.effect() && x.aura() == sp.aura()).mapToInt(Effect::mechanic);
    }

    /** SpellAuraHolder::HasMechanicMask: the spell or one of its effects has a mechanic of {@code mask}. */
    boolean has(int spell, int mask) {
        Row row = spells.getOrDefault(spell, PLAIN);
        return in(row.mechanic(), mask) || row.effects().stream().anyMatch(x -> in(x.mechanic(), mask));
    }

    private static boolean in(int mechanic, int mask) {
        return mechanic > 0 && (mask & 1 << mechanic - 1) != 0;
    }

    /** Immunity {@code spell} ends the auras it protects against. */
    public void putPurge(int spell) {
        purge.note(spell, ImmunityPurge.ATTR_EX_PURGES);
    }

    /** Only Divine Shield and its like stop {@code spell}. */
    public void putPiercing(int spell) {
        auras.putPiercing(spell);
    }

    int dispelOf(int spell) {
        return auras.dispel(spell);
    }

    /** The Dispel type of {@code spell}. */
    public void putDispel(int spell, int dispel) {
        auras.putDispel(spell, dispel);
    }

    /** The spell does nothing to this target, and the client shows "Immune". Asked before it lands. */
    public boolean whole(SpellEngine e, Unit caster, Unit target, SpellInfo sp) {
        return always(e, caster, target, sp)
                || sp != null && target != null && e.rules.diminishing.whole(e, caster, target, sp);
    }

    /** {@link #whole}, apart from the diminishing returns of what already landed. */
    public boolean always(SpellEngine e, Unit caster, Unit target, SpellInfo sp) {
        if (sp == null || target == null || ignored(sp.id())) {
            return false;
        }
        if (toSpell(caster, target, sp) || auras.toSpell(e, target, sp)) {
            return true;
        }
        List<SpellInfo> extras = e.catalog.extraEffectsOf(sp.id());
        return stops(e, caster, target, sp)
                && (extras == null || extras.stream().allMatch(x -> stops(e, caster, target, x)));
    }

    /** An interrupt, silence or stun of {@code sp} gets through to {@code target}. */
    public boolean endsCast(SpellEngine e, Unit caster, Unit target, SpellInfo sp) {
        List<SpellInfo> extras = e.catalog.extraEffectsOf(sp.id());
        return !whole(e, caster, target, sp)
                && Stream.concat(Stream.of(sp), extras == null ? Stream.empty() : extras.stream())
                        .anyMatch(x -> (x.effect() == SpellEngine.EFFECT_INTERRUPT_CAST
                                || x.aura() == AuraEngine.SPELL_AURA_MOD_SILENCE
                                || x.aura() == AuraEngine.SPELL_AURA_MOD_STUN) && !stops(e, caster, target, x));
    }

    /** This one effect does nothing to this target. */
    boolean stops(SpellEngine e, Unit caster, Unit target, SpellInfo sp) {
        return Totems.refuses(e, caster, target, sp) || !ignored(sp.id()) && (toSpell(caster, target, sp) || auras.toEffect(e, target, sp)
                || caster != target && target instanceof Creature c
                        && mechanicsOf(sp).anyMatch(x -> mechanic(c.entry, x)));
    }

    /** By its template a creature never stops its own spell. */
    private boolean toSpell(Unit caster, Unit target, SpellInfo sp) {
        return caster != target && target instanceof Creature c && (mechanic(c.entry, mechanicOf(sp.id()))
                || (creatures.getOrDefault(c.entry, NOTHING).schools() & sp.school()) != 0);
    }

    void load(GameData data) {
        for (var kind : data.creatures().kinds()) {
            if (kind.immuneMechanics() != 0 || kind.immuneSchools() != 0) {
                putCreature(kind.entry(), kind.immuneMechanics(), kind.immuneSchools());
            }
        }
        for (SpellTemplate s : data.spells()) {
            boolean ignores = (s.attributes().basic() & ATTR_NO_IMMUNITIES) != 0;
            Effect[] effects = s.effects().stream().filter(e -> e.mechanic() != 0)
                    .map(e -> new Effect(e.kind(), e.aura(), e.mechanic())).toArray(Effect[]::new);
            if (ignores || s.mechanic() != 0 || effects.length > 0) {
                putSpell(s.id(), ignores, s.mechanic(), effects);
            }
            int ex = s.attributes().ex();
            if ((ex & ImmunityPurge.ATTR_EX_PURGES) != 0) {
                purge.note(s.id(), ex);
            }
            boolean pierces = (ex & AuraImmunity.ATTR_EX_PIERCES) != 0
                    || (s.attributes().ex2() & AuraImmunity.ATTR_EX2_PIERCES) != 0;
            if (s.dispel() != 0 || pierces) {
                putDispel(s.id(), s.dispel());
            }
            if (pierces) {
                putPiercing(s.id());
            }
        }
        log.info("loaded immunities of {} creature templates", creatures.size());
    }
}
