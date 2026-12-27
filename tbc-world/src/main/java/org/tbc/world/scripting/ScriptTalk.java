package org.tbc.world.scripting;

import org.tbc.common.WowBuffer;
import org.tbc.world.content.NpcText;
import org.tbc.world.content.NpcTextSlot;
import org.tbc.world.entity.Creature;
import org.tbc.world.entity.Player;
import org.tbc.world.net.wow8606.Opcodes;
import org.tbc.world.world.Broadcaster;
import org.tbc.world.world.World;

import java.nio.charset.StandardCharsets;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.zip.CRC32;

/** The conversations of one scripted NPC: one page a player. */
final class ScriptTalk {
    /** Menus and texts of the database stay far below this. */
    static final int FIRST_ID = 0x4000_0000;
    /** GOSSIP_ICON_CHAT. */
    private static final int ICON_CHAT = 0;

    /** Every page has a number of its own, so that a late click on an older page does nothing. */
    private static int pages;

    private final Map<Long, Page> open = new HashMap<>();

    /** @param run what the script does when the player picks it */
    record Option(String text, Object run) {
    }

    private record Page(int menu, List<Option> options) {
    }

    static boolean owns(int menu) {
        return menu >= FIRST_ID;
    }

    boolean with(Player p) {
        return open.containsKey(p.guid);
    }

    /** SMSG_GOSSIP_MESSAGE. The client handles a click on a quest itself, so those need no option. */
    void show(Creature c, Player p, String text, List<Option> options, World world) {
        int menu = FIRST_ID + (pages++ & (FIRST_ID - 1));
        open.put(p.guid, new Page(menu, options));
        WowBuffer b = new WowBuffer(64);
        b.putU64(c.guid);
        b.putU32(menu);
        b.putU32(textId(text, world.objectMgr.npcTexts));
        b.putU32(options.size());
        for (int i = 0; i < options.size(); i++) {
            b.putU32(i);
            b.putU8(ICON_CHAT);
            b.putU8(0);
            b.putU32(0);
            b.putCString(options.get(i).text());
            b.putCString("");
        }
        world.content.scriptedQuests.putRows(b, p, c);
        Broadcaster.toPlayer(p, Opcodes.SMSG_GOSSIP_MESSAGE, b.array());
    }

    /**
     * The client keeps every text it ever got in a file under its number and never asks again. So the number follows from
     * the text: another text, also after a reload or a restart, has another one.
     */
    private static int textId(String text, Map<Integer, NpcText> texts) {
        CRC32 sum = new CRC32();
        sum.update(text.getBytes(StandardCharsets.UTF_8));
        int id = FIRST_ID | (int) sum.getValue() & (FIRST_ID - 1);
        texts.put(id, new NpcText(id, new NpcTextSlot[] {new NpcTextSlot(1f, text, text, 0, new int[6])}));
        return id;
    }

    /** The page is over. @return what the player picked; null for a page that is not the last one */
    Option pick(Player p, int menu, int option) {
        Page page = open.get(p.guid);
        if (page == null || page.menu() != menu || option < 0 || option >= page.options().size()) {
            return null;
        }
        open.remove(p.guid);
        return page.options().get(option);
    }

    void forget(Player p) {
        open.remove(p.guid);
    }

    static void sendClosed(Player p) {
        Broadcaster.toPlayer(p, Opcodes.SMSG_GOSSIP_COMPLETE, new byte[0]);
    }
}
