package org.tbc.world.entity;

import org.tbc.common.WowBuffer;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;

class ReputationMgrTest {
    @Test
    void setInactiveWhenVisibleShouldSetInactiveFlag() {
        ReputationMgr r = new ReputationMgr();
        r.seedCreateDefaults(ReputationMgr.TEAM_ALLIANCE);
        r.setInactive(ReputationMgr.LIST_STORMWIND, true);
        assertEquals(ReputationMgr.FLAG_INACTIVE,
                r.flags(ReputationMgr.LIST_STORMWIND) & ReputationMgr.FLAG_INACTIVE);
        assertEquals(ReputationMgr.FLAG_VISIBLE,
                r.flags(ReputationMgr.LIST_STORMWIND) & ReputationMgr.FLAG_VISIBLE);
    }

    @Test
    void setInactiveWhenUnknownListShouldNoOp() {
        ReputationMgr r = new ReputationMgr();
        r.setInactive(ReputationMgr.LIST_STORMWIND, true);
        assertEquals(0, r.flags(ReputationMgr.LIST_STORMWIND));
    }

    @Test
    void setInactiveWhenHiddenShouldNoOp() {
        ReputationMgr r = new ReputationMgr();
        r.put(ReputationMgr.LIST_STORMWIND, ReputationMgr.FLAG_VISIBLE | ReputationMgr.FLAG_HIDDEN);
        r.setInactive(ReputationMgr.LIST_STORMWIND, true);
        assertEquals(0, r.flags(ReputationMgr.LIST_STORMWIND) & ReputationMgr.FLAG_INACTIVE);
    }

    @Test
    void setInactiveWhenInvisibleForcedShouldNoOp() {
        ReputationMgr r = new ReputationMgr();
        r.put(ReputationMgr.LIST_STORMWIND, ReputationMgr.FLAG_VISIBLE | ReputationMgr.FLAG_INVISIBLE_FORCED);
        r.setInactive(ReputationMgr.LIST_STORMWIND, true);
        assertEquals(0, r.flags(ReputationMgr.LIST_STORMWIND) & ReputationMgr.FLAG_INACTIVE);
    }

    @Test
    void setInactiveWhenNotVisibleShouldNoOp() {
        ReputationMgr r = new ReputationMgr();
        r.put(ReputationMgr.LIST_STORMWIND, 0);
        r.setInactive(ReputationMgr.LIST_STORMWIND, true);
        assertEquals(0, r.flags(ReputationMgr.LIST_STORMWIND) & ReputationMgr.FLAG_INACTIVE);
    }

    @Test
    void setInactiveWhenOffShouldClearFlag() {
        ReputationMgr r = new ReputationMgr();
        r.seedCreateDefaults(ReputationMgr.TEAM_ALLIANCE);
        r.setInactive(ReputationMgr.LIST_STORMWIND, true);
        r.setInactive(ReputationMgr.LIST_STORMWIND, false);
        assertEquals(0, r.flags(ReputationMgr.LIST_STORMWIND) & ReputationMgr.FLAG_INACTIVE);
        assertEquals(ReputationMgr.STORMWIND_ALLIANCE_FLAGS, r.flags(ReputationMgr.LIST_STORMWIND));
    }

    @Test
    void setInactiveWhenAlreadySetShouldNoOp() {
        ReputationMgr r = new ReputationMgr();
        r.seedCreateDefaults(ReputationMgr.TEAM_ALLIANCE);
        r.setInactive(ReputationMgr.LIST_STORMWIND, true);
        int once = r.flags(ReputationMgr.LIST_STORMWIND);
        r.setInactive(ReputationMgr.LIST_STORMWIND, true);
        assertEquals(once, r.flags(ReputationMgr.LIST_STORMWIND));
    }

    @Test
    void applyCrossFactionNeutralWhenHordeShouldShowStormwindNeutral() {
        ReputationMgr r = new ReputationMgr();
        r.seedCreateDefaults(67);
        r.applyCrossFactionNeutral(67);
        assertEquals(ReputationMgr.FLAG_VISIBLE, r.flags(ReputationMgr.LIST_STORMWIND));
        assertEquals(0, r.flags(ReputationMgr.LIST_STORMWIND) & ReputationMgr.FLAG_AT_WAR);
        assertEquals(ReputationMgr.OPPOSING_NEUTRAL_STANDING, r.standing(ReputationMgr.LIST_STORMWIND));
        assertEquals(ReputationMgr.FLAG_VISIBLE | ReputationMgr.FLAG_PEACE_FORCED,
                r.flags(ReputationMgr.LIST_ORGRIMMAR));
        assertEquals(0, r.standing(ReputationMgr.LIST_ORGRIMMAR));
    }

    @Test
    void applyCrossFactionNeutralWhenAlreadySetShouldKeepStanding() {
        ReputationMgr r = new ReputationMgr();
        r.applyCrossFactionNeutral(ReputationMgr.TEAM_ALLIANCE);
        r.setStanding(ReputationMgr.LIST_ORGRIMMAR, 100);
        r.applyCrossFactionNeutral(ReputationMgr.TEAM_ALLIANCE);
        assertEquals(100, r.standing(ReputationMgr.LIST_ORGRIMMAR));
    }

    @Test
    void seedCreateDefaultsWhenHordeShouldLeaveStormwindEmpty() {
        ReputationMgr r = new ReputationMgr();
        r.seedCreateDefaults(67);
        assertEquals(0, r.flags(ReputationMgr.LIST_STORMWIND));
    }

    @Test
    void writeInitialWhenStormwindSeededShouldWriteSlot19() {
        ReputationMgr r = new ReputationMgr();
        r.seedCreateDefaults(ReputationMgr.TEAM_ALLIANCE);
        WowBuffer out = new WowBuffer(4 + ReputationMgr.SLOTS * 5);
        r.writeInitial(out);
        WowBuffer in = new WowBuffer(out.array());
        assertEquals(0x80, in.getU32());
        for (int i = 0; i < ReputationMgr.LIST_STORMWIND; i++) {
            assertEquals(0, in.getU8());
            assertEquals(0, in.getU32());
        }
        assertEquals(ReputationMgr.STORMWIND_ALLIANCE_FLAGS, in.getU8());
        assertEquals(0, in.getU32());
    }

    @Test
    void setAtWarWhenBootyBayShouldSetFlag() {
        ReputationMgr r = new ReputationMgr();
        r.seedCreateDefaults(ReputationMgr.TEAM_ALLIANCE);
        r.setAtWar(ReputationMgr.LIST_BOOTY_BAY, true);
        assertEquals(ReputationMgr.FLAG_AT_WAR, r.flags(ReputationMgr.LIST_BOOTY_BAY) & ReputationMgr.FLAG_AT_WAR);
    }

    @Test
    void setAtWarWhenStormwindPeaceForcedShouldNoOp() {
        ReputationMgr r = new ReputationMgr();
        r.seedCreateDefaults(ReputationMgr.TEAM_ALLIANCE);
        r.setAtWar(ReputationMgr.LIST_STORMWIND, true);
        assertEquals(0, r.flags(ReputationMgr.LIST_STORMWIND) & ReputationMgr.FLAG_AT_WAR);
    }

    @Test
    void setAtWarWhenHatedPeaceForcedShouldSetFlag() {
        ReputationMgr r = new ReputationMgr();
        r.seedCreateDefaults(ReputationMgr.TEAM_ALLIANCE);
        r.setStanding(ReputationMgr.LIST_STORMWIND, -7000);
        r.setAtWar(ReputationMgr.LIST_STORMWIND, true);
        assertEquals(ReputationMgr.FLAG_AT_WAR, r.flags(ReputationMgr.LIST_STORMWIND) & ReputationMgr.FLAG_AT_WAR);
    }

    @Test
    void setAtWarWhenHiddenShouldNoOp() {
        ReputationMgr r = new ReputationMgr();
        r.put(ReputationMgr.LIST_BOOTY_BAY, ReputationMgr.FLAG_HIDDEN);
        r.setAtWar(ReputationMgr.LIST_BOOTY_BAY, true);
        assertEquals(0, r.flags(ReputationMgr.LIST_BOOTY_BAY) & ReputationMgr.FLAG_AT_WAR);
    }

    @Test
    void setAtWarWhenOffShouldClearFlag() {
        ReputationMgr r = new ReputationMgr();
        r.seedCreateDefaults(ReputationMgr.TEAM_ALLIANCE);
        r.setAtWar(ReputationMgr.LIST_BOOTY_BAY, true);
        r.setAtWar(ReputationMgr.LIST_BOOTY_BAY, false);
        assertEquals(0, r.flags(ReputationMgr.LIST_BOOTY_BAY) & ReputationMgr.FLAG_AT_WAR);
    }

    @Test
    void setAtWarWhenUnknownListShouldNoOp() {
        ReputationMgr r = new ReputationMgr();
        r.setAtWar(ReputationMgr.LIST_BOOTY_BAY, true);
        assertEquals(0, r.flags(ReputationMgr.LIST_BOOTY_BAY));
    }

    @Test
    void encodeStandingUpdateWhenOccupiedShouldWriteRafCountListStanding() {
        ReputationMgr r = new ReputationMgr();
        r.seedCreateDefaults(ReputationMgr.TEAM_ALLIANCE);
        r.addStanding(ReputationMgr.LIST_STORMWIND, 75);
        WowBuffer in = new WowBuffer(r.encodeStandingUpdate(ReputationMgr.LIST_STORMWIND));
        assertEquals(0f, in.getFloat());
        assertEquals(1, in.getU32());
        assertEquals(ReputationMgr.LIST_STORMWIND, in.getU32());
        assertEquals(75, in.getU32());
        assertEquals(75, r.standing(ReputationMgr.LIST_STORMWIND));
    }

    @Test
    void encodeStandingUpdateWhenEmptyOrUnknownShouldReturnEmpty() {
        ReputationMgr r = new ReputationMgr();
        assertEquals(0, r.encodeStandingUpdate(ReputationMgr.LIST_STORMWIND).length);
        assertEquals(0, r.encodeStandingUpdate(-1).length);
        assertEquals(-1, ReputationMgr.listIdForFaction(9999));
        assertEquals(ReputationMgr.LIST_STORMWIND, ReputationMgr.listIdForFaction(ReputationMgr.FACTION_STORMWIND));
        assertEquals(ReputationMgr.LIST_BOOTY_BAY, ReputationMgr.listIdForFaction(ReputationMgr.FACTION_BOOTY_BAY));
        r.addStanding(ReputationMgr.LIST_STORMWIND, 10);
        assertEquals(0, r.standing(ReputationMgr.LIST_STORMWIND));
        assertEquals(0, r.standing(-1));
        assertEquals(0, r.standing(ReputationMgr.SLOTS));
    }
}
