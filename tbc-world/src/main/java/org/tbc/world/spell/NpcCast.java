package org.tbc.world.spell;

import org.tbc.world.entity.Creature;
import org.tbc.world.entity.Unit;
import org.tbc.world.map.GameMap;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;

/**
 * The effects of an NPC spell, on the map the NPC stands on: summons need to know where they land.
 *
 * <p>Changes when: an effect of a creature's spell has to land in another way. Whether it may cast is in
 * {@code NpcCastCheck}.
 * <p>Works with: {@code CreatureCasts}, {@code TotemCombat} and {@code CompanionBlows} (cast with it),
 * {@link MeleeAbility} (spells that are a blow), {@link Reflection} (spells that come back), {@link AreaTargets} (the
 * hits it carries out).
 */
public final class NpcCast {
    private NpcCast() {}

    /** The damage at one unit; {@code blow} is null for anything but a weapon ability. */
    public record Landed(int damage, int absorbed, int resisted, boolean missed, MeleeAbility.Hit blow, boolean crit) {
        private static Landed of(int damage) {
            return new Landed(damage, 0, 0, false, null, false);
        }

        private static Landed of(MeleeAbility.Hit hit) {
            return new Landed(hit.damage(), hit.absorbed(), hit.resisted(), false, hit, hit.crit());
        }

        private Landed plus(Landed more) {
            return new Landed(damage + more.damage, absorbed + more.absorbed, resisted + more.resisted, missed || more.missed,
                    blow == null ? more.blow : blow, crit || more.crit);
        }

        /** SpellMissInfo; 0 when it landed. */
        public int missInfo() {
            return blow != null ? blow.missInfo() : missed ? SpellEngine.SPELL_MISS_RESIST : 0;
        }
    }

    /**
     * Every effect lands on its own unit: {@code target} (which takes the first), the caster, or {@code foe} (whom the
     * caster fights) for the harmful half of a spell the caster casts on itself.
     *
     * An area spell lands on {@code hits} instead.
     *
     * @return everyone an effect was aimed at, with the damage it did there
     */
    public static Map<Unit, Landed> apply(SpellEngine engine, GameMap map, Unit caster, Unit target, Unit foe,
                               SpellEngine.SpellInfo sp, List<AreaTargets.Hit> hits, long nowMs) {
        GameMap before = engine.effectMap;
        engine.effectMap = map;
        AreaTargets.Point aim = engine.rules.ground.aim(engine.rules.ground.atCaster(sp.id()) ? null
                : AreaTargets.Point.of(target == caster && foe != null ? foe : target));
        try {
            Map<Unit, Landed> reached = new LinkedHashMap<>();
            if (engine.rules.area.covers(sp.id())) {
                for (AreaTargets.Hit hit : hits) {
                    engine.rules.area.land(hit, () -> reached.merge(hit.unit(),
                            one(engine, caster, hit, sp, nowMs), Landed::plus));
                }
                return reached;
            }
            if (caster instanceof Creature && caster != target && MeleeAbility.covers(engine, sp)) {
                reached.put(target, Landed.of(MeleeAbility.strike(engine, caster, target, sp, nowMs)));
                return reached;
            }
            if (engine.rules.reflection.reflects(engine, caster, target, sp, nowMs)) {
                MeleeAbility.Hit back = Reflection.shown(engine, caster, target, sp);
                reached.put(target, Landed.of(back));
                if (back == MeleeAbility.Hit.REFLECT) {
                    reached.putAll(apply(engine, map, caster, caster, caster, sp, hits, nowMs));
                }
                return reached;
            }
            MeleeAbility.Hit stopped = stopped(engine, caster, target, sp);
            Landed first = stopped != null ? Landed.of(stopped) : first(engine, caster, target, sp, nowMs);
            reached.put(target, first);
            List<SpellEngine.SpellInfo> extras = first.missed ? null : engine.extraEffectsOf(sp.id());
            for (int i = 0; extras != null && i < extras.size(); i++) {
                Unit unit = engine.rules.auraTargets.unitFor(sp.id(), i + 1, caster, target, foe);
                // A corpse takes no slow or stun from the blow that killed it.
                if (unit.alive() && !(stopped != null && unit == target)) {
                    reached.merge(unit, Landed.of(engine.apply(caster, unit, extras.get(i), nowMs)),
                            Landed::plus);
                }
            }
            return reached;
        } finally {
            engine.effectMap = before;
            engine.rules.ground.aim(aim);
        }
    }

    /** SMSG_SPELL_GO: who dodged, parried or was missed stands on the miss list. */
    public static byte[] encodeGo(long caster, List<Unit> units, Map<Unit, Landed> reached, int spell, long nowMs,
                                  SpellCastTargets targets) {
        List<Long> hits = new ArrayList<>();
        Map<Long, Integer> misses = new LinkedHashMap<>();
        for (Unit unit : units) {
            Landed landed = reached.get(unit);
            if (landed == null || landed.missInfo() == 0) {
                hits.add(unit.guid);
            } else {
                misses.put(unit.guid, landed.missInfo());
            }
        }
        return SpellCastPackets.encodeGo(caster, hits, misses, spell, nowMs, targets);
    }

    /** Null when at least a part of the spell reaches {@code target}. */
    private static MeleeAbility.Hit stopped(SpellEngine engine, Unit caster, Unit target, SpellEngine.SpellInfo sp) {
        return MeleeAbility.stopped(engine, caster, target, sp);
    }

    private static Landed one(SpellEngine engine, Unit caster, AreaTargets.Hit hit, SpellEngine.SpellInfo sp, long nowMs) {
        MeleeAbility.Hit stopped = stopped(engine, caster, hit.unit(), sp);
        if (stopped != null) {
            return Landed.of(stopped);
        }
        AreaTargets.Shot shot = new AreaTargets.Shot(hit.unit(), hit.mask(), true);
        if (caster instanceof Creature && MeleeAbility.covers(engine, sp) && MeleeAbility.hurts(engine, sp, shot)) {
            return Landed.of(MeleeAbility.strike(engine, caster, shot, sp, nowMs));
        }
        List<SpellEngine.SpellInfo> all = new ArrayList<>(List.of(sp));
        all.addAll(Objects.requireNonNullElse(engine.extraEffectsOf(sp.id()), List.of()));
        Landed done = Landed.of(0);
        for (int i = 0; i < all.size() && !done.missed; i++) {
            if ((hit.mask() & 1 << i) != 0 && hit.unit().alive()) {
                done = done.plus(i == 0 ? first(engine, caster, hit.unit(), sp, nowMs)
                        : Landed.of(engine.apply(caster, hit.unit(), all.get(i), nowMs)));
            }
        }
        return done;
    }

    /** A damage spell that does nothing at all missed, and then its other effects do nothing either. */
    private static Landed first(SpellEngine engine, Unit caster, Unit target, SpellEngine.SpellInfo sp, long nowMs) {
        int outer = engine.lastAbsorb;
        engine.lastAbsorb = 0;
        engine.rules.resists.last(0);
        engine.rules.traits.takeCrit();
        int damage = engine.apply(caster, target, sp, nowMs);
        int absorbed = engine.lastAbsorb;
        engine.lastAbsorb = outer;
        return new Landed(damage, absorbed, engine.rules.resists.last(),
                sp.effect() == SpellEngine.EFFECT_SCHOOL_DAMAGE && damage == 0 && absorbed == 0, null, engine.rules.traits.takeCrit());
    }
}
