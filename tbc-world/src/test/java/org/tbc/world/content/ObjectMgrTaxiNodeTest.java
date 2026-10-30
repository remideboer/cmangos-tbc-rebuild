package org.tbc.world.content;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;

/** ObjectMgr.cpp GetNearestTaxiNode — same map, team mount flag, nearest 3D node. */
class ObjectMgrTaxiNodeTest {
    private static final int ALLIANCE = 469;
    private static final int HORDE = 67;

    @Test
    void nearestTaxiNodeWhenAllianceShouldPickCloserAllianceNodeOnThisMap() {
        ObjectMgr mgr = new ObjectMgr();
        mgr.taxiNodes.put(1, new TaxiNode(1, 0, 0f, 0f, 0f, true, false));
        mgr.taxiNodes.put(2, new TaxiNode(2, 0, 10f, 0f, 0f, true, false));
        mgr.taxiNodes.put(3, new TaxiNode(3, 0, 1f, 0f, 0f, false, true));
        mgr.taxiNodes.put(4, new TaxiNode(4, 1, 0f, 0f, 0f, true, true));
        assertEquals(1, mgr.nearestTaxiNode(3f, 0f, 0f, 0, ALLIANCE));
    }

    @Test
    void nearestTaxiNodeWhenHordeShouldIgnoreAllianceOnlyNodes() {
        ObjectMgr mgr = new ObjectMgr();
        mgr.taxiNodes.put(1, new TaxiNode(1, 0, 0f, 0f, 0f, true, false));
        mgr.taxiNodes.put(2, new TaxiNode(2, 0, 30f, 0f, 0f, false, true));
        assertEquals(2, mgr.nearestTaxiNode(0f, 0f, 0f, 0, HORDE));
    }

    @Test
    void nearestTaxiNodeWhenCloserInThreeDimensionsShouldWin() {
        ObjectMgr mgr = new ObjectMgr();
        mgr.taxiNodes.put(1, new TaxiNode(1, 0, 5f, 0f, 0f, true, true));
        mgr.taxiNodes.put(2, new TaxiNode(2, 0, 0f, 0f, 20f, true, true));
        assertEquals(1, mgr.nearestTaxiNode(0f, 0f, 0f, 0, ALLIANCE));
    }

    @Test
    void nearestTaxiNodeWhenNoneMatchShouldReturnZero() {
        ObjectMgr mgr = new ObjectMgr();
        mgr.taxiNodes.put(1, new TaxiNode(1, 1, 0f, 0f, 0f, true, true));
        assertEquals(0, mgr.nearestTaxiNode(0f, 0f, 0f, 0, ALLIANCE));
        assertEquals(0, new ObjectMgr().nearestTaxiNode(0f, 0f, 0f, 0, HORDE));
    }
}
