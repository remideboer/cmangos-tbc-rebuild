package org.tbc.world.instance;

import org.tbc.world.ai.MotionMaster;
import org.tbc.world.ai.WaypointNode;
import org.tbc.world.content.Content;
import org.tbc.world.content.GossipMenuItem;
import org.tbc.world.dbscript.BroadcastText;
import org.tbc.world.dbscript.Doors;
import org.tbc.world.dbscript.MoveCommands;
import org.tbc.world.dbscript.SpawnCommands;
import org.tbc.world.entity.Creature;
import org.tbc.world.entity.GameObject;
import org.tbc.world.entity.Player;
import org.tbc.world.entity.Posture;
import org.tbc.world.entity.Unit;
import org.tbc.world.map.GameMap;
import org.tbc.world.net.wow8606.UpdateBuilder;
import org.tbc.world.net.wow8606.UpdateFields;
import org.tbc.world.world.CreatureCasts;
import org.tbc.world.world.World;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.ThreadLocalRandom;

/**
 * Shadowfang Keep (CMaNGOS instance_shadowfang_keep): the prisoners who open the courtyard, the worgen that come with
 * Nandos, the walk of the voidwalkers and the ghost of Vincent. spec/05-domain/scripts/shadowfang-keep.md
 *
 * <p>Changes when: something else has to happen in this dungeon. The fight with Arugal is in {@link ArugalAI}.
 * <p>Works with: {@link InstanceScript} (what every dungeon can do), {@link Instances} (makes one per copy),
 * {@link MotionMaster} and {@link MoveCommands} (walks of the NPCs), {@link SpawnCommands} (who comes and goes).
 */
final class ShadowfangKeepInstance extends InstanceScript {
    static final int MAP = 33;
    static final int NPC_ADAMANT = 3849;
    static final int NPC_ASHCROMBE = 3850;
    static final int NPC_RETHILGORE = 3914;
    static final int NPC_FENRUS = 4274;
    static final int NPC_NANDOS = 3927;
    static final int NPC_ARCHMAGE_ARUGAL = 4275;
    static final int NPC_ARUGAL = 10000;
    static final int NPC_VINCENT = 4444;
    static final int NPC_VOIDWALKER = 4627;
    static final int GO_COURTYARD_DOOR = 18895;
    static final int GO_SORCERER_DOOR = 18972;
    static final int GO_ARUGAL_DOOR = 18971;
    static final int GO_ARUGAL_FOCUS = 18973;
    /** Lupine Horror, Wolfguard Worg, Bleak Worg, Slavering Worg. */
    private static final Set<Integer> WOLVES = Set.of(3863, 5058, 3861, 3862);
    private static final int SPELL_SPAWN = 7741;
    private static final int SPELL_ARUGAL_TELEPORT = 7136;
    private static final int SPELL_FIRE = 6422;
    private static final int SPELL_UNLOCK = 6421;
    /** pool_creature 45001: the Deathsworn Captain or an ordinary guard on the same walk. */
    private static final int GUID_CAPTAIN = 3_300_098;
    private static final int GUID_CAPTAIN_STAND_IN = 3_300_100;
    private static final int CAPTAIN_PERCENT = 30;
    /** Menus of the prisoners while the courtyard door is shut: their own menu plus the option. */
    private static final int MENU_OFFSET = 3_300_000;
    private static final String ASK_DOOR = "Please unlock the courtyard door.";
    private static final int NPC_TEXT_ASHCROMBE = 798;
    private static final int NPC_TEXT_ADAMANT = 799;
    private static final int STAND_STATE_DEAD = 7;
    private static final int FACTION_FRIENDLY = 35;
    private static final int FOCUS_MS = 3_000;
    private static final int ARUGAL_STAY_MS = 30_000;
    private static final int WALKERS = 4;
    private static final int FOLLOW_MS = 1_000;
    private static final float FOLLOW_DISTANCE = 1f;
    private static final float CLOSE_ENOUGH = 1.5f;
    private static final float[] NANDOS_POINT = {-170.6f, 2182.45f, 151.91f};
    private static final float[] ARUGAL_AT_FENRUS = {-136.89f, 2169.17f, 136.58f, 2.794f};
    private static final float[] WALKER_HOME = {-146.06f, 2172.84f, 127.953f};
    private static final float[][] WALKER_SPAWNS = {
            {-155.352f, 2172.780f, 128.448f, 4.679f},
            {-147.059f, 2163.193f, 128.696f, 0.128f},
            {-148.869f, 2180.859f, 128.448f, 1.814f},
            {-140.203f, 2175.263f, 128.448f, 0.373f}};

    private static final int SAY = 0;
    private static final int YELL = 1;
    private static final int TEXT_EMOTE = 2;
    private static final int ORCISH = 1;
    private static final int COMMON = 7;
    private static final int EMOTE_TALK = 1;
    private static final int EMOTE_EXCLAMATION = 5;
    private static final int EMOTE_LAUGH = 11;
    private static final int EMOTE_POINT = 25;
    private static final int EMOTE_USE_STANDING = 69;

    private static final BroadcastText ASH_FREE =
            new BroadcastText(1331, "Follow me and I'll open the courtyard door for you.", "", SAY, COMMON, 0, EMOTE_POINT);
    private static final BroadcastText ASH_AT_DOOR = new BroadcastText(1332, "I have just the spell to get this door open. "
            + "Too bad the cell doors weren't locked so haphazardly.", "", SAY, COMMON, 0, 0);
    private static final BroadcastText ASH_DOOR_OPEN = new BroadcastText(1334, "There it is! Wide open. Good luck to you "
            + "conquering what lies beyond. I must report back to the Kirin Tor at once!", "", SAY, COMMON, 0, 0);
    private static final BroadcastText ASH_VANISHES = new BroadcastText(1343, "%s vanishes.", "", TEXT_EMOTE, 0, 0, 0);
    private static final BroadcastText ASH_REJOICES =
            new BroadcastText(1329, "For once I agree with you... scum.", "", SAY, COMMON, 0, EMOTE_TALK);
    private static final BroadcastText ADA_FREE = new BroadcastText(1320,
            "Free from this wretched cell at last! Let me show you to the courtyard....", "", SAY, ORCISH, 0, EMOTE_TALK);
    private static final BroadcastText ADA_AT_DOOR = new BroadcastText(1321, "You are indeed courageous for wanting to "
            + "brave the horrors that lie beyond this door.", "", SAY, ORCISH, 0, EMOTE_TALK);
    private static final BroadcastText ADA_UNLOCKS = new BroadcastText(1322,
            "%s fumbles with the rusty lock on the courtyard door.", "", TEXT_EMOTE, 0, 0, EMOTE_USE_STANDING);
    private static final BroadcastText ADA_DOOR_OPEN =
            new BroadcastText(1323, "There we go!", "", SAY, ORCISH, 0, EMOTE_POINT);
    private static final BroadcastText ADA_LEAVES = new BroadcastText(1324,
            "Good luck with Arugal. I must hurry back to Hadrec now.", "", SAY, ORCISH, 0, 0);
    private static final BroadcastText ADA_REJOICES =
            new BroadcastText(1328, "About time someone killed the wretch.", "", SAY, ORCISH, 0, EMOTE_TALK);
    private static final BroadcastText VINCENT_FALLS = new BroadcastText(1458, "Arrrgh!", "", SAY, 0, 0, 0);
    private static final BroadcastText INTRO_1 = new BroadcastText(1456, "I have changed my mind loyal servants, you do "
            + "not need to bring the prisoner all the way to my study, I will deal with him here and now.", "", SAY, 0, 0,
            EMOTE_TALK);
    private static final BroadcastText INTRO_2 = new BroadcastText(5680, "Vincent!  You and your pathetic ilk will find "
            + "no more success in routing my sons and I than those beggardly remnants of the Kirin Tor.", "", SAY, 0, 0, 0);
    private static final BroadcastText INTRO_3 = new BroadcastText(5681, "If you will not serve my Master with your sword "
            + "and knowledge of his enemies...", "", SAY, 0, 0, EMOTE_TALK);
    private static final BroadcastText INTRO_4 = new BroadcastText(5682, "Your moldering remains will serve ME as a "
            + "testament to what happens when one is foolish enough to trespass in my domain!", "", SAY, 0, 0, 0);
    private static final BroadcastText FENRUS_DEAD =
            new BroadcastText(1435, "Who dares interfere with the Sons of Arugal?", "", YELL, 0, 5791, 0);
    private static final BroadcastText PACK_DEAD = new BroadcastText(2086,
            "I can't believe it! You've destroyed my pack... Now face my wrath!", "", YELL, 0, 0, 0);

    /** script_waypoint points with something to do, counted from 1. */
    private static final int POINT_NEAR_DOOR = 11;
    private static final int POINT_DOOR = 12;
    private static final int POINT_ADAMANT_GONE = 31;
    private static final int ESCORT_START_MS = 2_500;

    /** Prisoners on their way, by guid, with the last point that was handled. */
    private final Map<Long, Integer> escorts = new HashMap<>();
    private final Set<Long> pack = new HashSet<>();
    private final List<Creature> walkers = new ArrayList<>();
    private boolean introStarted;
    private boolean introDone;
    private boolean courtyardOpen;
    private int walkersDead;
    private int followMs;

    ShadowfangKeepInstance(World world, GameMap map) {
        super(world, map);
        offerDoor(NPC_ASHCROMBE, NPC_TEXT_ASHCROMBE);
        offerDoor(NPC_ADAMANT, NPC_TEXT_ADAMANT);
        for (Creature c : map.creatures.values()) {
            if (WOLVES.contains(c.entry) && c.spawnZ > NANDOS_POINT[2] && !c.temporarySummon) {
                pack.add(c.guid);
            }
        }
        Creature vincent = creature(NPC_VINCENT);
        if (vincent != null) {
            vincent.unkillable = true;
            vincent.posture.applyStandState(Posture.UNIT_STAND_STATE_STAND);
        }
        Creature arugal = creature(NPC_ARUGAL);
        if (arugal != null) {
            arugal.invisible = true;
        }
        Creature captain = spawned(GUID_CAPTAIN);
        Creature guard = spawned(GUID_CAPTAIN_STAND_IN);
        if (captain != null && guard != null) {
            map.remove(ThreadLocalRandom.current().nextInt(100) < CAPTAIN_PERCENT ? guard : captain);
        }
    }

    private CreatureCasts act() {
        return new CreatureCasts(world, map);
    }

    // The prisoners

    private void offerDoor(int entry, int text) {
        Creature prisoner = creature(entry);
        if (prisoner == null) {
            return;
        }
        int menu = MENU_OFFSET + entry;
        world.objectMgr.gossipTextIds.put(menu, text);
        world.objectMgr.gossipOptions.put(menu, List.of(new GossipMenuItem(menu, 0, 0, ASK_DOOR,
                Content.GOSSIP_OPTION_GOSSIP, Content.UNIT_NPC_FLAG_GOSSIP, 0, 0, "", -1)));
        prisoner.gossipMenu = menu;
        // Adamant has this in creature_template. Without it the worgen next door can kill Ashcrombe before anyone comes.
        prisoner.setInt(UpdateFields.UNIT_FIELD_FLAGS,
                prisoner.getInt(UpdateFields.UNIT_FIELD_FLAGS) | Unit.UNIT_FLAG_IMMUNE_TO_NPC);
    }

    @Override
    public void onGossipSelect(Player p, Creature c, int menu) {
        boolean asked = menu == MENU_OFFSET + c.entry && c.gossipMenu == menu;
        if (!asked || courtyardOpen || c.inCombat || escorts.containsKey(c.guid)) {
            return;
        }
        List<WaypointNode> path = world.objectMgr.waypoints.escortPath(c.entry);
        if (path.size() < POINT_DOOR) {
            return;
        }
        escorts.put(c.guid, 0);
        c.npcFlags = 0;
        c.setInt(UpdateFields.UNIT_NPC_FLAGS, 0);
        act().show(c, UpdateFields.UNIT_NPC_FLAGS);
        act().say(c, p, c.entry == NPC_ASHCROMBE ? ASH_FREE : ADA_FREE);
        later(ESCORT_START_MS, () -> {
            c.scriptedMotion(MotionMaster.WAYPOINT, 0, path);
            if (!c.inCombat) {
                c.motion.moveWaypoint(null);
                c.startOocMotion();
                c.nextUpdateMs = 0;
            }
        });
    }

    private void escort() {
        for (Map.Entry<Long, Integer> e : List.copyOf(escorts.entrySet())) {
            Creature c = map.creatures.get(e.getKey());
            if (c == null || !c.alive()) {
                escorts.remove(e.getKey());
                continue;
            }
            int reached = c.motion.lastReachedWaypoint();
            if (reached > e.getValue()) {
                escorts.put(c.guid, reached);
                arrived(c, reached);
            }
        }
    }

    private void arrived(Creature c, int point) {
        boolean ashcrombe = c.entry == NPC_ASHCROMBE;
        if (point == POINT_NEAR_DOOR && ashcrombe) {
            act().say(c, null, ASH_AT_DOOR);
        } else if (point == POINT_DOOR) {
            c.motion.pauseWaypoints(c, true);
            faceDoor(c);
            if (ashcrombe) {
                act().tryCast(c, c, SPELL_UNLOCK);
                ifAliveLater(c, 5_000, () -> ashcrombeOpens(c));
            } else {
                act().say(c, null, ADA_AT_DOOR);
                act().say(c, null, ADA_UNLOCKS);
                ifAliveLater(c, 6_000, () -> adamantOpens(c));
            }
        } else if (point == POINT_ADAMANT_GONE && !ashcrombe) {
            act().despawn(c, 0);
        }
    }

    private void ifAliveLater(Creature c, int ms, Runnable then) {
        later(ms, () -> {
            if (c.alive()) {
                then.run();
            }
        });
    }

    private void faceDoor(Creature c) {
        GameObject door = object(GO_COURTYARD_DOOR);
        if (door != null) {
            MoveCommands.face(map, c, (float) Math.atan2(door.y - c.y, door.x - c.x));
        }
    }

    private void ashcrombeOpens(Creature c) {
        act().say(c, null, ASH_DOOR_OPEN);
        openCourtyard();
        ifAliveLater(c, 2_000, () -> act().cast(c, c, SPELL_FIRE));
        ifAliveLater(c, 4_500, () -> {
            act().say(c, null, ASH_VANISHES);
            act().despawn(c, 0);
        });
    }

    private void adamantOpens(Creature c) {
        act().say(c, null, ADA_DOOR_OPEN);
        openCourtyard();
        ifAliveLater(c, 2_000, () -> {
            c.motion.running(true);
            c.motion.pauseWaypoints(c, false);
            act().say(c, null, ADA_LEAVES);
        });
    }

    private void openCourtyard() {
        courtyardOpen = true;
        openDoor(GO_COURTYARD_DOOR, false);
        for (int entry : new int[] {NPC_ASHCROMBE, NPC_ADAMANT}) {
            Creature prisoner = creature(entry);
            if (prisoner != null) {
                prisoner.gossipMenu = 0;
            }
        }
    }

    // Vincent and Arugal

    @Override
    public void onPlayerEnter(Player p) {
        if (!introStarted) {
            introStarted = true;
            later(3_000, this::vincentDies);
        }
    }

    private void vincentDies() {
        introDone = true;
        layVincentDown();
        later(8_000, () -> ifArugal(a -> SpawnCommands.setVisible(world, map, a, true)));
        later(8_100, () -> ifArugal(a -> act().cast(a, a, SPELL_SPAWN)));
        later(11_300, () -> ifArugal(this::faceVincent));
        later(11_400, () -> ifArugal(a -> act().say(a, null, INTRO_1)));
        later(14_900, () -> ifArugal(a -> act().emote(a, EMOTE_POINT)));
        later(16_900, () -> ifArugal(a -> act().say(a, null, INTRO_2)));
        later(18_400, () -> ifArugal(a -> act().emote(a, EMOTE_EXCLAMATION)));
        later(21_400, () -> ifArugal(a -> act().say(a, null, INTRO_3)));
        later(24_400, () -> ifArugal(a -> act().emote(a, EMOTE_LAUGH)));
        later(26_900, () -> ifArugal(a -> act().say(a, null, INTRO_4)));
        later(29_400, () -> ifArugal(a -> act().cast(a, a, SPELL_ARUGAL_TELEPORT)));
        later(31_400, () -> ifArugal(a -> {
            SpawnCommands.setVisible(world, map, a, false);
            act().despawn(a, 0);
        }));
    }

    private void ifArugal(java.util.function.Consumer<Creature> then) {
        Creature arugal = creature(NPC_ARUGAL);
        if (arugal != null && arugal.alive()) {
            then.accept(arugal);
        }
    }

    private void faceVincent(Creature arugal) {
        Creature vincent = creature(NPC_VINCENT);
        if (vincent != null) {
            MoveCommands.face(map, arugal, (float) Math.atan2(vincent.y - arugal.y, vincent.x - arugal.x));
        }
    }

    private void layVincentDown() {
        Creature vincent = creature(NPC_VINCENT);
        if (vincent != null && !vincent.inCombat) {
            stand(vincent, STAND_STATE_DEAD);
        }
    }

    private void stand(Creature c, int state) {
        if (c.posture.standState() != state) {
            c.posture.applyStandState(state);
            act().show(c, UpdateFields.UNIT_FIELD_BYTES_1);
        }
    }

    /** npc_deathstalker_vincent: he gets up to fight, and gives in instead of dying. */
    private void vincentFights() {
        Creature vincent = creature(NPC_VINCENT);
        if (vincent == null || !vincent.alive()) {
            return;
        }
        if (vincent.deathPrevented) {
            vincent.deathPrevented = false;
            vincent.setFaction(FACTION_FRIENDLY);
            vincent.scriptedFaction = true;
            act().show(vincent, UpdateFields.UNIT_FIELD_FACTIONTEMPLATE);
            world.enterEvadeMode(map, vincent, act());
            act().say(vincent, null, VINCENT_FALLS);
        } else if (vincent.inCombat) {
            stand(vincent, Posture.UNIT_STAND_STATE_STAND);
        } else if (introDone && !vincent.evading) {
            stand(vincent, STAND_STATE_DEAD);
        }
    }

    // Bosses

    @Override
    protected void onCreatureDeath(Creature c) {
        switch (c.entry) {
            case NPC_RETHILGORE -> prisonersRejoice();
            case NPC_FENRUS -> arugalAvengesFenrus();
            case NPC_NANDOS -> openDoor(GO_ARUGAL_DOOR, false);
            case NPC_VOIDWALKER -> {
                walkersDead++;
                if (walkersDead >= WALKERS) {
                    openDoor(GO_SORCERER_DOOR, false);
                }
            }
            default -> {
                if (pack.remove(c.guid) && pack.isEmpty()) {
                    nandosJoins();
                }
            }
        }
    }

    private void prisonersRejoice() {
        Creature adamant = creature(NPC_ADAMANT);
        Creature ashcrombe = creature(NPC_ASHCROMBE);
        if (adamant != null && adamant.alive() && ashcrombe != null && ashcrombe.alive()) {
            act().say(adamant, null, ADA_REJOICES);
            act().say(ashcrombe, null, ASH_REJOICES);
        }
    }

    private void nandosJoins() {
        Creature nandos = creature(NPC_NANDOS);
        if (nandos != null && nandos.alive() && !nandos.inCombat) {
            act().say(nandos, null, PACK_DEAD);
            nandos.motion.movePoint(NANDOS_POINT[0], NANDOS_POINT[1], NANDOS_POINT[2], Float.NaN, UpdateBuilder.RUN);
            nandos.nextUpdateMs = 0;
        }
    }

    private void arugalAvengesFenrus() {
        float[] at = ARUGAL_AT_FENRUS;
        Creature arugal = world.objectMgr.spawnCreature(NPC_ARCHMAGE_ARUGAL, map.mapId, at[0], at[1], at[2], at[3],
                world.scripts);
        arugal.temporarySummon = true;
        arugal.invisible = true;
        arugal.react = Creature.REACT_PASSIVE;
        arugal.setInt(UpdateFields.UNIT_FIELD_FLAGS, arugal.getInt(UpdateFields.UNIT_FIELD_FLAGS)
                | Unit.UNIT_FLAG_IMMUNE_TO_PLAYER | Unit.UNIT_FLAG_IMMUNE_TO_NPC);
        map.add(arugal);
        map.scriptStage.summoned(arugal, ARUGAL_STAY_MS);
        later(100, () -> {
            SpawnCommands.setVisible(world, map, arugal, true);
            act().say(arugal, null, FENRUS_DEAD);
        });
        later(2_100, () -> act().cast(arugal, arugal, SPELL_FIRE));
        later(7_100, () -> {
            GameObject focus = object(GO_ARUGAL_FOCUS);
            if (focus != null) {
                Doors.flash(map, focus, FOCUS_MS);
            }
        });
        later(12_100, () -> SpawnCommands.setVisible(world, map, arugal, false));
        later(12_600, this::callVoidwalkers);
    }

    private void callVoidwalkers() {
        for (float[] at : WALKER_SPAWNS) {
            Creature c = world.objectMgr.spawnCreature(NPC_VOIDWALKER, map.mapId, at[0], at[1], at[2], at[3],
                    world.scripts);
            c.temporarySummon = true;
            c.spawnX = WALKER_HOME[0];
            c.spawnY = WALKER_HOME[1];
            c.spawnZ = WALKER_HOME[2];
            map.add(c);
            map.scriptStage.summoned(c, 0);
            world.updateObjectVisibility(c);
            walkers.add(c);
        }
        followMs = 0;
    }

    /** The first one alive walks up and down the stairs, the others stay around it. */
    private void walkersFollow(int diffMs) {
        followMs -= diffMs;
        if (walkers.isEmpty() || followMs > 0) {
            return;
        }
        followMs = FOLLOW_MS;
        walkers.removeIf(c -> !c.alive());
        for (int i = 0; i < walkers.size(); i++) {
            Creature c = walkers.get(i);
            if (c.inCombat || c.evading || c.motion.type() == MotionMaster.HOME) {
                continue;
            }
            if (i > 0) {
                follow(c, walkers.getFirst(), Math.PI / 2 * i);
            } else if (c.motion.type() != MotionMaster.WAYPOINT) {
                c.scriptedMotion(MotionMaster.WAYPOINT, 0, world.objectMgr.waypoints.pathFor(0, NPC_VOIDWALKER));
                c.startOocMotion();
                c.nextUpdateMs = 0;
            }
        }
    }

    private static void follow(Creature c, Creature leader, double angle) {
        float x = leader.x + (float) Math.cos(leader.o + angle) * FOLLOW_DISTANCE;
        float y = leader.y + (float) Math.sin(leader.o + angle) * FOLLOW_DISTANCE;
        double left = Math.hypot(x - c.x, y - c.y);
        if (left > CLOSE_ENOUGH) {
            float speed = (float) Math.min(2 * UpdateBuilder.RUN, Math.max(UpdateBuilder.WALK, left * 1000 / FOLLOW_MS));
            c.motion.movePoint(x, y, leader.z, Float.NaN, speed);
            c.nextUpdateMs = 0;
        }
    }

    @Override
    protected void update(int diffMs) {
        escort();
        vincentFights();
        walkersFollow(diffMs);
    }
}
