package org.tbc.world.session;

import org.tbc.common.WowBuffer;
import org.tbc.world.net.wow8606.Opcodes;
import org.tbc.world.world.World;

/**
 * The client saves its settings on the server, or asks for them back (CMSG_UPDATE_ACCOUNT_DATA,
 * CMSG_REQUEST_ACCOUNT_DATA). What is kept is in {@link AccountData}.
 */
public final class AccountDataHandler {
    private AccountDataHandler() {}

    public static void register(OpcodeTable t) {
        t.register(Opcodes.CMSG_UPDATE_ACCOUNT_DATA, AccountDataHandler::update)
                .register(Opcodes.CMSG_REQUEST_ACCOUNT_DATA, AccountDataHandler::request);
    }

    public static void update(WorldSession s, World world, WowBuffer in) {
        s.handleUpdateAccountData(world, in);
    }

    public static void request(WorldSession s, World world, WowBuffer in) {
        s.handleRequestAccountData(in);
    }
}
