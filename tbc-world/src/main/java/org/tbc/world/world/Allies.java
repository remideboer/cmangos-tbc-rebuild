package org.tbc.world.world;

import org.tbc.world.combat.Relations;
import org.tbc.world.content.CreatureLinks;
import org.tbc.world.content.CreatureLinks.Link;
import org.tbc.world.content.SpawnGroupRotation;
import org.tbc.world.content.SpawnGroups;
import org.tbc.world.dbscript.Followings;
import org.tbc.world.dbscript.SpawnCommands;
import org.tbc.world.entity.Creature;
import org.tbc.world.entity.HelpCall;
import org.tbc.world.entity.Player;
import org.tbc.world.entity.Unit;
import org.tbc.world.map.GameMap;
import org.tbc.world.map.LineOfSight;
import org.tbc.world.net.wow8606.UpdateFields;

import java.util.List;

/**
 * Creatures that stand together fight together (Unit::TriggerAggroLinkingEvent, CreatureGroup, CreatureLinkingHolder,
 * UnitAI::CheckForHelp). Two seconds into a fight its spawn group, the creatures linked to it and the friends beside
 * it join; after that whoever comes near the fight does. The same ties bring them home, back to life or off the map.
 *
 * <p>Changes when: it changes who comes to help whom, or who shares the fate of a group.
 * <p>Works with: {@link SpawnGroups} and {@link CreatureLinks} (which creatures belong together), {@link HelpCall}
 * (who hears a call), {@link Reinforcements} (brings them into the fight), {@link EvadeService} (sends them home
 * together), {@link SpawnCommands} (takes who leaves off the map).
 */
public final class Allies {
    /** CreatureCheckForHelpAggroDelay. */
    static final int DELAY_MS = 2_000;
    /** CreatureFamilyAssistanceRadius and CreatureCheckForHelpRadius. */
    static final float NEAR = 5f;
    private static final int LOOK_EVERY_MS = 1_000;
    private static final int GROUP_FIGHTS = 0x1;
    private static final int GROUP_RESPAWNS = 0x2;
    private static final int GROUP_GOES_HOME = 0x4;
    private static final int EXTRA_NO_CALL_ASSIST = 0x800;
    private static final int SELF_CONTROL_LOST = Unit.UNIT_FLAG_CONFUSED | Unit.UNIT_FLAG_FLEEING
            | Unit.UNIT_FLAG_STUNNED;

    private Allies() {
    }

    /** The creatures that wait for the death of their master are not there when the map opens. */
    static void placed(World world, GameMap map) {
        for (Creature c : links(world).bound(List.copyOf(map.creatures.values()))) {
            if (c.alive() && !maySpawn(links(world), map, c, world.nowMs())) {
                SpawnGroupRotation.makeDormant(c);
                c.respawnAtMs = 1;
            }
        }
    }

    /** CreatureLinkingHolder::CanSpawn. Rebuild: a boss fight that is under way does not hold anybody back. */
    static boolean maySpawn(CreatureLinks links, GameMap map, Creature c, long nowMs) {
        Link link = links.of(c);
        if (link == null || !link.has(CreatureLinks.ONLY_WITH_LIVING_MASTER | CreatureLinks.ONLY_WITH_DEAD_MASTER)) {
            return true;
        }
        Creature master = master(map, link, c);
        if (master == null) {
            return link.byEntry() || link.has(CreatureLinks.ONLY_WITH_LIVING_MASTER);
        }
        boolean lives = master.alive() || !link.byEntry() && master.respawnAtMs > 0 && master.respawnAtMs <= nowMs;
        return lives == link.has(CreatureLinks.ONLY_WITH_LIVING_MASTER);
    }

    static void tick(World world, GameMap map, Creature c) {
        if (c.helpCall == null) {
            c.helpCall = new HelpCall();
            arrived(world, map, c);
        }
        HelpCall call = c.helpCall;
        if (!c.inCombat || !c.alive()) {
            call.fightOver();
            if (call.leader != null) {
                Followings.tick(world, map, c);
            }
            return;
        }
        if (c.practiceTarget || c.playerControlledPet || c.masterGuid() != 0) {
            return;
        }
        long now = world.nowMs();
        if (call.sinceMs == 0) {
            call.sinceMs = now;
            Unit enemy = world.maps.unitByGuid(map, c.victim);
            call.heard = call.quiet || enemy == null ? List.of() : listeners(world, map, c, enemy);
            return;
        }
        if (now - call.sinceMs < DELAY_MS) {
            return;
        }
        Unit enemy = world.maps.unitByGuid(map, c.victim);
        if (enemy == null || !enemy.alive()) {
            return;
        }
        if (!call.called) {
            call.called = true;
            linkedJoin(world, map, c, enemy);
            groupJoins(world, map, c, enemy);
            for (Creature friend : call.heard) {
                if (free(friend) && Reinforcements.answers(world, friend)
                        && Relations.canAttack(friend, enemy, world.factions)) {
                    summon(world, friend, enemy);
                }
            }
            call.heard = List.of();
        }
        if (now >= call.nextLookMs) {
            call.nextLookMs = now + LOOK_EVERY_MS;
            passersBy(world, map, c, enemy);
        }
    }

    /** Creature::MarkCallAssistanceOnPull: who is near enough to hear it at the moment it is attacked. */
    private static List<Creature> listeners(World world, GameMap map, Creature c, Unit enemy) {
        if (silent(c)) {
            return List.of();
        }
        float yards = links(world).heardWithin(c.entry, NEAR);
        return near(world, map, c, yards).stream()
                .filter(f -> Relations.canAttack(f, enemy, world.factions)).toList();
    }

    /** UnitAI::CheckForHelp: an idle friend beside the fight that would attack this enemy anyway. */
    private static void passersBy(World world, GameMap map, Creature c, Unit enemy) {
        if (silent(c) || (c.getInt(UpdateFields.UNIT_FIELD_FLAGS) & SELF_CONTROL_LOST) != 0) {
            return;
        }
        for (Creature friend : near(world, map, c, NEAR)) {
            if (!silent(friend) && Relations.canAttackOnSight(friend, enemy, world.factions)) {
                Reinforcements.attack(world, friend, enemy);
            }
        }
    }

    private static List<Creature> near(World world, GameMap map, Creature c, float yards) {
        LineOfSight los = world.surfaces().lineOfSight();
        return map.nearbyCreatures(c, yards + CreatureSenses.REACH_SEARCH).stream()
                .filter(f -> f != c && free(f) && CreatureSenses.gap(c, f) <= yards
                        && (map.dungeon() || CreatureSenses.assists(world, f, c)) && los.canEngage(c, f)).toList();
    }

    /** It has no fight, no master and no reason to stay out of it. */
    private static boolean free(Creature c) {
        return c.alive() && !c.inCombat && !c.evading && !c.totem && !c.practiceTarget && !c.playerControlledPet
                && c.masterGuid() == 0 && c.react == Creature.REACT_AGGRESSIVE && Relations.canInitiateAttack(c)
                && (c.extraFlags & Creature.CREATURE_EXTRA_FLAG_NO_AGGRO_ON_SIGHT) == 0 && !CrowdControl.helpless(c);
    }

    private static boolean silent(Creature c) {
        return (c.extraFlags & EXTRA_NO_CALL_ASSIST) != 0;
    }

    private static void linkedJoin(World world, GameMap map, Creature c, Unit enemy) {
        for (Creature slave : slaves(world, map, c, CreatureLinks.AGGRO_WITH_MASTER)) {
            join(world, slave, enemy, false);
        }
        Creature master = masterThat(world, map, c, CreatureLinks.MASTER_AGGRO_TOO);
        if (master != null) {
            join(world, master, enemy, false);
        }
    }

    private static void groupJoins(World world, GameMap map, Creature c, Unit enemy) {
        SpawnGroups.Group group = group(world, c, GROUP_FIGHTS);
        if (group == null || enemy instanceof Creature foe && group.guids.contains(foe.spawnId)) {
            return;
        }
        for (Creature member : SpawnGroupRotation.creatures(map, group)) {
            if (member != c) {
                join(world, member, enemy, true);
            }
        }
    }

    /** One that fights already hates the enemy as well; an idle one attacks. */
    private static void join(World world, Creature c, Unit enemy, boolean quiet) {
        if (!c.alive() || c.evading || c.playerControlledPet) {
            return;
        }
        if (!c.inCombat) {
            if (quiet) {
                summon(world, c, enemy);
            } else {
                Reinforcements.attack(world, c, enemy);
            }
        } else if (c != enemy && c.threatManager.threatOf(enemy) == 0f) {
            c.threatManager.add(enemy, 0f);
            if (enemy instanceof Player p) {
                world.combat.setInCombatWith(p, c);
            }
        }
    }

    /** It comes because it was called, so it does not call others in turn. */
    private static void summon(World world, Creature c, Unit enemy) {
        if (c.helpCall == null) {
            c.helpCall = new HelpCall();
        }
        c.helpCall.quiet = true;
        Reinforcements.attack(world, c, enemy);
    }

    static void evaded(World world, GameMap map, Creature c) {
        CreatureCasts sink = new CreatureCasts(world, map);
        for (Creature slave : slaves(world, map, c, CreatureLinks.DESPAWN_ON_EVADE)) {
            leave(world, map, slave);
        }
        for (Creature slave : slaves(world, map, c, CreatureLinks.RESPAWN_ON_EVADE)) {
            respawn(world, slave);
        }
        for (Creature slave : slaves(world, map, c, CreatureLinks.EVADE_ON_EVADE)) {
            goHome(world, map, slave, sink);
        }
        Creature master = masterThat(world, map, c, CreatureLinks.MASTER_RESPAWN_ON_EVADE);
        if (master != null) {
            respawn(world, master);
        }
        SpawnGroups.Group group = group(world, c, GROUP_GOES_HOME);
        if (group != null) {
            SpawnGroupRotation.creatures(map, group).forEach(member -> goHome(world, map, member, sink));
        }
        if (!c.evading) {
            home(world, map, c);
        }
    }

    private static void goHome(World world, GameMap map, Creature c, CreatureCasts sink) {
        if (c.alive() && c.inCombat && !c.evading) {
            EvadeService.enterEvadeMode(world, map, c, sink);
        }
    }

    /** CreatureGroup::ClearRespawnTimes: the fallen of the group are back with the survivor. */
    static void home(World world, GameMap map, Creature c) {
        SpawnGroups.Group group = group(world, c, GROUP_RESPAWNS);
        if (group != null) {
            SpawnGroupRotation.creatures(map, group).forEach(member -> respawn(world, member));
        }
    }

    private static void arrived(World world, GameMap map, Creature c) {
        for (Creature slave : slaves(world, map, c, CreatureLinks.RESPAWN_ON_RESPAWN)) {
            respawn(world, slave);
        }
        for (Creature slave : slaves(world, map, c, CreatureLinks.DESPAWN_ON_RESPAWN)) {
            leave(world, map, slave);
        }
        home(world, map, c);
        SpawnGroups.Group group = c.spawnId == 0 ? null : world.objectMgr.spawnGroups.creatureGroup(c.spawnId);
        if (group == null || group.formation == null) {
            c.helpCall.leader = masterThat(world, map, c, CreatureLinks.FOLLOWS);
        }
    }

    /** Its body is gone, or a script took it away. */
    public static void left(World world, GameMap map, Creature c) {
        for (Creature slave : slaves(world, map, c, CreatureLinks.DESPAWN_ON_DESPAWN)) {
            if (!slave.corpseRemoved) {
                SpawnCommands.despawn(world, map, slave);
            }
        }
    }

    static void died(World world, GameMap map, Creature c) {
        for (Creature slave : slaves(world, map, c, CreatureLinks.DIE_ON_DEATH)) {
            if (slave.alive()) {
                slave.setHealth(0);
                SpellHits.diedByScript(world, map, slave, null);
            }
        }
        for (Creature slave : slaves(world, map, c, CreatureLinks.DESPAWN_ON_DEATH)) {
            leave(world, map, slave);
        }
        for (Creature slave : slaves(world, map, c, CreatureLinks.RESPAWN_ON_DEATH)) {
            respawn(world, slave);
        }
    }

    private static void leave(World world, GameMap map, Creature c) {
        if (c.alive()) {
            SpawnCommands.despawn(world, map, c);
        }
    }

    /** A dead one with a timer comes back once its body is gone; a member that the group holds back stays away. */
    private static void respawn(World world, Creature c) {
        if (!c.alive() && c.respawnAtMs > world.nowMs()) {
            c.respawnAtMs = Math.max(world.nowMs(), c.corpseRemoved ? 0 : c.corpseExpireAtMs);
        }
    }

    private static List<Creature> slaves(World world, GameMap map, Creature master, int flag) {
        CreatureLinks links = links(world);
        if (master.playerControlledPet || !links.isMaster(master)) {
            return List.of();
        }
        return map.creatures.values().stream().filter(c -> {
            Link link = c.playerControlledPet ? null : links.of(c);
            return link != null && link.has(flag) && link.leads(master, c);
        }).toList();
    }

    private static Creature masterThat(World world, GameMap map, Creature slave, int flag) {
        Link link = slave.playerControlledPet ? null : links(world).of(slave);
        return link == null || !link.has(flag) ? null : master(map, link, slave);
    }

    private static Creature master(GameMap map, Link link, Creature slave) {
        return map.creatures.values().stream().filter(c -> link.leads(c, slave)).findFirst().orElse(null);
    }

    private static SpawnGroups.Group group(World world, Creature c, int flag) {
        SpawnGroups.Group group = c.spawnId == 0 ? null : world.objectMgr.spawnGroups.creatureGroup(c.spawnId);
        return group == null || (group.flags & flag) == 0 ? null : group;
    }

    private static CreatureLinks links(World world) {
        return world.objectMgr.spawnGroups.links;
    }
}
