package org.tbc.world.entity;

/** A summons by a warlock or a meeting stone that a character can still accept: by whom, to where and until when. */
public final class SummonOffer {
    /** Pending ritual/GM summon (Player::m_summon_*). */
    public long summonerGuid;
    public long summonExpireMs;
    public int summonMapId;
    public float summonX, summonY, summonZ;

    /** Offer a summon destination (SMSG_SUMMON_REQUEST path). */
    public void offerSummon(long summoner, int mapId, float x, float y, float z, long expireAtMs) {
        summonerGuid = summoner;
        summonMapId = mapId;
        summonX = x;
        summonY = y;
        summonZ = z;
        summonExpireMs = expireAtMs;
    }

    /**
     * CMSG_SUMMON_RESPONSE — CMaNGOS SummonIfPossible. Returns true when teleport should run.
     */
    public boolean summonIfPossible(boolean agree, long summoner, long nowMs) {
        if (summoner != summonerGuid) {
            return false;
        }
        if (!agree) {
            summonExpireMs = 0;
            return false;
        }
        if (summonExpireMs < nowMs) {
            return false;
        }
        summonExpireMs = 0;
        summonerGuid = 0;
        return true;
    }
}
