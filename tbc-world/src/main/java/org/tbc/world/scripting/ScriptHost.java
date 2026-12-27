package org.tbc.world.scripting;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.tbc.common.Conf;
import org.tbc.world.ai.EventAi;
import org.tbc.world.ai.FactorySelector;
import org.tbc.world.ai.NpcEvents;
import org.tbc.world.content.CreatureBrains;
import org.tbc.world.entity.Creature;
import org.tbc.world.entity.Player;
import org.tbc.world.entity.Unit;
import org.tbc.world.map.GameMap;
import org.tbc.world.scripting.lua.LuavaEngine;
import org.tbc.world.world.CreatureCasts;
import org.tbc.world.world.World;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Queue;
import java.util.function.Supplier;
import java.util.stream.Stream;

/**
 * NPC scripts from files, without a build (docs/features/lua-scripts.md). Off unless {@code Scripts.Enable = 1}: then nothing
 * here does anything. Everything runs on the world thread.
 */
public final class ScriptHost {
    public static final String ENABLE = "Scripts.Enable";
    public static final String DIR = "Scripts.Dir";
    private static final String DEFAULT_DIR = "content/scripts";
    /** Events that a script causes itself wait for the one that runs; more than this many in a row is a circle. */
    private static final int MAX_CHAIN = 32;
    private static final Logger log = LoggerFactory.getLogger(ScriptHost.class);

    private World world;
    private Path dir;
    private ScriptEngine engine;
    /** Null before the first script directory without mistakes. */
    private ScriptProgram program;
    private Map<Object, ScriptSpec> specs = Map.of();
    private final Queue<Runnable> waiting = new ArrayDeque<>();
    private boolean running;

    /** After the spawns of the world are placed. */
    public void start(World started, Conf conf) {
        if (conf == null || !conf.getBool(ENABLE, false)) {
            return;
        }
        world = started;
        dir = Path.of(conf.get(DIR, DEFAULT_DIR));
        engine = new LuavaEngine();
        log.info("Setting: {} is on. {}", ENABLE, reload());
    }

    /** {@code .reload scripts}. */
    public String handleCommand(World asked, Player p) {
        if (!asked.testers.mayTest(asked, p)) {
            return "You do not have access to that command.";
        }
        return world == null ? "Scripts are off (" + ENABLE + " in mangosd.conf)." : reload();
    }

    /** All or nothing: with a mistake in any file the scripts that ran before stay. */
    private String reload() {
        ScriptProgram next;
        Map<Object, ScriptSpec> found = new HashMap<>();
        List<ScriptFile> files;
        try {
            files = read();
            next = engine.load(files, new NpcApi(world));
        } catch (IOException | ScriptFault e) {
            log.error("scripts not loaded: {}", e.getMessage());
            return "Scripts not loaded, nothing changed. " + e.getMessage();
        }
        next.npcs().forEach(spec -> found.put(spec.key, spec));
        ScriptProgram old = program;
        program = next;
        specs = found;
        Map<ScriptSpec, Integer> placed = rebind();
        if (old != null) {
            old.close();
        }
        for (ScriptSpec spec : next.npcs()) {
            log.info("script {} {}: {} in the world{}", spec.file, spec.key, placed.getOrDefault(spec, 0),
                    spec.replaces ? ", REPLACES the standard behaviour" : "");
            if (!known(spec.key)) {
                log.warn("script {}: there is no NPC {}", spec.file, spec.key);
            }
        }
        return "Scripts loaded: " + files.size() + " files, " + specs.size() + " kinds of NPC, "
                + placed.values().stream().mapToInt(Integer::intValue).sum() + " in the world.";
    }

    private boolean known(Object key) {
        return key instanceof Long entry ? world.objectMgr.creature(entry.intValue()) != null
                : world.objectMgr.creatures.values().stream().anyMatch(t -> key.equals(t.scriptName()));
    }

    private List<ScriptFile> read() throws IOException {
        if (!Files.isDirectory(dir)) {
            throw new ScriptFault("There is no directory " + dir.toAbsolutePath().normalize());
        }
        List<ScriptFile> files = new ArrayList<>();
        try (Stream<Path> found = Files.walk(dir)) {
            for (Path p : found.filter(p -> p.toString().endsWith(engine.extension())).sorted().toList()) {
                files.add(new ScriptFile(dir.relativize(p).toString().replace('\\', '/'), Files.readString(p)));
            }
        }
        return files;
    }

    private Map<ScriptSpec, Integer> rebind() {
        Map<ScriptSpec, Integer> placed = new HashMap<>();
        for (GameMap map : world.maps()) {
            for (Creature c : List.copyOf(map.creatures.values())) {
                if (c.npcScript instanceof ScriptedNpc old && old.spec.replaces) {
                    restore(c);
                } else {
                    bind(c);
                }
                if (c.npcScript instanceof ScriptedNpc now) {
                    placed.merge(now.spec, 1, Integer::sum);
                }
            }
        }
        return placed;
    }

    /** For every creature that comes into the world or becomes another one, after it got its standard AI. */
    public void bind(Creature c) {
        unbind(c);
        ScriptSpec spec = specs.isEmpty() ? null : match(c);
        if (spec == null || spec.off()) {
            return;
        }
        c.npcScript = new ScriptedNpc(this, program, spec, c);
        if (spec.replaces) {
            c.script = null;
            c.eventAi = null;
            FactorySelector.selectAI(c, null);
        }
    }

    private ScriptSpec match(Creature c) {
        ScriptSpec byEntry = specs.get((long) c.entry);
        return byEntry != null || c.scriptName == null ? byEntry : specs.get(c.scriptName);
    }

    private void unbind(Creature c) {
        if (c.npcScript instanceof ScriptedNpc old) {
            old.stop(c.inCombat ? unit(world.mapOf(c), c.victim) : null);
        }
        c.npcScript = null;
    }

    /** The standard AI again, and then the script that now belongs to the creature, if any. */
    private void restore(Creature c) {
        unbind(c);
        c.script = null;
        c.eventAi = null;
        CreatureBrains.assign(c, world.objectMgr.eventAiStore, world.scripts);
    }

    /** The script of {@code c} made too many mistakes. */
    void release(Creature c, EventAi.SpellCast cast) {
        boolean replaced = c.npcScript instanceof ScriptedNpc npc && npc.spec.replaces;
        unbind(c);
        if (!replaced) {
            return;
        }
        restore(c);
        if (c.inCombat) {
            NpcEvents.aggro(c, unit(casts(c).map(), c.victim), cast);
            if (c.script != null) {
                c.script.aggro();
            }
        }
    }

    /**
     * Runs {@code body} for {@code npc}, now or right after the script that is running.
     *
     * @return what it returned; null when it failed or has to wait
     */
    Object call(ScriptedNpc npc, Supplier<Object> body) {
        if (running) {
            waiting.add(() -> guarded(npc, body));
            return null;
        }
        running = true;
        try {
            Object result = guarded(npc, body);
            for (int i = 0; !waiting.isEmpty(); i++) {
                if (i == MAX_CHAIN) {
                    fault(npc.spec, new ScriptFault("its events keep causing each other"));
                    break;
                }
                waiting.poll().run();
            }
            return result;
        } finally {
            waiting.clear();
            running = false;
        }
    }

    /** Nothing that a script does may end the world thread, so not even an Error passes. */
    private Object guarded(ScriptedNpc npc, Supplier<Object> body) {
        if (npc.spec.off()) {
            return null;
        }
        try {
            return body.get();
        } catch (Throwable t) {
            fault(npc.spec, t);
            return null;
        }
    }

    private static void fault(ScriptSpec spec, Throwable t) {
        int count = spec.fault();
        if (t instanceof ScriptFault) {
            log.error("script {} {}: {} (error {} of {})", spec.file, spec.key, t.getMessage(), count,
                    ScriptSpec.MAX_FAULTS);
        } else {
            log.error("script {} {}: error {} of {}", spec.file, spec.key, count, ScriptSpec.MAX_FAULTS, t);
        }
        if (count == ScriptSpec.MAX_FAULTS) {
            log.error("script {} {} is off until .reload scripts; its NPCs behave as without it", spec.file, spec.key);
        }
    }

    CreatureCasts casts(Creature c) {
        return new CreatureCasts(world, world.mapOf(c));
    }

    Unit unit(GameMap map, long guid) {
        return world.unitByGuid(map, guid);
    }
}
