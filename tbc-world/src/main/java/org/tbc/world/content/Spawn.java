package org.tbc.world.content;

import java.util.concurrent.ThreadLocalRandom;

/** creature / gameobject row; respawn min/max = spawntimesecsmin/max (seeded rows keep the 300 s default). */
public record Spawn(int guid, int entry, int map, float x, float y, float z, float o,
        float spawnDist, int movementType, int respawnMinSecs, int respawnMaxSecs) {
    public static final int DEFAULT_RESPAWN_SECS = 300;

    public Spawn(int guid, int entry, int map, float x, float y, float z, float o) {
        this(guid, entry, map, x, y, z, o, 0f, 0);
    }

    public Spawn(int guid, int entry, int map, float x, float y, float z, float o,
            float spawnDist, int movementType) {
        this(guid, entry, map, x, y, z, o, spawnDist, movementType, DEFAULT_RESPAWN_SECS, DEFAULT_RESPAWN_SECS);
    }

    /** Same row at a new position/orientation. */
    public Spawn withPose(float x, float y, float z, float o) {
        return new Spawn(guid, entry, map, x, y, z, o, spawnDist, movementType, respawnMinSecs, respawnMaxSecs);
    }

    /** CreatureData::GetRandomRespawnTime — urand(min, max); max below min is clamped to min (ObjectMgr). */
    public int randomRespawnSecs() {
        int max = Math.max(respawnMinSecs, respawnMaxSecs);
        return respawnMinSecs + ThreadLocalRandom.current().nextInt(max - respawnMinSecs + 1);
    }
}
