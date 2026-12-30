package org.tbc.world.world;

import org.tbc.common.WowBuffer;
import org.tbc.world.content.ObjectMgr;
import org.tbc.world.entity.Player;
import org.tbc.world.entity.Unit;
import org.tbc.world.map.GameMap;

/**
 * Shows or hides a unit for the players near it, when it went into stealth or came out of it (CMaNGOS
 * WorldObject::UpdateVisibilityAndView).
 */
public final class VisibilityService {
    private VisibilityService() {}

    public static void updateObject(Unit u, GameMap m, int serverTime, ObjectMgr objectMgr) {
        if (u == null || m == null) {
            return;
        }
        if (u instanceof org.tbc.world.entity.Creature c) {
            c.stealthLookMs = 0;
        }
        for (Player pl : m.nearbyPlayers(u, GameMap.VISIBILITY)) {
            if (pl.session == null) {
                continue;
            }
            boolean visible = org.tbc.world.classless.CasterArmorPolicy.visibleTo(u, pl, objectMgr);
            if (!visible && pl.session.hasSeen(u.guid)) {
                WowBuffer d = new WowBuffer(8);
                d.putU64(u.guid);
                pl.session.destroyObject(u.guid, d.array());
            } else if (visible && !pl.session.hasSeen(u.guid)) {
                pl.session.revealUnit(u, serverTime);
            }
        }
    }
}
