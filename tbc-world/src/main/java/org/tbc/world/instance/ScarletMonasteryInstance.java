package org.tbc.world.instance;

import org.tbc.world.ai.DbScriptStore;
import org.tbc.world.ai.MotionMaster;
import org.tbc.world.ai.NpcEvents;
import org.tbc.world.ai.WaypointNode;
import org.tbc.world.content.ItemStore;
import org.tbc.world.dbscript.BroadcastText;
import org.tbc.world.dbscript.DbScripts;
import org.tbc.world.dbscript.SpawnCommands;
import org.tbc.world.entity.Creature;
import org.tbc.world.entity.Item;
import org.tbc.world.entity.Player;
import org.tbc.world.map.GameMap;
import org.tbc.world.net.wow8606.UpdateFields;
import org.tbc.world.world.CreatureCasts;
import org.tbc.world.world.World;

import java.util.List;
import java.util.Set;
import java.util.concurrent.ThreadLocalRandom;

/**
 * The four wings of the Scarlet Monastery (CMaNGOS instance_scarlet_monastery): the scenes, doors and creatures that
 * react to each other. spec/05-domain/scripts/scarlet-monastery.md
 *
 * <p>Changes when: something else has to happen in this dungeon. The fights with its bosses are Lua scripts
 * (docs/features/lua-scripts.md).
 * <p>Works with: {@link InstanceScript} (what every dungeon can do), {@link Instances} (makes one per copy),
 * {@link SpawnCommands} (creatures that come later), {@link DbScripts} (scenes from the database),
 * {@link CreatureCasts} (what they cast).
 */
final class ScarletMonasteryInstance extends InstanceScript {
    static final int MAP = 189;
    static final int NPC_MOGRAINE = 3976;
    static final int NPC_WHITEMANE = 3977;
    static final int NPC_HEROD = 3975;
    static final int NPC_VISHAS = 3983;
    static final int NPC_VORREL = 3981;
    static final int NPC_TRAINEE = 6575;
    static final int NPC_HIGHLORD = 16440;
    static final int GO_WHITEMANE_DOOR = 104600;
    static final int GO_CHAPEL_DOOR = 104591;
    static final int TRIGGER_CATHEDRAL = 4089;
    static final int ITEM_ASHBRINGER = 22691;
    private static final int PULSE_EVERY_MS = 5_000;
    private static final float PULSE_YARDS = 15f;
    private static final int RELAY_ASHBRINGER = 9001;
    /** The minute of his relay ends on the way to his last words, which come 26 s after a walk of 35 s. */
    private static final int HIGHLORD_LIFE_MS = 75_000;
    private static final int GUIDS = 1_890_000;
    private static final int FACTION_FRIENDLY = 35;
    /** Everyone who kneels for the Ashbringer. */
    private static final Set<Integer> SCARLETS =
            Set.of(NPC_MOGRAINE, 4294, 4295, 4298, 4299, 4300, 4301, 4302, 4303, 4540, 4542);
    private static final int BACK_AFTER_WIPE_MS = 30_000;
    private static final int TRAINEES = 20;
    private static final float[] TRAINEES_AT = {1939.18f, -431.58f, 17.09f, 6.22f};
    private static final int TRAINEE_LIFE_MS = 600_000;
    private static final int TRAINEE_STAY_MS = 300_000;
    private static final int ORCISH = 1;
    private static final int ZONE_YELL = 6;
    private static final BroadcastText AVENGE =
            new BroadcastText(2842, "The master has fallen!  Avenge him, my brethren!", "", 1, 0, 5834, 0);
    private static final BroadcastText VORREL_FREE =
            new BroadcastText(1376, "Finally. The bastard got what he deserved.", "", 0, ORCISH, 0, 0);
    private static final BroadcastText ASHBRINGER = new BroadcastText(12389, "Bow down! Kneel before the Ashbringer! A new "
            + "dawn approaches, brothers and sisters! Our message will be delivered to the filth of this world through the "
            + "chosen one!", "", ZONE_YELL, 0, 0, 0);

    /** SURVIVOR: a wipe after one of the two had died for good. */
    private enum Scene { NOT_STARTED, FALLEN, SURVIVOR }

    private enum Sword { AWAY, CARRIED, SEEN, ANSWERED }

    private Scene scene = Scene.NOT_STARTED;
    private Sword sword = Sword.AWAY;
    private int pulseMs;
    private boolean whitemaneFights;

    ScarletMonasteryInstance(World world, GameMap map) {
        super(world, map);
        keepCreatures(1, GUIDS + 336, GUIDS + 337, GUIDS + 340);
        keepObjects(1, GUIDS + 121, GUIDS + 122, GUIDS + 123);
        keepObjects(2, GUIDS + 131, GUIDS + 132, GUIDS + 133, GUIDS + 134);
        keepObjects(1, GUIDS + 111, GUIDS + 112, GUIDS + 113, GUIDS + 114);
    }

    private CreatureCasts act() {
        return new CreatureCasts(world, map);
    }

    static Creature living(GameMap map, int entry) {
        return map.creatures.values().stream().filter(c -> c.entry == entry && c.alive()).findFirst().orElse(null);
    }

    private static int random(int min, int max) {
        return ThreadLocalRandom.current().nextInt(min, max + 1);
    }

    @Override
    protected void onCreatureDeath(Creature c) {
        if (c.entry == NPC_HEROD) {
            traineesCome();
        } else if (c.entry == NPC_VISHAS) {
            Creature vorrel = living(map, NPC_VORREL);
            if (vorrel != null) {
                act().say(vorrel, null, VORREL_FREE);
            }
        }
    }

    @Override
    protected void onCreatureRespawn(Creature c) {
        if (scene == Scene.SURVIVOR && (c.entry == NPC_MOGRAINE || c.entry == NPC_WHITEMANE)) {
            NpcEvents.signal(c, "alone", null);
        }
        if (sword != Sword.AWAY) {
            befriend(c);
        }
    }

    // Herod

    private void traineesCome() {
        List<WaypointNode> path = world.objectMgr.waypoints.escortPath(NPC_TRAINEE);
        for (int i = 0; i < TRAINEES; i++) {
            Creature c = SpawnCommands.summon(world, map, NPC_TRAINEE, TRAINEES_AT[0], TRAINEES_AT[1], TRAINEES_AT[2],
                    TRAINEES_AT[3], TRAINEE_LIFE_MS);
            if (c == null) {
                return;
            }
            if (i == 0) {
                act().say(c, null, AVENGE);
            }
            later(random(1_000, 6_000), () -> march(c, path));
        }
    }

    private void march(Creature c, List<WaypointNode> path) {
        if (!c.alive() || path.isEmpty()) {
            return;
        }
        c.scriptedMotion(MotionMaster.WAYPOINT, 0, path);
        c.motion.running(true);
        if (!c.inCombat) {
            c.motion.moveWaypointOnce(path);
            c.nextUpdateMs = 0;
        }
        leaveAtTheEnd(c, path.size());
    }

    private void leaveAtTheEnd(Creature c, int points) {
        later(1_000, () -> {
            if (!c.alive()) {
                return;
            }
            if (c.motion.lastReachedWaypoint() < points) {
                leaveAtTheEnd(c, points);
            } else {
                later(TRAINEE_STAY_MS, () -> {
                    if (c.alive() && !c.inCombat) {
                        act().despawn(c, 0);
                    }
                });
            }
        });
    }

    // Mograine and Whitemane, who fight in content/bosses/scarlet_monastery

    @Override
    public void onSignal(Creature from, String name) {
        if (!"mograine_fallen".equals(name)) {
            return;
        }
        scene = Scene.FALLEN;
        whitemaneFights = false;
        openDoor(GO_WHITEMANE_DOOR, false);
        NpcEvents.signal(living(map, NPC_WHITEMANE), name, from);
    }

    @Override
    protected void update(int diffMs) {
        showTheSword(diffMs);
        letTheHighlordFinish();
        if (scene == Scene.FALLEN) {
            watchForWipe();
        }
    }

    /** EnterEvadeMode of either one. */
    private void watchForWipe() {
        Creature mograine = living(map, NPC_MOGRAINE);
        Creature whitemane = living(map, NPC_WHITEMANE);
        whitemaneFights |= whitemane != null && whitemane.inCombat;
        boolean lost = mograine != null && !mograine.inCombat
                || whitemane != null && !whitemane.inCombat && whitemaneFights;
        if (!lost) {
            return;
        }
        boolean both = mograine != null && whitemane != null;
        scene = both ? Scene.NOT_STARTED : Scene.SURVIVOR;
        for (Creature c : new Creature[] {mograine, whitemane}) {
            if (c != null) {
                SpawnCommands.despawn(world, map, c);
                c.respawnAtMs = world.nowMs() + BACK_AFTER_WIPE_MS;
            }
        }
        if (both) {
            closeDoor(GO_WHITEMANE_DOOR);
        }
    }

    // The Ashbringer

    /** at_cathedral_entrance. */
    @Override
    public void onAreaTrigger(Player p, int trigger) {
        if (trigger != TRIGGER_CATHEDRAL || sword != Sword.AWAY || p.gmMode || !p.alive()
                || ItemStore.carried(p, ITEM_ASHBRINGER) == 0) {
            return;
        }
        sword = Sword.CARRIED;
        openDoor(GO_CHAPEL_DOOR, false);
        Creature whitemane = living(map, NPC_WHITEMANE);
        if (whitemane != null && !whitemane.inCombat && scene == Scene.NOT_STARTED) {
            SpawnCommands.despawn(world, map, whitemane);
        }
        List.copyOf(map.creatures.values()).forEach(this::befriend);
        Creature mograine = creature(NPC_MOGRAINE);
        if (mograine != null) {
            mograine.zoneId = p.zoneId;
            act().say(mograine, null, ASHBRINGER);
        }
    }

    /** Aura 28282 of the drawn sword pulses 28441, which reaches the Scarlets around its bearer. */
    private void showTheSword(int diffMs) {
        if (sword != Sword.CARRIED) {
            return;
        }
        pulseMs += diffMs;
        if (pulseMs < PULSE_EVERY_MS) {
            return;
        }
        pulseMs = 0;
        Creature mograine = living(map, NPC_MOGRAINE);
        if (mograine == null || mograine.inCombat) {
            return;
        }
        for (Player p : map.nearbyPlayers(mograine, PULSE_YARDS)) {
            Item drawn = p.durability.usable(Player.EQUIPMENT_SLOT_MAINHAND);
            if (p.alive() && drawn != null && drawn.entry == ITEM_ASHBRINGER) {
                sword = Sword.SEEN;
                DbScripts.start(world, map, DbScriptStore.RELAY, RELAY_ASHBRINGER, mograine, p);
                return;
            }
        }
    }

    private void letTheHighlordFinish() {
        Creature highlord = sword == Sword.SEEN ? living(map, NPC_HIGHLORD) : null;
        if (highlord != null) {
            sword = Sword.ANSWERED;
            map.scriptStage.summoned(highlord, HIGHLORD_LIFE_MS);
        }
    }

    private void befriend(Creature c) {
        if (SCARLETS.contains(c.entry) && c.alive() && !c.inCombat && c.faction != FACTION_FRIENDLY) {
            c.setFaction(FACTION_FRIENDLY);
            c.scriptedFaction = true;
            act().show(c, UpdateFields.UNIT_FIELD_FACTIONTEMPLATE);
        }
    }
}
