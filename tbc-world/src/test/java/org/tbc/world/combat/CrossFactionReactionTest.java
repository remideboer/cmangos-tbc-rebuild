package org.tbc.world.combat;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.tbc.world.CrossFaction;
import org.tbc.world.entity.Creature;
import org.tbc.world.entity.Group;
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
        assertEquals(FactionTemplate.REP_NEUTRAL, factions.reaction(horde(), stormwindGuard()));
    }

    @Test
    void reactionWhenHordeCompanionMeetsStormwindGuardShouldBeNeutral() {
        Factions factions = Factions.seeded();
        Creature companion = hordeCompanion();
        Creature guard = stormwindGuard();
        assertEquals(FactionTemplate.REP_NEUTRAL, factions.reaction(companion, guard));
        assertEquals(FactionTemplate.REP_NEUTRAL, factions.reaction(guard, companion));
    }

    @Test
    void reactionWhenHordeCompanionAndSettingOffShouldStayHostile() {
        CrossFaction.setEnabled(false);
        Factions factions = Factions.seeded();
        assertEquals(FactionTemplate.REP_HOSTILE, factions.reaction(hordeCompanion(), stormwindGuard()));
    }

    @Test
    void reactionWhenWolfMeetsHordeCompanionShouldStayHostile() {
        Factions factions = Factions.seeded();
        Creature wolf = new Creature();
        wolf.setInt(UpdateFields.UNIT_FIELD_FACTIONTEMPLATE, 7);
        assertEquals(FactionTemplate.REP_HOSTILE, factions.reaction(wolf, hordeCompanion()));
    }

    @Test
    void reactionWhenHordeCreatureWithoutCharacterMeetsStormwindGuardShouldStayHostile() {
        Factions factions = Factions.seeded();
        Creature body = new Creature();
        body.setInt(UpdateFields.UNIT_FIELD_FACTIONTEMPLATE, 2);
        assertEquals(FactionTemplate.REP_HOSTILE, factions.reaction(body, stormwindGuard()));
    }

    @Test
    void reactionWhenOwnerMeetsOpposingCompanionShouldBeNeutral() {
        Factions factions = Factions.seeded();
        Creature companion = new Creature();
        companion.setInt(UpdateFields.UNIT_FIELD_FACTIONTEMPLATE, 1);
        companion.representedCharacter = alliance();
        assertEquals(FactionTemplate.REP_NEUTRAL, factions.reaction(horde(), companion));
    }

    /** TP-SL34-838 */
    @Test
    void reactionWhenOpposingPlayersShareAGroupShouldBeFriendly() {
        Player human = alliance();
        Player orc = horde();
        human.guid = 1;
        orc.guid = 2;
        Creature companion = hordeCompanion();
        companion.setGuid(UpdateFields.UNIT_FIELD_CREATEDBY, orc.guid);
        Factions factions = Factions.seeded();
        factions.knowing(guid -> guid == 1 ? human : guid == 2 ? orc : null);
        human.group = new Group();
        assertEquals(FactionTemplate.REP_NEUTRAL, factions.reaction(human, orc));
        orc.group = human.group;
        assertEquals(FactionTemplate.REP_FRIENDLY, factions.reaction(human, orc));
        assertEquals(FactionTemplate.REP_FRIENDLY, factions.reaction(human, companion));
        orc.group = new Group();
        assertEquals(FactionTemplate.REP_NEUTRAL, factions.reaction(human, orc));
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

    private static Creature hordeCompanion() {
        Creature body = new Creature();
        body.setInt(UpdateFields.UNIT_FIELD_FACTIONTEMPLATE, 2);
        body.representedCharacter = horde();
        return body;
    }

    private static Creature stormwindGuard() {
        Creature guard = new Creature();
        guard.setInt(UpdateFields.UNIT_FIELD_FACTIONTEMPLATE, 12);
        return guard;
    }

    @Test
    void reactionWhenAnEscortedNpcOfTheOtherTeamHasNoEnemiesShouldBeNeutral() {
        Factions factions = Factions.seeded();
        int hordeEscortee = 775;
        factions.add(new FactionTemplate(new FactionTemplate.Identity(hordeEscortee, 40, 8),
                new FactionTemplate.GroupMasks(FactionTemplate.GROUP_PLAYER | FactionTemplate.GROUP_HORDE,
                        FactionTemplate.GROUP_HORDE, 0),
                new FactionTemplate.FactionLists(new int[4], new int[4])));
        Creature npc = new Creature();
        npc.setInt(UpdateFields.UNIT_FIELD_FACTIONTEMPLATE, hordeEscortee);
        assertEquals(FactionTemplate.REP_NEUTRAL, factions.reaction(alliance(), npc));
        CrossFaction.setEnabled(false);
        assertEquals(FactionTemplate.REP_HOSTILE, factions.reaction(alliance(), npc));
    }
}
