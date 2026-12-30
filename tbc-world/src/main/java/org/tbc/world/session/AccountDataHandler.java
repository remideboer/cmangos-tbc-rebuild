package org.tbc.world.session;

import org.tbc.common.WowBuffer;
import org.tbc.world.entity.Guid;
import org.tbc.world.entity.Player;
import org.tbc.world.net.wow8606.Opcodes;
import org.tbc.world.world.World;

/**
 * The client saves its settings on the server, or asks for them back (CMSG_UPDATE_ACCOUNT_DATA,
 * CMSG_REQUEST_ACCOUNT_DATA). Also reads them from the database when an account or a character comes in.
 *
 * <p>Changes when: the moment at which settings are read or saved changes. What is kept is in {@link AccountData}.
 */
public final class AccountDataHandler {
    private AccountDataHandler() {}

    public static void register(OpcodeTable t) {
        t.register(Opcodes.CMSG_UPDATE_ACCOUNT_DATA, AccountDataHandler::update)
                .register(Opcodes.CMSG_REQUEST_ACCOUNT_DATA, AccountDataHandler::request);
    }

    /** WorldSession::SetAccountData: the settings of a character are also taken shortly after its logout. */
    public static void update(WorldSession s, World world, WowBuffer in) {
        int type = s.accountData.update(in);
        if (type < 0) {
            return;
        }
        boolean global = AccountData.isGlobal(type);
        Player player = s.player();
        int owner = global ? s.account().id() : (player != null ? Guid.low(player.guid) : s.lastCharGuidLow);
        world.characters.saveAccountData(global, owner, type, 0L, s.accountData.slot(type));
    }

    public static void request(WorldSession s, World world, WowBuffer in) {
        byte[] payload = s.accountData.request(in);
        if (payload != null) {
            s.send(Opcodes.SMSG_UPDATE_ACCOUNT_DATA, payload);
        }
    }

    static void loadGlobal(WorldSession s, World world) {
        if (s.account() == null) {
            return;
        }
        s.accountData.clearMask(AccountData.GLOBAL_CACHE_MASK);
        for (var row : world.characters.loadAccountData(true, s.account().id())) {
            if (AccountData.isGlobal(row.type())) {
                s.accountData.setSlot(row.type(), row.time(), row.data());
            }
        }
    }

    static void loadCharacter(WorldSession s, World world) {
        Player player = s.player();
        if (player == null) {
            return;
        }
        s.accountData.clearMask(AccountData.PER_CHARACTER_CACHE_MASK);
        for (var row : world.characters.loadAccountData(false, Guid.low(player.guid))) {
            if (!AccountData.isGlobal(row.type())) {
                s.accountData.setSlot(row.type(), row.time(), row.data());
            }
        }
    }
}
