package org.tbc.world.session;

import org.tbc.common.WowBuffer;
import org.tbc.world.companion.Companion;
import org.tbc.world.content.QuestTemplate;
import org.tbc.world.entity.Player;
import org.tbc.world.net.wow8606.Opcodes;
import org.tbc.world.world.World;

/** A player shares a quest with the party (CMSG_PUSHQUESTTOPARTY; CMaNGOS HandlePushQuestToParty). */
public final class QuestShareHandler {
    private QuestShareHandler() {}

    public static void register(OpcodeTable t) {
        t.register(Opcodes.CMSG_PUSHQUESTTOPARTY, (s, w, in) -> pushQuestToParty(s, w, in));
    }

    public static void pushQuestToParty(WorldSession s, World world, WowBuffer in) {
        Player p = s.player();
        int q = in.remaining() >= 4 ? in.getU32() : 0;
        WowBuffer result = new WowBuffer(9);
        result.putU64(p.guid);
        result.putU8(0);
        s.send(Opcodes.MSG_QUEST_PUSH_RESULT, result.array());
        if (p.group != null) {
            for (Player m : p.group.members) {
                if (m != p && m.session != null) {
                    WowBuffer d = new WowBuffer(8);
                    d.putU32(q);
                    m.session.send(Opcodes.SMSG_QUESTGIVER_QUEST_DETAILS, d.array());
                }
            }
        }
        shareWithCompanions(s, world, p, q);
    }

    /** PlayerbotAI::AcceptQuest — companion has no client, so the snapshot takes the quest. */
    private static void shareWithCompanions(WorldSession s, World world, Player owner, int questId) {
        for (Companion c : owner.companions) {
            if (c == null || c.snapshot() == null) {
                continue;
            }
            int code = world.content.shareWithCompanion(
                    owner, c.snapshot(), c.worldBody(), questId, world::nextItemGuid);
            if (code < 0) {
                continue;
            }
            WowBuffer one = new WowBuffer(9);
            one.putU64(c.snapshot().guid);
            one.putU8(code);
            s.send(Opcodes.MSG_QUEST_PUSH_RESULT, one.array());
            if (code == 2) {
                QuestTemplate taken = world.objectMgr.quest(questId);
                String title = taken == null || taken.title() == null ? "" : taken.title();
                s.send(Opcodes.SMSG_MESSAGECHAT, WorldSession.chatPacket(
                        0, 0, 0, 0, c.snapshot().name + " accepts " + title + ".", 0));
                world.characters.save(c.snapshot());
            }
        }
    }
}
