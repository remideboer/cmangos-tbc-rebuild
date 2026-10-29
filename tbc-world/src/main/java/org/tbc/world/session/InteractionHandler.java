package org.tbc.world.session;

import org.tbc.common.WowBuffer;
import org.tbc.world.net.wow8606.Opcodes;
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
        s.handleUnlearnSkill(in);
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
        s.handleInspect(in);
    }

    public static void duelAccepted(WorldSession s, World world, WowBuffer in) {
        s.handleDuel(world);
    }

    public static void duelCancelled(WorldSession s, World world, WowBuffer in) {
        s.cancelDuel(world, in);
    }

    public static void togglePvp(WorldSession s, World world, WowBuffer in) {
        s.togglePvp(in);
    }
}
