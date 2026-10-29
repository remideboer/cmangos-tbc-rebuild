package org.tbc.world.session;

import org.tbc.common.WowBuffer;
import org.tbc.world.entity.Creature;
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

    /** spell.md CMSG_GET_MIRRORIMAGE_DATA — SMSG_MIRRORIMAGE_DATA (CMaNGOS HandleGetMirrorimageData). */
    public static void mirrorImage(WorldSession s, World world, WowBuffer in) {
        Player player = s.player();
        if (player == null || in.remaining() < 8) {
            return;
        }
        long guid = in.getU64();
        Creature clone = world.map(player.mapId, player.instanceId).creatures.get(guid);
        if (clone == null) {
            return;
        }
        if (clone.auras.stream().noneMatch(a -> a.spellId() == WorldSession.SPELL_MIRROR_IMAGE)) {
            return;
        }
        Player caster = org.tbc.world.companion.CompanionAppearance.resolveAppearanceSource(player, clone, world);
        if (caster == null) {
            caster = world.playerByGuid(clone.mirrorImageCasterGuid);
        }
        WowBuffer out = new WowBuffer(68);
        out.putU64(guid);
        out.putU32(clone.getInt(UpdateFields.UNIT_FIELD_DISPLAYID));
        int bytes0 = clone.getInt(UpdateFields.UNIT_FIELD_BYTES_0);
        out.putU8(bytes0 & 0xFF);
        out.putU8((bytes0 >> 16) & 0xFF);
        if (caster != null) {
            out.putU8(caster.skin & 0xFF);
            out.putU8(caster.face & 0xFF);
            out.putU8(caster.hairStyle & 0xFF);
            out.putU8(caster.hairColor & 0xFF);
            out.putU8(caster.facialHair & 0xFF);
            out.putU32(caster.guildId);
            int[] displays = org.tbc.world.companion.CompanionAppearance.mirrorEquipmentDisplays(
                    caster, world.objectMgr);
            for (int display : displays) {
                out.putU32(display);
            }
        } else {
            out.putU8(0);
            out.putU8(0);
            out.putU8(0);
            out.putU8(0);
            out.putU8(0);
            out.putU32(0);
            for (int i = 0; i < 11; i++) {
                out.putU32(0);
            }
        }
        s.send(Opcodes.SMSG_MIRRORIMAGE_DATA, out.array());
    }

    /** spell.md CMSG_FAR_SIGHT — Camera SetView/ResetView, do not rewrite PLAYER_FARSIGHT. */
    public static void farSight(WorldSession s, World world, WowBuffer in) {
        Player player = s.player();
        if (player == null || in.remaining() < 1) {
            return;
        }
        int op = in.getU8() & 0xFF;
        long far = player.farSightGuid();
        if (far == 0) {
            return;
        }
        Creature obj = world.map(player.mapId, player.instanceId).creatures.get(far);
        if (obj == null) {
            return;
        }
        switch (op) {
            case 0 -> player.setCameraViewGuid(0);
            case 1 -> player.setCameraViewGuid(far);
            default -> {
            }
        }
    }

    /** movement.md CMSG_SUMMON_RESPONSE — SummonIfPossible then TeleportTo. */
    public static void summonResponse(WorldSession s, World world, WowBuffer in) {
        Player player = s.player();
        if (player == null || !player.alive() || player.inCombat) {
            return;
        }
        if (in.remaining() < 9) {
            return;
        }
        long summoner = in.getU64();
        boolean agree = (in.getU8() & 0xFF) != 0;
        if (!player.summonIfPossible(agree, summoner, world.nowMs())) {
            return;
        }
        world.teleport(player, player.summonMapId, player.summonX, player.summonY, player.summonZ, player.o);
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
        Player player = s.player();
        if (player == null) {
            return;
        }
        WowBuffer cd = new WowBuffer(8);
        cd.putU32(3000);
        s.send(Opcodes.SMSG_DUEL_COUNTDOWN, cd.array());
        long started = world.nowMs();
        player.duelCountdownStartMs = started;
        if (player.duelOpponent != null) {
            player.duelOpponent.duelCountdownStartMs = started;
            if (player.duelOpponent.session != null) {
                player.duelOpponent.session.send(Opcodes.SMSG_DUEL_COUNTDOWN, cd.array());
            }
        }
    }

    /**
     * HandleDuelCancelledOpcode when startTime is 0: DuelComplete(DUEL_INTERRUPTED).
     * SMSG_DUEL_COMPLETE uint8 0 to both; no SMSG_DUEL_WINNER. Guid is read and unused.
     */
    public static void duelCancelled(WorldSession s, World world, WowBuffer in) {
        Player player = s.player();
        if (player == null) {
            return;
        }
        if (in.remaining() >= 8) {
            in.getU64();
        }
        Player opponent = player.duelOpponent;
        if (opponent == null) {
            return;
        }
        player.promoteDuel(world.nowMs());
        if (player.duelStartedAtMs != 0) {
            world.forfeitDuel(player);
            return;
        }
        byte[] complete = new byte[] {0};
        s.send(Opcodes.SMSG_DUEL_COMPLETE, complete);
        if (opponent.session != null) {
            opponent.session.send(Opcodes.SMSG_DUEL_COMPLETE, complete);
        }
        player.completeDuel();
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
