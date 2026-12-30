package org.tbc.world.world;

import org.tbc.common.WowBuffer;
import org.tbc.world.combat.StealthSight;
import org.tbc.world.content.CreatureTemplateFields;
import org.tbc.world.entity.Concealment;
import org.tbc.world.entity.Creature;
import org.tbc.world.entity.Player;
import org.tbc.world.map.GameMap;
import org.tbc.world.session.NearbyReveal;

/** Player::HandleStealthedUnitsDetection: who finds a creature that sneaks, and who loses it again. */
final class StealthDetection {
    /** Map::IsStealthTick. */
    private static final int LOOK_EVERY_MS = 2_000;

    private StealthDetection() {}

    static void tick(World world, GameMap m, Creature c) {
        if (c.concealment.visibility() != Concealment.Visibility.GROUP_STEALTH || !c.inCombat && world.nowMs() < c.stealthLookMs) {
            return;
        }
        c.stealthLookMs = world.nowMs() + LOOK_EVERY_MS;
        for (Player p : m.nearbyPlayers(c, GameMap.VISIBILITY)) {
            if (p.session == null) {
                continue;
            }
            boolean sees = CreatureTemplateFields.alwaysSees(p, c)
                    || StealthSight.sees(p, c, world.surfaces().lineOfSight());
            if (sees && !p.session.hasSeen(c.guid)) {
                NearbyReveal.show(p.session, c, (int) world.nowMs());
            } else if (!sees && p.session.hasSeen(c.guid)) {
                WowBuffer gone = new WowBuffer(8);
                gone.putU64(c.guid);
                p.session.destroyObject(c.guid, gone.array());
            }
        }
    }
}
