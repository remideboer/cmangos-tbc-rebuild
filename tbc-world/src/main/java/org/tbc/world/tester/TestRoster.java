package org.tbc.world.tester;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.tbc.common.Codes;
import org.tbc.world.classless.ClasslessConfig;
import org.tbc.world.entity.Experience;
import org.tbc.world.entity.PlayerNames;
import org.yaml.snakeyaml.Yaml;

import java.io.IOException;
import java.io.InputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.stream.Stream;

/**
 * The characters of the test accounts: every {@code *.yaml} under {@code content/testers}, in file order.
 * {@code account} puts the characters of a file on another login, because one character screen shows ten.
 * {@code retired} lists former names, so a renamed test character does not stay behind.
 * {@code classSpells} holds, per class id, the spells a player gets from a quest instead of a trainer.
 *
 * <p>Changes when: the files can describe something new about a test character.
 * <p>Works with: {@link TestAccountService} (reads it), {@link TestCharacter} (what comes out), {@link PlayerNames}
 * (whether a name is allowed).
 */
public record TestRoster(List<TestCharacter> characters, List<String> retired,
                         Map<Integer, List<Integer>> classSpells) {
    /** The 8606 character screen shows ten characters. */
    public static final int MAX_CHARACTERS = 10;
    /** A refresh resets the password of the login, so a typing error must not name an ordinary account. */
    private static final String LOGIN = TestAccountService.USERNAME + "([2-9]|[1-9][0-9])?";
    private static final Logger log = LoggerFactory.getLogger(TestRoster.class);

    private static final Map<String, Integer> RACES = Map.of("human", 1, "orc", 2, "dwarf", 3, "nightelf", 4,
            "undead", 5, "tauren", 6, "gnome", 7, "troll", 8, "bloodelf", 10, "draenei", 11);
    private static final Map<String, Integer> CLASSES = Map.of("warrior", 1, "paladin", 2, "hunter", 3, "rogue", 4,
            "priest", 5, "shaman", 7, "mage", 8, "warlock", 9, "druid", 11,
            "hero", ClasslessConfig.CLASS_CLASSLESS);

    /** A character with a mistake is left out with a warning; the others stay usable. */
    public static TestRoster read(Path dir) {
        Map<String, TestCharacter> characters = new LinkedHashMap<>();
        List<String> retired = new ArrayList<>();
        Map<Integer, List<Integer>> classSpells = new HashMap<>();
        if (!Files.isDirectory(dir)) {
            return new TestRoster(List.of(), List.of(), Map.of());
        }
        try (var stream = Files.list(dir)) {
            for (Path file : stream.filter(p -> p.toString().endsWith(".yaml")).sorted().toList()) {
                readFile(file, characters, retired, classSpells);
            }
        } catch (IOException e) {
            log.warn("test roster {}: {}", dir, e.getMessage());
        }
        return new TestRoster(List.copyOf(characters.values()), List.copyOf(retired), Map.copyOf(classSpells));
    }

    private static void readFile(Path file, Map<String, TestCharacter> characters, List<String> retired,
                                 Map<Integer, List<Integer>> classSpells) {
        try (InputStream in = Files.newInputStream(file)) {
            Object doc = new Yaml().load(in);
            if (!(doc instanceof Map<?, ?> map)) {
                throw new IllegalArgumentException("expected a mapping");
            }
            String login = login(map.get("account"));
            for (Object name : list(map.get("retired"))) {
                retired.add(PlayerNames.normalize(String.valueOf(name)));
            }
            if (map.get("classSpells") instanceof Map<?, ?> byClass) {
                byClass.forEach((clazz, spells) -> classSpells.put(CLASSES.get(String.valueOf(clazz)), ints(spells)));
            }
            for (Object row : list(map.get("characters"))) {
                try {
                    add(characters, character(login, (Map<?, ?>) row));
                } catch (RuntimeException e) {
                    log.warn("test roster {}: {}", file.getFileName(), e.getMessage());
                }
            }
        } catch (Exception e) {
            log.warn("test roster {}: {}", file, e.getMessage());
        }
    }

    /** The logins in use. {@code TESTER} is always there, so a character that moved away is removed from it. */
    public List<String> logins() {
        return Stream.concat(Stream.of(TestAccountService.USERNAME), characters.stream().map(TestCharacter::login))
                .distinct().toList();
    }

    private static String login(Object raw) {
        String login = raw == null ? TestAccountService.USERNAME : String.valueOf(raw).toUpperCase(Locale.ROOT);
        if (!isTestLogin(login)) {
            throw new IllegalArgumentException("account '" + raw + "' is not tester or tester2 to tester99");
        }
        return login;
    }

    private static boolean isTestLogin(String login) {
        return login.matches(LOGIN);
    }

    private static void add(Map<String, TestCharacter> characters, TestCharacter c) {
        if (characters.containsKey(c.name())) {
            throw new IllegalArgumentException(c.name() + " is listed twice");
        }
        long onLogin = characters.values().stream().filter(o -> o.login().equals(c.login())).count();
        if (onLogin >= MAX_CHARACTERS) {
            throw new IllegalArgumentException(c.name() + " does not fit on " + c.login()
                    + ", the client shows " + MAX_CHARACTERS);
        }
        characters.put(c.name(), c);
    }

    static TestCharacter character(String login, Map<?, ?> m) {
        String name = name(String.valueOf(m.get("name")));
        int race = id(RACES, m, "race", name);
        int clazz = id(CLASSES, m, "class", name);
        int level = number(m.get("level"), Experience.MAX_LEVEL).intValue();
        if (level < 1 || level > Experience.MAX_LEVEL) {
            throw new IllegalArgumentException(name + ": level " + level);
        }
        Map<?, ?> near = m.get("near") instanceof Map<?, ?> n ? n : Map.of();
        TestCharacter.Place place = m.get("at") instanceof Map<?, ?> at
                ? new TestCharacter.Place(number(at.get("map"), 0).intValue(), number(at.get("x"), 0).floatValue(),
                        number(at.get("y"), 0).floatValue(), number(at.get("z"), 0).floatValue(),
                        number(at.get("o"), 0).floatValue())
                : null;
        List<TestCharacter.Stack> items = new ArrayList<>();
        for (Object row : list(m.get("items"))) {
            items.add(row instanceof Map<?, ?> stack
                    ? new TestCharacter.Stack(number(stack.get("id"), 0).intValue(), number(stack.get("count"), 1).intValue(),
                            number(stack.get("durability"), TestCharacter.Stack.WHOLE).intValue(),
                            number(stack.get("property"), 0).intValue(), Boolean.TRUE.equals(stack.get("carried")))
                    : new TestCharacter.Stack(((Number) row).intValue(), 1, TestCharacter.Stack.WHOLE, 0, false));
        }
        return new TestCharacter(login, name, String.valueOf(m.get("tests")), race, clazz,
                "female".equals(m.get("gender")) ? 1 : 0, level,
                number(near.get("npc"), 0).intValue(), number(near.get("distance"), 3).floatValue(), place,
                number(m.get("zone"), 0).intValue(),
                ints(m.get("spells")), ints(m.get("bar")), List.copyOf(items),
                number(m.get("ammo"), 0).intValue(), number(m.get("money"), 0).intValue(),
                number(m.get("xp"), 0).intValue(),
                ints(m.get("questsActive")), ints(m.get("questsComplete")), ints(m.get("questsRewarded")), skills(m.get("skills")),
                Boolean.TRUE.equals(m.get("untrained")), Boolean.TRUE.equals(m.get("untaught")));
    }

    /** Letters only and no letter three times in a row: other names cannot be typed in the client. */
    private static String name(String raw) {
        String name = PlayerNames.normalize(raw);
        if (name == null || PlayerNames.check(name) != Codes.CHAR_NAME_SUCCESS || !name.matches("[A-Za-z]+")
                || name.toLowerCase(Locale.ROOT).matches(".*(.)\\1\\1.*")) {
            throw new IllegalArgumentException("'" + raw + "' is not a valid character name");
        }
        return name;
    }

    private static int id(Map<String, Integer> ids, Map<?, ?> m, String key, String name) {
        Integer id = ids.get(String.valueOf(m.get(key)));
        if (id == null) {
            throw new IllegalArgumentException(name + ": unknown " + key + " " + m.get(key));
        }
        return id;
    }

    private static Number number(Object raw, Number missing) {
        return raw == null ? missing : (Number) raw;
    }

    private static List<?> list(Object raw) {
        return raw instanceof List<?> l ? l : List.of();
    }

    private static Map<Integer, Integer> skills(Object raw) {
        Map<Integer, Integer> values = new HashMap<>();
        if (raw instanceof Map<?, ?> m) {
            m.forEach((skill, value) -> values.put(((Number) skill).intValue(), ((Number) value).intValue()));
        }
        return values;
    }

    private static List<Integer> ints(Object raw) {
        return list(raw).stream().map(v -> ((Number) v).intValue()).toList();
    }
}
