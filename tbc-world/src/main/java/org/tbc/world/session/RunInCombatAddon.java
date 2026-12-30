package org.tbc.world.session;

import org.tbc.world.Deviation;
import org.tbc.world.net.wow8606.Opcodes;

/** The checkbox in the game for {@code RunInCombat}, from the add-on of that name. docs/features/run-in-combat.md */
final class RunInCombatAddon {
    private static final String PREFIX = "RunInCombat\t";
    private static final int WHISPER = 0x07;

    private RunInCombatAddon() {
    }

    static boolean handleInbound(WorldSession s, int language, String message) {
        if (!message.startsWith(PREFIX)) {
            return false;
        }
        s.player().combatRun.wanted = !message.equals(PREFIX + "Off");
        String answer = PREFIX + (Deviation.RUN_IN_COMBAT.on() ? "Allowed" : "Disabled");
        long guid = s.player().guid;
        s.send(Opcodes.SMSG_MESSAGECHAT, ChatHandler.chatPacket(WHISPER, language, guid, guid, answer, 0));
        return true;
    }
}
