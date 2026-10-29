package org.tbc.world.session;

import org.tbc.common.WowBuffer;
import org.tbc.world.net.wow8606.Opcodes;
import org.tbc.world.world.World;

/**
 * Logout request / cancel / player-logout (CMaNGOS LogoutHandler / empty PlayerLogout).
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
        s.handleLogoutRequest(world);
    }

    public static void cancel(WorldSession s) {
        s.handleLogoutCancel();
    }
}
