package org.tbc.world.tester;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.tbc.world.entity.Player;
import org.tbc.world.gm.GmCommands;
import org.tbc.world.persist.CharacterStore.Deletion;
import org.tbc.world.persist.TestAccountPersist;
import org.tbc.world.world.Account;
import org.tbc.world.world.World;

import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import java.util.stream.Stream;

/**
 * The local test accounts: {@code tester}, and {@code tester2} and up when the roster asks for them, with one
 * ready-made character per open client test. A refresh runs inside the world process, because the world caches
 * characters and hands out guids itself. It only touches characters of these accounts whose name is in the roster
 * (docs/test-account.md).
 *
 * <p>Changes when: it changes when test characters are made again, or which accounts take part. What a character looks
 * like is in {@link TestCharacterBuilder}.
 * <p>Works with: {@link TestRoster} (who has to be there), {@link TestCharacterBuilder} (dresses and trains them),
 * {@link TestAccountPersist} (accounts, and rows of old ones), {@link World} (runs it at the start and on
 * {@code .tester}).
 */
public final class TestAccountService {
    public static final String USERNAME = "TESTER";
    public static final String PASSWORD = "1234";
    public static final String ENABLE = "TestAccount.Enable";
    public static final String ROSTER_DIR = "TestAccount.RosterDir";
    private static final String DEFAULT_ROSTER_DIR = "content/testers";
    private static final Logger log = LoggerFactory.getLogger(TestAccountService.class);

    private static final String OFF = "The test account is off (" + ENABLE + " in mangosd.conf).";
    private static final String NO_ACCESS = "You do not have access to that command.";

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
            return OFF;
        }
        List<Account> accounts = accounts(world, roster(world));
        if (!mayTest(p, accounts)) {
            return NO_ACCESS;
        }
        if (inWorld(world, accounts)) {
            pending = true;
            return "Log out to the character screen: the test characters are reset there.";
        }
        return refresh(world);
    }

    /** {@code .tester talk}: only for the test accounts, so not for an administrator either. */
    public String talk(World world, Player p) {
        if (!enabled(world)) {
            return OFF;
        }
        return owns(p, accounts(world, roster(world))) ? TesterTalk.click(world, p) : NO_ACCESS;
    }

    /** Commands that shorten a client test: administrators, and the test accounts while they are on. */
    public boolean mayTest(World world, Player p) {
        return mayTest(p, enabled(world) ? accounts(world, roster(world)) : List.of());
    }

    private static boolean mayTest(Player p, List<Account> accounts) {
        return p.gmLevel >= GmCommands.SEC_ADMINISTRATOR || owns(p, accounts);
    }

    private static boolean owns(Player p, List<Account> accounts) {
        return accounts.stream().anyMatch(account -> account.id() == p.accountId);
    }

    /** Before the character list is sent. */
    public void refreshIfPending(World world, int accountId) {
        if (!pending) {
            return;
        }
        List<Account> accounts = accounts(world, roster(world));
        if (accounts.stream().anyMatch(account -> account.id() == accountId) && !inWorld(world, accounts)) {
            refresh(world);
        }
    }

    /** @return one line for chat; the details are in world.log */
    String refresh(World world) {
        pending = false;
        TestRoster roster = roster(world);
        for (String login : roster.logins()) {
            TestAccountPersist.ensureAccount(world.login, login, PASSWORD);
        }
        List<Account> accounts = accounts(world, roster);
        if (accounts.isEmpty()) {
            log.warn("test account {} is not available", USERNAME);
            return "The test account is not available, see world.log.";
        }
        List<String> problems = new ArrayList<>();
        // All accounts first: a character that moved to another login must free its name.
        for (Account account : accounts) {
            removeOld(world, account.id(), roster, problems);
        }
        int ready = 0;
        for (TestCharacter spec : roster.characters()) {
            Account account = world.accounts.lookupAccount(spec.login());
            if (account == null) {
                problems.add(spec.name() + ": no account " + spec.login());
                continue;
            }
            List<Integer> questSpells = roster.classSpells().getOrDefault(spec.clazz(), List.of());
            if (create(world, account.id(), spec, questSpells, problems)) {
                ready++;
            }
        }
        world.characters.flushSaves();
        problems.forEach(problem -> log.warn("test account: {}", problem));
        log.info("test accounts {}: {} of {} characters ready", roster.logins(), ready, roster.characters().size());
        return ready + " of " + roster.characters().size() + " test characters are ready"
                + (problems.isEmpty() ? "." : ", " + problems.size() + " problems in world.log.");
    }

    private static TestRoster roster(World world) {
        return TestRoster.read(Path.of(world.conf.get(ROSTER_DIR, DEFAULT_ROSTER_DIR)));
    }

    /** The accounts that exist; before the first refresh there may be none. */
    private static List<Account> accounts(World world, TestRoster roster) {
        return roster.logins().stream().map(world.accounts::lookupAccount).filter(Objects::nonNull).toList();
    }

    private static void removeOld(World world, int accountId, TestRoster roster, List<String> problems) {
        List<String> names = Stream.concat(roster.characters().stream().map(TestCharacter::name),
                roster.retired().stream()).toList();
        for (Player old : List.copyOf(world.characters.enumAccount(accountId, world.objectMgr))) {
            if (!names.contains(old.name)) {
                continue;
            }
            Deletion result = world.characters.delete(accountId, old.guid);
            if (result != Deletion.DONE) {
                problems.add(old.name + (result == Deletion.GUILD_LEADER ? ": guild leader, not reset" : ": not deleted"));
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

    private static boolean inWorld(World world, List<Account> accounts) {
        return world.maps.playersOnline().stream()
                .anyMatch(p -> accounts.stream().anyMatch(account -> account.id() == p.accountId));
    }

    private static boolean enabled(World world) {
        return world.conf != null && world.conf.getBool(ENABLE, false);
    }
}
