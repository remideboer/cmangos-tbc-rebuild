package org.tbc.world.world;

import org.tbc.world.ai.EventAi;
import org.tbc.world.combat.CombatPackets;
import org.tbc.world.entity.Creature;
import org.tbc.world.entity.Player;
import org.tbc.world.entity.Unit;
import org.tbc.world.map.GameMap;
import org.tbc.world.net.wow8606.Opcodes;
import org.tbc.world.net.wow8606.UpdateBuilder;
import org.tbc.world.net.wow8606.UpdateFields;

import java.util.List;

/**
 * A creature gives up and goes home, or turns to the next enemy on its list when the first is gone (CMaNGOS
 * UnitAI::EnterEvadeMode).
 *
 * <p>Changes when: it changes when a creature gives up, or what is left of the fight afterwards.
 * <p>Works with: {@link EventAi} (what its script does then), {@link Allies} (go home with it), {@link DeathAuras}
 * (what comes off), {@link CrowdControl} (takes off what held it).
 */
public final class EvadeService {
    private EvadeService() {}

    /** CombatStop / SendMeleeAttackStop + full health VALUES. */
    public static void enterEvadeMode(World world, GameMap m, Creature c, EventAi.SpellCast sink) {
        long victimGuid = c.victim;
        CrowdControl.release(world, m, c);
        if (!c.playerControlledPet) {
            DeathAuras.clear(world, m, c);
        }
        world.combat.evade(c, sink);
        byte[] stop = victimGuid != 0 ? CombatPackets.encodeAttackStop(c.guid, victimGuid, false) : null;
        var hp = UpdateBuilder.maybeCompress(UpdateBuilder.values(c, UpdateFields.UNIT_FIELD_HEALTH,
                UpdateFields.UNIT_FIELD_POWER1));
        for (Player pl : m.nearbyPlayers(c, GameMap.VISIBILITY)) {
            if (pl.session == null) {
                continue;
            }
            if (stop != null) {
                pl.session.send(Opcodes.SMSG_ATTACKSTOP, stop);
            }
            pl.session.send(hp.opcode(), hp.payload());
        }
        if (!c.evading) {
            c.startOocMotion();
        }
        Allies.evaded(world, m, c);
    }

    /**
     * Drop the threat of whoever died or left and keep fighting the next living one on the list.
     * Evade only when nothing living remains to hate.
     */
    public static void retargetOrEvadeAfterLostUnit(World world, GameMap m, Creature c, Unit lost,
                                                    EventAi.SpellCast sink) {
        if (c == null || !c.alive()) {
            return;
        }
        if (lost != null) {
            c.threatManager.modifyThreatPercent(lost, -101);
        }
        Unit living = nextLiving(world, m, c);
        if (living != null) {
            turnTo(c, living);
            return;
        }
        enterEvadeMode(world, m, c, sink);
    }

    /** Unit::EvadeTimerExpired: it could not get to its victim. It turns to the next on its list, or goes home. */
    static void outOfReach(World world, GameMap m, Creature c, EventAi.SpellCast sink) {
        long unreached = c.victim;
        c.threatManager.suppress(unreached);
        Unit next = nextLiving(world, m, c);
        if (next == null || next.guid == unreached) {
            enterEvadeMode(world, m, c, sink);
        } else {
            turnTo(c, next);
        }
    }

    /** HostileRefManager::HandleSuppressed: it leaves a victim it cannot hurt while it hates somebody it can. */
    static void spareImmune(World world, GameMap m, Creature c) {
        Unit victim = world.maps.unitByGuid(m, c.victim);
        if (victim == null || !victim.immunities.isImmuneToDamage(1)) {
            return;
        }
        c.threatManager.suppress(victim.guid);
        Unit next = nextLiving(world, m, c);
        if (next != null && next != victim && !next.immunities.isImmuneToDamage(1)) {
            turnTo(c, next);
        }
    }

    private static void turnTo(Creature c, Unit next) {
        c.inCombat = true;
        c.evading = false;
        c.victim = next.guid;
        c.setGuid(UpdateFields.UNIT_FIELD_TARGET, c.holdsBack ? 0L : next.guid);
        c.setInt(UpdateFields.UNIT_FIELD_FLAGS, c.getInt(UpdateFields.UNIT_FIELD_FLAGS) | Unit.UNIT_FLAG_IN_COMBAT);
        if (c.chases()) {
            c.motion.moveChase(next);
        }
    }

    /** Everyone who was fighting the dead one turns to the next on its own list, or goes home. */
    static void hatersMoveOn(World world, GameMap m, Creature dead, EventAi.SpellCast sink) {
        for (Creature hater : List.copyOf(m.creatures.values())) {
            if (hater == dead || !hater.alive()) {
                continue;
            }
            if (hater.victim == dead.guid) {
                retargetOrEvadeAfterLostUnit(world, m, hater, dead, sink);
            } else {
                hater.threatManager.forget(dead.guid);
            }
        }
        Allies.died(world, m, dead);
    }

    /** The most hated one that still lives here; the dead and the departed leave the list on the way. */
    private static Unit nextLiving(World world, GameMap m, Creature c) {
        for (long guid = c.threatManager.highestGuid(); guid != 0; guid = c.threatManager.highestGuid()) {
            Unit next = world.maps.unitByGuid(m, guid);
            if (next != null && next.alive() && next != c) {
                return next;
            }
            c.threatManager.forget(guid);
        }
        return null;
    }
}
