package org.tbc.world.session;

import org.tbc.common.WowBuffer;
import org.tbc.world.entity.Player;
import org.tbc.world.net.wow8606.MovementInfo;
import org.tbc.world.net.wow8606.Opcodes;
import org.tbc.world.world.World;

/**
 * A player logs out, or changes their mind: at once in an inn, on a flight or as a game master, not at all in a fight,
 * and otherwise after a while (CMaNGOS LogoutHandler).
 */
public final class LogoutHandler {
    private LogoutHandler() {}

    public static void register(OpcodeTable t) {
        t.register(Opcodes.CMSG_LOGOUT_REQUEST, LogoutHandler::request)
                .register(Opcodes.CMSG_LOGOUT_CANCEL, (s, w, in) -> cancel(s))
                // logout.md: CMaNGOS HandlePlayerLogoutOpcode is empty — not a LOGOUT_REQUEST substitute
                .register(Opcodes.CMSG_PLAYER_LOGOUT, (s, w, in) -> { });
    }

    public static void request(WorldSession s, World world, WowBuffer in) {
        Player player = s.player();
        int fallMask = MovementInfo.MOVEFLAG_FALLING | MovementInfo.MOVEFLAG_FALLINGFAR;
        boolean cant = player.inCombat
                || player.duel.duelOpponent != null
                || (player.movement.moveFlags & fallMask) != 0;
        boolean inst = player.rest.resting
                || player.taxiPath != 0
                || s.account().gmlevel() >= world.config.instantLogout();
        WowBuffer b = new WowBuffer(5);
        b.putU32(cant ? 1 : 0);
        b.putU8(!cant && inst ? 1 : 0);
        s.send(Opcodes.SMSG_LOGOUT_RESPONSE, b.array());
        if (cant) {
            s.clearLogoutAt();
            return;
        }
        if (inst) {
            s.logout(world, true);
        } else {
            s.scheduleLogout(world.nowMs() + WorldSession.LOGOUT_DELAY_MS);
        }
    }

    public static void cancel(WorldSession s) {
        s.clearLogoutAt();
        s.send(Opcodes.SMSG_LOGOUT_CANCEL_ACK, new byte[0]);
    }
}
