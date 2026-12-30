package org.tbc.world.world;

import org.tbc.world.combat.GearFields;
import org.tbc.world.combat.SheetAttackPower;
import org.tbc.world.combat.SheetChances;
import org.tbc.world.entity.Creature;
import org.tbc.world.entity.Player;
import org.tbc.world.entity.Unit;
import org.tbc.world.map.GameMap;
import org.tbc.world.spell.AuraSlots;
import org.tbc.world.spell.EatDrink;
import org.tbc.world.spell.PeriodicAuraTicks;
import org.tbc.world.spell.SpellEngine;
import org.tbc.world.spell.SpellInfo;
import org.tbc.world.spell.WeaponEnchants;

import java.util.ArrayList;
import java.util.Collection;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.function.BiConsumer;
import java.util.function.BiFunction;
import java.util.function.LongSupplier;

/**
 * Every tick: what auras do by the second to creatures and companions on the map, such as poison, a heal over time, or
 * a drink (CMaNGOS Unit::_UpdateSpells).
 *
 * <p>Changes when: an aura that works by the second has to do so for others or in another order. What one pulse does
 * is in {@link SpellEngine}.
 * <p>Works with: {@link SpellEngine} (does the pulse), {@link CreaturePulses} (auras that cast at every pulse),
 * {@link ChargeProcs} (auras that jump on), {@link Broadcaster} (shows the health).
 */
public final class AuraPulseService {
    private AuraPulseService() {}

    public static void tickMaps(Collection<GameMap> maps, SpellEngine spells, LongSupplier nowMs,
                                BiFunction<Integer, Integer, GameMap> mapLookup) {
        tickMaps(maps, spells, nowMs, mapLookup, null);
    }

    public static void tickMaps(Collection<GameMap> maps, SpellEngine spells, LongSupplier nowMs,
                                BiFunction<Integer, Integer, GameMap> mapLookup, World world) {
        long now = nowMs.getAsLong();
        for (GameMap m : maps) {
            for (Player p : m.players()) {
                pulseUnit(m, p, now, spells, world);
                if (world != null) {
                    ChargeProcs.tick(world, m, p);
                }
                WeaponEnchants.expire(p, now);
                p.reactives.update(now);
                if (world != null) {
                    BiConsumer<Integer, byte[]> own = p.session == null ? null : p.session::send;
                    if (p.gearStale) {
                        world.objectMgr.applyEquippedMelee(p);
                        GearFields.send(p, own);
                    }
                    spells.rules.passives.refresh(spells, p);
                    spells.rules.mods.tell(p);
                    spells.rules.interrupts.startWaiting(spells, p, now);
                    SheetChances.refresh(p, world.objectMgr.levelStats, own);
                    SheetAttackPower.refresh(p, own);
                }
                if (p.companions != null) {
                    pulseCompanions(p, now, spells, mapLookup, world);
                }
            }
            for (Creature c : m.creaturesNearPlayers(GameMap.VISIBILITY, now)) {
                pulseUnit(m, c, now, spells, world);
            }
        }
    }

    public static void pulseCompanions(Player owner, long now, SpellEngine spells,
                                       BiFunction<Integer, Integer, GameMap> mapLookup) {
        pulseCompanions(owner, now, spells, mapLookup, null);
    }

    public static void pulseCompanions(Player owner, long now, SpellEngine spells,
                                       BiFunction<Integer, Integer, GameMap> mapLookup, World world) {
        if (owner == null || owner.companions == null) {
            return;
        }
        GameMap m = mapLookup.apply(owner.mapId, owner.instanceId);
        for (org.tbc.world.companion.Companion c : owner.companions) {
            if (c == null || c.worldBody() == null) {
                continue;
            }
            Creature body = c.worldBody();
            pulseUnit(m, body, now, spells, world);
            if (world != null) {
                ChargeProcs.tick(world, m, body);
            }
            if (body.victim != 0) {
                Creature prey = m.creatures.get(body.victim);
                if (prey != null) {
                    pulseUnit(m, prey, now, spells, world);
                }
            }
        }
    }

    static void pulseUnit(GameMap m, Unit u, long now, SpellEngine spells, World world) {
        boolean wasAlive = u.alive();
        Unit[] killer = new Unit[1];
        Map<Integer, Integer> lost = new HashMap<>();
        // Well Fed is a new aura, and the list of auras is being walked here.
        List<Runnable> fed = new ArrayList<>();
        AuraSlots.pulsePeriodic(u, now, a -> {
            SpellInfo sp = spells.catalog.info(a.spellId());
            if (EatDrink.is(spells, sp)) {
                var seen = Broadcaster.nearbyAndSelfSink(m, u, GameMap.VISIBILITY);
                EatDrink.accrue(u, a, sp, now, seen);
                fed.add(() -> EatDrink.feed(spells, u, a, now, seen));
                return true;
            }
            Unit caster = m.players.get(a.casterGuid());
            if (caster == null) {
                caster = m.creatures.get(a.casterGuid());
            }
            if (caster == null) {
                return false;
            }
            if (caster == u && world != null && u instanceof Creature c && TotemCombat.trigger(world, m, c, sp)) {
                return false;
            }
            var sink = Broadcaster.messageToSetSink(m, caster, u, GameMap.VISIBILITY);
            spells.bindEffectMap(m);
            int before = u.health();
            if (!CreaturePulses.trigger(world, m, caster, u, sp)) {
                PeriodicAuraTicks.tick(spells, caster, u, sp, sink);
            }
            var extras = spells.catalog.extraEffectsOf(a.spellId());
            if (extras != null) {
                for (SpellInfo extra : extras) {
                    if (extra.amplitudeMs() > 0 && u.applied.ticks(extra)
                            && !CreaturePulses.trigger(world, m, caster, u, extra)) {
                        PeriodicAuraTicks.tick(spells, caster, u, extra, sink);
                    }
                }
            }
            if (wasAlive && !u.alive()) {
                killer[0] = caster;
            }
            lost.merge(a.spellId(), before - u.health(), Integer::sum);
            return false;
        });
        fed.forEach(Runnable::run);
        spells.rules.procs.fireTicks(spells, m, now);
        AuraSlots.sendCharges(u, Broadcaster.nearbyAndSelfSink(m, u, GameMap.VISIBILITY));
        lost.forEach((spell, damage) -> spells.rules.endings.hurt(spells, u, damage, spell));
        if (world != null && wasAlive && u instanceof Creature c && !c.alive()) {
            SpellHits.diedByScript(world, m, c, killer[0]);
        }
        if (world != null) {
            Seeds.tick(world, m, u);
        }
    }
}
