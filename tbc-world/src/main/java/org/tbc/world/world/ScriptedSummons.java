package org.tbc.world.world;

import org.tbc.world.ai.EventAi;
import org.tbc.world.ai.EventAiStore;
import org.tbc.world.entity.Creature;
import org.tbc.world.entity.Unit;
import org.tbc.world.map.GameMap;

/** ACTION_T_SPAWN and ACTION_T_SUMMON_ID: a script calls a creature, which attacks the target of the row at once. */
final class ScriptedSummons {
    /** CreatureCreatePos: in front of the summoner, or beside it when others stand there. */
    private static final float DISTANCE = 2f;
    private static final float ROOM = 1f;
    private static final int PLACES = 6;
    /** TEMPSPAWN_TIMED_OOC_DESPAWN without a time: gone as soon as it does not fight. */
    private static final int AT_ONCE_MS = 1;

    private ScriptedSummons() {
    }

    static boolean call(World world, GameMap map, Creature by, Unit target, EventAi.Action a) {
        EventAiStore.SummonSpot spot = a.type() == EventAi.ACTION_SPAWN ? beside(map, by, a.param3())
                : world.objectMgr.eventAiStore.summonSpot(a.param3());
        if (spot == null || world.objectMgr.creature(a.param1()) == null) {
            return false;
        }
        Creature c = world.objectMgr.spawnCreature(a.param1(), map.mapId, spot.x(), spot.y(), spot.z(), spot.o(),
                world.scripts);
        c.temporarySummon = true;
        c.spawner = by.guid;
        map.add(c);
        map.scriptStage.summoned(c, spot.lifeMs() > 0 ? spot.lifeMs() : AT_ONCE_MS);
        world.updateObjectVisibility(c);
        if (a.param2() != EventAi.TARGET_SELF) {
            Reinforcements.attack(world, c, target);
        }
        return true;
    }

    private static EventAiStore.SummonSpot beside(GameMap map, Creature by, int lifeMs) {
        float x = by.x;
        float y = by.y;
        for (int i = 0; i < PLACES; i++) {
            double angle = by.o + i * 2 * Math.PI / PLACES;
            x = by.x + DISTANCE * (float) Math.cos(angle);
            y = by.y + DISTANCE * (float) Math.sin(angle);
            if (free(map, by, x, y)) {
                break;
            }
        }
        return new EventAiStore.SummonSpot(x, y, by.z, 0f, lifeMs);
    }

    private static boolean free(GameMap map, Creature by, float x, float y) {
        return map.nearbyCreatures(by, DISTANCE + ROOM).stream()
                .noneMatch(c -> c.alive() && Math.hypot(c.x - x, c.y - y) < ROOM);
    }
}
