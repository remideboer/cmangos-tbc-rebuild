package org.tbc.world.world;

import org.tbc.world.entity.Player;
import org.tbc.world.map.GameMap;

/** What a drink does to a player, and Player::HandleSobering: it wears off a little every ten seconds. */
public final class Drink {
    private static final int EVERY_MS = 10_000;
    private static final int A_LITTLE = 256;

    private Drink() {}

    public static void take(GameMap map, Player p, int drinks) {
        change(map, p, drinks * A_LITTLE);
    }

    public static void soberUp(GameMap map, Player p, long nowMs) {
        if (p.drunkenness.drunkValue() == 0) {
            p.drunkenness.soberAtMs = 0;
        } else if (p.drunkenness.soberAtMs == 0) {
            p.drunkenness.soberAtMs = nowMs + EVERY_MS;
        } else if (nowMs >= p.drunkenness.soberAtMs) {
            p.drunkenness.soberAtMs = nowMs + EVERY_MS;
            change(map, p, -A_LITTLE);
        }
    }

    /** The client blurs the screen by PLAYER_BYTES_3. */
    private static void change(GameMap map, Player p, int by) {
        SheetDiff look = SheetDiff.of(p);
        p.drunkenness.setDrunkValue(p.drunkenness.drunkValue() + by);
        look.send(map);
    }
}
