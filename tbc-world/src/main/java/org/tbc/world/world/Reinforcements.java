package org.tbc.world.world;

import org.tbc.world.combat.FactionTemplate;
import org.tbc.world.combat.Relations;
import org.tbc.world.entity.Creature;
import org.tbc.world.entity.Player;
import org.tbc.world.entity.Unit;
import org.tbc.world.map.GameMap;
import org.tbc.world.map.LineOfSight;

import java.util.Comparator;
import java.util.List;

/** How a script brings more fighters into a fight: AttackStart, CallForHelp and SetInCombatWithZone. */
final class Reinforcements {
    /** DBCEnums.h FACTION_TEMPLATE_RESPOND_TO_CALL_FOR_HELP and FACTION_TEMPLATE_FLEE_FROM_CALL_FOR_HELP. */
    private static final int RESPONDS = 0x001;
    private static final int RUNS_AWAY = 0x400;

    private Reinforcements() {
    }

    /** UnitAI::AttackStart. */
    static boolean attack(World world, Creature c, Unit target) {
        if (target == null || target == c || !target.alive() || !c.alive()) {
            return false;
        }
        c.threatManager.add(target, 0f);
        if (target instanceof Player p) {
            EngageService.creatureStarts(world, c, p);
        } else if (target instanceof Creature foe) {
            world.engage(c, foe);
        }
        return true;
    }

    /** Creature::CallForHelp: every friend in sight that is not fighting yet joins against the victim. */
    static boolean callForHelp(World world, GameMap map, Creature c, double radius) {
        Unit victim = world.maps.unitByGuid(map, c.victim);
        if (victim == null || !c.inCombat || c.playerControlledPet) {
            return false;
        }
        LineOfSight los = world.surfaces().lineOfSight();
        for (Creature friend : List.copyOf(map.nearbyCreatures(c, radius + CreatureSenses.REACH_SEARCH))) {
            if (friend != c && !friend.inCombat && !friend.evading && !friend.playerControlledPet
                    && CreatureSenses.gap(c, friend) <= radius && answers(world, friend)
                    && CreatureSenses.assists(world, friend, c)
                    && Relations.canAttack(friend, victim, world.factions) && los.canEngage(c, friend)) {
                attack(world, friend, victim);
            }
        }
        return true;
    }

    /** CreatureAI::OnCallForHelp. */
    static boolean answers(World world, Creature friend) {
        FactionTemplate faction = world.factions.template(friend);
        return faction == null || (faction.factionFlags & (RESPONDS | RUNS_AWAY)) == RESPONDS;
    }

    /** Creature::SetInCombatWithZone: all players of the dungeon; then the nearest enemy when it has no victim yet. */
    static boolean zonePulse(World world, GameMap map, Creature c) {
        if (map.dungeon()) {
            for (Player p : map.players.values()) {
                if (p.alive() && !p.gmMode && Relations.canAttack(c, p, world.factions)) {
                    c.threatManager.add(p, 0f);
                    if (c.inCombat) {
                        world.combat.setInCombatWith(p, c);
                    }
                }
            }
        }
        return c.inCombat && world.maps.unitByGuid(map, c.victim) != null
                || attack(world, c, CreatureSenses.hated(world, map, c).stream()
                        .min(Comparator.comparingDouble(c::distance2d)).orElse(null));
    }
}
