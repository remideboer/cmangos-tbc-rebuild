package org.tbc.world.session;

import org.tbc.common.WowBuffer;
import org.tbc.world.entity.Player;
import org.tbc.world.net.wow8606.Opcodes;
import org.tbc.world.net.wow8606.UpdateBuilder;
import org.tbc.world.net.wow8606.UpdateFields;
import org.tbc.world.world.World;

/**
 * What a player switches on or off in the client: helm and cloak, extra action bars, the reputation bar, being at war
 * with a faction; also asks for the played time (CMaNGOS MiscHandler, CharacterHandler).
 */
public final class PlayerPrefsHandler {
    private PlayerPrefsHandler() {}

    public static void register(OpcodeTable t) {
        t.register(Opcodes.CMSG_PLAYED_TIME, (s, w, in) -> playedTime(s))
                .register(Opcodes.CMSG_SET_ACTIONBAR_TOGGLES, PlayerPrefsHandler::actionBarToggles)
                .register(Opcodes.CMSG_SHOWING_HELM, (s, w, in) -> toggleFlag(s, Player.PLAYER_FLAGS_HIDE_HELM))
                .register(Opcodes.CMSG_SHOWING_CLOAK, (s, w, in) -> toggleFlag(s, Player.PLAYER_FLAGS_HIDE_CLOAK))
                .register(Opcodes.CMSG_SET_TAXI_BENCHMARK_MODE, PlayerPrefsHandler::taxiBenchmark)
                .register(Opcodes.CMSG_SET_WATCHED_FACTION, PlayerPrefsHandler::watchedFaction)
                .register(Opcodes.CMSG_SET_FACTION_INACTIVE, PlayerPrefsHandler::factionInactive)
                .register(Opcodes.CMSG_SET_FACTION_ATWAR, PlayerPrefsHandler::factionAtWar);
    }

    public static void playedTime(WorldSession s) {
        WowBuffer out = new WowBuffer(8);
        out.putU32(s.player().totalPlayedTime);
        out.putU32(s.player().levelPlayedTime);
        s.send(Opcodes.SMSG_PLAYED_TIME, out.array());
    }

    public static void actionBarToggles(WorldSession s, World world, WowBuffer in) {
        if (in.remaining() < 1) {
            return;
        }
        Player player = s.player();
        int bar = in.getU8();
        int shift = Player.PLAYER_FIELD_BYTES_OFFSET_ACTION_BAR_TOGGLES * 8;
        int bytes = player.getInt(UpdateFields.PLAYER_FIELD_BYTES);
        bytes = (bytes & ~(0xFF << shift)) | ((bar & 0xFF) << shift);
        player.setInt(UpdateFields.PLAYER_FIELD_BYTES, bytes);
        var upd = UpdateBuilder.maybeCompress(UpdateBuilder.values(player, UpdateFields.PLAYER_FIELD_BYTES));
        s.send(upd.opcode(), upd.payload());
    }

    public static void taxiBenchmark(WorldSession s, World world, WowBuffer in) {
        if (in.remaining() < 1) {
            return;
        }
        Player player = s.player();
        int flags = player.getInt(UpdateFields.PLAYER_FLAGS);
        if (in.getU8() != 0) {
            flags |= Player.PLAYER_FLAGS_TAXI_BENCHMARK;
        } else {
            flags &= ~Player.PLAYER_FLAGS_TAXI_BENCHMARK;
        }
        player.setInt(UpdateFields.PLAYER_FLAGS, flags);
        var upd = UpdateBuilder.maybeCompress(UpdateBuilder.values(player, UpdateFields.PLAYER_FLAGS));
        s.send(upd.opcode(), upd.payload());
    }

    public static void watchedFaction(WorldSession s, World world, WowBuffer in) {
        if (in.remaining() < 4) {
            return;
        }
        Player player = s.player();
        int repId = in.getU32();
        player.watchedFaction = repId;
        player.setInt(UpdateFields.PLAYER_FIELD_WATCHED_FACTION_INDEX, repId);
        var upd = UpdateBuilder.maybeCompress(
                UpdateBuilder.values(player, UpdateFields.PLAYER_FIELD_WATCHED_FACTION_INDEX));
        s.send(upd.opcode(), upd.payload());
    }

    public static void factionInactive(WorldSession s, World world, WowBuffer in) {
        if (in.remaining() < 5) {
            return;
        }
        int listId = in.getU32();
        int inactive = in.getU8();
        s.player().reputations.setInactive(listId, inactive != 0);
    }

    public static void factionAtWar(WorldSession s, World world, WowBuffer in) {
        if (in.remaining() < 5) {
            return;
        }
        int listId = in.getU32();
        int flag = in.getU8();
        s.player().reputations.setAtWar(listId, flag != 0);
    }

    private static void toggleFlag(WorldSession s, int mask) {
        Player player = s.player();
        int flags = player.getInt(UpdateFields.PLAYER_FLAGS) ^ mask;
        player.setInt(UpdateFields.PLAYER_FLAGS, flags);
        var upd = UpdateBuilder.maybeCompress(UpdateBuilder.values(player, UpdateFields.PLAYER_FLAGS));
        s.send(upd.opcode(), upd.payload());
    }
}
