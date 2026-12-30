package org.tbc.world.entity;

import org.tbc.common.WowBuffer;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * Where one player stands with every faction: the points, the rank, and what the reputation window shows of it, such
 * as at war or inactive. CMaNGOS ReputationMgr. It knows Booty Bay and the ten cities by itself, and every other
 * faction after {@link #begin}.
 *
 * <p>Changes when: standing is kept, counted or shown in another way.
 * <p>Works with: {@link ReputationRules} (where one begins, and who shares in a gain), {@code ReputationGains} (what a
 * kill or a quest gives), {@code Factions} (friend or enemy), {@code ReputationPersist} (saves it).
 */
public final class ReputationMgr {
    public static final int SLOTS = 128;
    /** ReputationMgr.cpp PointsInRank / ReputationToRank. */
    private static final int[] POINTS_IN_RANK = {36000, 3000, 3000, 3000, 6000, 12000, 21000, 1000};
    private static final int LOWEST = -42_000;
    /** SharedDefines.h ReputationRank. */
    public static final int REP_HATED = 0;
    private static final int REP_HOSTILE = 1;
    private static final int REP_UNFRIENDLY = 2;
    public static final int REP_NEUTRAL = 3;
    public static final int EXALTED = 7;
    /** ReputationMgr.h FACTION_FLAG_VISIBLE. */
    public static final int FLAG_VISIBLE = 0x01;
    /** ReputationMgr.h FACTION_FLAG_AT_WAR. */
    public static final int FLAG_AT_WAR = 0x02;
    /** ReputationMgr.h FACTION_FLAG_HIDDEN. */
    public static final int FLAG_HIDDEN = 0x04;
    /** ReputationMgr.h FACTION_FLAG_INVISIBLE_FORCED. */
    public static final int FLAG_INVISIBLE_FORCED = 0x08;
    /** ReputationMgr.h FACTION_FLAG_PEACE_FORCED. */
    public static final int FLAG_PEACE_FORCED = 0x10;
    /** ReputationMgr.h FACTION_FLAG_INACTIVE. */
    public static final int FLAG_INACTIVE = 0x20;
    /** ReputationMgr.h FACTION_FLAG_TEAM_REPUTATION. */
    static final int FLAG_TEAM_REPUTATION = 0x80;
    /** Faction.dbc 21 Booty Bay. */
    public static final int FACTION_BOOTY_BAY = 21;
    /** Faction.dbc 72 Stormwind City. */
    public static final int FACTION_STORMWIND = 72;
    /** Faction.dbc 47 Ironforge. */
    public static final int FACTION_IRONFORGE = 47;
    /** Faction.dbc 69 Darnassus. */
    public static final int FACTION_DARNASSUS = 69;
    /** Faction.dbc 930 Exodar. */
    public static final int FACTION_EXODAR = 930;
    /** Faction.dbc 54 Gnomeregan Exiles. */
    public static final int FACTION_GNOMEREGAN = 54;
    /** Faction.dbc 76 Orgrimmar. */
    public static final int FACTION_ORGRIMMAR = 76;
    /** Faction.dbc 81 Thunder Bluff. */
    public static final int FACTION_THUNDER_BLUFF = 81;
    /** Faction.dbc 68 Undercity. */
    public static final int FACTION_UNDERCITY = 68;
    /** Faction.dbc 530 Darkspear Trolls. */
    public static final int FACTION_DARKSPEAR = 530;
    /** Faction.dbc 911 Silvermoon City. */
    public static final int FACTION_SILVERMOON = 911;
    /** Faction.dbc 21 Booty Bay reputationListID. */
    public static final int LIST_BOOTY_BAY = 1;
    /** Faction.dbc 72 Stormwind reputationListID. */
    public static final int LIST_STORMWIND = 19;
    public static final int LIST_IRONFORGE = 20;
    public static final int LIST_DARNASSUS = 21;
    public static final int LIST_EXODAR = 49;
    public static final int LIST_GNOMEREGAN = 18;
    public static final int LIST_ORGRIMMAR = 14;
    public static final int LIST_THUNDER_BLUFF = 16;
    public static final int LIST_UNDERCITY = 17;
    public static final int LIST_DARKSPEAR = 15;
    public static final int LIST_SILVERMOON = 55;
    /** Wire standing that cancels a Faction.dbc hated base of -42000, so the client shows Neutral. */
    public static final int OPPOSING_NEUTRAL_STANDING = 42_000;
    /** ChrStatic.team Alliance / Faction.dbc Stormwind parent. */
    public static final int TEAM_ALLIANCE = 469;
    public static final int TEAM_HORDE = 67;
    private static final int[][] CITIES = {
            {FACTION_STORMWIND, LIST_STORMWIND, TEAM_ALLIANCE},
            {FACTION_IRONFORGE, LIST_IRONFORGE, TEAM_ALLIANCE},
            {FACTION_DARNASSUS, LIST_DARNASSUS, TEAM_ALLIANCE},
            {FACTION_EXODAR, LIST_EXODAR, TEAM_ALLIANCE},
            {FACTION_GNOMEREGAN, LIST_GNOMEREGAN, TEAM_ALLIANCE},
            {FACTION_ORGRIMMAR, LIST_ORGRIMMAR, TEAM_HORDE},
            {FACTION_THUNDER_BLUFF, LIST_THUNDER_BLUFF, TEAM_HORDE},
            {FACTION_UNDERCITY, LIST_UNDERCITY, TEAM_HORDE},
            {FACTION_DARKSPEAR, LIST_DARKSPEAR, TEAM_HORDE},
            {FACTION_SILVERMOON, LIST_SILVERMOON, TEAM_HORDE}
    };
    /** Faction.dbc 72 ReputationFlags for Alliance race indices (VISIBLE|PEACE_FORCED). */
    public static final int STORMWIND_ALLIANCE_FLAGS = FLAG_VISIBLE | FLAG_PEACE_FORCED;

    private final boolean[] occupied = new boolean[SLOTS];
    private final int[] flags = new int[SLOTS];
    /** What was earned: the client adds the {@link #base} of the race and class by itself. */
    private final int[] standing = new int[SLOTS];
    private final int[] base = new int[SLOTS];
    /** Faction.dbc id of a slot. */
    private final int[] ids = new int[SLOTS];
    /** Slots that differ from what every character begins with. */
    private final boolean[] own = new boolean[SLOTS];
    /** Standing and flags of factions without a slot, by Faction.dbc id. */
    private final Map<Integer, int[]> unlisted = new HashMap<>();
    private ReputationRules rules = ReputationRules.NONE;
    /** Race and class it began with. */
    private int[] born = new int[2];
    /** The other team begins without war. */
    private boolean truce;
    /** CMaNGOS ForcedReactions — Faction.dbc id → ReputationRank. */
    private final Map<Integer, Integer> forcedReactions = new HashMap<>();

    /**
     * Player::Create / ReputationMgr::Initialize subset.
     * Booty Bay flags 0 (Faction.dbc); Stormwind VISIBLE|PEACE_FORCED for Alliance.
     */
    public void seedCreateDefaults(int team) {
        put(LIST_BOOTY_BAY, 0);
        if (team == TEAM_ALLIANCE) {
            put(LIST_STORMWIND, STORMWIND_ALLIANCE_FLAGS);
        }
    }

    /**
     * ReputationMgr::Initialize: every faction of the database gets its slot, with the standing and flags this race and
     * class begin with. What the character already had, stays. With {@code neutralTeams} (see CrossFaction) a faction of
     * the other team does not begin at war.
     */
    public void begin(ReputationRules rules, int race, int clazz, boolean neutralTeams) {
        this.rules = rules;
        born = new int[] {race, clazz};
        truce = neutralTeams;
        for (ReputationRules.Faction faction : rules.factions()) {
            int list = faction.list();
            if (list < 0 || list >= SLOTS) {
                continue;
            }
            int column = faction.columnFor(race, clazz);
            ids[list] = faction.id();
            base[list] = column < 0 ? 0 : faction.base()[column];
            int[] had = unlisted.remove(faction.id());
            if (had != null) {
                put(list, had[1]);
                standing[list] = had[0];
            } else if (!occupied[list]) {
                occupied[list] = true;
                int start = column < 0 ? 0 : faction.flags()[column];
                flags[list] = neutralTeams && faction.ofTheOtherTeam(column) ? start & ~FLAG_AT_WAR : start;
            }
        }
    }

    /**
     * Whether a faction goes by this character's standing. Not one without a place in the pane, and with CrossFaction
     * not one of the other team: that hates the character on paper, but leaves it alone.
     */
    public boolean decides(int factionId) {
        ReputationRules.Faction faction = rules.faction(factionId);
        return faction != null && slotOf(factionId) >= 0
                && !(truce && faction.ofTheOtherTeam(faction.columnFor(born[0], born[1])));
    }

    public ReputationRules rules() {
        return rules;
    }

    /** A row of character_reputation. */
    public void restore(int factionId, int earned, int factionFlags, int team) {
        int list = listOf(factionId);
        if (list < 0) {
            unlisted.put(factionId, new int[] {earned, factionFlags});
            return;
        }
        put(list, factionFlags);
        standing[list] = earned;
        base[list] = -crossFactionBaseline(team, factionId);
    }

    /** One row per faction that differs from the start: faction id, standing and flags. */
    public List<int[]> rows() {
        List<int[]> out = new ArrayList<>();
        for (int list = 0; list < SLOTS; list++) {
            if (own[list] && idOf(list) != 0) {
                out.add(new int[] {idOf(list), standing[list], flags[list]});
            }
        }
        unlisted.forEach((id, row) -> out.add(new int[] {id, row[0], row[1]}));
        return out;
    }

    private int idOf(int list) {
        if (ids[list] != 0) {
            return ids[list];
        }
        if (list == LIST_BOOTY_BAY) {
            return FACTION_BOOTY_BAY;
        }
        for (int[] city : CITIES) {
            if (city[1] == list) {
                return city[0];
            }
        }
        return 0;
    }

    private int listOf(int factionId) {
        ReputationRules.Faction faction = rules.faction(factionId);
        return faction == null ? listIdForFaction(factionId) : faction.list();
    }

    /** What the reputation pane shows: where the race and class begin, plus what was earned. */
    public int total(int factionId) {
        int list = listOf(factionId);
        if (occupied(list)) {
            return base[list] + standing[list];
        }
        int[] row = unlisted.get(factionId);
        return row == null ? 0 : row[0];
    }

    /** ReputationRank: 0 hated, 3 neutral, 4 friendly, 7 exalted. */
    public int rank(int factionId) {
        return reputationToRank(total(factionId));
    }

    /**
     * ReputationMgr::SetOneFactionReputation. Nobody else shares in it.
     *
     * @return the slot that changed, or -1 for a faction the client has no slot for
     */
    public int add(int factionId, int amount) {
        int list = listOf(factionId);
        if (!occupied(list)) {
            unlisted.computeIfAbsent(factionId, id -> new int[2])[0] += amount;
            return -1;
        }
        int before = reputationToRank(base[list] + standing[list]);
        int now = Math.clamp((long) base[list] + standing[list] + amount, LOWEST, ReputationRules.CAP);
        standing[list] = now - base[list];
        own[list] = true;
        int rank = reputationToRank(now);
        if (rank < REP_UNFRIENDLY && rank < before && before > REP_HOSTILE) {
            war(list, true);
        } else if (rank > REP_UNFRIENDLY && before < REP_NEUTRAL) {
            setAtWar(list, false);
        }
        return list;
    }

    /** To the very beginning of {@code rank}, and into the pane. */
    public void raise(int factionId, int rank) {
        int least = ReputationRules.CAP + 1;
        for (int i = EXALTED; i >= rank; i--) {
            least -= POINTS_IN_RANK[i];
        }
        show(add(factionId, least - total(factionId)));
    }

    /**
     * ReputationMgr::SetReputation: the faction and who shares in the gain.
     *
     * @return the slots that changed, {@code factionId} first
     */
    public Set<Integer> gain(int factionId, int amount, boolean alone) {
        Set<Integer> shared = new LinkedHashSet<>();
        for (ReputationRules.Spill spill : alone ? List.<ReputationRules.Spill>of() : rules.sharedWith(factionId)) {
            int part = (int) (amount * spill.rate());
            if (part != 0 && rank(spill.faction()) <= spill.maxRank()) {
                shared.add(add(spill.faction(), part));
            }
        }
        Set<Integer> changed = new LinkedHashSet<>();
        changed.add(add(factionId, amount));
        changed.addAll(shared);
        changed.remove(-1);
        return changed;
    }

    /** ReputationMgr::SetVisible: the faction appears in the pane. False when it was there, or never will be. */
    public boolean show(int list) {
        if (!occupied(list) || (flags[list] & (FLAG_VISIBLE | FLAG_INVISIBLE_FORCED | FLAG_HIDDEN)) != 0) {
            return false;
        }
        flags[list] |= FLAG_VISIBLE;
        own[list] = true;
        return true;
    }

    /** The slot of a faction the client can show, or -1. */
    public int slotOf(int factionId) {
        int list = listOf(factionId);
        return occupied(list) ? list : -1;
    }

    public boolean atWar(int factionId) {
        int list = listOf(factionId);
        return occupied(list) && (flags[list] & FLAG_AT_WAR) != 0;
    }

    /**
     * Fill city factions that are still empty. The other team is visible and not at war,
     * with a standing the client shows as Neutral. Own cities stay at the DBC base.
     */
    public void applyCrossFactionNeutral(int team) {
        for (int[] city : CITIES) {
            int list = city[1];
            if (list < 0 || list >= SLOTS || occupied[list]) {
                continue;
            }
            boolean opposing = city[2] != team;
            put(list, opposing ? FLAG_VISIBLE : FLAG_VISIBLE | FLAG_PEACE_FORCED);
            if (opposing) {
                setStanding(list, OPPOSING_NEUTRAL_STANDING);
                base[list] = LOWEST;
            }
        }
    }

    public void put(int listId, int factionFlags) {
        if (listId < 0 || listId >= SLOTS) {
            return;
        }
        occupied[listId] = true;
        own[listId] = true;
        flags[listId] = factionFlags;
    }

    /** ReputationMgr::SetInactive — no SMSG; next login burst carries the flag. */
    public void setInactive(int listId, boolean inactive) {
        if (listId < 0 || listId >= SLOTS || !occupied[listId]) {
            return;
        }
        int f = flags[listId];
        if (inactive && ((f & (FLAG_INVISIBLE_FORCED | FLAG_HIDDEN)) != 0 || (f & FLAG_VISIBLE) == 0)) {
            return;
        }
        if (((f & FLAG_INACTIVE) != 0) == inactive) {
            return;
        }
        flags[listId] = inactive ? f | FLAG_INACTIVE : f & ~FLAG_INACTIVE;
        own[listId] = true;
    }

    /** ReputationMgr::SetAtWar — no SMSG; next login burst carries the flag. */
    public void setAtWar(int listId, boolean atWar) {
        if (listId < 0 || listId >= SLOTS || !occupied[listId]) {
            return;
        }
        if ((flags[listId] & (FLAG_INVISIBLE_FORCED | FLAG_HIDDEN)) == 0) {
            war(listId, atWar);
        }
    }

    private void war(int list, boolean on) {
        if (on && (flags[list] & FLAG_PEACE_FORCED) != 0 && reputationToRank(standing[list]) > REP_HATED) {
            return;
        }
        int after = on ? flags[list] | FLAG_AT_WAR : flags[list] & ~FLAG_AT_WAR;
        own[list] |= after != flags[list];
        flags[list] = after;
    }

    /** FactionState.Standing overlay (ReputationMgr::SetAtWar uses this, not base+standing). */
    public void setStanding(int listId, int amount) {
        if (listId < 0 || listId >= SLOTS || !occupied[listId]) {
            return;
        }
        standing[listId] = amount;
    }

    public int standing(int listId) {
        if (listId < 0 || listId >= SLOTS) {
            return 0;
        }
        return standing[listId];
    }

    /** Wire standing already includes this for an opposing city, so the client shows Neutral. */
    private static int crossFactionBaseline(int team, int factionId) {
        for (int[] city : CITIES) {
            if (city[0] == factionId && city[2] != team) {
                return OPPOSING_NEUTRAL_STANDING;
            }
        }
        return 0;
    }

    public boolean occupied(int listId) {
        return listId >= 0 && listId < SLOTS && occupied[listId];
    }

    /** Faction.dbc id → reputationListID for Booty Bay and the cities. */
    public static int listIdForFaction(int factionId) {
        if (factionId == FACTION_BOOTY_BAY) {
            return LIST_BOOTY_BAY;
        }
        for (int[] city : CITIES) {
            if (city[0] == factionId) {
                return city[1];
            }
        }
        return -1;
    }

    /** ReputationMgr::ApplyForceReaction — faction.dbc id → ReputationRank. */
    public void applyForceReaction(int factionId, int rank, boolean apply) {
        if (factionId == 0) {
            return;
        }
        if (apply) {
            forcedReactions.put(factionId, rank);
        } else {
            forcedReactions.remove(factionId);
        }
    }

    /** Forced rank for faction id, or −1 when none. */
    public int forcedReactionRank(int factionId) {
        Integer rank = forcedReactions.get(factionId);
        return rank == null ? -1 : rank;
    }

    /**
     * ReputationMgr::SendState — SMSG_SET_FACTION_STANDING (0x124):
     * raf float, count u32, (listId u32, standing u32)*count.
     */
    public byte[] encodeStandings(Set<Integer> lists) {
        WowBuffer out = new WowBuffer(8 + lists.size() * 8);
        out.putFloat(0f);
        out.putU32(lists.size());
        for (int list : lists) {
            out.putU32(list);
            out.putU32(standing[list]);
        }
        return out.array();
    }

    static int reputationToRank(int standing) {
        int limit = ReputationRules.CAP + 1;
        for (int i = POINTS_IN_RANK.length - 1; i >= 0; i--) {
            limit -= POINTS_IN_RANK[i];
            if (standing >= limit) {
                return i;
            }
        }
        return REP_HATED;
    }

    public int flags(int listId) {
        if (listId < 0 || listId >= SLOTS) {
            return 0;
        }
        return flags[listId];
    }

    public void copyFrom(ReputationMgr src) {
        System.arraycopy(src.occupied, 0, occupied, 0, SLOTS);
        System.arraycopy(src.flags, 0, flags, 0, SLOTS);
        System.arraycopy(src.standing, 0, standing, 0, SLOTS);
        System.arraycopy(src.base, 0, base, 0, SLOTS);
        System.arraycopy(src.ids, 0, ids, 0, SLOTS);
        System.arraycopy(src.own, 0, own, 0, SLOTS);
        unlisted.clear();
        src.unlisted.forEach((id, row) -> unlisted.put(id, row.clone()));
        rules = src.rules;
        born = src.born;
        truce = src.truce;
        forcedReactions.clear();
        forcedReactions.putAll(src.forcedReactions);
    }

    /** ReputationMgr::SendInitialReputations — count 0x80 then 128 × (flags u8, standing u32). */
    public void writeInitial(WowBuffer out) {
        out.putU32(SLOTS);
        for (int i = 0; i < SLOTS; i++) {
            out.putU8(flags[i]);
            out.putU32(standing[i]);
        }
    }
}
