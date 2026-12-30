package org.tbc.world.spell;

import org.tbc.world.entity.Creature;
import org.tbc.world.entity.Player;
import org.tbc.world.entity.Unit;
import org.tbc.world.gamedata.SpellEffect;
import org.tbc.world.gamedata.SpellTemplate;
import org.tbc.world.gamedata.SpellTemplates;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * What a unit's auras, stance and talents do to the threat it causes. CMaNGOS ThreatCalcHelper::CalcThreat: the
 * SPELLMOD_THREAT modifiers of the spell, then every SPELL_AURA_MOD_THREAT for the first school of the damage.
 *
 * <p>The server does not apply the passive spell of a stance, nor learned talents, as auras. Their threat part is
 * therefore read here from the form and the known spells. A companion body uses those of its character.
 *
 * <p>Changes when: an aura, stance or talent changes threat in another way. The threat of a hit is in
 * {@link DamageThreat}, that of a heal in {@link HealThreat}.
 * <p>Works with: {@link DamageThreat} and {@link HealThreat} (pass their threat through it), {@link SpellModifiers}
 * (talents that change it), {@link SpellRules} (the family of a spell).
 */
public final class ThreatModifiers {
    private static final int EFFECTS = 3;
    private static final int AURA_MOD_THREAT = 10;
    private static final int SPELLMOD_THREAT = 2;
    private static final int ATTR_PASSIVE = 0x40;
    private static final int CLASS_ROGUE = 4;
    /** Cast on every rogue at creation (playercreateinfo_spell). */
    private static final int ROGUE_PASSIVE = 21184;
    /** SpellAuras.cpp switches the threat of Defiance off outside Defensive Stance; its Stances column is empty. */
    private static final Set<Integer> DEFIANCE = Set.of(12303, 12788, 12789);
    private static final int DEFENSIVE_ONLY = 1 << (Unit.FORM_DEFENSIVESTANCE - 1);

    private record FormPassive(int spellId, int percent) {
    }

    /** Aura::HandleShapeshiftBoosts: the passive spell of each form and its MOD_THREAT amount. */
    private static final FormPassive BEAR = new FormPassive(21178, 30);
    private static final Map<Integer, FormPassive> FORMS = Map.of(
            Unit.FORM_CAT, new FormPassive(3025, -29),
            Unit.FORM_BEAR, BEAR,
            Unit.FORM_DIREBEAR, BEAR,
            Unit.FORM_BATTLESTANCE, new FormPassive(21156, -20),
            Unit.FORM_DEFENSIVESTANCE, new FormPassive(7376, 30),
            Unit.FORM_BERSERKERSTANCE, new FormPassive(7381, -20));

    /** One effect. {@code schools} is set for a MOD_THREAT aura; {@code family} and {@code spells} for a spell modifier. */
    public record Effect(int aura, int amount, int schools, int family, long spells, int stances) {
        public static Effect percent(int amount, int schools) {
            return new Effect(AURA_MOD_THREAT, amount, schools, 0, 0L, 0);
        }

        public static Effect spellPercent(int amount, int family, long spells) {
            return new Effect(SpellModifiers.SPELLMOD_PCT, amount, 0, family, spells, 0);
        }

        Effect inStances(int mask) {
            return new Effect(aura, amount, schools, family, spells, mask);
        }

        private boolean active(int form) {
            return stances == 0 || form > 0 && (stances & 1 << (form - 1)) != 0;
        }

        private boolean changes(SpellRules.Row spell) {
            return aura != AURA_MOD_THREAT && family == spell.family() && (spells & spell.familyFlags()) != 0;
        }
    }

    private final SpellRules rules;
    private final Map<Integer, List<Effect>> passives = new HashMap<>();
    private final Map<Integer, List<Effect>> others = new HashMap<>();

    ThreatModifiers(SpellRules rules) {
        this.rules = rules;
    }

    /** A talent or class passive: counts for whoever knows it. */
    public void putPassive(int spellId, List<Effect> effects) {
        passives.put(spellId, effects);
    }

    /** Whose stance and talents count; null for an ordinary creature. */
    static Player characterOf(Unit unit) {
        return unit instanceof Player p ? p : unit instanceof Creature c ? c.representedCharacter : null;
    }

    /** A warrior is never without a stance: Player::_LoadAuras casts Battle Stance on one that has none. */
    private static int form(Unit dealer, Player character) {
        int form = dealer.shapeshiftForm();
        if (form != Unit.FORM_NONE || character == null) {
            return form;
        }
        return character.shapeshiftForm() == Unit.FORM_NONE && character.clazz == Player.CLASS_WARRIOR
                ? Unit.FORM_BATTLESTANCE : character.shapeshiftForm();
    }

    /** {@code raw} threat of {@code dealer}, after everything it wears. {@code school} is a mask, 0 for none. */
    public float scale(Unit dealer, float raw, int school, int spellId) {
        if (dealer == null || raw == 0f) {
            return 0f;
        }
        Player character = characterOf(dealer);
        int form = form(dealer, character);
        Sum sum = new Sum(rules.of(spellId), school & -school, form);
        Set<Integer> worn = new HashSet<>();
        for (Unit.Aura aura : dealer.auras) {
            if (worn.add(aura.spellId())) {
                sum.addSpellModifiers(others.get(aura.spellId()));
                sum.addSpellModifiers(passives.get(aura.spellId()));
            }
        }
        if (character != null) {
            Set<Integer> known = new HashSet<>(character.spells);
            if (character.clazz == CLASS_ROGUE) {
                known.add(ROGUE_PASSIVE);
            }
            known.removeAll(worn);
            known.forEach(id -> sum.addAll(passives.get(id)));
        }
        FormPassive passive = FORMS.get(form);
        if (passive != null && !worn.contains(passive.spellId())) {
            sum.addAura(passive.percent());
        }
        float auras = school == 0 ? 1f
                : sum.multiplier * dealer.threatMods.threatModifier(Integer.numberOfTrailingZeros(school));
        return Math.max(0f, (raw + sum.flat) * Math.max(0, sum.percent) / 100f * auras);
    }

    private static final class Sum {
        private final SpellRules.Row spell;
        private final int school;
        private final int form;
        private int flat;
        private int percent = 100;
        private float multiplier = 1f;

        private Sum(SpellRules.Row spell, int school, int form) {
            this.spell = spell;
            this.school = school;
            this.form = form;
        }

        private void addAll(List<Effect> effects) {
            addSpellModifiers(effects);
            if (effects != null) {
                effects.stream().filter(e -> e.aura == AURA_MOD_THREAT && e.active(form) && (e.schools & school) != 0)
                        .forEach(e -> addAura(e.amount));
            }
        }

        private void addSpellModifiers(List<Effect> effects) {
            if (effects == null) {
                return;
            }
            for (Effect e : effects) {
                if (!e.changes(spell) || !e.active(form)) {
                    continue;
                }
                if (e.aura == SpellModifiers.SPELLMOD_FLAT) {
                    flat += e.amount;
                } else {
                    percent += e.amount;
                }
            }
        }

        private void addAura(int amount) {
            multiplier *= (100f + amount) / 100f;
        }
    }

    void load(SpellTemplates spells, AffectedSpells affected) {
        spells.forEach(s -> read(s, affected));
    }

    private void read(SpellTemplate s, AffectedSpells affected) {
        boolean passive = (s.attributes().basic() & ATTR_PASSIVE) != 0;
        List<Effect> found = new ArrayList<>();
        for (int i = 0; i < SpellTemplate.EFFECTS; i++) {
            SpellEffect e = s.effect(i);
            boolean modifier = e.misc() == SPELLMOD_THREAT
                    && (e.aura() == SpellModifiers.SPELLMOD_FLAT || e.aura() == SpellModifiers.SPELLMOD_PCT);
            if (!modifier && (e.aura() != AURA_MOD_THREAT || !passive)) {
                continue;
            }
            Effect effect = new Effect(e.aura(), e.amount(), e.misc(), s.family().id(), affected.by(s, i),
                    s.demands().stances());
            found.add(DEFIANCE.contains(s.id()) ? effect.inStances(DEFENSIVE_ONLY) : effect);
        }
        if (!found.isEmpty()) {
            (passive ? passives : others).put(s.id(), List.copyOf(found));
        }
    }
}
