package org.tbc.world.session;

import org.tbc.common.WowBuffer;
import org.tbc.world.entity.Player;
import org.tbc.world.net.wow8606.Opcodes;
import org.tbc.world.net.wow8606.UpdateBuilder;
import org.tbc.world.net.wow8606.UpdateFields;
import org.tbc.world.world.World;

/**
 * Small messages of the client that need no more than an answer or a field: time, zone, selection, action buttons,
 * cinematics and titles (CMaNGOS MiscHandler).
 *
 * <p>Changes when: one of these messages changes. A subject that grows deserves a handler of its own.
 * <p>Works with: {@link WorldSession} (the player, and the way back), {@link WeatherHandler} and
 * {@link LivingPresence} (what a player hears about a new zone), {@link PossessedMover} (which unit the client
 * steers).
 */
public final class MiscHandler {
    private MiscHandler() {}

    public static void register(OpcodeTable t) {
        t.register(Opcodes.CMSG_QUERY_TIME, MiscHandler::queryTime)
                .register(Opcodes.CMSG_TIME_SYNC_RESP, MiscHandler::timeSyncResp)
                .register(Opcodes.CMSG_SET_ACTIVE_MOVER, MiscHandler::setActiveMover)
                .register(Opcodes.CMSG_ZONEUPDATE, MiscHandler::zoneUpdate)
                .register(Opcodes.CMSG_SET_ACTION_BUTTON, MiscHandler::setActionButton)
                .register(Opcodes.CMSG_NEXT_CINEMATIC_CAMERA, MiscHandler::cinematicAck)
                .register(Opcodes.CMSG_COMPLETE_CINEMATIC, MiscHandler::cinematicAck)
                .register(Opcodes.CMSG_SET_SELECTION, MiscHandler::setSelection)
                .register(Opcodes.CMSG_SET_TITLE, MiscHandler::setTitle);
    }

    public static void queryTime(WorldSession s, World world, WowBuffer in) {
        WowBuffer b = new WowBuffer(8);
        b.putU32((int) (System.currentTimeMillis() / 1000));
        b.putU32(0);
        s.send(Opcodes.SMSG_QUERY_TIME_RESPONSE, b.array());
    }

    public static void timeSyncResp(WorldSession s, World world, WowBuffer in) {
        in.skip(Math.min(8, in.remaining()));
    }

    public static void setActiveMover(WorldSession s, World world, WowBuffer in) {
        if (s.player() != null && in.remaining() >= 8) {
            PossessedMover.named(s.player(), in.getU64());
        }
    }

    public static void zoneUpdate(WorldSession s, World world, WowBuffer in) {
        Player player = s.player();
        if (player == null || in.remaining() < 4) {
            return;
        }
        player.zoneClient = in.getU32();
        int zone = world.areas.zoneId(player.zoneClient);
        player.zoneId = zone > 0 ? zone : player.zoneId;
        WeatherHandler.sendSnapshot(s, world, player.zoneId);
        LivingPresence.arrive(world, player, player.zoneId);
        world.spells.rules.mounts.arrived(world.spells, player);
        Discovery.check(world, s.player());
    }

    public static void setActionButton(WorldSession s, World world, WowBuffer in) {
        Player player = s.player();
        if (player == null || in.remaining() < 5) {
            return;
        }
        int button = in.getU8();
        int packed = in.getU32();
        if (button < 132) {
            player.actionButtons[button] = packed;
        }
    }

    public static void cinematicAck(WorldSession s, World world, WowBuffer in) {
        // CMaNGOS HandleNextCinematicCamera / CompleteCinematic — no S2C.
    }

    public static void setSelection(WorldSession s, World world, WowBuffer in) {
        Player player = s.player();
        if (player == null) {
            return;
        }
        player.selection = in.remaining() >= 8 ? in.getU64() : 0;
        var met = world.map(player.mapId, player.instanceId).creatures.get(player.selection);
        var faction = met == null ? null : world.factions.template(met);
        if (faction != null) {
            org.tbc.world.content.ReputationGains.meet(player, faction.faction, s::send);
        }
    }

    public static void setTitle(WorldSession s, World world, WowBuffer in) {
        Player player = s.player();
        if (player == null) {
            return;
        }
        int title = in.remaining() >= 4 ? in.getU32() : 0;
        // HandleSetTitleOpcode — title>0 && <64 require known; else clear to 0.
        if (title > 0 && title < 64) {
            if (!player.knownTitles.contains(title)) {
                return;
            }
        } else {
            title = 0;
        }
        player.setInt(UpdateFields.PLAYER_CHOSEN_TITLE, title);
        player.selectedTitle = title;
        var upd = UpdateBuilder.maybeCompress(
                UpdateBuilder.values(player, UpdateFields.PLAYER_CHOSEN_TITLE));
        s.send(upd.opcode(), upd.payload());
    }

    /** MiscHandler::HandleRealmSplitOpcode — echo unk, state 0 (normal), date 01/01/01. */
    public static void realmSplit(WorldSession s, World world, WowBuffer in) {
        if (in.remaining() < 4) {
            return;
        }
        int unk = in.getU32();
        WowBuffer out = new WowBuffer(32);
        out.putU32(unk);
        out.putU32(0);
        out.putCString("01/01/01");
        s.send(Opcodes.SMSG_REALM_SPLIT, out.array());
    }
}
