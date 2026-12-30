package org.tbc.world.spell.effects;

import org.tbc.world.entity.Player;
import org.tbc.world.entity.Unit;
import org.tbc.world.spell.Rituals;
import org.tbc.world.spell.SpellEngine;
import org.tbc.world.spell.SpellInfo;

import static org.tbc.world.spell.SpellEngine.EFFECT_FORCE_CAST;
import static org.tbc.world.spell.SpellEngine.EFFECT_FORCE_CAST_WITH_VALUE;
import static org.tbc.world.spell.SpellEngine.EFFECT_SUMMON_RAF_FRIEND;
import static org.tbc.world.spell.SpellEngine.EFFECT_TRIGGER_MISSILE;
import static org.tbc.world.spell.SpellEngine.EFFECT_TRIGGER_SPELL;
import static org.tbc.world.spell.SpellEngine.EFFECT_TRIGGER_SPELL_2;
import static org.tbc.world.spell.SpellEngine.EFFECT_TRIGGER_SPELL_WITH_VALUE;

/**
 * Effects that cast another spell; they return the damage of that spell.
 *
 * <p>Changes when: a spell effect triggers another spell in another way.
 * <p>Works with: {@link EffectTable} (finds the class for an effect), {@code TriggeredSpells} and {@link Rituals}
 * (which spell, by whom and on whom).
 */
public final class TriggerEffects {

    private TriggerEffects() {
    }

    static void register(EffectTable t) {
        t.register(EFFECT_TRIGGER_SPELL,
                (e, caster, target, sp, now) -> e.rules.triggered.trigger(e, caster, target, sp, now));
        t.register(EFFECT_TRIGGER_MISSILE, (e, caster, target, sp, now) ->
                e.rules.triggered.trigger(e, caster, target, sp, now));
        t.register(EFFECT_TRIGGER_SPELL_2,
                (e, caster, target, sp, now) -> e.rules.rituals.second(e, caster, target, sp, now));
        t.register(EFFECT_SUMMON_RAF_FRIEND, (e, caster, target, sp, now) -> summonRafFriend(e, caster, sp.misc()));
        t.register(EFFECT_FORCE_CAST,
                (e, caster, target, sp, now) -> e.rules.triggered.force(e, target, sp, 0, now));
        t.register(EFFECT_FORCE_CAST_WITH_VALUE,
                (e, caster, target, sp, now) -> e.rules.triggered.force(e, target, sp, EffectAmount.of(sp), now));
        t.register(EFFECT_TRIGGER_SPELL_WITH_VALUE,
                (e, caster, target, sp, now) -> e.rules.triggered.triggerWithValue(e, caster, target, sp, now));
    }

    /**
     * Effect 142 — SPELL_EFFECT_TRIGGER_SPELL_WITH_VALUE. CMaNGOS caster CastCustomSpell bp = damage.
     * Prayer of Mending 33076 SQL trigger is 41635 (later). Nested uses catalog. Fireball 133 vehicle.
     */
    public static int triggerSpellWithValue(SpellEngine e, Unit caster, Unit target, int triggerSpellId, int value) {
        if (caster == null) {
            return 0;
        }
        SpellInfo nested = e.catalog.info(triggerSpellId);
        if (nested == null) {
            return 0;
        }
        if (value > 0) {
            return e.apply(caster, target, new SpellInfo(
                    nested.id(), nested.effect(), nested.aura(), nested.school(), nested.mana(),
                    value, value, nested.maxRange(), nested.misc(), nested.equippedItemClass()));
        }
        return e.apply(caster, target, nested);
    }

    /**
     * Effect 151 — SPELL_EFFECT_TRIGGER_SPELL_2. CMaNGOS caster CastSpell(unitTarget, trigger).
     * Ritual of Summoning 698 SQL trigger is 46546 (SUMMON later). Nested uses catalog.
     */
    public static int triggerRitualOfSummoning(SpellEngine e, Unit caster, Unit target, int triggerSpellId) {
        if (caster == null) {
            return 0;
        }
        SpellInfo nested = e.catalog.info(triggerSpellId);
        if (nested == null) {
            return 0;
        }
        return e.apply(caster, target, nested);
    }

    /**
     * Effect 152 — SPELL_EFFECT_SUMMON_RAF_FRIEND. CMaNGOS caster CastSpell on recruiting friend.
     * Summon Friend 45927 SQL trigger is 48955 (later). Nested uses catalog. Fireball 133 vehicle.
     */
    public static int summonRafFriend(SpellEngine e, Unit caster, int triggerSpellId) {
        if (!(caster instanceof Player p)) {
            return 0;
        }
        Player friend = p.recruitingFriend();
        if (friend == null) {
            return 0;
        }
        SpellInfo nested = e.catalog.info(triggerSpellId);
        if (nested == null) {
            return 0;
        }
        return e.apply(p, friend, nested);
    }
}
