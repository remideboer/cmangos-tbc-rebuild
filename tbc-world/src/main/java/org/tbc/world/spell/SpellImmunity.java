package org.tbc.world.spell;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.tbc.world.entity.Creature;
import org.tbc.world.entity.Unit;
import org.tbc.world.spell.SpellEngine.SpellInfo;

import java.sql.Connection;
import java.sql.ResultSet;
import java.sql.Statement;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * What a creature is immune to by its template: MechanicImmuneMask and SchoolImmuneMask. CMaNGOS
 * Creature::IsImmuneToSpell stops a whole spell, Creature::IsImmuneToSpellEffect only the effect with that mechanic.
 */
public final class SpellImmunity {
    private static final Logger log = LoggerFactory.getLogger(SpellImmunity.class);
    public static final int MECHANIC_SILENCE = 9;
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
    private final Map<Integer, Row> spells = new HashMap<>();
    final ImmunityPurge purge = new ImmunityPurge();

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

    /** The spell does nothing to this target, and the client shows "Immune". */
    public boolean whole(SpellEngine e, Unit caster, Unit target, SpellInfo sp) {
        if (!applies(caster, target, sp)) {
            return false;
        }
        if (toSpell((Creature) target, sp) || !toEffect((Creature) target, sp)) {
            return toSpell((Creature) target, sp);
        }
        List<SpellInfo> extras = e.extraEffectsOf(sp.id());
        return extras == null || extras.stream().allMatch(x -> toEffect((Creature) target, x));
    }

    /** This one effect does nothing to this target. */
    boolean stops(Unit caster, Unit target, SpellInfo sp) {
        return applies(caster, target, sp) && (toSpell((Creature) target, sp) || toEffect((Creature) target, sp));
    }

    private boolean applies(Unit caster, Unit target, SpellInfo sp) {
        return sp != null && target instanceof Creature c && caster != target && creatures.containsKey(c.entry)
                && !ignored(sp.id());
    }

    private boolean toSpell(Creature c, SpellInfo sp) {
        return mechanic(c.entry, spells.getOrDefault(sp.id(), PLAIN).mechanic())
                || (creatures.get(c.entry).schools() & sp.school()) != 0;
    }

    private boolean toEffect(Creature c, SpellInfo sp) {
        return spells.getOrDefault(sp.id(), PLAIN).effects().stream()
                .anyMatch(x -> x.effect() == sp.effect() && x.aura() == sp.aura() && mechanic(c.entry, x.mechanic()));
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
            log.info("loaded immunities of {} creature templates", creatures.size());
        } catch (Exception e) {
            log.warn("immunities of creatures not loaded: {}", e.getMessage());
        }
    }
}
