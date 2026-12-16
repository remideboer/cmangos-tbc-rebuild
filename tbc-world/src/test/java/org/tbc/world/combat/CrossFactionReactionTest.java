package org.tbc.world.combat;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.tbc.world.CrossFaction;
import org.tbc.world.entity.Creature;
import org.tbc.world.entity.Player;
import org.tbc.world.entity.ReputationMgr;
import org.tbc.world.net.wow8606.UpdateFields;

import static org.junit.jupiter.api.Assertions.assertEquals;

class CrossFactionReactionTest {
    @AfterEach
    void restore() {
        CrossFaction.setEnabled(true);
    }

    @Test
    void reactionWhenOpposingPlayersShouldBeNeutral() {
        Factions factions = Factions.seeded();
        assertEquals(FactionTemplate.REP_NEUTRAL, factions.reaction(alliance(), horde()));
    }

    @Test
    void reactionWhenOpposingPlayersAndSettingOffShouldStayHostile() {
        CrossFaction.setEnabled(false);
        Factions factions = Factions.seeded();
        assertEquals(FactionTemplate.REP_HOSTILE, factions.reaction(alliance(), horde()));
    }

    @Test
    void reactionWhenMonsterHatesPlayersShouldStayHostile() {
        Factions factions = Factions.seeded();
        Creature wolf = new Creature();
        wolf.setInt(UpdateFields.UNIT_FIELD_FACTIONTEMPLATE, 7);
        assertEquals(FactionTemplate.REP_HOSTILE, factions.reaction(alliance(), wolf));
    }

    @Test
    void reactionWhenHordeMeetsStormwindNpcShouldBeNeutral() {
        Factions factions = Factions.seeded();
        Creature guard = new Creature();
        guard.setInt(UpdateFields.UNIT_FIELD_FACTIONTEMPLATE, 12);
        assertEquals(FactionTemplate.REP_NEUTRAL, factions.reaction(horde(), guard));
    }

    private static Player alliance() {
        Player p = new Player();
        p.team = ReputationMgr.TEAM_ALLIANCE;
        p.setInt(UpdateFields.UNIT_FIELD_FACTIONTEMPLATE, 1);
        return p;
    }

    private static Player horde() {
        Player p = new Player();
        p.team = 67;
        p.setInt(UpdateFields.UNIT_FIELD_FACTIONTEMPLATE, 2);
        return p;
    }
}
