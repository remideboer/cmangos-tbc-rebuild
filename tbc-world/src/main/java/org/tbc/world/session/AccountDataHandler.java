package org.tbc.world.session;

import org.tbc.common.WowBuffer;
import org.tbc.world.net.wow8606.Opcodes;
import org.tbc.world.world.World;

/** CMSG_UPDATE_ACCOUNT_DATA / REQUEST_ACCOUNT_DATA (CMaNGOS MiscHandler account-data path). */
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
