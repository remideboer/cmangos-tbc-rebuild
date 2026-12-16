package org.tbc.world.entity;

import org.tbc.common.WowBuffer;

import java.util.HashMap;
import java.util.Map;

/**
 * CMaNGOS ReputationMgr — 128 ReputationListID slots for {@code SMSG_INITIALIZE_FACTIONS}.
 * Seeds Alliance Stormwind (Faction.dbc 72) and Booty Bay (21).
 */
public final class ReputationMgr {
    public static final int SLOTS = 128;
    /** ReputationMgr.cpp PointsInRank / ReputationToRank. */
    private static final int[] POINTS_IN_RANK = {36000, 3000, 3000, 3000, 6000, 12000, 21000, 1000};
    private static final int REPUTATION_CAP = 42999;
    /** SharedDefines.h REP_HATED. */
    public static final int REP_HATED = 0;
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
    private static final int TEAM_HORDE = 67;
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
    private final int[] standing = new int[SLOTS];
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
            }
        }
    }

    public void put(int listId, int factionFlags) {
        if (listId < 0 || listId >= SLOTS) {
            return;
        }
        occupied[listId] = true;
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
    }

    /** ReputationMgr::SetAtWar — no SMSG; next login burst carries the flag. */
    public void setAtWar(int listId, boolean atWar) {
        if (listId < 0 || listId >= SLOTS || !occupied[listId]) {
            return;
        }
        int f = flags[listId];
        if ((f & (FLAG_INVISIBLE_FORCED | FLAG_HIDDEN)) != 0) {
            return;
        }
        if (atWar && (f & FLAG_PEACE_FORCED) != 0 && reputationToRank(standing[listId]) > REP_HATED) {
            return;
        }
        if (((f & FLAG_AT_WAR) != 0) && atWar) {
            return;
        }
        flags[listId] = atWar ? f | FLAG_AT_WAR : f & ~FLAG_AT_WAR;
    }

    /** FactionState.Standing overlay (ReputationMgr::SetAtWar uses this, not base+standing). */
    public void setStanding(int listId, int amount) {
        if (listId < 0 || listId >= SLOTS || !occupied[listId]) {
            return;
        }
        standing[listId] = amount;
    }

    /** ReputationMgr::SetOneFactionReputation incremental — Standing += amount when slot occupied. */
    public void addStanding(int listId, int amount) {
        if (listId < 0 || listId >= SLOTS || !occupied[listId] || amount == 0) {
            return;
        }
        standing[listId] += amount;
    }

    public int standing(int listId) {
        if (listId < 0 || listId >= SLOTS) {
            return 0;
        }
        return standing[listId];
    }

    /** Wire standing already includes this for an opposing city, so the client shows Neutral. */
    public static int crossFactionBaseline(int team, int factionId) {
        for (int[] city : CITIES) {
            if (city[0] == factionId && city[2] != team) {
                return OPPOSING_NEUTRAL_STANDING;
            }
        }
        return 0;
    }

    /** Faction ids written to character_reputation. */
    public static int[] persistedFactions() {
        int[] ids = new int[1 + CITIES.length];
        ids[0] = FACTION_BOOTY_BAY;
        for (int i = 0; i < CITIES.length; i++) {
            ids[i + 1] = CITIES[i][0];
        }
        return ids;
    }

    public boolean occupied(int listId) {
        return listId >= 0 && listId < SLOTS && occupied[listId];
    }

    /** Faction.dbc id → reputationListID for seeded factions. */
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
    public byte[] encodeStandingUpdate(int listId) {
        if (listId < 0 || listId >= SLOTS || !occupied[listId]) {
            return new byte[0];
        }
        WowBuffer out = new WowBuffer(16);
        out.putFloat(0f);
        out.putU32(1);
        out.putU32(listId);
        out.putU32(standing[listId]);
        return out.array();
    }

    static int reputationToRank(int standing) {
        int limit = REPUTATION_CAP + 1;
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
