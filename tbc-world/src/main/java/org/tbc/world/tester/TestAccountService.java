package org.tbc.world.tester;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.tbc.world.entity.Player;
import org.tbc.world.gm.GmCommands;
import org.tbc.world.persist.TestAccountPersist;
import org.tbc.world.world.World;

import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.stream.Stream;

/**
 * The local test account: a fixed login with one ready-made character per open client test.
 * A refresh runs inside the world process, because the world caches characters and hands out guids itself.
 * It only touches characters of this account whose name is in the roster (docs/test-account.md).
 */
public final class TestAccountService {
    public static final String USERNAME = "TESTER";
    public static final String PASSWORD = "1234";
    public static final String ENABLE = "TestAccount.Enable";
    public static final String ROSTER_DIR = "TestAccount.RosterDir";
    private static final String DEFAULT_ROSTER_DIR = "content/testers";
    private static final Logger log = LoggerFactory.getLogger(TestAccountService.class);

    private volatile boolean pending;

    /** World start: off unless mangosd.conf turns it on. */
    public void refreshAtStart(World world) {
        if (enabled(world)) {
            refresh(world);
        }
    }

    /** {@code .tester refresh}: now, or at the character screen while a test character is in the world. */
    public String handleCommand(World world, Player p) {
        if (!enabled(world)) {
            return "The test account is off (" + ENABLE + " in mangosd.conf).";
        }
        World.Account account = world.lookupAccount(USERNAME);
        boolean own = account != null && account.id() == p.accountId;
        if (!own && p.gmLevel < GmCommands.SEC_ADMINISTRATOR) {
            return "You do not have access to that command.";
        }
        if (account != null && inWorld(world, account.id())) {
            pending = true;
            return "Log out to the character screen: the test characters are reset there.";
        }
        return refresh(world);
    }

    /** Before the character list is sent. */
    public void refreshIfPending(World world, int accountId) {
        if (!pending) {
            return;
        }
        World.Account account = world.lookupAccount(USERNAME);
        if (account != null && account.id() == accountId && !inWorld(world, accountId)) {
            refresh(world);
        }
    }

    /** @return one line for chat; the details are in world.log */
    String refresh(World world) {
        pending = false;
        TestAccountPersist.ensureAccount(world.login, USERNAME, PASSWORD);
        World.Account account = world.lookupAccount(USERNAME);
        if (account == null) {
            log.warn("test account {} is not available", USERNAME);
            return "The test account is not available, see world.log.";
        }
        TestRoster roster = TestRoster.read(Path.of(world.conf.get(ROSTER_DIR, DEFAULT_ROSTER_DIR)));
        List<String> problems = new ArrayList<>();
        removeOld(world, account.id(), roster, problems);
        int ready = 0;
        for (TestCharacter spec : roster.characters()) {
            List<Integer> questSpells = roster.classSpells().getOrDefault(spec.clazz(), List.of());
            if (create(world, account.id(), spec, questSpells, problems)) {
                ready++;
            }
        }
        world.characters.flushSaves();
        problems.forEach(problem -> log.warn("test account: {}", problem));
        log.info("test account {}: {} of {} characters ready", USERNAME, ready, roster.characters().size());
        return ready + " of " + roster.characters().size() + " test characters are ready"
                + (problems.isEmpty() ? "." : ", " + problems.size() + " problems in world.log.");
    }

    private static void removeOld(World world, int accountId, TestRoster roster, List<String> problems) {
        List<String> names = Stream.concat(roster.characters().stream().map(TestCharacter::name),
                roster.retired().stream()).toList();
        for (Player old : List.copyOf(world.characters.enumAccount(accountId, world.objectMgr))) {
            if (!names.contains(old.name)) {
                continue;
            }
            if (world.characters.delete(accountId, old.guid)) {
                TestAccountPersist.purgeCharacter(world.charsDb, old.guid);
            } else {
                problems.add(old.name + ": guild leader, not reset");
            }
        }
    }

    private static boolean create(World world, int accountId, TestCharacter spec, List<Integer> questSpells,
                                  List<String> problems) {
        Player p = world.characters.create(accountId, spec.name(), spec.race(), spec.clazz(), spec.gender(),
                1, 1, 1, 1, 0, world.objectMgr);
        if (p == null) {
            problems.add(spec.name() + ": the name is already in use");
            return false;
        }
        try {
            new TestCharacterBuilder(world, spec, questSpells, p, problems).build();
        } catch (RuntimeException e) {
            // A bad roster entry must not stop the world from starting.
            log.warn("test character {}", spec.name(), e);
            problems.add(spec.name() + ": " + e);
            return false;
        }
        world.characters.save(p);
        return true;
    }

    private static boolean inWorld(World world, int accountId) {
        return world.playersOnline().stream().anyMatch(p -> p.accountId == accountId);
    }

    private static boolean enabled(World world) {
        return world.conf != null && world.conf.getBool(ENABLE, false);
    }
}
