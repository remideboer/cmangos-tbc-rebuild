package org.tbc.world.debug;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.concurrent.ConcurrentLinkedDeque;

/** Last N C2S/S2C opcodes per player name. Lab inspect only. */
public final class DebugPacketRing {
    static final int CAP = 64;
    private static final ConcurrentLinkedDeque<Row> ROWS = new ConcurrentLinkedDeque<>();

    private DebugPacketRing() {
    }

    public static void record(String who, String dir, int opcode, String name, int payloadLen) {
        String player = who == null || who.isEmpty() ? "-" : who;
        ROWS.addLast(new Row(player, dir == null ? "?" : dir, opcode, name == null ? "" : name, payloadLen,
                System.currentTimeMillis()));
        while (ROWS.size() > CAP * 8) {
            ROWS.pollFirst();
        }
    }

    public static void clear() {
        ROWS.clear();
    }

    static List<Row> recent(String who, int limit) {
        int cap = Math.max(1, Math.min(limit, CAP));
        String want = who == null ? "" : who.toLowerCase(Locale.ROOT);
        List<Row> all = new ArrayList<>();
        for (Row row : ROWS) {
            if (want.isEmpty() || row.who.toLowerCase(Locale.ROOT).equals(want)) {
                all.add(row);
            }
        }
        int from = Math.max(0, all.size() - cap);
        return all.subList(from, all.size());
    }

    record Row(String who, String dir, int opcode, String name, int payloadLen, long atMs) {
    }
}
