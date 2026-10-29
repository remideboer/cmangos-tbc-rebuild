package org.tbc.world.content;

import java.util.Map;

/** playercreateinfo race/class → CreateInfo lookups. */
final class PlayerCreateLookup {
    private final Map<Long, CreateInfo> createInfo;

    PlayerCreateLookup(Map<Long, CreateInfo> createInfo) {
        this.createInfo = createInfo;
    }

    CreateInfo create(int race, int clazz) {
        CreateInfo i = createInfo.get(ObjectMgr.key(race, clazz));
        if (i == null) {
            i = createInfo.get(ObjectMgr.key(1, 1));
        }
        return i;
    }

    /**
     * Race starter from {@code playercreateinfo}: prefer warrior (class 1), else any row for the race,
     * else human warrior. Used by classless spawn (BE has no warrior row).
     */
    CreateInfo createForRace(int race) {
        CreateInfo warrior = createInfo.get(ObjectMgr.key(race, 1));
        if (warrior != null) {
            return warrior;
        }
        for (var e : createInfo.entrySet()) {
            if ((int) (e.getKey() >> 8) == race) {
                return e.getValue();
            }
        }
        return createInfo.get(ObjectMgr.key(1, 1));
    }
}
