package org.tbc.world.session;

import org.tbc.common.WowBuffer;
import org.tbc.world.entity.Group;
import org.tbc.world.entity.Player;
import org.tbc.world.instance.Instances;
import org.tbc.world.net.wow8606.Opcodes;
import org.tbc.world.world.World;

/** A player resets dungeons or chooses normal or heroic (CMaNGOS MiscHandler.cpp; instance.md). */
public final class InstanceHandler {
    private InstanceHandler() {}

    public static void register(OpcodeTable t) {
        t.register(Opcodes.CMSG_RESET_INSTANCES, (s, w, in) -> resetInstances(s, w))
                .register(Opcodes.MSG_SET_DUNGEON_DIFFICULTY, (s, w, in) -> setDungeonDifficulty(s, in));
    }

    /** MiscHandler::HandleResetInstancesOpcode — one answer for each dungeon the player or the group is bound to. */
    public static void resetInstances(WorldSession s, World world) {
        for (Instances.Reset r : world.instances.reset(s.player())) {
            WowBuffer out = new WowBuffer(8);
            if (r.done()) {
                out.putU32(r.mapId());
                s.send(Opcodes.SMSG_INSTANCE_RESET, out.array());
            } else {
                out.putU32(0);
                out.putU32(r.mapId());
                s.send(Opcodes.SMSG_INSTANCE_RESET_FAILED, out.array());
            }
        }
    }

    /**
     * MiscHandler.cpp HandleSetDungeonDifficultyOpcode + SendDungeonDifficulty (instance.md). Custom: heroic asks for no
     * level (FR-INS-003), where CMaNGOS wants 70.
     */
    public static void setDungeonDifficulty(WorldSession s, WowBuffer in) {
        Player p = s.player();
        if (in.remaining() < 4) {
            return;
        }
        int mode = in.getU32();
        if (mode >= 2) {
            return;
        }
        if (mode == p.difficulty) {
            return;
        }
        if (p.instanceId != 0) {
            return;
        }
        Group g = p.group;
        if (g != null) {
            if (g.leaderGuid != p.guid) {
                return;
            }
            g.instanceId = 0;
            g.bindMap = 0;
            g.difficulty = mode;
            for (Player m : g.members) {
                m.difficulty = mode;
                if (m.session != null) {
                    m.session.send(Opcodes.MSG_SET_DUNGEON_DIFFICULTY, difficultyPacket(mode, true));
                }
            }
            return;
        }
        p.difficulty = mode;
        s.send(Opcodes.MSG_SET_DUNGEON_DIFFICULTY, difficultyPacket(mode, false));
    }

    /** Group::AddMember: who joins gets the difficulty of the group. Custom: at every level (FR-INS-003). */
    static void takeGroupDifficulty(Player p) {
        if (p.difficulty == p.group.difficulty) {
            return;
        }
        p.difficulty = p.group.difficulty;
        p.session.send(Opcodes.MSG_SET_DUNGEON_DIFFICULTY, difficultyPacket(p.difficulty, true));
    }

    private static byte[] difficultyPacket(int mode, boolean inGroup) {
        WowBuffer b = new WowBuffer(12);
        b.putU32(mode);
        b.putU32(1);
        b.putU32(inGroup ? 1 : 0);
        return b.array();
    }
}
