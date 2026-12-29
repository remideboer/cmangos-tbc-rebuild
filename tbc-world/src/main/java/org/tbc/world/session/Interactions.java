package org.tbc.world.session;

import org.tbc.common.WowBuffer;
import org.tbc.world.entity.Player;
import org.tbc.world.net.wow8606.Opcodes;
import org.tbc.world.spell.AuraEndings;
import org.tbc.world.world.NpcTalks;
import org.tbc.world.world.World;

import java.util.Set;

/** Player::DoInteraction and DoLoot: who talks to an NPC or loots gives up Stealth and most disguises. */
final class Interactions {
    /** The packets whose handler asks Player::GetNPCIfCanInteractWith. */
    private static final Set<Integer> TALKS = Set.of(Opcodes.CMSG_GOSSIP_HELLO, Opcodes.CMSG_GOSSIP_SELECT_OPTION,
            Opcodes.CMSG_QUESTGIVER_HELLO, Opcodes.CMSG_LIST_INVENTORY, Opcodes.CMSG_BUY_ITEM,
            Opcodes.CMSG_BUY_ITEM_IN_SLOT, Opcodes.CMSG_SELL_ITEM, Opcodes.CMSG_BUYBACK_ITEM,
            Opcodes.CMSG_REPAIR_ITEM, Opcodes.CMSG_TRAINER_LIST, Opcodes.CMSG_TRAINER_BUY_SPELL,
            Opcodes.CMSG_BANKER_ACTIVATE, Opcodes.CMSG_BINDER_ACTIVATE, Opcodes.CMSG_TAXIQUERYAVAILABLENODES,
            Opcodes.CMSG_ACTIVATETAXI, Opcodes.CMSG_ACTIVATETAXIEXPRESS, Opcodes.MSG_AUCTION_HELLO);

    private Interactions() {
    }

    static void begin(WorldSession s, World world, int opcode, WowBuffer in) {
        int flags = TALKS.contains(opcode) ? AuraEndings.INTERACTING
                : opcode == Opcodes.CMSG_LOOT ? AuraEndings.LOOTING : 0;
        Player p = s.player();
        if (p != null) {
            NpcTalks.heard(world, p, opcode, in);
        }
        if (flags != 0 && p != null) {
            world.spells.rules.endings.end(world.spells, p, flags);
        }
    }
}
