package org.tbc.world.content;

/** One npc_text probability/emote slot. */
public record NpcTextSlot(float probability, String text0, String text1, int language, int[] emotes) {
    public NpcTextSlot {
        text0 = text0 == null ? "" : text0;
        text1 = text1 == null ? "" : text1;
        emotes = emotes == null || emotes.length != 6 ? new int[6] : emotes;
    }
}
