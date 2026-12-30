package org.tbc.world.scripting;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.tbc.common.Conf;
import org.tbc.world.ai.EventAi;
import org.tbc.world.ai.FactorySelector;
import org.tbc.world.ai.NpcEvents;
import org.tbc.world.content.CreatureBrains;
import org.tbc.world.content.OwnQuests;
import org.tbc.world.content.QuestOverlayYaml;
import org.tbc.world.entity.Creature;
import org.tbc.world.entity.Player;
import org.tbc.world.entity.Unit;
import org.tbc.world.map.GameMap;
import org.tbc.world.net.wow8606.UpdateFields;
import org.tbc.world.scripting.lua.LuavaEngine;
import org.tbc.world.world.Broadcaster;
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
import java.util.Set;
import java.util.function.Supplier;

/**
 * NPC scripts from files, without a build (docs/features/lua-scripts.md): those of the bosses always, and those of the
 * owner of the server only with {@code Scripts.Enable = 1}. Everything runs on the world thread.
 *
 * <p>Changes when: scripts are found, loaded, replaced or stopped in another way. What a script can do is in
 * {@link NpcApi}.
 * <p>Works with: {@code ScriptRegistry} (asks whether an NPC has a script), {@link ScriptSet} (the scripts of one
 * directory), {@link ScriptEngine} (the language), {@link ScriptedNpc} (each creature with a script),
 * {@link OwnQuests} (quests of the owner).
 */
public final class ScriptHost {
    public static final String ENABLE = "Scripts.Enable";
    public static final String DIR = "Scripts.Dir";
    public static final String BOSS_DIR = "Scripts.BossDir";
    private static final String DEFAULT_DIR = "content/scripts";
    private static final String DEFAULT_BOSS_DIR = "content/bosses";
    /** Events that a script causes itself wait for the one that runs; more than this many in a row is a circle. */
    private static final int MAX_CHAIN = 32;
    private static final Logger log = LoggerFactory.getLogger(ScriptHost.class);

    private World world;
    private ScriptSet bosses;
    /** Null while they are off. */
    private ScriptSet own;
    private Path ownDir;
    private OwnQuests quests;
    private int questCount;
    private final Queue<Runnable> waiting = new ArrayDeque<>();
    private boolean running;

    /** After the spawns of the world are placed. */
    public void start(World started, Conf conf) {
        if (conf == null) {
            return;
        }
        world = started;
        ScriptEngine engine = new LuavaEngine();
        NpcApi api = new NpcApi(world);
        bosses = new ScriptSet(Path.of(conf.get(BOSS_DIR, DEFAULT_BOSS_DIR)), engine, api);
        if (conf.getBool(ENABLE, false)) {
            ownDir = Path.of(conf.get(DIR, DEFAULT_DIR));
            own = new ScriptSet(ownDir, engine, api);
            quests = new OwnQuests(world.objectMgr);
        }
        log.info("Setting: {} is {}. {}", ENABLE, own == null ? "off" : "on", reload());
    }

    /** {@code .reload scripts}. */
    public String handleCommand(World asked, Player p) {
        if (!asked.testers.mayTest(asked, p)) {
            return "You do not have access to that command.";
        }
        return world == null ? "Scripts are off." : reload();
    }

    private String reload() {
        List<ScriptProgram> old = new ArrayList<>();
        String ownProblem = own == null ? null : loadOwn(old);
        String bossProblem = load(bosses, old);
        Map<ScriptSpec, Integer> placed = rebind();
        old.forEach(ScriptProgram::close);
        report(bosses, bossProblem, placed);
        String said = own == null ? "Scripts are off (" + ENABLE + " in mangosd.conf)."
                : ownProblem == null ? "Scripts loaded: " + own.summary(placed) + " Own quests: " + questCount + "."
                : "Scripts not loaded, nothing changed. " + ownProblem;
        if (own != null) {
            report(own, ownProblem, placed);
        }
        return said + (bossProblem == null ? " Bosses loaded: " + bosses.summary(placed)
                : " Bosses not loaded, nothing changed. " + bossProblem);
    }

    /** Scripts and quests, both or neither. @return what is wrong, or null */
    private String loadOwn(List<ScriptProgram> old) {
        List<QuestOverlayYaml.Overlay> found;
        try {
            found = Files.isDirectory(ownDir) ? OwnQuestFiles.read(ownDir, quests) : List.of();
        } catch (IOException | ScriptFault e) {
            log.error("scripts not loaded: {}", e.getMessage());
            return e.getMessage();
        }
        String problem = load(own, old);
        if (problem == null) {
            questCount = found.size();
            showGivers(quests.replaceWith(found));
        }
        return problem;
    }

    /** The marks above the heads of NPCs that give or take quests, for who is in the world. */
    private void showGivers(Set<Integer> changed) {
        for (GameMap map : world.maps.all()) {
            for (Creature c : map.creatures.values()) {
                if (changed.contains(c.entry)) {
                    c.npcFlags = world.objectMgr.creature(c.entry).npcFlags();
                    c.setInt(UpdateFields.UNIT_NPC_FLAGS, c.npcFlags);
                    casts(c).show(c, UpdateFields.UNIT_NPC_FLAGS);
                }
            }
            for (Player p : map.players()) {
                world.content.questGiverStatusMultiple(p, map, Broadcaster.sink(p));
            }
        }
    }

    /** @return what is wrong, or null */
    private static String load(ScriptSet set, List<ScriptProgram> old) {
        try {
            ScriptProgram before = set.load();
            if (before != null) {
                old.add(before);
            }
            return null;
        } catch (IOException | ScriptFault e) {
            log.error("scripts not loaded: {}", e.getMessage());
            return e.getMessage();
        }
    }

    private void report(ScriptSet set, String problem, Map<ScriptSpec, Integer> placed) {
        if (problem != null) {
            return;
        }
        for (ScriptSpec spec : set.npcs()) {
            log.info("script {} {}: {} in the world{}", spec.file, spec.key, placed.getOrDefault(spec, 0),
                    spec.replaces ? ", REPLACES the standard behaviour" : "");
            if (!known(spec.key)) {
                log.warn("script {}: there is no NPC {}", spec.file, spec.key);
            }
        }
    }

    private boolean known(Object key) {
        return key instanceof Long entry ? world.objectMgr.creature(entry.intValue()) != null
                : world.objectMgr.creatures.values().stream().anyMatch(t -> key.equals(t.scriptName()));
    }

    private Map<ScriptSpec, Integer> rebind() {
        Map<ScriptSpec, Integer> placed = new HashMap<>();
        for (GameMap map : world.maps.all()) {
            for (Creature c : List.copyOf(map.creatures.values())) {
                ScriptedNpc old = c.npcScript instanceof ScriptedNpc scripted ? scripted : null;
                if (old != null && old.spec == match(c)) {
                    // Its own directory did not load, so its script goes on where it was.
                    placed.merge(old.spec, 1, Integer::sum);
                    continue;
                }
                if (old != null && old.spec.replaces) {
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

    /** A script of the owner goes before that of a boss, so a boss can be changed without touching its file. */
    private ScriptSpec match(Creature c) {
        ScriptSpec spec = own == null ? null : own.match(c);
        return spec != null || bosses == null ? spec : bosses.match(c);
    }

    /** Whether a file has a script for this ScriptName. */
    public boolean scripted(String scriptName) {
        return own != null && own.has(scriptName) || bosses != null && bosses.has(scriptName);
    }

    /** For every creature that comes into the world or becomes another one, after it got its standard AI. */
    public void bind(Creature c) {
        unbind(c);
        ScriptSpec spec = match(c);
        if (spec == null) {
            return;
        }
        c.npcScript = new ScriptedNpc(this, (own != null && own.owns(spec) ? own : bosses).program(), spec, c);
        if (spec.replaces) {
            c.script = null;
            c.eventAi = null;
            FactorySelector.selectAI(c, null);
        }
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
        if (!(c.npcScript instanceof ScriptedNpc npc) || !npc.spec.replaces) {
            bind(c);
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
        return world.maps.unitByGuid(map, guid);
    }
}
