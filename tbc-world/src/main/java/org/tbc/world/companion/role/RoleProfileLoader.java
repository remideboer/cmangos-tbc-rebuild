package org.tbc.world.companion.role;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.yaml.snakeyaml.Yaml;

import java.io.InputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Loads {@link RoleProfile} YAML from {@code content/companions/roles/}; falls back to defaults.
 *
 * <p>Changes when: the file of a role gets another field, or comes from another place.
 * <p>Works with: {@link CompanionActionSelector} (asks for a profile), {@link RoleProfile} (what it fills),
 * {@link AbilityTag} (order of preference in the file).
 */
public final class RoleProfileLoader {
    private static final Logger log = LoggerFactory.getLogger(RoleProfileLoader.class);
    private static final Map<CompanionRole, RoleProfile> CACHE = new ConcurrentHashMap<>();

    private RoleProfileLoader() {}

    public static RoleProfile profile(CompanionRole role) {
        CompanionRole r = role == null ? CompanionRole.DPS : role;
        return CACHE.computeIfAbsent(r, RoleProfileLoader::loadOrDefault);
    }

    /** Clear cache (tests / reload). */
    public static void reset() {
        CACHE.clear();
    }

    /** Load all YAML under dir into cache (missing files keep defaults). */
    public static void loadDirectory(Path dir) {
        reset();
        for (CompanionRole role : CompanionRole.values()) {
            CACHE.put(role, RoleProfile.defaults(role));
        }
        if (dir == null || !Files.isDirectory(dir)) {
            return;
        }
        try (var stream = Files.list(dir)) {
            stream.filter(p -> {
                String n = p.getFileName().toString().toLowerCase();
                return n.endsWith(".yaml") || n.endsWith(".yml");
            }).forEach(RoleProfileLoader::loadFile);
        } catch (Exception e) {
            log.debug("role profile dir {}: {}", dir, e.getMessage());
        }
    }

    private static RoleProfile loadOrDefault(CompanionRole role) {
        Path cwd = Path.of("content", "companions", "roles", role.name().toLowerCase() + ".yaml");
        if (Files.isRegularFile(cwd)) {
            RoleProfile p = readFile(cwd, role);
            if (p != null) {
                return p;
            }
        }
        return RoleProfile.defaults(role);
    }

    private static void loadFile(Path file) {
        try {
            RoleProfile p = readFile(file, null);
            if (p != null) {
                CACHE.put(p.role(), p);
            }
        } catch (Exception e) {
            log.debug("role profile {}: {}", file, e.getMessage());
        }
    }

    @SuppressWarnings("unchecked")
    static RoleProfile readFile(Path file, CompanionRole fallbackRole) {
        try (InputStream in = Files.newInputStream(file)) {
            Object doc = new Yaml().load(in);
            if (!(doc instanceof Map<?, ?> map)) {
                return null;
            }
            CompanionRole role = CompanionRole.parse(str(map.get("role")));
            if (fallbackRole != null && role != fallbackRole
                    && (map.get("role") == null || str(map.get("role")).isBlank())) {
                role = fallbackRole;
            }
            RoleProfile base = RoleProfile.defaults(role);
            float combat = floatOr(map.get("combatMinMissingPct"), base.combatMinMissingPct());
            float eff = floatOr(map.get("healEfficiencyMin"), base.healEfficiencyMin());
            float crit = floatOr(map.get("selfCriticalPct"), base.selfCriticalPct());
            boolean idle = map.get("dpsWhenIdle") instanceof Boolean b ? b : base.dpsWhenIdle();
            List<AbilityTag> dmg = tags(map.get("damagePriority"), base.damagePriority());
            List<AbilityTag> heal = tags(map.get("healPriority"), base.healPriority());
            float emergency = floatOr(map.get("emergencyHealPct"), base.emergencyHealPct());
            return new RoleProfile(role, combat, eff, crit, idle, dmg, heal, emergency);
        } catch (Exception e) {
            log.debug("read {}: {}", file, e.getMessage());
            return null;
        }
    }

    private static List<AbilityTag> tags(Object raw, List<AbilityTag> fallback) {
        if (!(raw instanceof List<?> list) || list.isEmpty()) {
            return fallback;
        }
        List<AbilityTag> out = new ArrayList<>();
        for (Object o : list) {
            if (o == null) {
                continue;
            }
            try {
                out.add(AbilityTag.valueOf(o.toString().trim().toUpperCase()));
            } catch (IllegalArgumentException ignored) {
            }
        }
        return out.isEmpty() ? fallback : out;
    }

    private static String str(Object o) {
        return o == null ? "" : o.toString();
    }

    private static float floatOr(Object o, float def) {
        if (o instanceof Number n) {
            return n.floatValue();
        }
        if (o != null) {
            try {
                return Float.parseFloat(o.toString());
            } catch (NumberFormatException ignored) {
            }
        }
        return def;
    }
}
