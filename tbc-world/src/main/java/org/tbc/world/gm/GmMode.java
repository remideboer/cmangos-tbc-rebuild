package org.tbc.world.gm;

import org.tbc.world.entity.Creature;
import org.tbc.world.entity.Player;
import org.tbc.world.map.GameMap;
import org.tbc.common.WowBuffer;
import org.tbc.world.net.wow8606.UpdateFields;
import org.tbc.world.world.World;

/** .gm [on|off] (cMaNGOS HandleGMCommand / Player::SetGameMaster): GM flag and sight of INVISIBLE creatures. */
public final class GmMode {
    /** PLAYER_FLAGS_GM. */
    public static final int PLAYER_FLAGS_GM = 0x00000008;

    private GmMode() {
    }

    public static String handle(World world, Player p, String[] parts) {
        if (parts.length < 2) {
            return "GM mode is " + (p.gmMode ? "ON" : "OFF") + ". Usage: .gm on|off";
        }
        String arg = parts[1].toLowerCase(java.util.Locale.ROOT);
        if (!"on".equals(arg) && !"off".equals(arg)) {
            return "Usage: .gm on|off";
        }
        set(world, p, "on".equals(arg));
        return "GM mode is " + (p.gmMode ? "ON" : "OFF") + ".";
    }

    /** Turns GM mode on / off; shows or hides the INVISIBLE creatures around the player. */
    public static void set(World world, Player p, boolean on) {
        p.gmMode = on;
        int flags = p.getInt(UpdateFields.PLAYER_FLAGS);
        p.setInt(UpdateFields.PLAYER_FLAGS, on ? flags | PLAYER_FLAGS_GM : flags & ~PLAYER_FLAGS_GM);
        if (p.session == null || world == null) {
            return;
        }
        if (on) {
            p.session.revealNearby(world);
            return;
        }
        GameMap map = world.map(p.mapId, p.instanceId);
        for (long guid : p.session.seenGuids()) {
            Creature c = map.creatures.get(guid);
            if (c != null && c.invisible) {
                WowBuffer d = new WowBuffer(8);
                d.putU64(guid);
                p.session.destroyObject(guid, d.array());
            }
        }
    }
}
