package org.tbc.e2e;

import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.DynamicTest;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.TestFactory;
import org.junit.jupiter.api.TestInstance;
import org.junit.jupiter.api.io.TempDir;
import org.opentest4j.TestAbortedException;
import org.tbc.bdd.WowClientDouble;
import org.tbc.common.Conf;
import org.tbc.common.DbPool;
import org.tbc.common.WowBuffer;
import org.tbc.world.combat.AutoShot;
import org.tbc.world.content.Spawn;
import org.tbc.world.content.SpawnGroups;
import org.tbc.world.entity.Creature;
import org.tbc.world.entity.Item;
import org.tbc.world.entity.Player;
import org.tbc.world.map.GameMap;
import org.tbc.world.map.LineOfSight;
import org.tbc.world.map.Terrain;
import org.tbc.world.mmap.DetourNative;
import org.tbc.world.net.wow8606.Opcodes;
import org.tbc.world.net.wow8606.UpdateFields;
import org.tbc.world.spell.SpellInfo;
import org.tbc.world.spell.SpellPowerCost;
import org.tbc.world.tester.TestCharacter;
import org.tbc.world.tester.TestRoster;
import org.tbc.world.world.Account;
import org.tbc.world.world.World;

import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeMap;
import java.util.TreeSet;
import java.util.stream.Stream;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Before a round in the real client: does every script find what it needs? The world of the lab runs here without a client, and
 * the character of each row in {@code tools/client-e2e/scenarios.csv} stands in it for as long as its test takes. It has to find
 * its enemy, live, and carry what it uses. Spells and keys of the script are not played, so this proves nothing about the test
 * itself. Every row has a chance of its own that is the same in each run. The data is not in the repository: without it every row is skipped and says why.
 */
@TestInstance(TestInstance.Lifecycle.PER_CLASS)
class ClientScenarioTest {
    private static final int TICK_MS = 100;
    /** Blows differ, so a character that is struck has to live twice, and never fall below this part. */
    private static final int ATTEMPTS = 2;
    private static final int LOWEST_PERCENT = 10;
    /** A script that has to win its fight wins it nearly always, each time with other blows. */
    private static final int FIGHTS = 10;
    private static final int WINS = 9;
    /** What a script makes with short presses of W between its other keys, in yards a second. */
    private static final float SCRIPT_PACE = Float.parseFloat(System.getProperty("client.pace", "3"));
    /** With this much mana or less a healer is out of it. */
    private static final int EMPTY_PERCENT = 10;
    /** Longer than a slow heal with the delay of some blows. */
    private static final int HEAL_SECONDS = 5;
    /** ACT_COMMAND and COMMAND_ATTACK, what /petattack sends. */
    private static final int ORDER_ATTACK = 0x07000002;
    /** COMMAND_FOLLOW, what /petfollow sends. */
    private static final int ORDER_FOLLOW = 0x07000001;
    /** ACT_REACTION, what /petpassive and /petdefensive send. */
    private static final int ORDER_PASSIVE = 0x06000000;
    private static final int ORDER_DEFENSIVE = 0x06000001;
    private static final int CHAT_WHISPER = 7;
    private static final int LANGUAGE_ADDON = -1;
    /** TARGET_FLAG_UNIT of the cast packet. */
    private static final int TARGET_UNIT = 2;
    private static final int LONGEST_ROUND_SECONDS = 5400;
    private static final float SAME_PLACE = 3f;
    /** So far under the ground a character falls through the world. */
    private static final float OFF_GROUND = 1.5f;
    /** The runner refuses a character that the world calls so far under the ground at its start. */
    private static final float SINKS_IN = 0.2f;
    private static final float CAVE = 20f;
    /** A route is looked at every so many yards, and the floor is this much higher or lower there at most. */
    private static final float LOOK_YARDS = 2f;
    private static final float SLOPE = 3f;
    /** A script attacks its enemy within this time; who walks by later does not matter. */
    private static final int HELP_SECONDS = 30;

    private List<ClientScenario> rows;
    private Map<String, TestCharacter> roster;
    private String missing;
    private DbPool db;
    private World world;
    private PullHelpers helpers;

    @BeforeAll
    void bootTheLabWorld(@TempDir Path dir) throws Exception {
        rows = ClientScenario.read(above("tools/client-e2e/scenarios.csv"));
        Path testers = above("content/testers");
        roster = new HashMap<>();
        TestRoster.read(testers).characters().forEach(c -> roster.put(c.name(), c));
        DumpDatabase.Dumps dumps = DumpDatabase.find();
        Path data = dataDir();
        missing = dumps == null ? "database_backup or tbc-db/Full_DB is not here" : data == null ? "DataDir has no maps" : null;
        if (missing != null) {
            return;
        }
        db = DumpDatabase.open(dumps);
        // The running server walks around walls; the rehearsal does so where java.library.path has the navigation library.
        boolean paths = DetourNative.isLoaded();
        System.out.println("REHEARSAL " + (paths ? "with paths around walls" : "without paths, tbcnav is not on java.library.path"));
        Path conf = dir.resolve("world.conf");
        Files.writeString(conf, "TestAccount.Enable = 1\nTestAccount.RosterDir = " + testers + "\nDataDir = " + data
                + "\nScripts.BossDir = " + above("content/bosses")
                + "\nmmap.enabled = " + (paths ? 1 : 0) + "\n");
        FixedChance.from("the start of the world");
        world = new World(Conf.load(conf, null), null, db, null);
        // Noon of this day, for the holidays that are on. From there every tick is as long as the next.
        world.clock.standStillAt(LocalDate.now().atTime(12, 0).atZone(ZoneId.systemDefault()).toInstant().toEpochMilli());
        helpers = new PullHelpers(world, db);
        int id = 7;
        for (String login : TestRoster.read(testers).logins()) {
            world.accounts.testAccounts.put(login, new Account(id++, login, new byte[40], 0, 1, "Win", "x86"));
        }
        // No script uses a chest, a herb or a door of the two continents, and a tick looks at every one of them.
        for (int continent = 0; continent < 2; continent++) {
            GameMap map = world.map(continent, 0);
            List.copyOf(map.gameObjects.values()).forEach(map::remove);
        }
    }

    @AfterAll
    void closeDatabase() {
        if (db != null) {
            db.close();
        }
    }

    @TestFactory
    Stream<DynamicTest> theCharacterFindsWhatItsTestNeeds() {
        // The rows without blows first: they leave the world as it is.
        String only = System.getProperty("client.rows", "");
        return rows.stream().filter(row -> only.isEmpty() || List.of(only.split(",")).contains(row.test())).sorted(Comparator.comparing(ClientScenario::contact))
                .map(row -> DynamicTest.dynamicTest(row.test() + " " + row.character(), () -> {
                    if (row.refused()) {
                        throw new TestAbortedException(row.test() + " may not enter a round: " + row.remark());
                    }
                    if (missing != null) {
                        throw new TestAbortedException("not checked, " + missing);
                    }
                    List<String> problems = rehearse(row);
                    assertTrue(problems.isEmpty(), row.test() + " " + row.character() + ": " + String.join("; ", problems));
                }));
    }

    /** Round 27 lost the chapel of 9.7 after two rehearsals that went well. */
    @TestFactory
    Stream<DynamicTest> aFightThatHasToBeWonIsWonNineTimesOutOfTen() {
        String only = System.getProperty("client.rows", "");
        return rows.stream().filter(row -> row.contact() == ClientScenario.Contact.STRIKE && !row.refused())
                .filter(row -> only.isEmpty() ? row.inRound() : List.of(only.split(",")).contains(row.test()))
                .map(row -> DynamicTest.dynamicTest(row.test() + " " + row.character(), () -> {
                    if (missing != null) {
                        throw new TestAbortedException("not checked, " + missing);
                    }
                    List<String> lost = lostFights(row, FIGHTS);
                    assertTrue(FIGHTS - lost.size() >= WINS, row.test() + " lost " + lost.size() + " of " + FIGHTS + ": " + lost);
                }));
    }

    private List<String> lostFights(ClientScenario row, int fights) {
        List<String> lost = new ArrayList<>();
        for (int i = 1; i <= fights; i++) {
            FixedChance.from(row.test() + " fight " + i);
            Rehearsal fight = new Rehearsal(row);
            fight.walksThere = true;
            List<String> problems = new ArrayList<>(fight.play());
            if (problems.isEmpty() && fight.first != null && !fight.firstFell) {
                problems.add(fight.first + " lives after " + row.alive() + " seconds");
            }
            System.out.println("FIGHT " + row.test() + " " + i + ": " + (problems.isEmpty() ? "won" : "lost, " + problems) + ", " + fight.seen()
                    + ", least mana " + fight.mana + ", gone " + fight.manaGone + ", fell " + fight.fell);
            if (!problems.isEmpty()) {
                lost.add(i + ": " + String.join(", ", problems));
            }
        }
        return lost;
    }

    /** The check itself: what went wrong in earlier rounds has to be found. */
    @TestFactory
    Stream<DynamicTest> aScriptThatCannotWorkIsRefused() {
        return Stream.of(
                refused("an enemy that is not there", "x;;Rare;;Hogger;40;12;leave;20;60;;;;;;", "Hogger is not there"),
                refused("a wall in between", "x;;Ogreheal;placed 0 -4780 -4114 309;Mo'grosh Mystic/Mo'grosh Enforcer;35;6;leave;20;60;;;;;;", "something stands between"),
                refused("a wall before one who walks up", "x;;Jailbreaker;placed 33 -244 2130 81.2;Rethilgore;20;12;strike;20;60;;;;;;", "something stands between"),
                refused("a place under the ground", "x;;Lastbreath;placed 0 537.4 -1411.7 63.2;;;;none;1;60;;;;;;", "under the ground"),
                refused("a character that dies", "x;;Runaway;;Razormane Water Seeker;16;6;meet;400;400;;;;;;", "dies after"),
                refused("a second enemy", "x;;Ogreheal;;Mo'grosh Mystic;35;6;leave;60;60;;;;;;", "attacked by [Mo'grosh Enforcer] too"),
                refused("a friend that comes to help", "x;;Shipmate;36 -26 -792;Mr. Smite;40;1;none;5;60;;;;;;", "[Defias Blackguard] would help"),
                refused("another start place", "x;;Runaway;1 0 0;;;;none;1;60;;;;;;", "content/testers starts it at"),
                refused("an empty bag", "x;;Shiv;;;;;none;1;60;;5140*21;;;;", "carries 20 of item 5140, needs 21"),
                refused("too little mana", "x;;Zealous;;;;;none;1;60;33072*90;;;;;", "mana and has"),
                refused("an unknown spell", "x;;Zealous;;;;;none;1;60;133*1;;;;;", "does not know spell 133"),
                refused("an NPC that is not there", "x;;Threetrades;;;;;none;1;60;;;;;;;;Nobody SMSG_TRAINER_LIST", "Nobody is not there"),
                refused("an NPC with another window", "x;;Threetrades;;;;;none;1;60;;;;;;;;Lilyssia Nightbreeze SMSG_LIST_INVENTORY", "does not answer with"),
                refused("a companion of another login", "x;;Zealous;;;;;none;1;60;;;;;;;Verger", "no companion Verger"));
    }

    /** An enemy that a script does not need may wander off, or walk into the character. */
    @Test
    void anEnemyWithoutADistanceIsNotNeeded() {
        ClientScenario row = ClientScenario.parse("x;;Shiv;;Hogger;;;none;1;60;;;;;;");
        assertFalse(row.needsEnemy());
        assertEquals(List.of("Hogger"), row.names());
        assertTrue(ClientScenario.parse("x;;Shiv;;Hogger;20;12;none;1;60;;;;;;").needsEnemy());
    }

    private DynamicTest refused(String name, String row, String why) {
        return DynamicTest.dynamicTest(name, () -> {
            if (missing != null) {
                throw new TestAbortedException("not checked, " + missing);
            }
            String problems = String.join("; ", rehearse(ClientScenario.parse(row)));
            assertTrue(problems.contains(why), problems);
        });
    }

    @Test
    void aCharacterThatWalkedOffIsNotAtItsStart() {
        ClientScenario first = ClientScenario.parse("a;1;Mender;;;;;none;1;60;;;;;yes;");
        ClientScenario second = ClientScenario.parse("b;2;Mender;;;;;none;1;60;;;;;;");
        assertEquals(List.of("b: Mender is no longer at its start after a"), movedAway(List.of(first, second)));
        ClientScenario brought = ClientScenario.parse("c;3;Mender;placed 0 1 2 3;;;;none;1;60;;;;;;");
        assertEquals(List.of(), movedAway(List.of(first, brought)));
        assertEquals(List.of(), movedAway(List.of(second, first)));
    }

    /** Two tests of one round may not want the same enemy, and a character that walked off is not at its start any more. */
    @TestFactory
    Stream<DynamicTest> theRound() {
        List<ClientScenario> round = rows.stream().filter(ClientScenario::inRound)
                .sorted(Comparator.comparingInt(r -> Integer.parseInt(r.round()))).toList();
        return Stream.of(
                DynamicTest.dynamicTest("takes at most an hour and a half", () -> assertTrue(
                        round.stream().mapToInt(ClientScenario::seconds).sum() <= LONGEST_ROUND_SECONDS, "too long")),
                DynamicTest.dynamicTest("starts every character at its place", () -> assertEquals(List.of(), movedAway(round))),
                DynamicTest.dynamicTest("has an enemy left for every test", () -> {
                    if (missing != null) {
                        throw new TestAbortedException("not checked, " + missing);
                    }
                    assertEquals(List.of(), usedUp(round));
                }));
    }

    private static List<String> movedAway(List<ClientScenario> round) {
        List<String> problems = new ArrayList<>();
        Map<String, String> moved = new HashMap<>();
        for (ClientScenario row : round) {
            String by = moved.get(row.character());
            if (by != null && !row.start().equals("any") && !row.start().startsWith("placed ")) {
                problems.add(row.test() + ": " + row.character() + " is no longer at its start after " + by);
            }
            if (row.moves()) {
                moved.put(row.character(), row.test());
            }
        }
        return problems;
    }

    private List<String> usedUp(List<ClientScenario> round) {
        List<String> problems = new ArrayList<>();
        Map<Integer, Integer> backAt = new HashMap<>();
        Map<Integer, String> killer = new HashMap<>();
        int now = 0;
        for (ClientScenario row : round) {
            Spawn target = nearestSpawn(row);
            if (target != null) {
                if (backAt.getOrDefault(target.guid(), 0) > now) {
                    problems.add(row.test() + ": " + String.join(" or ", row.target()) + " is dead since " + killer.get(target.guid())
                            + " and comes back " + (backAt.get(target.guid()) - now) + " seconds too late");
                }
                if (row.kills()) {
                    backAt.put(target.guid(), now + row.seconds() + target.respawnMaxSecs());
                    killer.put(target.guid(), row.test());
                }
            }
            now += row.seconds();
        }
        return problems;
    }

    private Spawn nearestSpawn(ClientScenario row) {
        Placed at = placed(row);
        return at == null || !row.needsEnemy() ? null : world.objectMgr.creatureSpawns().stream()
                .filter(s -> s.map() == at.map() && row.target().contains(nameOf(s)))
                .min(Comparator.comparingDouble(s -> Math.hypot(s.x() - at.x(), s.y() - at.y()))).orElse(null);
    }

    private String nameOf(Spawn s) {
        var template = world.objectMgr.creatures.get(s.entry());
        return template == null ? "" : template.name();
    }

    private record Placed(int map, float x, float y) {}

    private Placed placed(ClientScenario row) {
        float[] at = row.place();
        if (at.length > 0) {
            return new Placed((int) at[0], at[1], at[2]);
        }
        Player p = character(row.character());
        return p == null ? null : new Placed(p.mapId, p.x, p.y);
    }

    private List<String> rehearse(ClientScenario row) {
        FixedChance.from(row.test());
        List<String> problems = new ArrayList<>();
        Rehearsal last = null;
        // A walker passes once per start of the world, so there is one attempt.
        int attempts = row.contact() == ClientScenario.Contact.NONE || row.by() > ClientScenario.FIRST_KEY_SECONDS ? 1 : ATTEMPTS;
        for (int i = 0; i < attempts && problems.isEmpty(); i++) {
            last = new Rehearsal(row);
            problems.addAll(last.play());
        }
        System.out.println("SCENARIO " + row.test() + " " + row.character() + ": " + (last == null ? "" : last.seen()));
        return problems;
    }

    private Player character(String name) {
        for (Account account : world.accounts.testAccounts.values()) {
            for (Player p : world.characters.enumAccount(account.id(), world.objectMgr)) {
                if (p.name.equals(name)) {
                    return p;
                }
            }
        }
        return null;
    }

    /** One stay of a character in the world. */
    private final class Rehearsal {
        private final ClientScenario row;
        private final List<String> problems = new ArrayList<>();
        private final Set<String> attackers = new TreeSet<>();
        private WowClientDouble client;
        private Player p;
        private GameMap map;
        private Creature target;
        private double distance = Double.NaN;
        /** Whether the enemy could be seen from the start at some moment; behind a wall no spell reaches it, and nobody walks there. */
        private boolean sight;
        /** The check puts the character beside its enemy, where the script has to walk. */
        private boolean walked;
        private final List<float[]> stops = new ArrayList<>();
        private int attackedAt;
        private int lowest = 100;
        private int companionLowest = 100;
        private final Set<String> friends = new TreeSet<>();
        /** Beside its enemy at the pace of the script, and not at once. */
        private boolean walksThere;
        private String first;
        private boolean firstFell;
        /** The second at which a companion had no mana left, and at which it died. */
        private final Map<String, Integer> mana = new TreeMap<>();
        private final Map<String, Integer> manaGone = new TreeMap<>();
        private final Map<String, Integer> fell = new TreeMap<>();

        Rehearsal(ClientScenario row) {
            this.row = row;
        }

        String seen() {
            return String.format("%s at %.0f yards, lowest health %d%%, attacked by %s",
                    target == null ? "no enemy" : target.name + " (" + target.level + ")", distance, lowest, attackers)
                    + (attackers.isEmpty() ? "" : " after " + attackedAt + " s")
                    + (row.healed().isEmpty() ? "" : ", " + row.healed() + " lowest " + companionLowest + "%");
        }

        List<String> play() {
            world.testers.refreshAtStart(world);
            if (!enter()) {
                problems.add("no such character in content/testers");
                return problems;
            }
            checkStart();
            checkGround();
            checkWalk();
            checkBags();
            checkSpells();
            callCompanions();
            talk();
            for (int second = 0; second < Math.max(row.alive(), row.by()) && p.alive(); second++) {
                if (target == null && row.needsEnemy() && second >= Math.min(row.by(), ClientScenario.FIRST_KEY_SECONDS)) {
                    findEnemy(second);
                }
                if (second >= row.contactAt() && target != null) {
                    approach(second);
                }
                for (int ms = 0; ms < 1000; ms += TICK_MS) {
                    world.advanceMs(TICK_MS);
                    world.tick(TICK_MS);
                }
                watch(second);
                heal(second);
            }
            if (target != null && !sight && !seenOnTheWay()) {
                problems.add("something stands between the character and " + target.name);
            }
            if (target == null && row.needsEnemy() && p.alive()) {
                String name = String.join(" or ", row.target());
                problems.add(Double.isNaN(distance) ? name + " is not there"
                        : String.format("%s did not come within %d yards, nearest %.0f", name, row.within(), distance));
            }
            leave();
            friends.removeAll(row.names());
            if (!friends.isEmpty()) {
                problems.add(friends + " would help " + target.name);
            }
            Set<String> strangers = new TreeSet<>(attackers);
            strangers.removeAll(row.names());
            if (!strangers.isEmpty()) {
                problems.add("attacked by " + strangers + " too");
            }
            if (lowest > 0 && lowest < LOWEST_PERCENT) {
                problems.add("only " + lowest + "% health left");
            }
            return problems;
        }

        private boolean enter() {
            Player listed = character(row.character());
            if (listed == null) {
                return false;
            }
            if (row.start().startsWith("placed")) {
                listed.mapId = (int) row.place()[0];
                listed.relocate(row.place()[1], row.place()[2], row.place()[3], listed.o);
            }
            Account account = world.accounts.testAccounts.values().stream().filter(a -> a.id() == listed.accountId).findFirst().orElseThrow();
            client = new WowClientDouble();
            client.connect(account);
            world.addSession(client.session());
            client.login(world, listed.guid);
            p = client.session().player();
            map = world.map(p.mapId, p.instanceId);
            return true;
        }

        private void checkStart() {
            float[] want = row.place();
            if (want.length > 0 && (p.mapId != (int) want[0] || Math.hypot(p.x - want[1], p.y - want[2]) > SAME_PLACE)) {
                problems.add(String.format("content/testers starts it at %d %.1f %.1f, the script wants %s", p.mapId, p.x, p.y, row.start()));
            }
        }

        private void checkGround() {
            float sinks = world.terrain.at(p.mapId, p.x, p.y, p.z) - p.z;
            if (sinks > SINKS_IN && sinks < LineOfSight.FLOOR_STEP_YARDS) {
                problems.add(String.format("starts %.1f yards under the ground", sinks));
            }
            if (!Float.isNaN(world.surfaces().floorInRange(p.mapId, p.x, p.y, p.z, OFF_GROUND))) {
                return;
            }
            // Only this can be told: in the air it may be a ship or a building the server does not know, and deep below a cave.
            float under = world.terrain.asHeight().at(p.mapId, p.x, p.y, Terrain.INVALID) - p.z;
            if (under > 0 && under < CAVE) {
                problems.add(String.format("stands %.1f yards under the ground", under));
            }
        }

        /** The script steers past these points: a floor under each, and nothing in the way between two of them. */
        private void checkWalk() {
            float x = p.x;
            float y = p.y;
            float z = p.z;
            for (float[] to : row.walks()) {
                int pieces = (int) Math.ceil(Math.hypot(to[0] - x, to[1] - y) / LOOK_YARDS);
                float fromX = x;
                float fromY = y;
                for (int i = 1; i <= pieces; i++) {
                    float nextX = fromX + (to[0] - fromX) * i / pieces;
                    float nextY = fromY + (to[1] - fromY) * i / pieces;
                    float floor = world.surfaces().floorInRange(p.mapId, nextX, nextY, z, SLOPE);
                    if (Float.isNaN(floor)) {
                        problems.add(String.format("no floor at %.1f %.1f", nextX, nextY));
                        return;
                    }
                    if (!world.surfaces().lineOfSight().clearMove(p.mapId, x, y, z, nextX, nextY, floor)) {
                        problems.add(String.format("something stands in the way at %.1f %.1f", nextX, nextY));
                        return;
                    }
                    x = nextX;
                    y = nextY;
                    z = floor;
                }
                stops.add(new float[] {x, y, z});
            }
        }

        private boolean seenOnTheWay() {
            return stops.stream().anyMatch(at -> world.surfaces().lineOfSight().clear(p.mapId, at[0], at[1], at[2], target.x, target.y, target.z));
        }

        private void checkBags() {
            if (AutoShot.shootsAmmo(world, p) && !AutoShot.canShoot(world, p)) {
                problems.add("no ammunition in the ammo slot");
            }
            row.carries().forEach((item, count) -> {
                int has = p.items.values().stream().filter(it -> it.entry == item).mapToInt((Item it) -> it.count).sum();
                if (has < count) {
                    problems.add("carries " + has + " of item " + item + ", needs " + count);
                }
            });
        }

        private void checkSpells() {
            Set<Integer> used = new TreeSet<>(roster.get(row.character()).bar());
            used.addAll(row.casts().keySet());
            if (row.heals() > 0) {
                used.add(row.heals());
            }
            int mana = 0;
            for (int id : used) {
                SpellInfo spell = world.spells.catalog.info(id);
                if (spell == null || !p.spells.contains(id)) {
                    problems.add("does not know spell " + id);
                    continue;
                }
                int cost = SpellPowerCost.powerCost(p, spell);
                boolean health = spell.powerType() < 0;
                int most = health ? p.maxHealth() : p.getInt(UpdateFields.UNIT_FIELD_MAXPOWER1 + spell.powerType());
                // A druid gets the bar for rage or energy with the form.
                boolean form = most == 0 && spell.powerType() > Player.POWER_MANA;
                if (cost > most && !form) {
                    problems.add("spell " + id + " costs " + cost + " of " + most);
                }
                mana += spell.powerType() == Player.POWER_MANA ? cost * row.casts().getOrDefault(id, 0) : 0;
            }
            int full = p.getInt(UpdateFields.UNIT_FIELD_MAXPOWER1);
            if (mana > full) {
                problems.add("needs " + mana + " mana and has " + full);
            }
        }

        /** Through the same commands as the script. */
        private void callCompanions() {
            for (int i = 0; i < row.companions().size(); i++) {
                String[] who = row.companions().get(i).split(" ");
                client.say(world, ".companion summon " + who[0]);
                if (world.companions.companionAt(p, i) == null) {
                    problems.add("no companion " + who[0]);
                } else if (who.length > 1) {
                    client.say(world, ".companion role " + i + " " + who[1]);
                }
                if (who.length > 2) {
                    makePassive(i + 1);
                }
            }
            // The server puts a new companion beside its owner without looking for a wall; behind one it never heals.
            for (int i = 0; i < row.companions().size(); i++) {
                var companion = world.companions.companionAt(p, i);
                if (companion != null && !world.surfaces().lineOfSight().clear(companion.worldBody(), p)) {
                    problems.add(row.companions().get(i) + " appears behind a wall");
                }
            }
        }

        /** The tenth button of the companion bar; the bar of the client says first that it is there. */
        private void makePassive(int slot) {
            tellBar("enable");
            tellBar("Action;" + slot + ";10;0");
        }

        private void tellBar(String text) {
            WowBuffer order = new WowBuffer(64);
            order.putU32(CHAT_WHISPER);
            order.putU32(LANGUAGE_ADDON);
            order.putCString(p.name);
            order.putCString("CompanionBar\t" + text);
            client.handle(world, Opcodes.CMSG_MESSAGECHAT, order.array());
        }

        /** The command of the script opens the window of its NPC from where the character stands. */
        private void talk() {
            if (row.talk().isEmpty()) {
                return;
            }
            int cut = row.talk().lastIndexOf(' ');
            String name = row.talk().substring(0, cut);
            Creature npc = map.creatures.values().stream().filter(c -> c.name.equals(name)).min(Comparator.comparingDouble(p::distance2d)).orElse(null);
            if (npc == null) {
                problems.add(name + " is not there");
                return;
            }
            p.selection = npc.guid;
            client.clear();
            client.say(world, ".tester talk");
            try {
                int wanted = (int) Opcodes.class.getField(row.talk().substring(cut + 1)).get(null);
                if (!client.saw(wanted)) {
                    problems.add(name + " does not answer with " + row.talk().substring(cut + 1) + ": "
                            + new String(client.payload(Opcodes.SMSG_MESSAGECHAT), StandardCharsets.UTF_8).replaceAll("\\p{Cntrl}", ""));
                }
            } catch (ReflectiveOperationException e) {
                problems.add("no such packet: " + row.talk());
            }
        }

        private void orderCompanions(int what, long whom) {
            WowBuffer order = new WowBuffer(20);
            order.putU64(p.pet.guid);
            order.putU32(what);
            order.putU64(whom);
            client.handle(world, Opcodes.CMSG_PET_ACTION, order.array());
        }

        private void findEnemy(int second) {
            Creature found = map.creatures.values().stream().filter(Creature::alive).filter(c -> row.target().contains(c.name))
                    .min(Comparator.comparingDouble(p::distance2d)).orElse(null);
            if (found == null || second > row.by()) {
                return;
            }
            distance = Double.isNaN(distance) ? p.distance2d(found) : Math.min(distance, p.distance2d(found));
            if (distance > row.within()) {
                return;
            }
            target = found;
            first = found.name;
            SpawnGroups.Group group = world.objectMgr.spawnGroups.creatureGroup(found.spawnId);
            if (group != null && !group.unlimited() && group.guids.size() > group.maxCount()) {
                problems.add(found.name + " is at one of " + group.guids.size() + " places, chosen at the start of the world");
            }
        }

        /** Stands beside the enemy from here on; strikes once to be struck, or every second. */
        private void approach(int second) {
            if (!row.companions().isEmpty() && p.pet != null && target.alive()) {
                int fighting = second - row.contactAt();
                if (fighting == row.followsUntil() && fighting > 0) {
                    orderCompanions(ORDER_DEFENSIVE, 0);
                }
                if (!row.follows(fighting)) {
                    if (second % HEAL_SECONDS == 0) {
                        orderCompanions(ORDER_ATTACK, target.guid);
                    }
                } else if (fighting == row.followsFrom()) {
                    orderCompanions(ORDER_PASSIVE, 0);
                    orderCompanions(ORDER_FOLLOW, 0);
                }
            }
            if (row.contact() != ClientScenario.Contact.MEET && row.contact() != ClientScenario.Contact.STRIKE) {
                return;
            }
            if (!target.alive()) {
                target = row.contact() == ClientScenario.Contact.STRIKE ? nextEnemy() : target;
                if (!target.alive()) {
                    return;
                }
            }
            if (walksThere && p.distance2d(target) > 4 + SCRIPT_PACE) {
                double angle = Math.atan2(target.y - p.y, target.x - p.x);
                float x = p.x + SCRIPT_PACE * (float) Math.cos(angle);
                float y = p.y + SCRIPT_PACE * (float) Math.sin(angle);
                float floor = world.surfaces().floorInRange(p.mapId, x, y, p.z, SLOPE);
                p.relocate(x, y, Float.isNaN(floor) ? p.z : floor, (float) angle);
            } else if (p.distance2d(target) > 4) {
                walked = true;
                p.relocate(target.x + 2, target.y, target.z, (float) Math.PI);
            }
            p.o = (float) Math.atan2(target.y - p.y, target.x - p.x);
            boolean strike = row.contact() == ClientScenario.Contact.STRIKE ? !row.follows(second - row.contactAt()) : target.victim != p.guid;
            WowBuffer swing = new WowBuffer(8);
            swing.putU64(target.guid);
            client.handle(world, strike ? Opcodes.CMSG_ATTACKSWING : Opcodes.CMSG_ATTACKSTOP, strike ? swing.array() : new byte[0]);
        }

        private Creature nextEnemy() {
            return map.creatures.values().stream().filter(Creature::alive).filter(c -> row.names().contains(c.name))
                    .filter(c -> p.distance2d(c) < 40).min(Comparator.comparingDouble(p::distance2d)).orElse(target);
        }

        private void watchCompanions(int second) {
            for (int i = 0; i < row.companions().size(); i++) {
                var companion = world.companions.companionAt(p, i);
                Creature body = companion == null ? null : companion.worldBody();
                String name = row.companions().get(i);
                if (body == null || !body.alive()) {
                    fell.putIfAbsent(name, second);
                    continue;
                }
                int most = body.getInt(UpdateFields.UNIT_FIELD_MAXPOWER1);
                if (most > 0) {
                    mana.merge(name, body.getInt(UpdateFields.UNIT_FIELD_POWER1) * 100 / most, Math::min);
                }
                if (most > 0 && mana.get(name) <= EMPTY_PERCENT) {
                    manaGone.putIfAbsent(name, second);
                }
            }
        }

        private void watch(int second) {
            watchCompanions(second);
            // Mograine does not die the first time: he lies there with one health until Whitemane comes.
            if (!firstFell && target != null && target.health() <= 1) {
                firstFell = true;
                fell.put(first, second);
            }
            if (target != null && target.alive() && !target.inCombat && second <= HELP_SECONDS) {
                friends.addAll(helpers.of(map, p.mapId, target));
            }
            sight |= target != null && p.alive() && !walked && world.surfaces().lineOfSight().clear(p, target);
            lowest = Math.min(lowest, p.health() * 100 / Math.max(1, p.maxHealth()));
            if (!p.alive()) {
                lowest = 0;
                problems.add("dies after " + second + " seconds, the test needs " + row.alive());
            }
            for (Creature c : map.creatures.values()) {
                if (c.alive() && c.victim == p.guid) {
                    attackedAt = attackers.isEmpty() ? second : attackedAt;
                    attackers.add(c.name);
                }
            }
        }

        /** Not during a cast: the client does not ask for another one then, and the server would begin again. */
        private void heal(int second) {
            if (!row.healed().isEmpty()) {
                healCompanion(second);
                return;
            }
            boolean wanted = row.always() || second % HEAL_SECONDS == 0 && p.health() < p.maxHealth() * 2 / 3;
            if (row.heals() > 0 && second >= row.contactAt() && p.alive() && wanted) {
                WowBuffer cast = new WowBuffer(9);
                cast.putU32(row.heals());
                cast.putU8(1);
                cast.putU32(0);
                client.handle(world, Opcodes.CMSG_CAST_SPELL, cast.array());
            }
        }

        private void healCompanion(int second) {
            Creature hurt = null;
            for (int i = 0; i < row.companions().size(); i++) {
                Creature body = row.companions().get(i).startsWith(row.healed()) ? world.companions.companionAt(p, i).worldBody() : null;
                hurt = body == null ? hurt : body;
            }
            if (hurt == null || !hurt.alive()) {
                if (companionLowest > 0) {
                    problems.add(row.healed() + " is not alive after " + second + " seconds");
                }
                companionLowest = 0;
                return;
            }
            companionLowest = Math.min(companionLowest, hurt.health() * 100 / Math.max(1, hurt.maxHealth()));
            if (second >= ClientScenario.FIRST_KEY_SECONDS && second % HEAL_SECONDS == 0 && p.alive()
                    && hurt.health() < hurt.maxHealth() * 2 / 3) {
                WowBuffer cast = new WowBuffer(24);
                cast.putU32(row.heals());
                cast.putU8(1);
                cast.putU32(TARGET_UNIT);
                cast.putPackedGuid(hurt.guid);
                client.handle(world, Opcodes.CMSG_CAST_SPELL, cast.array());
            }
        }

        /** Out of the world, with everything that died alive again for the next one. */
        private void leave() {
            client.session().logout(world, true);
            map.players.remove(p.guid);
            for (Creature c : map.creatures.values()) {
                if (!c.alive() && c.respawnAtMs > 0) {
                    c.respawnAtMs = world.nowMs();
                }
            }
            for (int ms = 0; ms < 10_000; ms += TICK_MS) {
                world.advanceMs(TICK_MS);
                world.tick(TICK_MS);
            }
        }
    }

    /** The DataDir of the lab, or null when its maps are not on this computer. Nothing else is taken from that file. */
    private static Path dataDir() throws Exception {
        Path lab = above("conf/local-mangosd.conf");
        for (String line : lab == null ? List.<String>of() : Files.readAllLines(lab)) {
            if (line.matches("\\s*DataDir\\s*=.*")) {
                Path data = Path.of(line.substring(line.indexOf('=') + 1).trim().replace("\"", ""));
                return Files.isDirectory(data.resolve("maps")) ? data : null;
            }
        }
        return null;
    }

    /** The first folder at or above this one that has the path, or null. */
    private static Path above(String path) {
        for (Path at = Path.of("").toAbsolutePath(); at != null; at = at.getParent()) {
            if (Files.exists(at.resolve(path))) {
                return at.resolve(path);
            }
        }
        return null;
    }
}
