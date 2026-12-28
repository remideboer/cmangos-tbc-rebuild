package org.tbc.world.tester;

import org.tbc.common.WowBuffer;
import org.tbc.world.content.Content;
import org.tbc.world.entity.Creature;
import org.tbc.world.entity.Player;
import org.tbc.world.net.wow8606.Opcodes;
import org.tbc.world.world.World;

import java.util.List;
import java.util.Locale;

/**
 * {@code .tester talk}: a right click on the selected NPC, for client tests that cannot use the mouse. It decides what the
 * client decides, and then hands its packet to the session. docs/features/tester-talk.md
 */
final class TesterTalk {
    /** Wow.exe 0xba44ac holds the square of it; the size of the unit does not count. */
    private static final double CLICK_YARDS = Math.sqrt(30.8642);
    /** SMSG_QUESTGIVER_STATUS: no mark, or quests for a higher level. */
    private static final int NO_QUEST_YET = 1;

    private record Window(int npcFlag, int opcode) {
    }

    /** In the order of the client, after gossip and quest givers. */
    private static final List<Window> WINDOWS = List.of(
            new Window(Content.UNIT_NPC_FLAG_VENDOR, Opcodes.CMSG_LIST_INVENTORY),
            new Window(Content.UNIT_NPC_FLAG_FLIGHTMASTER, Opcodes.CMSG_TAXIQUERYAVAILABLENODES),
            new Window(Content.UNIT_NPC_FLAG_TRAINER, Opcodes.CMSG_TRAINER_LIST),
            new Window(Content.UNIT_NPC_FLAG_SPIRITHEALER, Opcodes.CMSG_SPIRIT_HEALER_ACTIVATE),
            new Window(Content.UNIT_NPC_FLAG_INNKEEPER, Opcodes.CMSG_BINDER_ACTIVATE),
            new Window(Content.UNIT_NPC_FLAG_BANKER, Opcodes.CMSG_BANKER_ACTIVATE),
            new Window(Content.UNIT_NPC_FLAG_PETITIONER, Opcodes.CMSG_PETITION_SHOWLIST),
            new Window(Content.UNIT_NPC_FLAG_TABARDDESIGNER, Opcodes.MSG_TABARDVENDOR_ACTIVATE),
            new Window(0x00100000, Opcodes.CMSG_BATTLEMASTER_HELLO),
            new Window(Content.UNIT_NPC_FLAG_AUCTIONEER, Opcodes.MSG_AUCTION_HELLO),
            new Window(0x00400000, Opcodes.MSG_LIST_STABLED_PETS));

    private TesterTalk() {
    }

    /** @return the line for the chat */
    static String click(World world, Player p) {
        Creature npc = world.map(p.mapId, p.instanceId).creatures.get(p.selection);
        String why = npc == null ? "nothing is selected" : refusal(world, p, npc);
        int opcode = why == null ? packet(world, p, npc) : 0;
        if (why == null && opcode == 0) {
            why = npc.name + " has nothing to say";
        }
        if (why != null) {
            return "No talk: " + why + ".";
        }
        WowBuffer guid = new WowBuffer(Long.BYTES);
        guid.putU64(npc.guid);
        p.session.handle(world, opcode, guid.array());
        return "Talk: " + Opcodes.name(opcode) + " to " + npc.name + ".";
    }

    /** The question of the server, and then the distance of the client. */
    private static String refusal(World world, Player p, Creature npc) {
        String why = world.content.npcs.refusal(p, npc);
        if (why != null) {
            return why;
        }
        double yards = p.distance3d(npc);
        return yards < CLICK_YARDS ? null : String.format(Locale.ROOT, "too far away (%.1f yards)", yards);
    }

    private static int packet(World world, Player p, Creature npc) {
        if ((npc.npcFlags & Content.UNIT_NPC_FLAG_GOSSIP) != 0) {
            return Opcodes.CMSG_GOSSIP_HELLO;
        }
        if ((npc.npcFlags & Content.UNIT_NPC_FLAG_QUESTGIVER) != 0 && world.content.questMark(p, npc) > NO_QUEST_YET) {
            return Opcodes.CMSG_QUESTGIVER_HELLO;
        }
        return WINDOWS.stream().filter(w -> (npc.npcFlags & w.npcFlag) != 0).mapToInt(Window::opcode).findFirst().orElse(0);
    }
}
