package org.tbc.world.world;

import org.tbc.world.combat.GearFields;
import org.tbc.world.combat.SheetAttackPower;
import org.tbc.world.combat.SheetChances;
import org.tbc.world.entity.Creature;
import org.tbc.world.entity.Player;
import org.tbc.world.entity.Unit;
import org.tbc.world.map.GameMap;
import org.tbc.world.spell.AuraEngine;
import org.tbc.world.spell.AuraSlots;
import org.tbc.world.spell.SpellEngine;
import org.tbc.world.spell.WeaponEnchants;

import java.util.Collection;
import java.util.HashMap;
import java.util.Map;
import java.util.function.BiConsumer;
import java.util.function.BiFunction;
import java.util.function.LongSupplier;

/**
 * Unit::_UpdateSpells periodic path (eat/drink + DoT/HoT) for map units and companion combat.
 */
public final class AuraPulseService {
    /** Most of these spells reach 5 yards, counted from the edges of both units. */
    private static final double AROUND_YARDS = 8;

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
        AuraSlots.pulsePeriodic(u, now, a -> {
            SpellEngine.SpellInfo sp = spells.info(a.spellId());
            if (spells.eatDrinkRegen(sp)) {
                spells.accrueEatDrink(u, a, sp, now, Broadcaster.nearbyAndSelfSink(m, u, GameMap.VISIBILITY));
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
            if (caster == u && u instanceof Creature c && burnsAround(m, c, sp, spells, world)) {
                return false;
            }
            var sink = Broadcaster.messageToSetSink(m, caster, u, GameMap.VISIBILITY);
            spells.bindEffectMap(m);
            int before = u.health();
            spells.tickPeriodic(caster, u, sp, sink);
            var extras = spells.extraEffectsOf(a.spellId());
            if (extras != null) {
                for (SpellEngine.SpellInfo extra : extras) {
                    if (extra.amplitudeMs() > 0 && u.applied.ticks(extra)) {
                        spells.tickPeriodic(caster, u, extra, sink);
                    }
                }
            }
            if (wasAlive && !u.alive()) {
                killer[0] = caster;
            }
            lost.merge(a.spellId(), before - u.health(), Integer::sum);
            return false;
        });
        spells.rules.procs.fireTicks(spells, m, now);
        AuraSlots.sendCharges(u, Broadcaster.nearbyAndSelfSink(m, u, GameMap.VISIBILITY));
        lost.forEach((spell, damage) -> spells.rules.endings.hurt(spells, u, damage, spell));
        if (world != null && wasAlive && u instanceof Creature c && !c.alive()) {
            KillRewardService.finishEffectDeath(world, m, c, killer[0]);
        }
        if (world != null) {
            Seeds.tick(world, m, u);
        }
    }

    /**
     * The fire shield or disease cloud of a creature: its ticks look for enemies around it, never for itself. Only the
     * one it fights is hit, as with every area spell of a creature.
     */
    private static boolean burnsAround(GameMap m, Creature c, SpellEngine.SpellInfo sp, SpellEngine spells, World world) {
        int trigger = sp == null || sp.aura() != AuraEngine.SPELL_AURA_PERIODIC_TRIGGER_SPELL ? 0
                : spells.triggerSpellId(sp.id());
        if (!spells.rules.auraTargets.aroundCaster(trigger)) {
            return false;
        }
        Unit foe = world == null || !c.inCombat ? null : world.unitByGuid(m, c.victim);
        if (foe != null && foe.alive() && foe.distance2d(c) <= AROUND_YARDS && spells.rules.auraTargets.harmful(trigger)) {
            new CreatureCasts(world, m).cast(c, foe, trigger);
        }
        return true;
    }
}
