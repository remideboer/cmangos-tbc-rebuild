package org.tbc.world.session;

import org.tbc.world.world.Account;
import org.tbc.world.world.World;

/**
 * Notices a client that pings faster than the real one does, which tells of a sped-up clock (CMaNGOS
 * WorldSocket::HandlePing). A game master may.
 *
 * <p>Changes when: the server judges the pings of a client in another way.
 */
final class PingWatch {
    private static final int FASTEST_MS = 27_000;
    private int overspeedPings;
    private long lastPingMs;

    /** Counts this ping; true when the client has to go. */
    boolean tooMany(World world, Account account) {
        long now = world.nowMs();
        if (lastPingMs != 0 && now - lastPingMs < FASTEST_MS) {
            overspeedPings++;
            int allowed = world.config.maxOverspeedPings();
            if (overspeedPings > allowed && allowed > 0 && (account == null || account.gmlevel() == 0)) {
                return true;
            }
        } else {
            overspeedPings = 0;
        }
        lastPingMs = now;
        return false;
    }
}
