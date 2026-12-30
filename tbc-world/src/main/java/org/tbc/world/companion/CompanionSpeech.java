package org.tbc.world.companion;

import org.tbc.world.entity.Creature;
import org.tbc.world.entity.Player;
import org.tbc.world.net.wow8606.Opcodes;
import org.tbc.world.session.ChatHandler;
import org.tbc.world.session.WorldSession;
import org.tbc.world.world.TextEmotes;

import java.util.LinkedHashMap;
import java.util.Map;

/**
 * Lets a companion speak: party chat from its character, and a text emote from its body when there is one, to the owner
 * and the group of the owner. The companion itself is no member of that group.
 *
 * <p>Changes when: a companion has to be heard in another way or by others. What it says, and when, is up to the caller.
 * <p>Works with: {@link ChatHandler} (the packet, and the name behind it), {@link TextEmotes} (the emote).
 */
public final class CompanionSpeech {
    static final int CHAT_MSG_PARTY = 0x02;

    private CompanionSpeech() {
    }

    public static void say(Player owner, Companion companion, String text) {
        say(owner, companion, text, 0);
    }

    /** @param textEmote EmotesText.dbc id, 0 for none */
    static void say(Player owner, Companion companion, String text, int textEmote) {
        Player snap = companion.snapshot();
        Creature body = companion.worldBody();
        if (snap == null) {
            return;
        }
        byte[] chat = ChatHandler.chatPacket(CHAT_MSG_PARTY, 0, snap.guid, snap.guid, text, 0);
        byte[] emote = textEmote == 0 || body == null ? null : TextEmotes.packet(body.guid, textEmote, 0, "");
        for (WorldSession s : listeners(owner).values()) {
            // Group mates (and a fresh client cache) do not know the offline alt: name both GUIDs.
            ChatHandler.publishName(s, snap.guid, snap);
            if (emote != null) {
                ChatHandler.publishName(s, body.guid, snap);
            }
            s.send(Opcodes.SMSG_MESSAGECHAT, chat);
            if (emote != null) {
                s.send(Opcodes.SMSG_TEXT_EMOTE, emote);
            }
        }
    }

    /** Owner + the owner's group members with a session, each once. */
    private static Map<Long, WorldSession> listeners(Player owner) {
        Map<Long, WorldSession> out = new LinkedHashMap<>();
        if (owner == null) {
            return out;
        }
        if (owner.session != null) {
            out.put(owner.guid, owner.session);
        }
        if (owner.group != null) {
            for (Player m : owner.group.members) {
                if (m != null && m.session != null) {
                    out.putIfAbsent(m.guid, m.session);
                }
            }
        }
        return out;
    }
}
