package org.tbc.world.session;

import org.tbc.common.WowBuffer;
import org.tbc.world.entity.Player;
import org.tbc.world.entity.Unit;
import org.tbc.world.net.wow8606.Opcodes;
import org.tbc.world.net.wow8606.UpdateBuilder;
import org.tbc.world.net.wow8606.UpdateFields;
import org.tbc.world.world.World;

/**
 * World object / duel / PvP-flag / summon / far-sight / mirror-image / unlearn-skill
 * (CMaNGOS MiscHandler + DuelHandler scraps still on the session switch).
 */
public final class InteractionHandler {
    private InteractionHandler() {}

    public static void register(OpcodeTable t) {
        t.register(Opcodes.CMSG_UNLEARN_SKILL, InteractionHandler::unlearnSkill)
                .register(Opcodes.CMSG_GET_MIRRORIMAGE_DATA, InteractionHandler::mirrorImage)
                .register(Opcodes.CMSG_FAR_SIGHT, InteractionHandler::farSight)
                .register(Opcodes.CMSG_SUMMON_RESPONSE, InteractionHandler::summonResponse)
                .register(Opcodes.CMSG_GAMEOBJ_USE, InteractionHandler::gameObjectUse)
                .register(Opcodes.CMSG_INSPECT, InteractionHandler::inspect)
                .register(Opcodes.CMSG_DUEL_ACCEPTED, InteractionHandler::duelAccepted)
                .register(Opcodes.CMSG_DUEL_CANCELLED, InteractionHandler::duelCancelled)
                .register(Opcodes.CMSG_TOGGLE_PVP, InteractionHandler::togglePvp);
    }

    public static void unlearnSkill(WorldSession s, World world, WowBuffer in) {
        Player player = s.player();
        if (player == null || in.remaining() < 4) {
            return;
        }
        player.unlearnSkill(in.getU32());
    }

    public static void mirrorImage(WorldSession s, World world, WowBuffer in) {
        s.handleGetMirrorImageData(world, in);
    }

    public static void farSight(WorldSession s, World world, WowBuffer in) {
        s.handleFarSight(world, in);
    }

    public static void summonResponse(WorldSession s, World world, WowBuffer in) {
        s.handleSummonResponse(world, in);
    }

    public static void gameObjectUse(WorldSession s, World world, WowBuffer in) {
        s.handleGoUse(world, in);
    }

    public static void inspect(WorldSession s, World world, WowBuffer in) {
        long guid = in.remaining() >= 8 ? in.getU64() : 0;
        WowBuffer out = new WowBuffer(80);
        out.putPackedGuid(guid);
        out.putU32(0x3D);
        for (int i = 0; i < 61; i++) {
            out.putU8(0);
        }
        s.send(Opcodes.SMSG_INSPECT_TALENT, out.array());
    }

    public static void duelAccepted(WorldSession s, World world, WowBuffer in) {
        s.handleDuel(world);
    }

    public static void duelCancelled(WorldSession s, World world, WowBuffer in) {
        s.cancelDuel(world, in);
    }

    /** MiscHandler HandleTogglePvP — PLAYER_FLAGS_PVP_DESIRED + UpdatePvP(true). */
    public static void togglePvp(WorldSession s, World world, WowBuffer in) {
        Player player = s.player();
        if (player == null) {
            return;
        }
        // Sanctuary: AreaTable AREA_FLAG_SANCTUARY — no AreaTable yet; skip when zone marks sanctuary.
        if (player.pvpSanctuary) {
            return;
        }
        int flags = player.getInt(UpdateFields.PLAYER_FLAGS);
        if (in.remaining() == 1) {
            boolean desired = in.getU8() != 0;
            if (desired) {
                flags |= Player.PLAYER_FLAGS_PVP_DESIRED;
            } else {
                flags &= ~Player.PLAYER_FLAGS_PVP_DESIRED;
            }
        } else {
            flags ^= Player.PLAYER_FLAGS_PVP_DESIRED;
        }
        player.setInt(UpdateFields.PLAYER_FLAGS, flags);
        player.pvpFlagged = (flags & Player.PLAYER_FLAGS_PVP_DESIRED) != 0;
        if ((flags & Player.PLAYER_FLAGS_PVP_DESIRED) != 0) {
            int uf = player.getInt(UpdateFields.UNIT_FIELD_FLAGS);
            player.setInt(UpdateFields.UNIT_FIELD_FLAGS, uf | Unit.UNIT_FLAG_PVP);
        }
        var upd = UpdateBuilder.maybeCompress(
                UpdateBuilder.values(player, UpdateFields.PLAYER_FLAGS, UpdateFields.UNIT_FIELD_FLAGS));
        s.send(upd.opcode(), upd.payload());
    }
}
