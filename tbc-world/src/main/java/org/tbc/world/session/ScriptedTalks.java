package org.tbc.world.session;

import org.tbc.common.WowBuffer;
import org.tbc.world.ai.NpcEvents;
import org.tbc.world.content.NpcAccess;
import org.tbc.world.entity.Creature;
import org.tbc.world.entity.Player;
import org.tbc.world.map.GameMap;
import org.tbc.world.world.World;

/** Conversations that a script of the NPC leads (docs/features/lua-scripts.md), before the menus of the database. */
final class ScriptedTalks {
    private static final int HELLO_BYTES = 8;
    private static final int SELECT_BYTES = 16;

    private ScriptedTalks() {
    }

    /** CMSG_GOSSIP_HELLO. @return false, with {@code in} untouched, when the standard menu has to answer */
    static boolean hello(World world, Player p, GameMap map, WowBuffer in) {
        Creature c = near(world, p, map, in, HELLO_BYTES);
        return c != null && !p.ghost && NpcEvents.gossip(c, p);
    }

    /** CMSG_GOSSIP_SELECT_OPTION: guid, menu, option. */
    static boolean select(World world, Player p, GameMap map, WowBuffer in) {
        Creature c = near(world, p, map, in, SELECT_BYTES);
        if (c == null) {
            return false;
        }
        int at = in.rpos();
        in.getU64();
        int menu = in.getU32();
        int option = in.getU32();
        in.rpos(at);
        return NpcEvents.gossipSelect(c, p, menu, option);
    }

    private static Creature near(World world, Player p, GameMap map, WowBuffer in, int bytes) {
        if (in.remaining() < bytes) {
            return null;
        }
        int at = in.rpos();
        Creature c = world.content.npcs.find(p, map, in.getU64(), NpcAccess.ANY);
        in.rpos(at);
        return c;
    }
}
