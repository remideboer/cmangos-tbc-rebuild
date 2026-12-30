package org.tbc.world.ecology;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.tbc.world.content.SpawnGroupRotation;
import org.tbc.world.content.SpawnGroups;
import org.tbc.world.entity.Creature;
import org.tbc.world.entity.Guid;
import org.tbc.world.entity.Player;
import org.tbc.world.map.GameMap;
import org.tbc.world.net.wow8606.Opcodes;
import org.tbc.world.persist.HabitatPersist;
import org.tbc.world.session.WorldSession;
import org.tbc.world.world.Broadcaster;
import org.tbc.world.world.World;

import java.nio.file.Path;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * WorldSim habitats (docs/features/worldsim). The habitat, not the creature's own timer, decides when a killed member
 * returns; the return itself is the ordinary respawn of {@code CreatureLifecycle}. Off unless
 * {@code WorldSim.Enable = 1}; creatures outside a habitat never change.
 *
 * <p>Changes when: a habitat gets influence on something else in the world. The rules of recovery belong in
 * {@link HabitatPopulation}.
 * <p>Works with: {@link HabitatCatalog} (the authored habitats), {@link HabitatPopulation} (who returns when),
 * {@link HabitatSpacing} (keeps members apart), {@code HabitatPersist} (survives a restart).
 */
public final class HabitatService {
    public static final String ENABLE = "WorldSim.Enable";
    public static final String OFFLINE_RECOVERY = "WorldSim.OfflineRecovery";
    public static final String DIR = "WorldSim.HabitatDir";
    private static final String DEFAULT_DIR = "content/worldsim";
    /** Nobody sees an animal appear closer than this. */
    static final double UNSEEN_YARDS = 40;
    private static final int CHECK_MS = 1000;
    /** A crash loses at most this much of the recovery clock. */
    private static final int SAVE_MS = 60_000;
    private static final Logger log = LoggerFactory.getLogger(HabitatService.class);

    private static final class Live {
        final HabitatPopulation population;
        /** Told to respawn, but not up yet: that happens once a player is near. */
        final Set<Integer> returning = new HashSet<>();

        Live(HabitatPopulation population) {
            this.population = population;
        }
    }

    private List<Live> habitats = List.of();
    private HabitatPersist store;
    private int sinceCheckMs;
    private int sinceSaveMs;

    public static boolean enabled(World world) {
        return world.conf != null && world.conf.getBool(ENABLE, false);
    }

    public static Path directory(World world) {
        return Path.of(world.conf.get(DIR, DEFAULT_DIR));
    }

    /** After the spawns of the world are placed, before anybody can log in. */
    public void start(World world) {
        if (!enabled(world)) {
            return;
        }
        store = new HabitatPersist(world.charsDb);
        Map<String, HabitatPersist.Row> rows = store.load();
        boolean offline = world.conf.getBool(OFFLINE_RECOVERY, false);
        List<Live> started = new ArrayList<>();
        for (HabitatSpec spec : HabitatCatalog.read(directory(world))) {
            String problem = problem(world, spec);
            if (problem != null) {
                log.warn("worldsim {} is off: {}", spec.id(), problem);
                continue;
            }
            HabitatPopulation population = new HabitatPopulation(spec);
            HabitatPersist.Row row = rows.get(spec.id());
            if (row != null) {
                population.restore(row.missing(), row.nextInMs());
                if (offline) {
                    population.catchUp(world.nowMs() - row.savedAtMs());
                }
            }
            for (int spawn : population.missing()) {
                SpawnGroupRotation.makeDormant(creature(world, spec, spawn));
            }
            HabitatSpacing.apply(members(world, spec), spec);
            started.add(new Live(population));
            log.info("worldsim {}: {} of {} alive", spec.id(), population.alive(), spec.spawns().size());
        }
        habitats = started;
    }

    private static String problem(World world, HabitatSpec spec) {
        for (int spawn : spec.spawns()) {
            Creature c = creature(world, spec, spawn);
            if (c == null) {
                return "spawn " + spawn + " is not on map " + spec.map();
            }
            if (c.entry != spec.npc()) {
                return "spawn " + spawn + " is npc " + c.entry + ", not " + spec.npc();
            }
            SpawnGroups.Group group = world.objectMgr.spawnGroups.creatureGroup(spawn);
            if (group != null && !group.unlimited()) {
                return "spawn " + spawn + " is in spawn group " + group.id + ", which picks its own members";
            }
        }
        return null;
    }

    public void tick(World world, int diff) {
        if (habitats.isEmpty()) {
            return;
        }
        sinceCheckMs += diff;
        if (sinceCheckMs < CHECK_MS) {
            return;
        }
        int passed = sinceCheckMs;
        sinceCheckMs = 0;
        sinceSaveMs += passed;
        boolean saveClock = sinceSaveMs >= SAVE_MS;
        if (saveClock) {
            sinceSaveMs = 0;
        }
        for (Live live : habitats) {
            boolean changed = countDead(world, live);
            live.population.advance(passed);
            if (live.population.due()) {
                changed |= bringBack(world, live, false);
            }
            if (changed || saveClock && !live.population.missing().isEmpty()) {
                save(world, live);
            }
        }
    }

    /** World stop: the recovery clock up to now. */
    public void stop(World world) {
        habitats.forEach(live -> save(world, live));
        if (store != null) {
            store.flush();
        }
    }

    /** Animals the habitat counts as alive, also those that only show once a player is near. -1 = no such habitat. */
    public int alive(String id) {
        return habitats.stream().filter(live -> live.population.spec().id().equals(id))
                .mapToInt(live -> live.population.alive()).findFirst().orElse(-1);
    }

    private boolean countDead(World world, Live live) {
        HabitatPopulation population = live.population;
        HabitatSpec spec = population.spec();
        int before = population.alive();
        Creature last = null;
        for (int spawn : spec.spawns()) {
            Creature c = creature(world, spec, spawn);
            if (c == null) {
                continue;
            }
            if (c.alive()) {
                live.returning.remove(spawn);
            } else if (!live.returning.contains(spawn) && population.died(spawn)) {
                c.respawnAtMs = 0;
                last = c;
            }
        }
        if (last == null) {
            return false;
        }
        int half = spec.spawns().size() / 2;
        if (population.alive() == 0) {
            tell(world, last, spec.name() + ": none are left. " + pace(spec));
        } else if (before > half && population.alive() <= half) {
            tell(world, last, spec.name() + ": only " + population.alive() + " of " + spec.spawns().size()
                    + " are left. " + pace(spec));
        }
        return true;
    }

    private static String pace(HabitatSpec spec) {
        long minutes = minutes(spec.recoveryMs());
        return "One returns every " + (minutes == 1 ? "minute." : minutes + " minutes.");
    }

    private static long minutes(long ms) {
        return Math.max(1, (ms + 59_999) / 60_000);
    }

    /** @param anywhere also in sight of a player (the test command) */
    private static boolean bringBack(World world, Live live, boolean anywhere) {
        HabitatSpec spec = live.population.spec();
        int spawn = live.population.recover(guid -> {
            Creature c = creature(world, spec, guid);
            return c != null && corpseGone(world, c) && (anywhere || unseen(world, spec, c));
        });
        if (spawn == 0) {
            return false;
        }
        live.returning.add(spawn);
        creature(world, spec, spawn).respawnAtMs = world.nowMs();
        return true;
    }

    private static boolean corpseGone(World world, Creature c) {
        return c.corpseRemoved || c.corpseExpireAtMs <= world.nowMs();
    }

    private static boolean unseen(World world, HabitatSpec spec, Creature c) {
        return world.map(spec.map(), 0).players().stream()
                .noneMatch(p -> c.spawnDistance2d(p.x, p.y) < UNSEEN_YARDS);
    }

    private static void tell(World world, Creature where, String text) {
        byte[] line = WorldSession.chatPacket(0, 0, 0, 0, text, 0);
        for (Player p : world.map(where.mapId, 0).nearbyPlayers(where, GameMap.VISIBILITY)) {
            Broadcaster.toPlayer(p, Opcodes.SMSG_MESSAGECHAT, line);
        }
    }

    private void save(World world, Live live) {
        HabitatPopulation p = live.population;
        store.save(p.spec().id(), new HabitatPersist.Row(p.missing(), p.nextInMs(), world.nowMs()));
    }

    private static Creature creature(World world, HabitatSpec spec, int spawn) {
        return world.map(spec.map(), 0).creatures.get(Guid.HIGH_CREATURE | (spawn & 0xFFFFFFFFL));
    }

    private static List<Creature> members(World world, HabitatSpec spec) {
        return spec.spawns().stream().map(spawn -> creature(world, spec, spawn)).toList();
    }

    /** {@code .habitat}, {@code .habitat recover} and {@code .habitat reset}. */
    public String handleCommand(World world, Player p, String action) {
        if (habitats.isEmpty()) {
            return "No habitats are active (" + ENABLE + " in mangosd.conf).";
        }
        if (action != null) {
            if (!world.testers.mayTest(world, p)) {
                return "You do not have access to that command.";
            }
            for (Live live : habitats) {
                countDead(world, live);
                boolean changed = false;
                while (bringBack(world, live, true)) {
                    changed = true;
                    if ("recover".equals(action)) {
                        break;
                    }
                }
                if (changed) {
                    save(world, live);
                }
            }
        }
        StringBuilder out = new StringBuilder();
        for (Live live : habitats) {
            HabitatPopulation population = live.population;
            out.append(out.isEmpty() ? "" : "\n").append(population.spec().name()).append(": ")
                    .append(population.alive()).append(" of ").append(population.spec().spawns().size())
                    .append(" alive");
            if (population.due()) {
                out.append(", the next one waits until nobody is near");
            } else if (!population.missing().isEmpty()) {
                out.append(", next in ").append(minutes(population.nextInMs())).append(" min");
            }
            out.append('.');
        }
        return out.toString();
    }
}
