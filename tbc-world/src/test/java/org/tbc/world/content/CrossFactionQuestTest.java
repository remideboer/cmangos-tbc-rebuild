package org.tbc.world.content;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.tbc.world.CrossFaction;
import org.tbc.world.combat.Factions;
import org.tbc.world.entity.Player;
import org.tbc.world.entity.ReputationMgr;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class CrossFactionQuestTest {
    @AfterEach
    void restore() {
        CrossFaction.setEnabled(true);
    }

    @Test
    void canTakeWhenHordeAndAllianceMaskShouldAllow() {
        Content content = new Content(new ObjectMgr());
        Player horde = horde();
        assertTrue(content.canTake(horde, quest(CrossFaction.ALLIANCE_RACES, 0)));
        assertFalse(content.canTake(horde, quest(1, 0)));
    }

    @Test
    void canTakeWhenSettingOffShouldKeepTheRaceGate() {
        CrossFaction.setEnabled(false);
        Content content = new Content(new ObjectMgr());
        assertFalse(content.canTake(horde(), quest(CrossFaction.ALLIANCE_RACES, 0)));
    }

    @Test
    void penalizeHarmWhenKillIsFriendlyToTheOtherTeamShouldLowerOrgrimmar() {
        ObjectMgr mgr = new ObjectMgr();
        mgr.factions = Factions.seeded();
        mgr.creatures.put(50, new CreatureTemplate(50, "Grunt", 1, 2, 10, 1, 0, "", "", 0));
        Player alliance = new Player();
        alliance.team = ReputationMgr.TEAM_ALLIANCE;
        alliance.reputations.applyCrossFactionNeutral(alliance.team);
        QuestTemplate quest = quest(0, 50);
        mgr.questExtras.put(quest.id(), QuestExtras.reputation(ReputationMgr.FACTION_STORMWIND, 75, 0, 0));
        List<Integer> ops = new ArrayList<>();
        Map<Integer, byte[]> last = new HashMap<>();
        CrossFaction.penalizeHarm(alliance, quest, mgr, (op, bytes) -> {
            ops.add(op);
            last.put(op, bytes);
        });
        assertEquals(ReputationMgr.OPPOSING_NEUTRAL_STANDING - 75,
                alliance.reputations.standing(ReputationMgr.LIST_ORGRIMMAR));
        assertFalse(ops.isEmpty());
    }

    private static Player horde() {
        Player p = new Player();
        p.race = 2;
        p.team = 67;
        p.level = 1;
        return p;
    }

    private static QuestTemplate quest(int races, int creature) {
        return new QuestTemplate(9001, "Other side", 1, 0, 0, "", "",
                creature, creature == 0 ? 0 : 1, 0, 0,
                1, 0, 0, 0,
                0, 0, 0, 0,
                0, 0, 0, 0, 0, 0,
                0, 0, 0, 0, 0, 0,
                0, races);
    }
}
