package org.tbc.world.content;

import java.util.Map;

/** The flight master nearest to a place, for one side (CMaNGOS ObjectMgr::GetNearestTaxiNode). */
public final class NearestTaxiNode {

    static final int TEAM_ALLIANCE = 469;

    private NearestTaxiNode() {
    }

    public static int find(Map<Integer, TaxiNode> taxiNodes, float x, float y, float z, int mapId, int team) {
        boolean alliance = team == TEAM_ALLIANCE;
        int id = 0;
        float best = Float.MAX_VALUE;
        boolean found = false;
        for (TaxiNode n : taxiNodes.values()) {
            if (n.mapId() != mapId) {
                continue;
            }
            if (alliance ? !n.alliance() : !n.horde()) {
                continue;
            }
            float dx = n.x() - x;
            float dy = n.y() - y;
            float dz = n.z() - z;
            float dist2 = dx * dx + dy * dy + dz * dz;
            if (!found || dist2 < best) {
                found = true;
                best = dist2;
                id = n.id();
            }
        }
        return id;
    }
}
