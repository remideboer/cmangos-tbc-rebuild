package org.tbc.world.world;

import org.tbc.world.entity.Creature;
import org.tbc.world.entity.Player;
import org.tbc.world.entity.Unit;
import org.tbc.world.map.GameMap;
import org.tbc.world.spell.AuraSlots;
import org.tbc.world.spell.SpellEngine;

import java.util.Collection;
import java.util.function.BiFunction;
import java.util.function.LongSupplier;

/**
 * Unit::_UpdateSpells periodic path (eat/drink + DoT/HoT) for map units and companion combat.
 */
public final class AuraPulseService {
    private AuraPulseService() {}

    public static void tickMaps(Collection<GameMap> maps, SpellEngine spells, LongSupplier nowMs,
                                BiFunction<Integer, Integer, GameMap> mapLookup) {
        long now = nowMs.getAsLong();
        for (GameMap m : maps) {
            for (Player p : m.players()) {
                pulseUnit(m, p, now, spells);
                if (p.companions != null) {
                    pulseCompanions(p, now, spells, mapLookup);
                }
            }
            for (Creature c : m.creaturesNearPlayers(GameMap.VISIBILITY, now)) {
                pulseUnit(m, c, now, spells);
            }
        }
    }

    public static void pulseCompanions(Player owner, long now, SpellEngine spells,
                                       BiFunction<Integer, Integer, GameMap> mapLookup) {
        if (owner == null || owner.companions == null) {
            return;
        }
        GameMap m = mapLookup.apply(owner.mapId, owner.instanceId);
        for (org.tbc.world.companion.Companion c : owner.companions) {
            if (c == null || c.worldBody() == null) {
                continue;
            }
            Creature body = c.worldBody();
            pulseUnit(m, body, now, spells);
            if (body.victim != 0) {
                Creature prey = m.creatures.get(body.victim);
                if (prey != null) {
                    pulseUnit(m, prey, now, spells);
                }
            }
        }
    }

    static void pulseUnit(GameMap m, Unit u, long now, SpellEngine spells) {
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
            spells.tickPeriodic(caster, u, sp,
                    Broadcaster.messageToSetSink(m, caster, u, GameMap.VISIBILITY));
            return false;
        });
    }
}
