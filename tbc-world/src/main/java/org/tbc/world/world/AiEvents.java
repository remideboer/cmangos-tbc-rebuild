package org.tbc.world.world;

import org.tbc.world.entity.Creature;
import org.tbc.world.entity.Unit;
import org.tbc.world.map.GameMap;

import java.util.List;

/** AIDefines.h AIEventType: signals creatures send each other, answered by EVENT_T_RECEIVE_AI_EVENT rows. */
public final class AiEvents {
    private static final int CUSTOM_A = 5;
    private static final int GOT_CCED = 7;
    private static final int CUSTOM_F = 11;
    private static final int START_ESCORT = 100;

    private AiEvents() {}

    /** UnitAI::SendAIEventAround. Custom events reach everyone in range, the others only who would help. */
    public static void around(World world, GameMap map, Creature from, int type, double radius, Unit invoker) {
        if (radius <= 0) {
            return;
        }
        boolean everyone = type >= CUSTOM_A && type <= CUSTOM_F && type != GOT_CCED || type > START_ESCORT;
        for (Creature c : List.copyOf(map.creaturesNear(from, radius))) {
            if (c.alive() && (everyone || c != from && c.faction == from.faction)) {
                deliver(world, map, c, type, from, invoker);
            }
        }
    }

    /** UnitAI::ReceiveAIEvent. */
    public static void deliver(World world, GameMap map, Creature to, int type, Unit sender, Unit invoker) {
        if (to.eventAi != null) {
            to.eventAi.onAiEvent(to, type, sender, invoker, new CreatureCasts(world, map));
        }
    }
}
