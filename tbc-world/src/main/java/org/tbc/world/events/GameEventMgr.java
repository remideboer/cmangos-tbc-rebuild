package org.tbc.world.events;

import org.tbc.common.Conf;
import org.tbc.common.DbPool;
import org.tbc.world.content.ObjectMgr;
import org.tbc.world.content.QuestDay;
import org.tbc.world.content.Spawn;
import org.tbc.world.dbscript.SpawnCommands;
import org.tbc.world.entity.Creature;
import org.tbc.world.entity.GameObject;
import org.tbc.world.entity.Guid;
import org.tbc.world.entity.Player;
import org.tbc.world.map.GameMap;
import org.tbc.world.world.World;

import java.sql.Connection;
import java.sql.SQLException;
import java.time.Instant;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * Which holidays and other events run at this moment: it starts and stops them by the calendar or by command, and
 * places and removes the creatures and objects that belong to them. spec/05-domain/world-loop.md
 *
 * <p>Changes when: an event changes something else in the world, or is started in another way.
 * <p>Works with: {@link EventCalendar} (when), {@link EventTables} (the rows), {@link EventLooks} (creatures that
 * dress up), {@code SpawnCommands} (places what belongs to it).
 */
public final class GameEventMgr {
    private static final Logger log = LoggerFactory.getLogger(GameEventMgr.class);
    private static final int CHECK_MS = 60_000;
    /** The staging area on Quel'Danas: the only phase of the island that the server knows. */
    private static final int QUEL_DANAS_PHASE_1 = 301;
    public static final String HOLIDAYS = "Holidays.Enable";
    /**
     * Midsummer, Winter Veil and its presents, New Year's Eve, Lunar Festival, Love is in the Air, Children's Week,
     * Harvest Festival, Hallow's End, Brewfest, Noblegarden and Pirates' Day. What is linked to one goes with it.
     */
    private static final Set<Integer> YEARLY_HOLIDAYS = Set.of(1, 2, 6, 7, 8, 9, 10, 11, 12, 26, 28, 44);

    private final Set<Integer> active = new HashSet<>();
    private final EventTables tables = new EventTables();
    private final Map<Integer, long[]> window = new HashMap<>();
    /** What an administrator said by hand; the calendar leaves it alone until the server starts again. */
    private final Map<Integer, Boolean> byHand = new HashMap<>();
    /** One event of each group, for this day. */
    private List<Integer> today = List.of();
    private long day = Long.MIN_VALUE;

    private boolean holidays = true;

    /** Without holidays only {@code .holiday start} brings one. */
    public void configure(Conf conf) {
        if (conf != null) {
            holidays = conf.getBool(HOLIDAYS, true);
            log.info("Setting: {} is {}", HOLIDAYS, holidays ? "on" : "off");
        }
    }

    public void load(DbPool worldDb) {
        if (worldDb == null) {
            return;
        }
        try (Connection c = worldDb.get()) {
            tables.load(c);
        } catch (SQLException e) {
            log.warn("game events not loaded: {}", e.getMessage());
        }
    }

    /** One of these events runs each day. */
    public void daily(int group, List<Integer> events) {
        tables.daily.put(group, events);
    }

    public void start(World world, int eventId) {
        if (world == null || eventId <= 0 || !active.add(eventId)) {
            return;
        }
        log.info("game event {} starts", eventId);
        for (GameMap map : placed(world)) {
            begin(world, map, eventId);
        }
    }

    public void stop(World world, int eventId) {
        if (world == null || !active.remove(eventId)) {
            return;
        }
        log.info("game event {} ends", eventId);
        for (GameMap map : placed(world)) {
            tables.looks.getOrDefault(eventId, List.of()).forEach(look -> undress(world, map, look));
            leave(world, map, eventId);
            appear(world, map, -eventId);
        }
    }

    /** A map whose creatures were just placed gets those of the running events too. */
    public void place(World world, GameMap map) {
        for (int eventId : List.copyOf(active)) {
            begin(world, map, eventId);
        }
    }

    private void begin(World world, GameMap map, int eventId) {
        leave(world, map, -eventId);
        appear(world, map, eventId);
        for (EventLooks.Look look : tables.looks.getOrDefault(eventId, List.of())) {
            Creature c = creature(map, look.guid());
            if (c != null) {
                EventLooks.on(world, map, c, look);
            }
        }
    }

    private static void undress(World world, GameMap map, EventLooks.Look look) {
        Creature c = creature(map, look.guid());
        if (c != null) {
            EventLooks.off(world, map, c, look, world.objectMgr.creatureSpawns().stream()
                    .filter(s -> s.guid() == look.guid()).mapToInt(Spawn::entry).findFirst().orElse(c.entry));
        }
    }

    private static void appear(World world, GameMap map, int key) {
        ObjectMgr mgr = world.objectMgr;
        for (Spawn s : rows(mgr.eventCreatures, key, map)) {
            SpawnCommands.place(world, map, mgr.spawnCreature(s, world.scripts));
        }
        for (Spawn s : rows(mgr.eventGameObjects, key, map)) {
            GameObject go = mgr.spawnGameObject(s);
            map.add(go);
        }
    }

    private static void leave(World world, GameMap map, int key) {
        for (Spawn s : rows(world.objectMgr.eventCreatures, key, map)) {
            Creature c = creature(map, s.guid());
            if (c != null) {
                SpawnCommands.takeAway(map, c);
            }
        }
        for (Spawn s : rows(world.objectMgr.eventGameObjects, key, map)) {
            GameObject go = map.gameObjects.get(Guid.HIGH_GAMEOBJECT | s.guid() & 0xFFFFFFFFL);
            if (go != null) {
                SpawnCommands.takeAway(map, go);
            }
        }
    }

    private static List<Spawn> rows(Map<Integer, List<Spawn>> all, int key, GameMap map) {
        return all.getOrDefault(key, List.of()).stream()
                .filter(s -> s.map() == map.mapId && s.inDifficulty(map.difficulty)).toList();
    }

    private static Creature creature(GameMap map, int guid) {
        return map.creatures.get(Guid.HIGH_CREATURE | guid & 0xFFFFFFFFL);
    }

    private static List<GameMap> placed(World world) {
        return world.maps.all().stream().filter(map -> map.spawnsPlaced).toList();
    }

    public boolean isActive(int eventId) {
        return active.contains(eventId) || eventId == QUEL_DANAS_PHASE_1;
    }

    /** Remember start/end so {@link #update} can start/stop on the events timer. */
    public void schedule(int eventId, long startAtMs, long endAtMs) {
        if (eventId <= 0) {
            return;
        }
        window.put(eventId, new long[] { startAtMs, endAtMs });
    }

    /** CMaNGOS GameEventMgr::Update. Returns next check delay ms. */
    public int update(World world, long nowMs) {
        if (world == null) {
            return CHECK_MS;
        }
        window.forEach((event, times) -> turn(world, event, nowMs >= times[0] && nowMs < times[1]));
        LocalDateTime now = LocalDateTime.ofInstant(Instant.ofEpochMilli(nowMs), ZoneId.systemDefault());
        List<EventCalendar.Row> linked = new ArrayList<>();
        for (EventCalendar.Row row : tables.rows) {
            if (tables.daily.values().stream().anyMatch(group -> group.contains(row.event()))) {
                continue;
            }
            if (row.linkedTo() == 0) {
                turn(world, row.event(), allowed(row.event()) && EventCalendar.runs(row, now));
            } else {
                linked.add(row);
            }
        }
        linked.forEach(row -> turn(world, row.event(), active.contains(row.linkedTo()) && EventCalendar.runs(row, now)));
        turnDay(world, QuestDay.of(nowMs, ZoneId.systemDefault()));
        return CHECK_MS;
    }

    /** {@code .holiday list}, {@code .holiday start id} and {@code .holiday stop id}. */
    public String command(World world, Player p, String[] parts) {
        if (!world.testers.mayTest(world, p)) {
            return "You do not have access to that command.";
        }
        String what = parts.length > 1 ? parts[1] : "";
        if (what.equals("list")) {
            return "Running: " + active.stream().sorted().map(event -> event + " " + name(event))
                    .collect(Collectors.joining(", "));
        }
        int event = parts.length > 2 && parts[2].matches("\\d{1,5}") ? Integer.parseInt(parts[2]) : 0;
        if (!tables.names.containsKey(event) || !what.equals("start") && !what.equals("stop")) {
            return "Usage: .holiday list, .holiday start id, .holiday stop id";
        }
        boolean on = what.equals("start");
        byHand.remove(event);
        turn(world, event, on);
        byHand.put(event, on);
        return name(event) + (on ? " runs" : " is over") + " until the server starts again.";
    }

    private boolean allowed(int event) {
        return holidays || !YEARLY_HOLIDAYS.contains(event);
    }

    private String name(int event) {
        return tables.names.getOrDefault(event, "");
    }

    private void turn(World world, int event, boolean on) {
        if (byHand.containsKey(event)) {
            return;
        }
        if (on) {
            start(world, event);
        } else {
            stop(world, event);
        }
    }

    private void turnDay(World world, long now) {
        if (now == day) {
            return;
        }
        day = now;
        List<Integer> before = today;
        today = DailyEvents.of(tables.daily.values(), now);
        before.stream().filter(event -> !today.contains(event)).forEach(event -> turn(world, event, false));
        today.forEach(event -> turn(world, event, true));
    }
}
