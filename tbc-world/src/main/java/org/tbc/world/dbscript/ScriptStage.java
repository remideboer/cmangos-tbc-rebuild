package org.tbc.world.dbscript;

import org.tbc.world.ai.EventAi;
import org.tbc.world.ai.NpcEvents;
import org.tbc.world.entity.Creature;
import org.tbc.world.entity.Entity;
import org.tbc.world.entity.Guid;
import org.tbc.world.map.GameMap;
import org.tbc.world.net.wow8606.UpdateFields;
import org.tbc.world.world.CreatureCasts;
import org.tbc.world.world.World;

import java.util.HashMap;
import java.util.Iterator;
import java.util.List;
import java.util.Map;

/**
 * What scripts left running on one map: summoned creatures, pending despawns, open doors and walks with a relay.
 *
 * <p>Changes when: something else that a script started has to be ended later.
 * <p>Works with: {@link GameMap} (holds one per map), {@link MoveCommands} (a walk with something at its end),
 * {@link NpcEvents} and {@link CreatureCasts} (tell an AI about its summons), {@link ScriptSpace} (takes creatures off
 * the map).
 */
public final class ScriptStage {
    record Arrival(int relay, Entity target) {
    }

    /** Life of a summoned creature that is left, counted while it is alive and out of combat. 0 = until it dies. */
    private static final class Summon {
        final Creature creature;
        final int lifeMs;
        int leftMs;
        boolean announced;
        boolean mourned;

        Summon(Creature creature, int lifeMs) {
            this.creature = creature;
            this.lifeMs = lifeMs;
            this.leftMs = lifeMs;
        }

        boolean over(int diff) {
            if (!creature.alive()) {
                return creature.corpseRemoved;
            }
            if (lifeMs == 0) {
                return false;
            }
            leftMs = creature.inCombat ? lifeMs : leftMs - diff;
            return leftMs <= 0;
        }
    }

    private static final class Timer {
        int leftMs;
        final Runnable then;

        Timer(int leftMs, Runnable then) {
            this.leftMs = leftMs;
            this.then = then;
        }
    }

    private final Map<Long, Summon> summons = new HashMap<>();
    private final Map<Long, Arrival> arrivals = new HashMap<>();
    /** By guid: a new timer for the same object replaces the old one. */
    private final Map<Long, Timer> timers = new HashMap<>();

    public void summoned(Creature c, int lifeMs) {
        summons.put(c.guid, new Summon(c, lifeMs));
    }

    public List<Creature> summonsOf(Creature summoner) {
        return summons.values().stream().map(s -> s.creature)
                .filter(c -> c.getGuid(UpdateFields.UNIT_FIELD_CREATEDBY) == summoner.guid).toList();
    }

    boolean isSummon(Creature c) {
        return summons.containsKey(c.guid);
    }

    void onArrival(Creature c, int relay, Entity target) {
        if (relay == 0) {
            arrivals.remove(c.guid);
        } else {
            arrivals.put(c.guid, new Arrival(relay, target));
        }
    }

    Arrival takeArrival(Creature c) {
        return arrivals.remove(c.guid);
    }

    public void after(long guid, int ms, Runnable then) {
        timers.put(guid, new Timer(ms, then));
    }

    void tick(World world, GameMap map, int diff) {
        for (Summon s : List.copyOf(summons.values())) {
            tellSummoner(world, map, s);
        }
        for (Iterator<Summon> it = summons.values().iterator(); it.hasNext();) {
            Summon s = it.next();
            if (s.over(diff) || abandoned(map, s.creature)) {
                it.remove();
                remove(map, s.creature);
            }
        }
        for (Map.Entry<Long, Timer> e : List.copyOf(timers.entrySet())) {
            Timer t = e.getValue();
            t.leftMs -= diff;
            if (t.leftMs <= 0) {
                timers.remove(e.getKey(), t);
                t.then.run();
            }
        }
    }

    /** Pet::Update: out of a fight a guardian leaves once the body of its summoner is gone. */
    private static boolean abandoned(GameMap map, Creature c) {
        long summoner = c.getGuid(UpdateFields.UNIT_FIELD_CREATEDBY);
        if (!c.guardian || c.inCombat || Guid.isPlayer(summoner)) {
            return false;
        }
        Creature by = map.creatures.get(summoner);
        return by == null || by.corpseRemoved;
    }

    /** UnitAI::JustSummoned and SummonedCreatureJustDied. */
    private static void tellSummoner(World world, GameMap map, Summon s) {
        boolean died = !s.creature.alive();
        if (died ? s.mourned : s.announced) {
            return;
        }
        s.announced = true;
        s.mourned = died;
        CreatureCasts casts = new CreatureCasts(world, map);
        if (casts.related(s.creature, null, EventAi.TARGET_SPAWNER) instanceof Creature by && by.alive()) {
            NpcEvents.summoned(died, by, world.maps.unitByGuid(map, by.victim), s.creature, casts);
        }
    }

    void unsummon(GameMap map, Creature c) {
        summons.remove(c.guid);
        remove(map, c);
    }

    private void remove(GameMap map, Creature c) {
        arrivals.remove(c.guid);
        ScriptSpace.destroy(map, c);
        map.remove(c);
    }
}
