package org.tbc.world.dbscript;

/** One broadcast_text row: what an NPC says, how, and the sound and emotes that go with it. */
public record BroadcastText(int id, String male, String female, int chatType, int language, int sound, int emote) {
    /** CMaNGOS BroadcastText::GetText — the female line only for a female speaker, or when it is the only line. */
    public String text(boolean femaleSpeaker) {
        if ((femaleSpeaker || male.isEmpty()) && !female.isEmpty()) {
            return female;
        }
        return male;
    }
}
