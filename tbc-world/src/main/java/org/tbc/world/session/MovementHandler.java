package org.tbc.world.session;

import org.tbc.common.WowBuffer;
import org.tbc.world.entity.Player;
import org.tbc.world.map.GameMap;
import org.tbc.world.map.MapCoords;
import org.tbc.world.net.wow8606.MovementInfo;
import org.tbc.world.net.wow8606.Opcodes;
import org.tbc.world.spell.HunterTame;
import org.tbc.world.world.FallOutOfWorld;
import org.tbc.world.world.Falling;
import org.tbc.world.world.Fright;
import org.tbc.world.world.RunInCombat;
import org.tbc.world.world.Broadcaster;
import org.tbc.world.world.World;

/**
 * Every step of a player: takes the place from the client, passes it on to whoever is near, and deals with what
 * follows, such as a fall. Also the answers of the client to a new speed, a knock back or a teleport (CMaNGOS
 * MovementHandler.cpp). Layout: movement.md
 *
 * <p>Changes when: the packets of moving change, or what a step can set off.
 * <p>Works with: {@link MovementInfo} (reads and writes the block of a step), {@link Broadcaster} (shows it to the
 * others), {@link Falling} and {@link FallOutOfWorld} (a hard landing, or none), {@link Fright} (who runs in fear does
 * not steer), {@link PossessedMover} (a step of a unit under control).
 */
public final class MovementHandler {
    private MovementHandler() {}

    /** Singleton movement opcodes; the two opcode classes go through the predicates below. */
    public static void register(OpcodeTable t) {
        // HandleMoveTeleportAckOpcode: raw guid + counter + time; position is the teleport dest.
        t.register(Opcodes.MSG_MOVE_TELEPORT_ACK, (s, w, in) -> { })
                .register(Opcodes.CMSG_FORCE_MOVE_ROOT_ACK, (s, w, in) -> move(s, w, Opcodes.CMSG_FORCE_MOVE_ROOT_ACK, in, true))
                .register(Opcodes.CMSG_FORCE_MOVE_UNROOT_ACK, (s, w, in) -> move(s, w, Opcodes.CMSG_FORCE_MOVE_UNROOT_ACK, in, true))
                .register(Opcodes.CMSG_MOVE_SPLINE_DONE, (s, w, in) -> splineDone(s, in))
                .register(Opcodes.CMSG_MOVE_TIME_SKIPPED, MovementHandler::timeSkipped)
                .register(Opcodes.CMSG_MOVE_FALL_RESET, MovementHandler::fallReset)
                .register(Opcodes.CMSG_MOVE_SET_FLY, (s, w, in) -> move(s, w, Opcodes.CMSG_MOVE_SET_FLY, in, false))
                .register(Opcodes.CMSG_MOVE_CHNG_TRANSPORT, (s, w, in) -> move(s, w, Opcodes.CMSG_MOVE_CHNG_TRANSPORT, in, false))
                .register(Opcodes.CMSG_MOVE_KNOCK_BACK_ACK, MovementHandler::knockBackAck)
                .register(Opcodes.CMSG_MOVE_HOVER_ACK, (s, w, in) -> flagChangeAck(s, w, in, Opcodes.MSG_MOVE_HOVER))
                .register(Opcodes.CMSG_MOVE_WATER_WALK_ACK, (s, w, in) -> flagChangeAck(s, w, in, Opcodes.MSG_MOVE_WATER_WALK))
                .register(Opcodes.CMSG_MOVE_FEATHER_FALL_ACK, (s, w, in) -> flagChangeAck(s, w, in, Opcodes.MSG_MOVE_FEATHER_FALL))
                .register(Opcodes.CMSG_MOVE_NOT_ACTIVE_MOVER, MovementHandler::notActiveMover);
    }

    public static boolean isForceSpeedChangeAck(int opcode) {
        return opcode == Opcodes.CMSG_FORCE_RUN_SPEED_CHANGE_ACK
                || opcode == Opcodes.CMSG_FORCE_RUN_BACK_SPEED_CHANGE_ACK
                || opcode == Opcodes.CMSG_FORCE_SWIM_SPEED_CHANGE_ACK
                || opcode == Opcodes.CMSG_FORCE_WALK_SPEED_CHANGE_ACK
                || opcode == Opcodes.CMSG_FORCE_SWIM_BACK_SPEED_CHANGE_ACK
                || opcode == Opcodes.CMSG_FORCE_TURN_RATE_CHANGE_ACK
                || opcode == Opcodes.CMSG_FORCE_FLIGHT_SPEED_CHANGE_ACK
                || opcode == Opcodes.CMSG_FORCE_FLIGHT_BACK_SPEED_CHANGE_ACK;
    }

    /**
     * CMaNGOS Opcodes.cpp handlers that call HandleMovementOpcodes with a bare MovementInfo
     * (no GUID/counter prefix). Do not use a numeric range — it includes SMSG and cheat opcodes.
     */
    public static boolean isLivingMoveOpcode(int opcode) {
        return switch (opcode) {
            case Opcodes.MSG_MOVE_START_FORWARD,
                    Opcodes.MSG_MOVE_START_BACKWARD,
                    Opcodes.MSG_MOVE_STOP,
                    Opcodes.MSG_MOVE_START_STRAFE_LEFT,
                    Opcodes.MSG_MOVE_START_STRAFE_RIGHT,
                    Opcodes.MSG_MOVE_STOP_STRAFE,
                    Opcodes.MSG_MOVE_JUMP,
                    Opcodes.MSG_MOVE_START_TURN_LEFT,
                    Opcodes.MSG_MOVE_START_TURN_RIGHT,
                    Opcodes.MSG_MOVE_STOP_TURN,
                    Opcodes.MSG_MOVE_START_PITCH_UP,
                    Opcodes.MSG_MOVE_START_PITCH_DOWN,
                    Opcodes.MSG_MOVE_STOP_PITCH,
                    Opcodes.MSG_MOVE_SET_RUN_MODE,
                    Opcodes.MSG_MOVE_SET_WALK_MODE,
                    Opcodes.MSG_MOVE_FALL_LAND,
                    Opcodes.MSG_MOVE_START_SWIM,
                    Opcodes.MSG_MOVE_STOP_SWIM,
                    Opcodes.MSG_MOVE_SET_FACING,
                    Opcodes.MSG_MOVE_SET_PITCH,
                    Opcodes.MSG_MOVE_HEARTBEAT,
                    Opcodes.MSG_MOVE_START_ASCEND,
                    Opcodes.MSG_MOVE_STOP_ASCEND,
                    Opcodes.MSG_MOVE_START_DESCEND -> true;
            default -> false;
        };
    }

    /** Speed-change ACK: movement + trailing float speed; malformed packets are ignored. */
    public static void forceSpeedChangeAck(WorldSession s, World world, int opcode, WowBuffer in) {
        try {
            move(s, world, opcode, in, true);
            if (in.remaining() >= 4) {
                Player p = s.player();
                p.lastAckSpeed = in.getFloat();
                // The others move this player along between two packets, so they need its speed too.
                if (opcode == Opcodes.CMSG_FORCE_RUN_SPEED_CHANGE_ACK) {
                    showSpeed(world, p, Opcodes.SMSG_SPLINE_SET_RUN_SPEED, p.runSpeed());
                } else if (opcode == Opcodes.CMSG_FORCE_WALK_SPEED_CHANGE_ACK) {
                    showSpeed(world, p, Opcodes.SMSG_SPLINE_SET_WALK_SPEED, p.speeds.walkSpeed());
                }
            }
        } catch (RuntimeException ignored) {
        }
    }

    private static void showSpeed(World world, Player p, int opcode, float speed) {
        WowBuffer seen = new WowBuffer(13);
        seen.putPackedGuid(p.guid);
        seen.putFloat(speed);
        broadcastToOthers(world, p, opcode, seen.array());
    }

    /** HandleMovementOpcodes — apply, echo to nearby (same opcode), duel bounds, explore, reveal. */
    public static void move(WorldSession s, World world, int opcode, WowBuffer in, boolean ack) {
        if (ack) {
            if (!skipAckGuid(in)) {
                return;
            }
            in.getU32();
        }
        Player player = s.player();
        MovementInfo m = MovementInfo.readC2s(in);
        if (PossessedMover.moved(world, player, opcode, m) || !acceptsMovement(player, m)) {
            return;
        }
        // CMaNGOS MovementHandler: MOVEFLAG_MASK_MOVING_OR_TURN while sitting → SetStandState(STAND)
        // (removes STANDING_CANCELS food/drink via leaveSeatedAuras).
        if ((m.moveFlags & MovementInfo.MOVEFLAG_MASK_MOVING_OR_TURN) != 0 && player.posture.isSitState()) {
            player.posture.stand();
        }
        float ox = player.x;
        float oy = player.y;
        float oz = player.z;
        if (apply(world, player, opcode, m)) {
            return;
        }
        if (player.x != ox || player.y != oy || player.z != oz) {
            HunterTame.interruptOnMove(world.spells, world.map(player.mapId, player.instanceId), player, s::send);
        }
        m.stime = (int) world.nowMs();
        WowBuffer echo = new WowBuffer(64);
        m.write(echo, true, player.guid, m.stime);
        byte[] echoed = echo.array();
        Broadcaster.nearby(world.map(player.mapId, player.instanceId), player, GameMap.VISIBILITY, opcode, echoed);
        RunInCombat.moved(world.map(player.mapId, player.instanceId), player, opcode);
        if (player.duel.duelOpponent != null && player.distance2d(player.duel.duelOpponent) > 50) {
            s.send(Opcodes.SMSG_DUEL_OUTOFBOUNDS, new byte[0]);
        }
        Discovery.check(world, s.player());
        s.revealNearby(world);
    }

    public static void splineDone(WorldSession s, WowBuffer in) {
        try {
            MovementInfo.readC2s(in);
            if (in.remaining() >= 4) {
                s.player().lastSplineDoneCounter = in.getU32();
            }
        } catch (RuntimeException ignored) {
        }
    }

    /**
     * HandleMoveTimeSkippedOpcode — raw guid + uint32. Observers get MSG_MOVE_TIME_SKIPPED
     * packed guid + skipped. Sender is excluded. Wrong guid is ignored.
     */
    public static void timeSkipped(WorldSession s, World world, WowBuffer in) {
        if (in.remaining() < 12) {
            return;
        }
        Player player = s.player();
        long guid = in.getU64();
        int skipped = in.getU32();
        if (guid != player.guid) {
            return;
        }
        WowBuffer data = new WowBuffer(16);
        data.putPackedGuid(player.guid);
        data.putU32(skipped);
        broadcastToOthers(world, player, Opcodes.MSG_MOVE_TIME_SKIPPED, data.array());
    }

    /**
     * HandleMovementOpcodes for CMSG_MOVE_FALL_RESET — apply MovementInfo, do not echo.
     * The 8606 client has no handler for this CMSG.
     */
    public static void fallReset(WorldSession s, World world, WowBuffer in) {
        Player player = s.player();
        MovementInfo m = MovementInfo.readC2s(in);
        if (PossessedMover.moved(world, player, Opcodes.CMSG_MOVE_FALL_RESET, m) || !acceptsMovement(player, m)) {
            return;
        }
        apply(world, player, 0, m);
    }

    /**
     * HandleMoveKnockBackAck — packed guid + counter + MovementInfo.
     * Observers get MSG_MOVE_KNOCK_BACK: packed guid + MovementInfo + jump cos/sin/xy/zspeed.
     * Sender excluded (SendMessageToAllWhoSeeMeMove).
     */
    public static void knockBackAck(WorldSession s, World world, WowBuffer in) {
        if (!skipAckGuid(in) || in.remaining() < 4) {
            return;
        }
        in.getU32();
        Player player = s.player();
        MovementInfo m = MovementInfo.readC2s(in);
        if (!acceptsMovement(player, m)) {
            return;
        }
        if (apply(world, player, 0, m)) {
            return;
        }
        m.stime = (int) world.nowMs();
        WowBuffer echo = new WowBuffer(80);
        m.write(echo, true, player.guid, m.stime);
        echo.putFloat(m.jumpCos);
        echo.putFloat(m.jumpSin);
        echo.putFloat(m.jumpXy);
        echo.putFloat(m.jumpZ);
        broadcastToOthers(world, player, Opcodes.MSG_MOVE_KNOCK_BACK, echo.array());
    }

    /**
     * HandleMoveFlagChangeOpcode — packed guid + counter + MovementInfo + isApplied u32.
     * Observers get response MSG (HOVER / WATER_WALK / FEATHER_FALL) with packed guid + MovementInfo.
     */
    public static void flagChangeAck(WorldSession s, World world, WowBuffer in, int responseOpcode) {
        if (!skipAckGuid(in) || in.remaining() < 4) {
            return;
        }
        in.getU32();
        Player player = s.player();
        MovementInfo m = MovementInfo.readC2s(in);
        if (in.remaining() >= 4) {
            in.getU32();
        }
        if (!acceptsMovement(player, m)) {
            return;
        }
        if (apply(world, player, 0, m)) {
            return;
        }
        m.stime = (int) world.nowMs();
        WowBuffer echo = new WowBuffer(64);
        m.write(echo, true, player.guid, m.stime);
        broadcastToOthers(world, player, responseOpcode, echo.array());
    }

    /** HandleMoveNotActiveMoverOpcode — packed guid + MovementInfo. Apply only; no echo. */
    public static void notActiveMover(WorldSession s, World world, WowBuffer in) {
        if (!skipAckGuid(in)) {
            return;
        }
        Player player = s.player();
        MovementInfo m = MovementInfo.readC2s(in);
        if (!acceptsMovement(player, m)) {
            return;
        }
        apply(world, player, 0, m);
    }

    /** CMaNGOS-tbc movement ACKs: {@code >> ObjectGuid} is a raw u64 (movement.md). */
    private static boolean skipAckGuid(WowBuffer in) {
        if (in.remaining() < 8) {
            return false;
        }
        in.getU64();
        return true;
    }

    /**
     * ProcessMovementInfo: ignore while IsBeingTeleported; VerifyMovementInfo drops
     * !IsValidMapCoord so a bad packet cannot strand the player in the void.
     */
    private static boolean acceptsMovement(Player player, MovementInfo m) {
        return !player.teleportPending && player.taxiRide == null && !Fright.steers(player)
                && MapCoords.valid(m.x, m.y, m.z, m.o);
    }

    /**
     * Relocate on the map grid and keep the last MovementInfo. True when the position is dealt with: under the world.
     * {@code opcode}: 0 for an acknowledgement.
     */
    private static boolean apply(World world, Player player, int opcode, MovementInfo m) {
        float ox = player.x;
        float oy = player.y;
        float oz = player.z;
        float oo = player.o;
        MovementInfo before = player.movement;
        player.relocate(m.x, m.y, m.z, m.o);
        world.map(player.mapId, player.instanceId).reindex(player, ox, oy);
        player.movement = m;
        world.spells.rules.endings.moved(world.spells, player, ox, oy, oz, oo, before, m);
        world.spells.rules.outdoors.moved(world.spells, player);
        // CheckAreaExploreAndOutdoor leave-inn (outdoor + outside leave radius).
        player.rest.leaveTavernIfOutside(true);
        Falling.moved(world, player, new Falling.Step(ox, oy, oz, m, opcode == Opcodes.MSG_MOVE_FALL_LAND));
        return FallOutOfWorld.caught(world, player);
    }

    private static void broadcastToOthers(World world, Player player, int opcode, byte[] pkt) {
        for (Player o : world.map(player.mapId, player.instanceId).nearbyPlayers(player, GameMap.VISIBILITY)) {
            if (o != player && o.session != null) {
                o.session.send(opcode, pkt);
            }
        }
    }
}
