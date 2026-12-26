package org.tbc.world.spell;

import org.tbc.world.entity.Creature;
import org.tbc.world.entity.Player;
import org.tbc.world.entity.Unit;
import org.tbc.world.net.wow8606.UpdateFields;
import org.tbc.world.spell.SpellDestinations.Place;
import org.tbc.world.spell.SpellEngine.SpellInfo;

import java.util.ArrayList;
import java.util.List;

/**
 * Spell::EffectTeleportUnits for a player, and for a creature that warps behind its victim. The journey starts in the
 * next world step, so that everyone still sees the end of the spell where it was cast.
 */
public final class Teleports {
    private static final int TARGET_CASTER_HOME_BIND = 9;
    private static final int TARGET_UNIT_BACK = 65;
    /** How far behind its victim a rogue comes out of Shadowstep. */
    private static final float BEHIND_YARDS = 1.5f;

    private record Trip(Unit who, Place to) {
    }

    private final List<Trip> trips = new ArrayList<>();

    void send(SpellEngine e, Unit target, SpellInfo sp) {
        if (target instanceof Creature c) {
            if (e.rules.auraTargets.second(sp.id()) == TARGET_UNIT_BACK) {
                start(c, behind(e, c, c.victim));
            }
            return;
        }
        // The Hearthstone item does its own journey.
        if (!(target instanceof Player p) || sp.id() == SpellEngine.HEARTHSTONE
                || (p.getInt(UpdateFields.UNIT_FIELD_FLAGS) & Unit.UNIT_FLAG_TAXI_FLIGHT) != 0) {
            return;
        }
        Place to = switch (e.rules.auraTargets.second(sp.id())) {
            case TARGET_CASTER_HOME_BIND -> new Place(p.bindMap, p.bindX, p.bindY, p.bindZ, p.o);
            case TARGET_UNIT_BACK -> behind(e, p, p.selection);
            default -> e.rules.destinations.of(sp.id());
        };
        start(p, to);
    }

    void leap(SpellRules rules, Unit unit, SpellInfo sp) {
        start(unit, unit == null ? null : rules.leaps.end(rules, unit, sp.id()));
    }

    private void start(Unit who, Place to) {
        if (to != null) {
            trips.add(new Trip(who, to));
        }
    }

    void update(SpellEngine e) {
        List<Trip> now = List.copyOf(trips);
        trips.clear();
        now.forEach(trip -> e.rules.scripts.teleport(trip.who, trip.to));
    }

    /** Behind the unit that {@code who} selected or fights, with the face to its back. */
    private static Place behind(SpellEngine e, Unit who, long guid) {
        Unit victim = null;
        if (e.effectMap != null) {
            Player player = e.effectMap.players.get(guid);
            victim = player != null ? player : e.effectMap.creatures.get(guid);
        }
        if (victim == null || victim == who) {
            return null;
        }
        return new Place(who.mapId, victim.x - (float) Math.cos(victim.o) * BEHIND_YARDS,
                victim.y - (float) Math.sin(victim.o) * BEHIND_YARDS, victim.z, victim.o);
    }
}
