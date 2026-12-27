package org.tbc.world;

import org.tbc.common.WowBuffer;
import org.tbc.world.combat.FactionTemplate;
import org.tbc.world.content.CreatureTemplate;
import org.tbc.world.content.ObjectMgr;
import org.tbc.world.content.QuestExtras;
import org.tbc.world.content.QuestTemplate;
import org.tbc.world.entity.Player;
import org.tbc.world.entity.ReputationMgr;
import org.tbc.world.net.wow8606.Opcodes;
import org.tbc.world.session.WorldSession;

import java.util.function.BiConsumer;

/**
 * Optional expansion: the two player factions start neutral to each other.
 * Default on. The launcher writes {@code CrossFactionNeutral} and the world applies it at startup.
 */
public final class CrossFaction {
    /** Client ReputationRank neutral. Offsets a Faction.dbc hated base of -42000 to absolute 0. */
    public static final int NEUTRAL_RANK = 3;
    /** quest_template RequiredRaces bits for every Alliance playable race. */
    public static final int ALLIANCE_RACES = 1101;
    /** quest_template RequiredRaces bits for every Horde playable race. */
    public static final int HORDE_RACES = 690;
    private static final int[] ALLIANCE_FACTIONS = {1, 3, 4, 115, 1629, 72, 47, 69, 54, 930};
    private static final int[] HORDE_FACTIONS = {2, 5, 6, 116, 1610, 76, 81, 68, 530, 911};

    private static volatile boolean enabled = true;

    private CrossFaction() {
    }

    public static boolean enabled() {
        return enabled;
    }

    public static void setEnabled(boolean on) {
        enabled = on;
    }

    /** Whether two players may not share a group or a chat channel because of their teams. */
    public static boolean keepsApart(Player one, Player other) {
        return !enabled && one.team != other.team;
    }

    public static void sendForcedReactions(WorldSession session, Player player) {
        if (!enabled || session == null || player == null) {
            return;
        }
        int[] ids = player.team == ReputationMgr.TEAM_ALLIANCE ? HORDE_FACTIONS : ALLIANCE_FACTIONS;
        WowBuffer out = new WowBuffer(4 + ids.length * 8);
        out.putU32(ids.length);
        for (int id : ids) {
            out.putU32(id);
            out.putU32(NEUTRAL_RANK);
        }
        session.send(Opcodes.SMSG_SET_FORCED_REACTIONS, out.array());
    }

    /**
     * Other team's quests, including a single race, while that side's parent city
     * (Stormwind or Orgrimmar) is Neutral or better.
     */
    public static boolean allowsOtherTeamQuest(Player player, int requiredRaces) {
        if (!enabled || player == null || requiredRaces == 0) {
            return false;
        }
        int other = player.team == ReputationMgr.TEAM_ALLIANCE ? HORDE_RACES : ALLIANCE_RACES;
        if ((requiredRaces & ~other) != 0) {
            return false;
        }
        return opposingCityStanding(player) >= ReputationMgr.OPPOSING_NEUTRAL_STANDING;
    }

    private static int opposingCityStanding(Player player) {
        int faction = player.team == ReputationMgr.TEAM_ALLIANCE
                ? ReputationMgr.FACTION_ORGRIMMAR : ReputationMgr.FACTION_STORMWIND;
        return player.reputations.standing(ReputationMgr.listIdForFaction(faction));
    }

    /**
     * Killing a creature friendly to the other team lowers that team's parent city.
     * Uses the quest's positive reward amount, or 100 when the quest grants none.
     */
    public static void penalizeHarm(Player player, QuestTemplate quest, ObjectMgr mgr,
                                     BiConsumer<Integer, byte[]> send) {
        if (!enabled || player == null || quest == null || mgr == null || mgr.factions == null) {
            return;
        }
        int otherBit = player.team == ReputationMgr.TEAM_ALLIANCE
                ? FactionTemplate.GROUP_HORDE : FactionTemplate.GROUP_ALLIANCE;
        if (!killsOtherTeam(quest, mgr, otherBit)) {
            return;
        }
        int city = otherBit == FactionTemplate.GROUP_HORDE
                ? ReputationMgr.FACTION_ORGRIMMAR : ReputationMgr.FACTION_STORMWIND;
        QuestExtras extra = mgr.questExtras.get(quest.id());
        int amount = extra != null && extra.rewRepValue() > 0 ? extra.rewRepValue() : 100;
        player.modifyReputation(city, -amount);
        if (send == null) {
            return;
        }
        int list = player.reputations.slotOf(city);
        if (list >= 0) {
            send.accept(Opcodes.SMSG_SET_FACTION_STANDING, player.reputations.encodeStandings(java.util.Set.of(list)));
        }
    }

    private static boolean killsOtherTeam(QuestTemplate quest, ObjectMgr mgr, int otherBit) {
        for (int i = 0; i < 4; i++) {
            int entry = quest.reqCreatureOrGOId(i);
            if (entry <= 0) {
                continue;
            }
            CreatureTemplate template = mgr.creature(entry);
            if (template == null) {
                continue;
            }
            var row = mgr.factions.get(template.faction());
            if (row != null && (row.friendGroupMask & otherBit) != 0) {
                return true;
            }
        }
        return false;
    }
}
