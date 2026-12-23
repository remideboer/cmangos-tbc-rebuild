package org.tbc.world.routine;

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

/** Reads {@code content/worldsim/posts/*.yaml}, one post per file. A file with a mistake is left out with a warning. */
public final class GuardPostCatalog {
    private static final Logger log = LoggerFactory.getLogger(GuardPostCatalog.class);

    private GuardPostCatalog() {}

    public static List<GuardPostSpec> read(Path dir) {
        List<GuardPostSpec> out = new ArrayList<>();
        if (!Files.isDirectory(dir)) {
            return out;
        }
        Set<Integer> guards = new HashSet<>();
        try (var files = Files.list(dir)) {
            for (Path file : files.filter(p -> p.toString().endsWith(".yaml")).sorted().toList()) {
                try (InputStream in = Files.newInputStream(file)) {
                    GuardPostSpec spec = parse(new Yaml().load(in));
                    if (spec.guards().stream().anyMatch(guards::contains)) {
                        throw new IllegalArgumentException(spec.id() + ": a guard already has another post");
                    }
                    guards.addAll(spec.guards());
                    out.add(spec);
                } catch (IOException | RuntimeException e) {
                    log.warn("worldsim post {}: {}", file.getFileName(), e.getMessage());
                }
            }
        } catch (IOException e) {
            log.warn("worldsim posts {}: {}", dir, e.getMessage());
        }
        return out;
    }

    private static GuardPostSpec parse(Object doc) {
        if (!(doc instanceof Map<?, ?> m)) {
            throw new IllegalArgumentException("expected a mapping");
        }
        List<Integer> guards = m.get("guards") instanceof List<?> l
                ? l.stream().map(v -> ((Number) v).intValue()).toList() : List.of();
        return new GuardPostSpec((String) m.get("id"), (String) m.get("name"), number(m, "map").intValue(),
                number(m, "npc").intValue(), Math.round(number(m, "shiftMinutes").doubleValue() * 60_000), guards,
                place(m.get("post")), place(m.get("rest")));
    }

    private static GuardPostSpec.Place place(Object raw) {
        return raw instanceof Map<?, ?> m ? new GuardPostSpec.Place(number(m, "x").floatValue(),
                number(m, "y").floatValue(), number(m, "z").floatValue(), number(m, "o").floatValue()) : null;
    }

    private static Number number(Map<?, ?> m, String key) {
        if (m.get(key) instanceof Number n) {
            return n;
        }
        throw new IllegalArgumentException(key + " is not a number");
    }
}
