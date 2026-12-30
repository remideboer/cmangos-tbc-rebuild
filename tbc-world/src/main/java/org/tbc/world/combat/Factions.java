package org.tbc.world.combat;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.tbc.world.CrossFaction;
import org.tbc.world.entity.Creature;
import org.tbc.world.entity.Player;
import org.tbc.world.entity.ReputationMgr;
import org.tbc.world.entity.Unit;
import org.tbc.world.net.wow8606.DbcFile;
import org.tbc.world.net.wow8606.UpdateFields;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.HashMap;
import java.util.Map;
import java.util.function.LongFunction;

/**
 * All factions, and the answer to the question whether two of them, or a creature and a player, are friends or
 * enemies. The reputation of a player counts too. It knows the most common factions by itself; FactionTemplate.dbc
 * replaces them.
 *
 * <p>Changes when: the judgement between factions changes, or the source they come from.
 * <p>Works with: {@link FactionTemplate} (one faction), {@code ReputationMgr} (the standing of a player),
 * {@link CrossFaction} (makes Alliance and Horde neutral), {@link Relations} (turns the judgement into who may attack
 * whom).
 */
public final class Factions {
    private static final Logger log = LoggerFactory.getLogger(Factions.class);
    private final Map<Integer, FactionTemplate> byId = new HashMap<>();

    public static Factions seeded() {
        Factions f = new Factions();
        f.seed();
        return f;
    }

    /** Standings, and what changes them. */
    public final org.tbc.world.entity.ReputationRules reputations = new org.tbc.world.entity.ReputationRules();

    private LongFunction<Player> players = guid -> null;

    /** Who is online, so that a pet, a totem and a companion meet others as their player does. */
    public Factions knowing(LongFunction<Player> online) {
        players = online;
        return this;
    }

    public FactionTemplate get(int id) {
        return byId.get(id);
    }

    public void add(FactionTemplate t) {
        if (t != null) {
            byId.put(t.id, t);
        }
    }

    public int reaction(Unit a, Unit b) {
        FactionTemplate fa = template(a);
        FactionTemplate fb = template(b);
        if (fa == null || fb == null) {
            return FactionTemplate.REP_NEUTRAL;
        }
        int known = standing(a, b, fa, fb);
        if (known >= 0) {
            return known;
        }
        int raw = fa.reactionTo(fb);
        if (!CrossFaction.enabled() || raw >= FactionTemplate.REP_UNFRIENDLY) {
            return raw;
        }
        if (opposingTeamOnly(a, b, fa, fb)) {
            return grouped(a, b) ? FactionTemplate.REP_FRIENDLY : FactionTemplate.REP_NEUTRAL;
        }
        return raw;
    }

    /**
     * CMaNGOS Unit::GetReactionTo between a player's side and a faction of the reputation pane: the faction goes by the
     * standing of the player, the player by the At War box. -1 when only the templates count.
     */
    private int standing(Unit a, Unit b, FactionTemplate fa, FactionTemplate fb) {
        Player mine = playerBehind(a);
        Player theirs = playerBehind(b);
        if ((mine == null) == (theirs == null)) {
            return -1;
        }
        ReputationMgr standings = mine != null ? mine.reputations : theirs.reputations;
        int faction = mine != null ? fb.faction : fa.faction;
        int forced = standings.forcedReactionRank(faction);
        if (forced >= 0 || !standings.decides(faction)) {
            return forced;
        }
        if (mine == null) {
            return standings.rank(faction);
        }
        return standings.atWar(faction) ? FactionTemplate.REP_HOSTILE : FactionTemplate.REP_FRIENDLY;
    }

    /** Whether {@code npc} judges {@code other} by a standing and not by its template. */
    public boolean judges(Creature npc, Unit other) {
        FactionTemplate own = template(npc);
        FactionTemplate its = template(other);
        return own != null && its != null && standing(npc, other, own, its) >= 0;
    }

    /** CMaNGOS Unit::GetReactionTo, as in the client: members of one group are friends, with their pets and companions. */
    private boolean grouped(Unit a, Unit b) {
        Player mine = playerBehind(a);
        Player theirs = playerBehind(b);
        return mine != null && theirs != null && mine.group != null && mine.group == theirs.group;
    }

    /** Unit::GetControllingPlayer: the player itself, or the owner of a pet, a totem or a companion. */
    private Player playerBehind(Unit u) {
        if (u instanceof Player player) {
            return player;
        }
        if (!u.playerControlled() && ((Creature) u).representedCharacter == null) {
            return null;
        }
        Player owner = players.apply(u.masterGuid());
        return owner != null ? owner : players.apply(u.getGuid(UpdateFields.UNIT_FIELD_CREATEDBY));
    }

    /** Hostile only because one side's template lists the other team, not all players. */
    private static boolean opposingTeamOnly(Unit a, Unit b, FactionTemplate fa, FactionTemplate fb) {
        if ((fa.enemyGroupMask & FactionTemplate.GROUP_PLAYER) != 0
                || (fb.enemyGroupMask & FactionTemplate.GROUP_PLAYER) != 0) {
            return false;
        }
        Player pa = persona(a);
        Player pb = persona(b);
        if (pa != null && pb != null) {
            return pa.team != 0 && pb.team != 0 && pa.team != pb.team;
        }
        if (pa != null) {
            return opposes(fb, pa);
        }
        if (pb != null) {
            return opposes(fa, pb);
        }
        return false;
    }

    /** Logged-in player, or the character a companion body stands in for. */
    private static Player persona(Unit u) {
        if (u instanceof Player player) {
            return player;
        }
        return ((Creature) u).representedCharacter;
    }

    private static boolean opposes(FactionTemplate npc, Player player) {
        boolean alliance = player.team == ReputationMgr.TEAM_ALLIANCE;
        int own = alliance ? FactionTemplate.GROUP_ALLIANCE : FactionTemplate.GROUP_HORDE;
        int other = alliance ? FactionTemplate.GROUP_HORDE : FactionTemplate.GROUP_ALLIANCE;
        // An escorted NPC belongs to a team and has no enemies itself: only the template of the player sees one.
        boolean ofTheOther = (npc.factionGroupMask & (other | FactionTemplate.GROUP_MONSTER)) == other;
        return (npc.enemyGroupMask & own) != 0 || ofTheOther;
    }

    public boolean isHostile(Unit a, Unit b) {
        return reaction(a, b) < FactionTemplate.REP_UNFRIENDLY;
    }

    public boolean isFriend(Unit a, Unit b) {
        return reaction(a, b) >= FactionTemplate.REP_FRIENDLY;
    }

    public FactionTemplate template(Unit u) {
        if (u == null) {
            return null;
        }
        int id = u.getInt(UpdateFields.UNIT_FIELD_FACTIONTEMPLATE);
        if (id == 0) {
            id = u.faction;
        }
        return byId.get(id);
    }

    public void loadFromDataDir(Path dataDir) {
        if (dataDir == null) {
            return;
        }
        Path file = dataDir.resolve("dbc").resolve("FactionTemplate.dbc");
        if (!Files.isRegularFile(file)) {
            return;
        }
        try {
            DbcFile dbc = DbcFile.load(file);
            int n = 0;
            for (int[] row : dbc.records) {
                if (row.length < 14) {
                    continue;
                }
                byId.put(row[0], new FactionTemplate(
                        new FactionTemplate.Identity(row[0], row[1], row[2]),
                        new FactionTemplate.GroupMasks(row[3], row[4], row[5]),
                        new FactionTemplate.FactionLists(
                                new int[]{row[6], row[7], row[8], row[9]},
                                new int[]{row[10], row[11], row[12], row[13]})));
                n++;
            }
            log.info("FactionTemplate {} rows from {}", n, file);
        } catch (Exception e) {
            log.warn("FactionTemplate load failed: {}", e.getMessage());
        }
    }

    private void seed() {
        alliancePlayer(1, 1);
        alliancePlayer(3, 3);
        alliancePlayer(4, 4);
        alliancePlayer(115, 115);
        alliancePlayer(1629, 1629);
        hordePlayer(2, 2);
        hordePlayer(5, 5);
        hordePlayer(6, 6);
        hordePlayer(116, 116);
        hordePlayer(1610, 1610);
        monster(7, 7);
        monster(14, 14);
        monster(16, 16);
        monster(21, 21);
        allianceNpc(12, 72);
        hordeNpc(org.tbc.world.classless.HeroClassUnlock.FACTION_SILVERMOON,
                org.tbc.world.classless.HeroClassUnlock.FACTION_SILVERMOON_REP);
        // FactionTemplate.dbc 2.4.3 rows used by starter-zone SQL (overwritten when DataDir loads).
        put(25, 25, 0, FactionTemplate.GROUP_MONSTER, 0, 0, new int[4], new int[]{25, 0, 0, 0});
        put(32, 29, 16, 0, 0, 0, new int[]{28, 0, 0, 0}, new int[4]);
        put(38, 29, 17, FactionTemplate.GROUP_MONSTER, 0, FactionTemplate.GROUP_PLAYER,
                new int[]{28, 0, 0, 0}, new int[]{29, 0, 0, 0});
    }

    private void alliancePlayer(int templateId, int factionId) {
        put(templateId, factionId, 0, FactionTemplate.GROUP_PLAYER | FactionTemplate.GROUP_ALLIANCE,
                FactionTemplate.GROUP_ALLIANCE, FactionTemplate.GROUP_HORDE | FactionTemplate.GROUP_MONSTER);
    }

    private void hordePlayer(int templateId, int factionId) {
        put(templateId, factionId, 0, FactionTemplate.GROUP_PLAYER | FactionTemplate.GROUP_HORDE,
                FactionTemplate.GROUP_HORDE, FactionTemplate.GROUP_ALLIANCE | FactionTemplate.GROUP_MONSTER);
    }

    private void monster(int templateId, int factionId) {
        put(templateId, factionId, 0, FactionTemplate.GROUP_MONSTER, 0, FactionTemplate.GROUP_PLAYER);
    }

    private void allianceNpc(int templateId, int factionId) {
        put(templateId, factionId, 0, FactionTemplate.GROUP_ALLIANCE,
                FactionTemplate.GROUP_PLAYER | FactionTemplate.GROUP_ALLIANCE,
                FactionTemplate.GROUP_HORDE | FactionTemplate.GROUP_MONSTER);
    }

    private void hordeNpc(int templateId, int factionId) {
        put(templateId, factionId, 0, FactionTemplate.GROUP_HORDE,
                FactionTemplate.GROUP_PLAYER | FactionTemplate.GROUP_HORDE,
                FactionTemplate.GROUP_ALLIANCE | FactionTemplate.GROUP_MONSTER);
    }

    private void put(int id, int faction, int flags, int group, int friendGroup, int enemyGroup) {
        put(id, faction, flags, group, friendGroup, enemyGroup, FactionTemplate.FactionLists.empty());
    }

    private void put(int id, int faction, int flags, int group, int friendGroup, int enemyGroup,
            int[] enemyFaction, int[] friendFaction) {
        put(id, faction, flags, group, friendGroup, enemyGroup,
                new FactionTemplate.FactionLists(enemyFaction, friendFaction));
    }

    private void put(int id, int faction, int flags, int group, int friendGroup, int enemyGroup,
            FactionTemplate.FactionLists lists) {
        byId.put(id, new FactionTemplate(
                new FactionTemplate.Identity(id, faction, flags),
                new FactionTemplate.GroupMasks(group, friendGroup, enemyGroup),
                lists));
    }
}
