package org.tbc.world.scripting;

import org.tbc.world.entity.Creature;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.stream.Stream;

/** The scripts of one directory. They load together or not at all, whatever another directory does. */
final class ScriptSet {
    private final Path dir;
    private final ScriptEngine engine;
    private final NpcApi api;
    /** Null before the first time without mistakes. */
    private ScriptProgram program;
    private Map<Object, ScriptSpec> specs = Map.of();
    private int files;

    ScriptSet(Path dir, ScriptEngine engine, NpcApi api) {
        this.dir = dir;
        this.engine = engine;
        this.api = api;
    }

    /**
     * @return the program before this one, for the caller to close once no NPC uses it; null at the first
     * @throws ScriptFault for a mistake in a file; then the old scripts stay
     */
    ScriptProgram load() throws IOException {
        List<ScriptFile> found = read();
        ScriptProgram next = engine.load(found, api);
        ScriptProgram old = program;
        program = next;
        files = found.size();
        specs = new HashMap<>();
        next.npcs().forEach(spec -> specs.put(spec.key, spec));
        return old;
    }

    private List<ScriptFile> read() throws IOException {
        if (!Files.isDirectory(dir)) {
            throw new ScriptFault("There is no directory " + dir.toAbsolutePath().normalize());
        }
        List<ScriptFile> out = new ArrayList<>();
        try (Stream<Path> all = Files.walk(dir)) {
            for (Path p : all.filter(p -> p.toString().endsWith(engine.extension())).sorted().toList()) {
                out.add(new ScriptFile(dir.relativize(p).toString().replace('\\', '/'), Files.readString(p)));
            }
        }
        return out;
    }

    /** @return the script for {@code c}, by entry before ScriptName; null without one or when it is off */
    ScriptSpec match(Creature c) {
        ScriptSpec byEntry = specs.get((long) c.entry);
        ScriptSpec spec = byEntry != null || c.scriptName == null ? byEntry : specs.get(c.scriptName);
        return spec == null || spec.off() ? null : spec;
    }

    boolean has(String scriptName) {
        return specs.containsKey(scriptName);
    }

    boolean owns(ScriptSpec spec) {
        return specs.get(spec.key) == spec;
    }

    ScriptProgram program() {
        return program;
    }

    List<ScriptSpec> npcs() {
        return program == null ? List.of() : program.npcs();
    }

    String summary(Map<ScriptSpec, Integer> placed) {
        return files + " files, " + specs.size() + " kinds of NPC, "
                + npcs().stream().mapToInt(spec -> placed.getOrDefault(spec, 0)).sum() + " in the world.";
    }
}
