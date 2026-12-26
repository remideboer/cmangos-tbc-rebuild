package org.tbc.world.combat;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.tbc.world.CrossFaction;
import org.tbc.world.ai.FactorySelector;
import org.tbc.world.entity.Creature;
import org.tbc.world.entity.Player;
import org.tbc.world.entity.ReputationMgr;
import org.tbc.world.entity.ReputationRules;
import org.tbc.world.entity.Unit;
import org.tbc.world.net.wow8606.UpdateFields;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** TP-SL34-721 to 725: guards and other folk of the reputation pane go by the standing of the player. */
class StandingReactionTest {
    private static final int BOOTY_BAY = 21;
    private static final int BRUISER = 120;
    private static final int HONOR_HOLD = 946;
    private static final int SENTRY = 1666;
    private static final int HORDE = 67;
    private static final int HUMAN = 1;
    private static final int ORC = 2;
    private static final int WARRIOR = 1;
    private static final int STORMWIND_TEAM = 1;
    private static final int ORGRIMMAR_TEAM = 2;

    private final Factions factions = Factions.seeded();
    private final Player p = new Player();
    private Creature bruiser;

    @BeforeEach
    void bootyBay() {
        factions.reputations.put(new ReputationRules.Faction(BOOTY_BAY, ReputationMgr.LIST_BOOTY_BAY, new int[4],
                new int[4], new int[] {500, 0, 0, 0}, new int[4], 0, 0, 0, 7));
        // Friends of the Alliance; the Horde is born hated and at war.
        factions.reputations.put(new ReputationRules.Faction(HONOR_HOLD, 40, new int[] {1101, 690, 0, 0}, new int[4],
                new int[] {0, -42_000, 0, 0}, new int[] {0, ReputationMgr.FLAG_AT_WAR, 0, 0}, 0, 0, 0, 7));
        factions.add(template(BRUISER, BOOTY_BAY, 0));
        factions.add(template(SENTRY, HONOR_HOLD, FactionTemplate.GROUP_HORDE));
        p.guid = 1;
        p.level = 40;
        p.setInt(UpdateFields.UNIT_FIELD_MAXHEALTH, 500);
        p.setHealth(500);
        born(HUMAN, STORMWIND_TEAM, true);
        bruiser = npc(BRUISER);
    }

    @AfterEach
    void restore() {
        CrossFaction.setEnabled(true);
    }

    private static FactionTemplate template(int id, int faction, int hates) {
        return new FactionTemplate(new FactionTemplate.Identity(id, faction, 0),
                new FactionTemplate.GroupMasks(0, 0, hates),
                new FactionTemplate.FactionLists(new int[] {87, 0, 0, 0}, null));
    }

    private void born(int race, int team, boolean truce) {
        p.race = race;
        p.clazz = WARRIOR;
        p.team = race == ORC ? HORDE : ReputationMgr.TEAM_ALLIANCE;
        wears(p, team);
        p.reputations.begin(factions.reputations, race, WARRIOR, truce);
    }

    private static void wears(Unit u, int template) {
        u.faction = template;
        u.setInt(UpdateFields.UNIT_FIELD_FACTIONTEMPLATE, template);
    }

    private static Creature npc(int template) {
        Creature c = new Creature();
        c.guid = 2;
        c.applyTemplate(4624, "Booty Bay Bruiser", 1, template, 5_000, 45);
        wears(c, template);
        FactorySelector.selectAI(c, null);
        c.relocate(3, 0, 0, 0);
        return c;
    }

    /** TP-SL34-721 */
    @Test
    void aBruiserShouldLeaveANeutralPlayerAloneAndAttackAHatedOne() {
        assertEquals(FactionTemplate.REP_NEUTRAL, factions.reaction(bruiser, p));
        assertFalse(Combat.canAggroOnSight(bruiser, p, factions));
        p.reputations.setStanding(ReputationMgr.LIST_BOOTY_BAY, -7_000);
        assertEquals(ReputationMgr.REP_HATED, factions.reaction(bruiser, p));
        assertTrue(Combat.canAggroOnSight(bruiser, p, factions));
    }

    /** TP-SL34-722 */
    @Test
    void aPlayerShouldOnlyAttackABruiserAfterDeclaringWar() {
        assertFalse(Relations.canAttack(p, bruiser, factions));
        p.reputations.setAtWar(ReputationMgr.LIST_BOOTY_BAY, true);
        assertTrue(Relations.canAttack(p, bruiser, factions));
        assertFalse(Combat.canAggroOnSight(bruiser, p, factions), "war is the player's choice, not the bruiser's");
    }

    /** TP-SL34-723 */
    @Test
    void aFriendlyBruiserShouldStrikeBackWhenAttacked() {
        p.reputations.setStanding(ReputationMgr.LIST_BOOTY_BAY, 5_000);
        assertEquals(FactionTemplate.REP_FRIENDLY, factions.reaction(bruiser, p));
        assertFalse(Relations.canAttack(bruiser, p, factions));
        p.reputations.setAtWar(ReputationMgr.LIST_BOOTY_BAY, true);
        assertTrue(Relations.canAttack(bruiser, p, factions));
    }

    /** TP-SL34-724 */
    @Test
    void aPetAndACompanionShouldShareTheStandingOfTheirPlayer() {
        factions.knowing(guid -> guid == p.guid ? p : null);
        p.reputations.setStanding(ReputationMgr.LIST_BOOTY_BAY, -7_000);
        Creature pet = npc(STORMWIND_TEAM);
        assertEquals(FactionTemplate.REP_NEUTRAL, factions.reaction(bruiser, pet), "nobody's creature");
        pet.setInt(UpdateFields.UNIT_FIELD_FLAGS, Unit.UNIT_FLAG_PLAYER_CONTROLLED);
        pet.setGuid(UpdateFields.UNIT_FIELD_CREATEDBY, p.guid);
        assertEquals(ReputationMgr.REP_HATED, factions.reaction(bruiser, pet));
        Creature companion = npc(STORMWIND_TEAM);
        companion.representedCharacter = new Player();
        companion.setGuid(UpdateFields.UNIT_FIELD_SUMMONEDBY, p.guid);
        assertEquals(ReputationMgr.REP_HATED, factions.reaction(bruiser, companion));
        assertEquals(factions.template(pet).reactionTo(factions.template(p)), factions.reaction(pet, p),
                "the same side goes by the templates");
    }

    /** TP-SL34-725 */
    @Test
    void theOtherTeamShouldStayNeutralUnlessThatSettingIsOff() {
        Player orc = p;
        orc.reputations.copyFrom(new ReputationMgr());
        born(ORC, ORGRIMMAR_TEAM, true);
        Creature sentry = npc(SENTRY);
        assertEquals(FactionTemplate.REP_NEUTRAL, factions.reaction(sentry, orc));
        assertEquals(FactionTemplate.REP_NEUTRAL, factions.reaction(orc, sentry));

        CrossFaction.setEnabled(false);
        orc.reputations.copyFrom(new ReputationMgr());
        born(ORC, ORGRIMMAR_TEAM, false);
        assertEquals(ReputationMgr.REP_HATED, factions.reaction(sentry, orc));
        assertEquals(FactionTemplate.REP_HOSTILE, factions.reaction(orc, sentry));

        orc.reputations.applyForceReaction(HONOR_HOLD, FactionTemplate.REP_FRIENDLY, true);
        assertEquals(FactionTemplate.REP_FRIENDLY, factions.reaction(sentry, orc), "a disguise goes before the standing");
    }

    @Test
    void someoneWithoutAFactionShouldNotBeJudged() {
        assertFalse(factions.judges(bruiser, npc(99_999)));
        assertFalse(factions.judges(npc(99_999), p));
    }
}
