package org.tbc.world.map;

import java.util.Set;

/** Which maps are a battleground, and which an arena. */
public final class BattlegroundMaps {
    /** CMaNGOS Map::IsBattleGround — AV, WSG, AB and EY, not the arenas. */
    private static final Set<Integer> BATTLEGROUNDS = Set.of(30, 489, 529, 566);
    private static final Set<Integer> ARENAS = Set.of(559, 562, 572);

    private BattlegroundMaps() {
    }

    public static boolean isBattleground(int mapId) {
        return BATTLEGROUNDS.contains(mapId);
    }

    public static boolean isBattlegroundOrArena(int mapId) {
        return isBattleground(mapId) || ARENAS.contains(mapId);
    }
}
