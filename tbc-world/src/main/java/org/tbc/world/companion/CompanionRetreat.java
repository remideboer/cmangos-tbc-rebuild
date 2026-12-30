package org.tbc.world.companion;

import org.tbc.world.ai.MotionMaster;
import org.tbc.world.combat.AutoShot;
import org.tbc.world.combat.CombatPackets;
import org.tbc.world.entity.Creature;
import org.tbc.world.entity.Pet;
import org.tbc.world.entity.Player;
import org.tbc.world.entity.Unit;
import org.tbc.world.map.GameMap;
import org.tbc.world.map.SurfaceQuery;
import org.tbc.world.map.SurfaceResult;
import org.tbc.world.net.wow8606.Opcodes;
import org.tbc.world.net.wow8606.UpdateBuilder;
import org.tbc.world.net.wow8606.UpdateFields;
import org.tbc.world.world.World;

import java.util.LinkedHashMap;

/**
 * Takes a companion out of a fight: because it is over, because the owner calls it back, or because it runs for its
 * life.
 *
 * <p>Changes when: a companion has to leave a fight at another moment, or the client has to see it leave in another way.
 */
public final class CompanionRetreat {
    /** Leave combat and run when at or below 20% max health. */
    private static final int FLEE_HEALTH_DENOM = 5;
    private static final float FLEE_YARDS = 18f;

    static void clearCombatMotion(Creature body) {
        body.victim = 0;
        body.inCombat = false;
        body.setGuid(UpdateFields.UNIT_FIELD_TARGET, 0);
        body.setInt(UpdateFields.UNIT_FIELD_FLAGS,
                body.getInt(UpdateFields.UNIT_FIELD_FLAGS) & ~Unit.UNIT_FLAG_IN_COMBAT);
        if (body.motion.type() == MotionMaster.CHASE || body.motion.type() == MotionMaster.POINT) {
            body.motion.moveIdle();
        }
    }

    static boolean shouldFlee(Creature body) {
        int max = body.maxHealth();
        return max > 0 && body.health() * FLEE_HEALTH_DENOM <= max;
    }

    /**
     * Drop the current victim, clear IN_COMBAT on the wire, and run away from the prey.
     */
    static void fleeFromCombat(World world, Player owner, Creature body) {
        long preyGuid = owner.pet != null ? owner.pet.victim : body.victim;
        Creature prey = preyGuid != 0
                ? world.map(owner.mapId, owner.instanceId).creatures.get(preyGuid) : null;
        if (owner.pet != null) {
            owner.pet.assistVictim = 0;
            owner.pet.victim = 0;
        }
        owner.companion.clearRequestedSpell();
        CompanionCasting.interruptPendingCast(world, owner, body, prey);
        CompanionChannel.stop(world, body);
        clearCombatMotion(body);
        body.setInt(UpdateFields.UNIT_FIELD_FLAGS,
                body.getInt(UpdateFields.UNIT_FIELD_FLAGS) | Unit.UNIT_FLAG_FLEEING);
        float dx = 1f;
        float dy = 0f;
        if (prey != null) {
            dx = body.x - prey.x;
            dy = body.y - prey.y;
            float len = (float) Math.hypot(dx, dy);
            if (len < 0.05f) {
                dx = 1f;
                dy = 0f;
                len = 1f;
            }
            dx /= len;
            dy /= len;
        }
        float[] dest = fleeDestination(world, body, dx, dy);
        byte[] spline = body.motion.launchMove(body, dest[0], dest[1], dest[2], UpdateBuilder.RUN);
        float ox = body.x;
        float oy = body.y;
        body.relocate(dest[0], dest[1], dest[2], body.o);
        world.map(owner.mapId, owner.instanceId).reindex(body, ox, oy);
        CompanionViewers.broadcastMove(world, owner, body, spline);
        sendLeaveCombat(world, owner, body, preyGuid);
    }

    /**
     * Shorten the dash until it lands on a vmap floor and crosses no WMO or doodad (CMaNGOS
     * FleeingMovementGenerator stops at GetHitPosition). Stays put when even 1 yd is blocked.
     */
    private static float[] fleeDestination(World world, Creature body, float dx, float dy) {
        SurfaceQuery surfaces = world.surfaces();
        for (float yards = FLEE_YARDS; yards >= 1f; yards /= 2f) {
            float nx = body.x + dx * yards;
            float ny = body.y + dy * yards;
            SurfaceResult ground = surfaces.query(body.mapId, nx, ny, body.z, body.inhabitType);
            float nz = SurfaceQuery.resolveOrHint(ground, body.z);
            if (!ground.blocksGroundMove()
                    && surfaces.lineOfSight().clearMove(body.mapId, body.x, body.y, body.z, nx, ny, nz)) {
                return new float[]{nx, ny, nz};
            }
        }
        return new float[]{body.x, body.y, body.z};
    }

    /** No hostiles left — clear stuck companion IN_COMBAT / victim for nearby viewers. */
    public static void leaveIfStillFighting(World world, Player owner) {
        if (owner == null || owner.companions == null) {
            return;
        }
        for (Companion c : owner.companions) {
            if (c == null) {
                continue;
            }
            Creature body = c.worldBody();
            if (body == null || !body.alive()) {
                continue;
            }
            Pet pet = c.pet();
            boolean fighting = body.inCombat || body.victim != 0
                    || (pet != null && pet.victim != 0)
                    || (body.getInt(UpdateFields.UNIT_FIELD_FLAGS) & Unit.UNIT_FLAG_IN_COMBAT) != 0;
            if (!fighting) {
                continue;
            }
            long prey = body.victim != 0 ? body.victim : (pet != null ? pet.victim : 0);
            leaveCombat(world, owner, body, prey);
        }
    }

    /** Prey died or was dropped: stop melee anim on the 8606 client. */
    public static void leaveCombat(World world, Player owner, Creature body, long preyGuid) {
        Companion c = CompanionService.slotOfBody(owner, body) >= 0
                ? CompanionService.companionAt(owner, CompanionService.slotOfBody(owner, body))
                : owner.companion;
        Pet pet = c != null ? c.pet() : owner.pet;
        if (pet != null && (preyGuid == 0 || pet.victim == preyGuid || !CompanionTargets.alivePrey(world, owner, pet.victim))) {
            if (pet.assistVictim == pet.victim || pet.assistVictim == preyGuid) {
                pet.assistVictim = 0;
            }
            pet.victim = 0;
        }
        if (c != null) {
            c.fleeing = false;
            c.orderedFoe = 0;
            c.tankGuid = 0;
            c.refuge = null;
            HealerPlace.halt(world, owner, body);
            c.standsBack = false;
            Creature prey = preyGuid != 0
                    ? world.map(owner.mapId, owner.instanceId).creatures.get(preyGuid) : null;
            CompanionBehavior.as(owner, c, () -> CompanionCasting.interruptPendingCast(world, owner, body, prey));
        }
        if (body != null) {
            CompanionChannel.stop(world, body);
            body.setInt(UpdateFields.UNIT_FIELD_FLAGS,
                    body.getInt(UpdateFields.UNIT_FIELD_FLAGS) & ~Unit.UNIT_FLAG_FLEEING);
            clearCombatMotion(body);
            body.rangedAutoShot = false;
            AutoShot.setReadyStance(world, body, 0, CompanionViewers.ownerSink(world, owner, body));
        }
        sendLeaveCombat(world, owner, body, preyGuid);
    }

    static void sendLeaveCombat(World world, Player owner, Creature body, long preyGuid) {
        if (owner == null || body == null) {
            return;
        }
        byte[] stop = preyGuid != 0 ? CombatPackets.encodeAttackStop(body.guid, preyGuid, false) : null;
        var vis = UpdateBuilder.maybeCompress(UpdateBuilder.values(body,
                UpdateFields.UNIT_FIELD_TARGET, UpdateFields.UNIT_FIELD_TARGET + 1,
                UpdateFields.UNIT_FIELD_FLAGS));
        LinkedHashMap<Long, Player> viewers = new LinkedHashMap<>();
        if (owner.session != null) {
            viewers.put(owner.guid, owner);
        }
        GameMap map = world.map(owner.mapId, owner.instanceId);
        for (Player pl : map.nearbyPlayers(body, GameMap.VISIBILITY)) {
            viewers.putIfAbsent(pl.guid, pl);
        }
        for (Player pl : viewers.values()) {
            if (pl.session == null) {
                continue;
            }
            if (stop != null) {
                pl.session.send(Opcodes.SMSG_ATTACKSTOP, stop);
            }
            pl.session.send(vis.opcode(), vis.payload());
        }
    }

    private CompanionRetreat() {
    }
}
