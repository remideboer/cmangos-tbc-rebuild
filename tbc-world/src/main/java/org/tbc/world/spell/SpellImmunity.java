package org.tbc.world.spell;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.tbc.world.entity.Creature;
import org.tbc.world.entity.Unit;
import org.tbc.world.spell.SpellEngine.SpellInfo;
import org.tbc.world.training.TravelDonkey;

import java.sql.Connection;
import java.sql.ResultSet;
import java.sql.Statement;
import java.util.ArrayList;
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
        List<SpellInfo> extras = e.extraEffectsOf(sp.id());
        return stops(e, caster, target, sp)
                && (extras == null || extras.stream().allMatch(x -> stops(e, caster, target, x)));
    }

    /** An interrupt, silence or stun of {@code sp} gets through to {@code target}. */
    public boolean endsCast(SpellEngine e, Unit caster, Unit target, SpellInfo sp) {
        List<SpellInfo> extras = e.extraEffectsOf(sp.id());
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

    void load(Connection c) {
        try (Statement st = c.createStatement()) {
            try (ResultSet rs = st.executeQuery("SELECT Entry, MechanicImmuneMask, SchoolImmuneMask "
                    + "FROM creature_template WHERE MechanicImmuneMask <> 0 OR SchoolImmuneMask <> 0")) {
                while (rs.next()) {
                    putCreature(rs.getInt("Entry"), SpellTemplateLoader.sqlInt(rs, "MechanicImmuneMask"),
                            SpellTemplateLoader.sqlInt(rs, "SchoolImmuneMask"));
                }
            }
            try (ResultSet rs = st.executeQuery("SELECT Id, Attributes, Mechanic, Effect1, Effect2, Effect3, "
                    + "EffectApplyAuraName1, EffectApplyAuraName2, EffectApplyAuraName3, "
                    + "EffectMechanic1, EffectMechanic2, EffectMechanic3 FROM spell_template "
                    + "WHERE Mechanic <> 0 OR EffectMechanic1 <> 0 OR EffectMechanic2 <> 0 OR EffectMechanic3 <> 0 "
                    + "OR Attributes & " + ATTR_NO_IMMUNITIES)) {
                while (rs.next()) {
                    List<Effect> effects = new ArrayList<>(3);
                    for (int i = 1; i <= 3; i++) {
                        if (rs.getInt("EffectMechanic" + i) != 0) {
                            effects.add(new Effect(rs.getInt("Effect" + i), rs.getInt("EffectApplyAuraName" + i),
                                    rs.getInt("EffectMechanic" + i)));
                        }
                    }
                    putSpell(rs.getInt("Id"),
                            (SpellTemplateLoader.sqlInt(rs, "Attributes") & ATTR_NO_IMMUNITIES) != 0,
                            rs.getInt("Mechanic"), effects.toArray(new Effect[0]));
                }
            }
            try (ResultSet rs = st.executeQuery("SELECT Id, AttributesEx FROM spell_template WHERE AttributesEx & "
                    + ImmunityPurge.ATTR_EX_PURGES)) {
                while (rs.next()) {
                    purge.note(rs.getInt("Id"), SpellTemplateLoader.sqlInt(rs, "AttributesEx"));
                }
            }
            try (ResultSet rs = st.executeQuery("SELECT Id, Dispel, AttributesEx, AttributesEx2 FROM spell_template "
                    + "WHERE Dispel <> 0 OR AttributesEx & " + AuraImmunity.ATTR_EX_PIERCES
                    + " OR AttributesEx2 & " + AuraImmunity.ATTR_EX2_PIERCES)) {
                while (rs.next()) {
                    putDispel(rs.getInt("Id"), rs.getInt("Dispel"));
                    if ((SpellTemplateLoader.sqlInt(rs, "AttributesEx") & AuraImmunity.ATTR_EX_PIERCES) != 0
                            || (SpellTemplateLoader.sqlInt(rs, "AttributesEx2") & AuraImmunity.ATTR_EX2_PIERCES) != 0) {
                        putPiercing(rs.getInt("Id"));
                    }
                }
            }
            log.info("loaded immunities of {} creature templates", creatures.size());
        } catch (Exception e) {
            log.warn("immunities of creatures not loaded: {}", e.getMessage());
        }
    }
}
