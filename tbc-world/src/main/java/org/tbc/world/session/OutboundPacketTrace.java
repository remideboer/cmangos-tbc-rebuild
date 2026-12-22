package org.tbc.world.session;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.tbc.world.entity.Player;
import org.tbc.world.net.wow8606.Opcodes;

import java.util.List;

/**
 * Lab outbound S2C lines for {@code logs/world.log}. Opcode, size, recipient.
 * Off unless {@code LogOutboundPackets = 1}.
 */
public final class OutboundPacketTrace {
    private static final Logger log = LoggerFactory.getLogger(OutboundPacketTrace.class);
    private static volatile boolean enabled;

    private OutboundPacketTrace() {}

    public static void setEnabled(boolean on) {
        enabled = on;
    }

    public static boolean enabled() {
        return enabled;
    }

    public static String format(String playerName, int opcode, int size) {
        String who = playerName == null || playerName.isEmpty() ? "-" : playerName;
        return String.format("S2C %s (0x%X) size=%d player=%s",
                Opcodes.name(opcode), opcode, size, who);
    }

    /** Record opcode, optionally log, return a non-null payload for the sink. */
    static byte[] take(List<Integer> sentOpcodes, Player player, int opcode, byte[] payload) {
        byte[] data = payload == null ? new byte[0] : payload;
        sentOpcodes.add(opcode);
        long metric = org.tbc.world.world.TickMetrics.begin();
        if (enabled) {
            String who = player == null ? null : player.name;
            log.info(format(who, opcode, data.length));
        }
        CombatPacketAudit.onSend(player, opcode, data, enabled);
        org.tbc.world.world.TickMetrics.end("packets.audit", metric);
        return data;
    }
}
