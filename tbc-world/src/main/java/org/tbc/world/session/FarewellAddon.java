package org.tbc.world.session;

import org.tbc.world.entity.Player;
import org.tbc.world.world.NpcTalks;

/**
 * The add-on NpcFarewell tells that the last window of an NPC closed: the 2.4.3 client sends nothing for it
 * (CloseGossip 0x4DA500, CloseMerchant 0x4CDF60).
 */
final class FarewellAddon {
    private static final String CLOSED = "NpcFarewell\tClosed";

    private FarewellAddon() {
    }

    static boolean handleInbound(Player p, String message) {
        if (!CLOSED.equals(message)) {
            return false;
        }
        NpcTalks.farewell(p);
        return true;
    }
}
