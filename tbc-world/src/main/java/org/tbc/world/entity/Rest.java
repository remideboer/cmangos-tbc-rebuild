package org.tbc.world.entity;

import org.tbc.world.net.wow8606.UpdateFields;

/**
 * The rest of a character: where it sleeps, and the extra experience that it saves up there, also while it is away.
 *
 * <p>Changes when: rest builds up, shows or pays out in another way.
 */
public final class Rest {
    /** player.h RestState — blue XP bar / ZZZ rested. */
    public static final int REST_STATE_RESTED = 0x01;
    public static final int REST_STATE_NORMAL = 0x02;
    /** player.h RestType. */
    public static final int REST_TYPE_NO = 0;
    public static final int REST_TYPE_IN_TAVERN = 1;
    public static final int REST_TYPE_IN_CITY = 2;
    /** player.h PLAYER_FLAGS_RESTING — ZZZ flag while in inn/city. */
    public static final int PLAYER_FLAGS_RESTING = 0x00000020;
    /** Leave-inn radius (yards) without AreaTrigger.dbc — approx tavern interior. */
    public static final float INN_LEAVE_RADIUS = 40f;
    private final Player player;
    public int restFlags;
    public boolean resting;
    public float restBonus;
    /** REST_TYPE_* — tavern/city rest place while online. */
    public int restType = REST_TYPE_NO;
    /** Area-trigger id that started tavern rest (CMaNGOS inn_trigger_id). */
    public int innTriggerId;
    /** Epoch seconds when the current inn stay started (CMaNGOS time_inn_enter). */
    public long timeInnEnterSec;
    /** Position stamped on inn enter for leave-radius checks (no DBC zone). */
    public float innX;
    public float innY;
    public float innZ;
    /** characters.logout_time (epoch sec) — offline ComputeRest on load. */
    public long logoutTimeSec;

    Rest(Player player) {
        this.player = player;
    }

    /**
     * CMaNGOS Player::SetRestBonus — clamp pool, publish PLAYER_BYTES_2 rest byte and
     * PLAYER_REST_STATE_EXPERIENCE (blue XP segment). Returns changed update fields.
     */
    public int[] setRestBonus(float restBonusNew) {
        if (player.level >= Experience.MAX_LEVEL) {
            restBonusNew = 0f;
        }
        if (restBonusNew < 0f) {
            restBonusNew = 0f;
        }
        float restBonusMax = player.getInt(UpdateFields.PLAYER_NEXT_LEVEL_XP) * 1.5f / 2.0f;
        // Cap only when NEXT_LEVEL_XP is live (bare persist copies may call applyCreateFields first).
        restBonus = restBonusMax > 0f && restBonusNew > restBonusMax ? restBonusMax : restBonusNew;
        int pb2 = player.getInt(UpdateFields.PLAYER_BYTES_2);
        int restByte = (pb2 >>> 24) & 0xFF;
        if (restBonus > 10f) {
            restByte = REST_STATE_RESTED;
        } else if (restBonus <= 1f) {
            restByte = REST_STATE_NORMAL;
        }
        player.setInt(UpdateFields.PLAYER_BYTES_2, (pb2 & 0x00FFFFFF) | (restByte << 24));
        player.setInt(UpdateFields.PLAYER_REST_STATE_EXPERIENCE, (int) restBonus);
        return new int[] {UpdateFields.PLAYER_BYTES_2, UpdateFields.PLAYER_REST_STATE_EXPERIENCE};
    }

    /**
     * CMaNGOS Player::ComputeRest — seconds × (NEXT_LEVEL_XP / 1_152_000). Rates default 1.0;
     * offline wilderness is /4 when not in a rest place.
     */
    public float computeRest(long timePassedSec, boolean offline, boolean inRestPlace) {
        float bonus = timePassedSec * (player.getInt(UpdateFields.PLAYER_NEXT_LEVEL_XP) / 1_152_000f);
        if (!offline) {
            return bonus;
        }
        if (inRestPlace) {
            return bonus;
        }
        return bonus / 4.0f;
    }

    /**
     * CMaNGOS Player::GetXPRestBonus — consume up to {@code xp} from the pool (kill path only).
     */
    public int getXpRestBonus(int xp) {
        int rested = (int) restBonus;
        if (rested > xp) {
            rested = xp;
        }
        setRestBonus(restBonus - rested);
        return rested;
    }

    /**
     * CMaNGOS Player::SetRestType — inn/city sets PLAYER_FLAGS_RESTING; leave clears it.
     */
    public void setRestType(int type, int areaTriggerId) {
        restType = type;
        if (type == REST_TYPE_NO) {
            resting = false;
            timeInnEnterSec = 0;
            innTriggerId = 0;
            int flags = player.getInt(UpdateFields.PLAYER_FLAGS) & ~PLAYER_FLAGS_RESTING;
            player.setInt(UpdateFields.PLAYER_FLAGS, flags);
            return;
        }
        resting = true;
        innTriggerId = areaTriggerId;
        timeInnEnterSec = System.currentTimeMillis() / 1000;
        innX = player.x;
        innY = player.y;
        innZ = player.z;
        player.setInt(UpdateFields.PLAYER_FLAGS, player.getInt(UpdateFields.PLAYER_FLAGS) | PLAYER_FLAGS_RESTING);
    }

    /**
     * While resting: every ≥10 s add ComputeRest(dt) and stamp time_inn_enter.
     * Returns changed update fields (empty when no tick).
     */
    public int[] updateRestBonus(long nowEpochSec) {
        if ((player.getInt(UpdateFields.PLAYER_FLAGS) & PLAYER_FLAGS_RESTING) == 0 || timeInnEnterSec <= 0) {
            return new int[0];
        }
        long timeInn = nowEpochSec - timeInnEnterSec;
        if (timeInn < 10) {
            return new int[0];
        }
        int[] changed = setRestBonus(restBonus + computeRest(timeInn, false, false));
        timeInnEnterSec = nowEpochSec;
        return changed;
    }

    /**
     * CMaNGOS CheckAreaExploreAndOutdoor leave-inn: outdoor and outside leave radius → clear tavern rest.
     * @return true when RESTING was cleared
     */
    public boolean leaveTavernIfOutside(boolean outdoor) {
        if (!outdoor || restType != REST_TYPE_IN_TAVERN) {
            return false;
        }
        float dx = player.x - innX;
        float dy = player.y - innY;
        float dz = player.z - innZ;
        if (dx * dx + dy * dy + dz * dz <= INN_LEAVE_RADIUS * INN_LEAVE_RADIUS) {
            return false;
        }
        setRestType(REST_TYPE_NO, 0);
        return true;
    }
}
