package org.tbc.world.content;

/** npc_text row (eight gossip text options). */
public record NpcText(int id, NpcTextSlot[] slots) {
    public NpcText {
        NpcTextSlot[] eight = new NpcTextSlot[Content.MAX_GOSSIP_TEXT_OPTIONS];
        for (int i = 0; i < eight.length; i++) {
            eight[i] = slots != null && i < slots.length && slots[i] != null
                    ? slots[i] : new NpcTextSlot(0f, "", "", 0, new int[6]);
        }
        slots = eight;
    }
}
