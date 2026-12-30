package org.tbc.world.session;

import org.tbc.common.WowBuffer;
import org.tbc.world.entity.Experience;
import org.tbc.world.entity.Player;
import org.tbc.world.net.wow8606.Opcodes;
import org.tbc.world.world.Broadcaster;
import org.tbc.world.world.KillRewardService;
import org.tbc.world.world.World;

/** Player::CheckAreaExploreAndOutdoor: a new area appears on the world map and the client names it. */
final class Discovery {
    /** Custom: the same for every area and level, because every level takes 1000 XP here. */
    static final int XP = 25;

    private Discovery() {
    }

    /** The area flag of the terrain; without a map tile the area that the client said it is in. */
    static void check(World world, Player p) {
        if (p == null || !p.alive() || p.ghost) {
            return;
        }
        int flag = world.terrain.area(p.mapId, p.x, p.y);
        if (flag == 0) {
            flag = world.areas.exploreFlag(p.zoneClient);
        }
        if (flag == 0) {
            flag = world.areas.exploreFlag(p.areaId);
        }
        int field = p.exploreAreaFlag(flag);
        if (field < 0) {
            return;
        }
        Broadcaster.ownValues(p, field);
        int area = world.areas.areaId(flag);
        if (world.areas.level(area) > 0) {
            int xp = p.level < Experience.MAX_LEVEL ? XP : 0;
            KillRewardService.giveXp(p, xp, null, 1f);
            WowBuffer b = new WowBuffer(8);
            b.putU32(area);
            b.putU32(xp);
            Broadcaster.toPlayer(p, Opcodes.SMSG_EXPLORATION_EXPERIENCE, b.array());
        }
    }
}
