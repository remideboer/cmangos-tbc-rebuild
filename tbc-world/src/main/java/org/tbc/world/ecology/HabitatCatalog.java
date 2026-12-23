package org.tbc.world.ecology;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.yaml.snakeyaml.Yaml;

import java.io.IOException;
import java.io.InputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

/** Reads {@code content/worldsim/*.yaml}, one habitat per file. A file with a mistake is left out with a warning. */
public final class HabitatCatalog {
    private static final Logger log = LoggerFactory.getLogger(HabitatCatalog.class);

    private HabitatCatalog() {}

    public static List<HabitatSpec> read(Path dir) {
        List<HabitatSpec> out = new ArrayList<>();
        if (!Files.isDirectory(dir)) {
            log.warn("worldsim: no directory {}", dir);
            return out;
        }
        Set<String> ids = new HashSet<>();
        Set<Integer> spawns = new HashSet<>();
        try (var files = Files.list(dir)) {
            for (Path file : files.filter(p -> p.toString().endsWith(".yaml")).sorted().toList()) {
                try (InputStream in = Files.newInputStream(file)) {
                    HabitatSpec spec = parse(new Yaml().load(in));
                    if (ids.contains(spec.id()) || spec.spawns().stream().anyMatch(spawns::contains)) {
                        throw new IllegalArgumentException(spec.id() + ": id or spawn is already in another habitat");
                    }
                    ids.add(spec.id());
                    spawns.addAll(spec.spawns());
                    out.add(spec);
                } catch (IOException | RuntimeException e) {
                    log.warn("worldsim {}: {}", file.getFileName(), e.getMessage());
                }
            }
        } catch (IOException e) {
            log.warn("worldsim {}: {}", dir, e.getMessage());
        }
        return out;
    }

    private static HabitatSpec parse(Object doc) {
        if (!(doc instanceof Map<?, ?> m)) {
            throw new IllegalArgumentException("expected a mapping");
        }
        List<Integer> spawns = m.get("spawns") instanceof List<?> l
                ? l.stream().map(v -> ((Number) v).intValue()).toList() : List.of();
        return new HabitatSpec((String) m.get("id"), (String) m.get("name"), number(m, "map").intValue(),
                number(m, "npc").intValue(), Math.round(number(m, "recoveryMinutes").doubleValue() * 60_000),
                optional(m, "roamYards"), optional(m, "spacingYards"), spawns);
    }

    private static float optional(Map<?, ?> m, String key) {
        return m.containsKey(key) ? number(m, key).floatValue() : 0f;
    }

    private static Number number(Map<?, ?> m, String key) {
        if (m.get(key) instanceof Number n) {
            return n;
        }
        throw new IllegalArgumentException(key + " is not a number");
    }
}
