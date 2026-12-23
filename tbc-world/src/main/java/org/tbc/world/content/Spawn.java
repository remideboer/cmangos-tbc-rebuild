package org.tbc.world.content;

import java.util.concurrent.ThreadLocalRandom;

/** creature / gameobject row; respawn min/max = spawntimesecsmin/max (seeded rows keep the 300 s default). */
public record Spawn(int guid, int entry, int map, float x, float y, float z, float o,
        float spawnDist, int movementType, int respawnMinSecs, int respawnMaxSecs,
        float rot0, float rot1, float rot2, float rot3, int spawnMask) {
    public static final int DEFAULT_RESPAWN_SECS = 300;
    /** spawnMask bit of difficulty 0; also what rows without the column get. */
    public static final int MASK_NORMAL = 1;

    public Spawn(int guid, int entry, int map, float x, float y, float z, float o) {
        this(guid, entry, map, x, y, z, o, 0f, 0);
    }

    public Spawn(int guid, int entry, int map, float x, float y, float z, float o,
            float spawnDist, int movementType) {
        this(guid, entry, map, x, y, z, o, spawnDist, movementType, DEFAULT_RESPAWN_SECS, DEFAULT_RESPAWN_SECS);
    }

    public Spawn(int guid, int entry, int map, float x, float y, float z, float o,
            float spawnDist, int movementType, int respawnMinSecs, int respawnMaxSecs) {
        this(guid, entry, map, x, y, z, o, spawnDist, movementType, respawnMinSecs, respawnMaxSecs,
                0f, 0f, 0f, 1f, MASK_NORMAL);
    }

    /** Gameobject row with quaternion rotation. Missing columns use the upright quaternion. */
    public Spawn(int guid, int entry, int map, float x, float y, float z, float o,
            float rot0, float rot1, float rot2, float rot3) {
        this(guid, entry, map, x, y, z, o, 0f, 0, DEFAULT_RESPAWN_SECS, DEFAULT_RESPAWN_SECS,
                rot0, rot1, rot2, rot3, MASK_NORMAL);
    }

    /** Same row for other difficulties: bit 0 normal, bit 1 heroic. 0 = only a script brings it up. */
    public Spawn withMask(int mask) {
        return new Spawn(guid, entry, map, x, y, z, o, spawnDist, movementType, respawnMinSecs, respawnMaxSecs,
                rot0, rot1, rot2, rot3, mask);
    }

    public boolean inDifficulty(int difficulty) {
        return (spawnMask & 1 << difficulty) != 0;
    }

    /** Same row with another entry (id = 0 rows resolved from creature_spawn_entry). */
    public Spawn withEntry(int newEntry) {
        return new Spawn(guid, newEntry, map, x, y, z, o, spawnDist, movementType, respawnMinSecs, respawnMaxSecs,
                rot0, rot1, rot2, rot3, spawnMask);
    }

    /** Same row at a new position/orientation. */
    public Spawn withPose(float x, float y, float z, float o) {
        return new Spawn(guid, entry, map, x, y, z, o, spawnDist, movementType, respawnMinSecs, respawnMaxSecs,
                rot0, rot1, rot2, rot3, spawnMask);
    }

    /** CreatureData::GetRandomRespawnTime — urand(min, max); max below min is clamped to min (ObjectMgr). */
    public int randomRespawnSecs() {
        int max = Math.max(respawnMinSecs, respawnMaxSecs);
        return respawnMinSecs + ThreadLocalRandom.current().nextInt(max - respawnMinSecs + 1);
    }
}
