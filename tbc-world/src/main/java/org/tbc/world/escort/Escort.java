package org.tbc.world.escort;

import org.tbc.common.WowBuffer;
import org.tbc.world.ai.MotionMaster;
import org.tbc.world.ai.WaypointNode;
import org.tbc.world.combat.Relations;
import org.tbc.world.content.CreatureTemplate;
import org.tbc.world.dbscript.Doors;
import org.tbc.world.dbscript.MoveCommands;
import org.tbc.world.dbscript.ObjectActions;
import org.tbc.world.dbscript.SpawnCommands;
import org.tbc.world.entity.Creature;
import org.tbc.world.entity.GameObject;
import org.tbc.world.entity.Player;
import org.tbc.world.entity.Posture;
import org.tbc.world.entity.ReputationMgr;
import org.tbc.world.entity.Unit;
import org.tbc.world.map.GameMap;
import org.tbc.world.map.SurfaceQuery;
import org.tbc.world.net.wow8606.Opcodes;
import org.tbc.world.net.wow8606.UpdateBuilder;
import org.tbc.world.net.wow8606.UpdateFields;
import org.tbc.world.spell.GameObjectUse;
import org.tbc.world.world.Broadcaster;
import org.tbc.world.world.CreatureCasts;
import org.tbc.world.world.KillRewardService;
import org.tbc.world.world.World;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.function.Consumer;

/**
 * One NPC on its way with a player (CMaNGOS npc_escortAI): walks from point to point, stops, speaks, fights ambushes,
 * and knows how far it is. The quest fails when the NPC dies, or when nobody of the group is near it any more.
 *
 * <p>Changes when: every escort needs a new action, or one ends in another way. What a certain NPC does is in its
 * {@link EscortPlan}.
 * <p>Works with: {@link EscortPlan} (the way and the steps), {@link Escorts} (holds those of a map),
 * {@link MotionMaster} (walks), {@link SpawnCommands} (ambushes and helpers), {@link GameObjectUse} (cages and doors
 * on the way).
 */
public final class Escort {
    /** MAX_PLAYER_DISTANCE. */
    static final double MAX_PLAYER_DISTANCE = 66;
    /** MAX_PLAYER_DISTANCE of a follower. */
    static final double MAX_LEADER_DISTANCE = 100;
    static final int GENERIC_FRIENDLY = 35;
    private static final int LONG_STAY_MS = 600_000;
    private static final int VISIT_MS = 180_000;
    private static final int TELEPORT_VISUAL = 12_980;
    /** UNIT_FLAG_SPAWNING: nobody can attack it. */
    private static final int UNIT_FLAG_SPAWNING = 0x2;
    static final int START_DELAY_MS = 2_500;
    private static final double FOLLOW_YARDS = 4;
    private static final int CHECK_MS = 1_000;
    /** IsAtGroupRewardDistance. */
    private static final double GROUP_CREDIT_RANGE = 74;
    /** An ambusher that lost its prey leaves after this time. */
    static final int AMBUSH_LIFE_MS = 60_000;
    /** CreatureTypeFlags::CAN_ASSIST. */
    private static final int TYPE_FLAG_CAN_ASSIST = 0x1000;

    private static final class Later {
        int leftMs;
        final EscortPlan.Step then;
        final boolean always;

        Later(int leftMs, EscortPlan.Step then, boolean always) {
            this.leftMs = leftMs;
            this.then = then;
            this.always = always;
        }
    }

    final World world;
    final GameMap map;
    public final Creature npc;
    final EscortPlan plan;
    private long leader;
    private final List<WaypointNode> way;
    /** Of an NPC that follows; null when it leads. */
    private final Trail trail;
    private final List<Later> laters = new ArrayList<>();
    private final List<Creature> ambushers = new ArrayList<>();
    private final List<Creature> followers = new ArrayList<>();
    private EscortPlan.Step ambushOver = EscortPlan.NOTHING;
    private int reached;
    private int leftFor;
    private int checkMs = CHECK_MS;
    private boolean paused;
    private boolean fighting;
    private boolean leaving;
    private boolean over;
    private boolean hurt;
    private boolean beaten;
    private final int unitFlags;
    /** Those of the world that fight on its side for now. */
    private final List<Creature> allies = new ArrayList<>();
    private final int[] spellMs;
    private int wardSpell;
    private Consumer<Creature> ward = c -> { };
    /** For the steps of a plan that count something. */
    int count;

    Escort(World world, GameMap map, Creature npc, Player leader, EscortPlan plan, List<WaypointNode> way) {
        this.world = world;
        this.map = map;
        this.npc = npc;
        this.plan = plan;
        this.leader = leader.guid;
        this.way = way;
        spellMs = new int[plan.spells.size()];
        unitFlags = npc.getInt(UpdateFields.UNIT_FIELD_FLAGS);
        npc.unkillable |= plan.yields;
        trail = plan.goal == null ? null : new Trail(this);
    }

    void begin() {
        if (!plan.aside) {
            npc.npcFlags = 0;
            npc.setInt(UpdateFields.UNIT_NPC_FLAGS, 0);
        }
        if (plan.faction != 0) {
            faction(plan.faction);
        }
        npc.setInt(UpdateFields.UNIT_FIELD_FLAGS, npc.getInt(UpdateFields.UNIT_FIELD_FLAGS) & ~plan.exposed);
        show(UpdateFields.UNIT_NPC_FLAGS, UpdateFields.UNIT_FIELD_FLAGS);
        if (trail != null) {
            stand(Posture.UNIT_STAND_STATE_STAND);
            npc.scriptedMotion(MotionMaster.IDLE, 0, List.of());
            plan.start.run(this);
            return;
        }
        plan.start.run(this);
        if (plan.stays) {
            return;
        }
        after(START_DELAY_MS, e -> {
            npc.posture.applyStandState(Posture.UNIT_STAND_STATE_STAND);
            show(UpdateFields.UNIT_FIELD_BYTES_1);
            npc.motion.moveWaypointOnce(way);
            npc.motion.running(plan.runs);
            npc.scriptedMotion(MotionMaster.WAYPOINT, 0, way);
            npc.nextUpdateMs = 0;
        });
    }

    /** @return false when it is over */
    boolean tick(int diff) {
        if (!npc.alive() || !map.creatures.containsKey(npc.guid)) {
            if (!leaving) {
                fail();
                partWithAllies();
            }
            return false;
        }
        if (npc.inCombat && !fighting) {
            plan.aggro.run(this);
            for (int i = 0; i < spellMs.length; i++) {
                spellMs[i] = plan.spells.get(i).firstMs();
            }
        }
        if (fighting && !npc.inCombat) {
            if (plan.yields && !beaten) {
                giveUp();
                return !over;
            }
            plan.calm.run(this);
        }
        fighting = npc.inCombat;
        if (fighting) {
            fight(diff);
        }
        ambushEnds();
        timers(diff);
        if (!fighting && !leaving) {
            if (trail != null) {
                trail.tick(diff);
            } else if (!plan.stays) {
                follow();
            }
        }
        checkMs -= diff;
        if (checkMs <= 0 && !over && !leaving) {
            checkMs = CHECK_MS;
            if (!fighting && !paused && !accompanied() || plan.ordeal && !playerLives()) {
                giveUp();
            } else {
                assist();
            }
            followers.forEach(this::keepUp);
        }
        return !over;
    }

    private void fight(int diff) {
        if (!hurt && healthPct() <= plan.hurtPct) {
            hurt = true;
            plan.hurt.run(this);
            return;
        }
        for (int i = 0; i < spellMs.length; i++) {
            EscortPlan.Spell s = plan.spells.get(i);
            spellMs[i] -= diff;
            Unit at = s.onSelf() ? npc : foe();
            if (spellMs[i] <= 0 && at != null && healthPct() <= s.belowPct() && !npc.busyCasting()) {
                cast(at, s.id());
                spellMs[i] = s.againMs();
            }
        }
    }

    private void ambushEnds() {
        if (!ambushers.isEmpty() && ambushers.stream().noneMatch(c -> c.alive() && map.creatures.containsKey(c.guid))) {
            ambushers.clear();
            EscortPlan.Step then = ambushOver;
            ambushOver = EscortPlan.NOTHING;
            then.run(this);
        }
    }

    private void timers(int diff) {
        for (Later l : List.copyOf(laters)) {
            if (fighting && !l.always) {
                continue;
            }
            l.leftMs -= diff;
            if (l.leftMs <= 0) {
                laters.remove(l);
                l.then.run(this);
            }
        }
    }

    private void follow() {
        while (reached < npc.motion.lastReachedWaypoint() && !over) {
            reached++;
            plan.reached(reached).run(this);
            if (reached == way.size()) {
                plan.last.run(this);
                npc.scriptedMotion(MotionMaster.IDLE, 0, List.of());
                after(way.get(reached - 1).waitMs(), e -> finish());
            }
        }
        int next = npc.motion.walkingTo();
        if (next > leftFor && !over) {
            leftFor = next;
            plan.leaving(next).run(this);
        }
    }

    /** The last point: what is still to be told comes first. */
    private void finish() {
        if (over || leaving) {
            return;
        }
        if (paused || !laters.isEmpty()) {
            after(CHECK_MS, e -> finish());
            return;
        }
        despawn(0);
    }

    private boolean playerLives() {
        return player() != null && player().alive();
    }

    private boolean accompanied() {
        return plan.aside || (trail == null || guide() != null)
                && group().stream().anyMatch(p -> npc.distance2d(p) <= plan.leash());
    }

    /** AssistPlayerInCombat. */
    private void assist() {
        CreatureTemplate t = world.objectMgr.creature(npc.entry);
        if (fighting || t == null || (t.typeFlags() & TYPE_FLAG_CAN_ASSIST) == 0) {
            return;
        }
        map.nearbyCreatures(npc, plan.leash()).stream()
                .filter(c -> c != npc && c.inCombat && troublesPlayers(c) && Relations.canAttackNow(npc, c, world.factions))
                .filter(c -> world.surfaces().lineOfSight().canEngage(npc, c))
                .min(Comparator.comparingDouble(npc::distance2d)).ifPresent(c -> world.engage(npc, c));
    }

    /** It is after a player, or after somebody who fights for one. */
    private boolean troublesPlayers(Creature foe) {
        Unit prey = world.maps.unitByGuid(map, foe.victim);
        return prey != null && prey.holder() != null;
    }

    boolean hurries(Player p) {
        return npc.motion.scriptSpeed() > UpdateBuilder.WALK && group().contains(p);
    }

    private List<Player> group() {
        Player p = player();
        if (p == null) {
            return List.of();
        }
        return p.group == null ? List.of(p)
                : p.group.members.stream().filter(m -> map.players.containsKey(m.guid)).toList();
    }

    /** GetPlayerForEscort; null when the player is gone from the map. */
    public Player player() {
        return map.players.get(leader);
    }

    /** GetLeaderForFollower: when the player dies, somebody of the group near the NPC takes over. */
    Player guide() {
        Player p = player();
        if (p == null || p.alive()) {
            return p;
        }
        Player next = group().stream().filter(m -> m.alive() && npc.distance2d(m) <= MAX_LEADER_DISTANCE)
                .findFirst().orElse(null);
        if (next != null) {
            leader = next.guid;
        }
        return next;
    }

    // What a step can do

    /** The quest is done for the player and for the group nearby. */
    void complete() {
        ended();
        for (Player p : group()) {
            if (p.guid == leader || npc.distance2d(p) <= GROUP_CREDIT_RANGE) {
                world.content.scriptedQuests.decide(p, map, plan.quest, true, Broadcaster.sink(p));
            }
        }
    }

    void fail() {
        for (Player p : group()) {
            for (int slot = 0; slot < p.questLogId.length; slot++) {
                if (p.questLogId[slot] == plan.quest && p.questLogState[slot] == 0) {
                    world.content.scriptedQuests.decide(p, map, plan.quest, false, Broadcaster.sink(p));
                }
            }
        }
    }

    /** The player lost, or left. */
    private void giveUp() {
        fail();
        if (plan.stays) {
            settle();
        } else {
            partWithAllies();
            despawn(0);
        }
    }

    /** It can die again, and leave. */
    void ended() {
        npc.unkillable &= !plan.yields;
    }

    /** It is over, and the NPC is again as it was before the quest. */
    void settle() {
        if (npc.inCombat) {
            stopFighting();
        }
        partWithAllies();
        restoreFaction(npc);
        npc.setInt(UpdateFields.UNIT_FIELD_FLAGS, unitFlags);
        show(UpdateFields.UNIT_FIELD_FLAGS);
        offerQuests();
        over = true;
    }

    /** Whoever it called for this leaves; who was there already goes back to its post. */
    private void partWithAllies() {
        if (plan.yields || plan.stays) {
            company().forEach(c -> SpawnCommands.forcedDespawn(world, map, c,
                    plan.aside && c.inCombat ? AMBUSH_LIFE_MS : 0));
        }
        for (Creature c : allies) {
            if (c.alive()) {
                if (c.inCombat) {
                    world.enterEvadeMode(map, c, acts());
                }
                restoreFaction(c);
            }
        }
        allies.clear();
    }

    private void restoreFaction(Creature c) {
        c.scriptedFaction = false;
        c.restoreOriginalFaction();
        acts().show(c, UpdateFields.UNIT_FIELD_FACTIONTEMPLATE);
    }

    /** Whenever somebody casts this spell at one of those that the NPC called. */
    void ward(int spell, Consumer<Creature> then) {
        wardSpell = spell;
        ward = then;
    }

    void hitCompany(Creature who, int spell) {
        if (spell == wardSpell && company().contains(who)) {
            ward.accept(who);
        }
    }

    /** One of its company breathes its last; nobody killed it. */
    void dies(Creature who) {
        who.setHealth(0);
        KillRewardService.finishEffectDeath(world, map, who, null);
    }

    /** One of its company runs off and is gone after five seconds. */
    void hurry(Creature who, float x, float y, float z) {
        who.motion.running(true);
        who.motion.movePoint(x, y, z, Float.NaN, who.motion.scriptSpeed());
        who.nextUpdateMs = 0;
        SpawnCommands.forcedDespawn(world, map, who, 5_000);
    }

    /** Everyone alive that the NPC called. */
    List<Creature> company() {
        return map.scriptStage.summonsOf(npc).stream().filter(Creature::alive).toList();
    }

    /** It stops fighting where it stands, as badly hurt as it is, and is nobody's enemy any more. */
    void surrender() {
        beaten = true;
        faction(GENERIC_FRIENDLY);
        int left = npc.health();
        stopFighting();
        npc.setHealth(left);
        show(UpdateFields.UNIT_FIELD_HEALTH);
        for (Creature c : company()) {
            c.setFaction(GENERIC_FRIENDLY);
            acts().show(c, UpdateFields.UNIT_FIELD_FACTIONTEMPLATE);
            world.enterEvadeMode(map, c, acts());
        }
    }

    /** Everyone of this kind around it turns on the player too. */
    void rally(int entry, double range, int faction) {
        for (Creature c : map.nearbyCreatures(npc, range)) {
            if (c.entry == entry && c.alive() && player() != null) {
                c.setFaction(faction);
                c.scriptedFaction = true;
                acts().show(c, UpdateFields.UNIT_FIELD_FACTIONTEMPLATE);
                allies.add(c);
                world.engage(c, player());
            }
        }
    }

    /** Those who rallied run there and are gone; they come back after their respawn time. */
    void scatter(float x, float y, float z) {
        for (Creature c : allies) {
            if (c.alive()) {
                world.enterEvadeMode(map, c, acts());
                goAway(c, x, y, z);
            }
        }
        allies.clear();
    }

    /** A line to everyone; below zero is script_texts, above it broadcast_text. */
    void say(int text) {
        speak(npc, null, text);
    }

    /** Draws from {@code outOf}; a draw past the last line is silence. */
    void sayOneOf(int outOf, int... texts) {
        int i = random(outOf);
        if (i < texts.length) {
            speak(npc, foe(), texts[i]);
        }
    }

    private int healthPct() {
        return (int) (100L * npc.health() / Math.max(1, npc.maxHealth()));
    }

    int random(int bound) {
        return world.objectMgr.dbScriptData.random.applyAsInt(bound);
    }

    /** What it fights; null out of a fight. */
    Unit foe() {
        return npc.inCombat ? world.maps.unitByGuid(map, npc.victim) : null;
    }

    int foeEntry() {
        return foe() instanceof Creature c ? c.entry : 0;
    }

    /** A line to the player. */
    void tell(int text) {
        speak(npc, player(), text);
    }

    void speak(Creature who, Unit to, int text) {
        if (who != null) {
            acts().say(who, to, text);
        }
    }

    /** Someone else says something to the NPC. */
    void answer(int entry, double range, int text) {
        speak(nearest(entry, range), npc, text);
    }

    Creature nearest(int entry, double range) {
        return map.nearbyCreatures(npc, range).stream().filter(c -> c != npc && c.entry == entry && c.alive())
                .min(Comparator.comparingDouble(npc::distance2d)).orElse(null);
    }

    /** Somebody appears and does nothing yet. */
    Creature summon(int entry, float x, float y, float z, float o, int lifeMs) {
        Creature c = SpawnCommands.summon(world, map, entry, x, y, z, o, lifeMs);
        if (c != null) {
            c.setGuid(UpdateFields.UNIT_FIELD_CREATEDBY, npc.guid);
        }
        return c;
    }

    /** Somebody appears and goes for the NPC. */
    Creature ambush(int entry, float x, float y, float z, float o) {
        Creature c = summon(entry, x, y, z, o, AMBUSH_LIFE_MS);
        if (c != null) {
            ambushers.add(c);
            world.engage(c, npc);
        }
        return c;
    }

    /** The same, but it goes for the player. */
    Creature ambushPlayer(int entry, float x, float y, float z, float o) {
        Creature c = summon(entry, x, y, z, o, AMBUSH_LIFE_MS);
        if (c != null) {
            atPlayer(c);
        }
        return c;
    }

    /** Ambush at {@code away} yards from the NPC, on the ground there; the angle is that of the map. */
    Creature ambushNear(int entry, double away, double angle) {
        float x = (float) (npc.x + away * Math.cos(angle));
        float y = (float) (npc.y + away * Math.sin(angle));
        return ambush(entry, x, y, ground(x, y, npc.z), (float) (angle + Math.PI));
    }

    /** Ambush somewhere within {@code radius} of a place. */
    Creature ambushAround(int entry, float x, float y, float z, int radius) {
        float[] at = spotAround(new float[] {x, y, z}, radius);
        return ambush(entry, at[0], at[1], at[2], 0);
    }

    /** Somebody appears within {@code radius} of a place, until it dies. */
    Creature summonAround(int entry, float[] place, int radius) {
        float[] at = spotAround(place, radius);
        return summon(entry, at[0], at[1], at[2], 0, 0);
    }

    float[] spotAround(float[] place, int radius) {
        double angle = random(6284) / 1000.0;
        double away = radius * random(1001) / 1000.0;
        float x = (float) (place[0] + away * Math.cos(angle));
        float y = (float) (place[1] + away * Math.sin(angle));
        return new float[] {x, y, ground(x, y, place[2])};
    }

    void chasePlayer(Creature c) {
        if (c != null) {
            atPlayer(c);
        }
    }

    /** It goes for whoever of the group, or the NPC itself, is nearest. */
    void ambushNearest(int entry, float x, float y, float z, float o) {
        Creature c = summon(entry, x, y, z, o, AMBUSH_LIFE_MS);
        if (c != null) {
            Player p = group().stream().filter(Unit::alive).min(Comparator.comparingDouble(c::distance2d)).orElse(null);
            ambushers.add(c);
            if (p == null || c.distance2d(npc) <= c.distance2d(p)) {
                world.engage(c, npc);
            } else {
                world.engage(c, p);
            }
        }
    }

    void despawn(Creature c, int ms) {
        SpawnCommands.forcedDespawn(world, map, c, ms);
    }

    void freeOf(Creature c, int spell) {
        acts().removeAura(c, spell);
    }

    /** The player gets the credit for what this spell does. */
    void castByPlayer(int spell) {
        if (player() != null) {
            world.sendEventAiCast(map, player(), player(), spell);
        }
    }

    /** Objects of this kind go out; they come back after their respawn time. */
    void vanish(int entry, double range) {
        List.copyOf(map.gameObjects.values()).stream()
                .filter(o -> o.entry == entry && npc.distance2d(o) <= range)
                .forEach(o -> SpawnCommands.despawn(world, map, o));
    }

    /** While it is busy it answers no attack. */
    void busy(boolean busy) {
        npc.react = busy ? Creature.REACT_PASSIVE : Creature.REACT_AGGRESSIVE;
    }

    private float ground(float x, float y, float z) {
        return SurfaceQuery.resolveOrHint(world.surfaces().query(map.mapId, x, y, z, npc.inhabitType), z);
    }

    /** Somebody appears beside the NPC. */
    Creature join(int entry, int lifeMs) {
        float x = npc.x + 2;
        return summon(entry, x, npc.y, ground(x, npc.y, npc.z), npc.o, lifeMs);
    }

    /** When everyone of the ambush is dead or gone. */
    void whenAmbushOver(EscortPlan.Step then) {
        ambushOver = then;
    }

    /** When nobody of this kind is left around here. */
    void whenGone(int entry, EscortPlan.Step then) {
        after(CHECK_MS, e -> {
            if (nearest(entry, GROUP_CREDIT_RANGE) == null) {
                then.run(e);
            } else {
                whenGone(entry, then);
            }
        });
    }

    /** When everyone the NPC called is dead or gone. */
    void whenAlone(EscortPlan.Step then) {
        after(CHECK_MS, e -> {
            if (company().isEmpty()) {
                then.run(e);
            } else {
                whenAlone(then);
            }
        });
    }

    /** Everyone of these kinds that came for the talk turns on the NPC. */
    void turnHostile(int faction, int... entries) {
        for (int entry : entries) {
            for (Creature c : map.nearbyCreatures(npc, GROUP_CREDIT_RANGE)) {
                if (c.entry == entry && c.alive() && c.temporarySummon) {
                    c.setFaction(faction);
                    acts().show(c, UpdateFields.UNIT_FIELD_FACTIONTEMPLATE);
                    ambushers.add(c);
                    world.engage(c, npc);
                }
            }
        }
    }

    /** Somebody who already stands there loses its protection and fights the NPC. */
    void provoke(int entry, double range) {
        Creature c = nearest(entry, range);
        if (c != null) {
            c.setInt(UpdateFields.UNIT_FIELD_FLAGS,
                    c.getInt(UpdateFields.UNIT_FIELD_FLAGS) & ~EscortPlan.IMMUNE_TO_ALL);
            acts().show(c, UpdateFields.UNIT_FIELD_FLAGS);
            ambushers.add(c);
            world.engage(c, npc);
        }
    }

    /** Everyone of this kind that was summoned before now goes for the player. */
    void loose(int entry) {
        for (Creature c : map.nearbyCreatures(npc, GROUP_CREDIT_RANGE)) {
            if (c.entry == entry && c.alive() && c.temporarySummon) {
                atPlayer(c);
            }
        }
    }

    /** Somebody who can only watch until {@link #challenge}. */
    void wait(int entry, float x, float y, float z, float o) {
        Creature c = summon(entry, x, y, z, o, LONG_STAY_MS);
        if (c != null) {
            c.setInt(UpdateFields.UNIT_FIELD_FLAGS, c.getInt(UpdateFields.UNIT_FIELD_FLAGS) | UNIT_FLAG_SPAWNING);
            acts().show(c, UpdateFields.UNIT_FIELD_FLAGS);
        }
    }

    /** It is the turn of this one. */
    void challenge(int entry) {
        for (Creature c : company()) {
            if (c.entry == entry) {
                c.setInt(UpdateFields.UNIT_FIELD_FLAGS, c.getInt(UpdateFields.UNIT_FIELD_FLAGS) & ~UNIT_FLAG_SPAWNING);
                acts().show(c, UpdateFields.UNIT_FIELD_FLAGS);
                atPlayer(c);
            }
        }
    }

    /** Somebody teleports in and walks up. */
    Creature arrive(int entry, float x, float y, float z, float toX, float toY, float toZ) {
        Creature c = summon(entry, x, y, z, (float) Math.atan2(toY - y, toX - x), VISIT_MS);
        if (c != null) {
            acts().tryCast(c, c, TELEPORT_VISUAL);
            walk(c, toX, toY, toZ);
        }
        return c;
    }

    /** It goes the way that the world database has for its kind, with the scripts at its points. */
    void ownWay(Creature c) {
        List<WaypointNode> own = c == null ? List.of() : world.objectMgr.waypoints.pathFor(0, c.entry);
        if (!own.isEmpty()) {
            c.scriptedMotion(MotionMaster.WAYPOINT, 0, own);
            c.startOocMotion();
            c.nextUpdateMs = 0;
        }
    }

    private void atPlayer(Creature c) {
        ambushers.add(c);
        if (player() == null) {
            world.engage(c, npc);
        } else {
            world.engage(c, player());
        }
    }

    /** Its spell goes on until it stops by itself. */
    void stopCasting() {
        acts().stopCasting(npc);
    }

    void attackPlayer() {
        if (player() != null) {
            world.engage(npc, player());
        }
    }

    void stopFighting() {
        world.enterEvadeMode(map, npc, acts());
    }

    /** Everyone of this kind walks along from here. */
    void bring(int entry, double range) {
        map.nearbyCreatures(npc, range).stream().filter(c -> c.entry == entry && c.alive()).forEach(followers::add);
    }

    private void keepUp(Creature c) {
        double away = npc.distance2d(c);
        if (c.alive() && !c.inCombat && away > FOLLOW_YARDS) {
            double angle = Math.atan2(c.y - npc.y, c.x - npc.x);
            walk(c, (float) (npc.x + 2 * Math.cos(angle)), (float) (npc.y + 2 * Math.sin(angle)), npc.z);
        }
    }

    void walk(Creature c, float x, float y, float z) {
        if (c == null) {
            return;
        }
        c.motion.movePoint(x, y, z, Float.NaN, npc.motion.scriptSpeed());
        c.nextUpdateMs = 0;
    }

    /** It is a quest giver again where it stands now. */
    void offerQuests() {
        CreatureTemplate t = world.objectMgr.creature(npc.entry);
        npc.npcFlags = t == null ? 0 : t.npcFlags();
        npc.setInt(UpdateFields.UNIT_NPC_FLAGS, npc.npcFlags);
        show(UpdateFields.UNIT_NPC_FLAGS);
    }

    boolean alliance() {
        return player() != null && player().team == ReputationMgr.TEAM_ALLIANCE;
    }

    void dropAura(int spell) {
        acts().removeAura(npc, spell);
    }

    void castBy(Creature who, Unit target, int spell) {
        if (who != null && target != null) {
            acts().tryCast(who, target, spell);
        }
    }

    /** NPCs and monsters leave it alone. */
    void immuneToNpcs(boolean immune) {
        flag(Unit.UNIT_FLAG_IMMUNE_TO_NPC, immune);
    }

    void flag(int flag, boolean on) {
        int now = npc.getInt(UpdateFields.UNIT_FIELD_FLAGS);
        npc.setInt(UpdateFields.UNIT_FIELD_FLAGS, on ? now | flag : now & ~flag);
        show(UpdateFields.UNIT_FIELD_FLAGS);
    }

    /** Relay script of the world database. */
    void relay(int id) {
        acts().relay(npc, npc, id);
    }

    /** SetEscortPaused. */
    void pause() {
        if (trail != null) {
            trail.stop();
            return;
        }
        paused = true;
        MoveCommands.pause(map, npc, true);
    }

    void goOn() {
        if (trail != null) {
            trail.goOn();
            return;
        }
        paused = false;
        MoveCommands.pause(map, npc, false);
        npc.nextUpdateMs = 0;
    }

    void halt() {
        MoveCommands.halt(world, map, npc);
    }

    /** A follower that waits for something, or is where it wanted to go. */
    boolean waits() {
        return trail.stopped();
    }

    boolean arrived() {
        return trail.arrived();
    }

    /** It strolls around a place some yards from here. */
    void stray(int from, int to, float radius) {
        double angle = random(6284) / 1000.0;
        double away = from + random(to - from + 1);
        float x = (float) (npc.x + away * Math.cos(angle));
        float y = (float) (npc.y + away * Math.sin(angle));
        npc.motion.moveRandom(radius, x, y, ground(x, y, npc.z));
        npc.nextUpdateMs = 0;
    }

    /** Somebody who came for the talk walks off and is gone after four seconds. */
    void goAway(Creature c, float x, float y, float z) {
        if (c != null) {
            walk(c, x, y, z);
            SpawnCommands.forcedDespawn(world, map, c, 4_000);
        }
    }

    void whenBeside(double range, EscortPlan.Step then) {
        after(CHECK_MS, e -> {
            if (player() != null && npc.distance2d(player()) <= range) {
                then.run(e);
            } else {
                whenBeside(range, then);
            }
        });
    }

    /** It goes there and disappears. */
    void leaveBy(float x, float y, float z) {
        walk(npc, x, y, z);
        whenAt(x, y);
    }

    private void whenAt(float x, float y) {
        after(CHECK_MS, e -> {
            if (Math.hypot(npc.x - x, npc.y - y) <= 1) {
                despawn(0);
            } else {
                whenAt(x, y);
            }
        });
    }

    /** Heard around the NPC. */
    void sound(int sound) {
        WowBuffer b = new WowBuffer(12);
        b.putU32(sound);
        b.putU64(npc.guid);
        Broadcaster.nearby(map, npc, GameMap.VISIBILITY, Opcodes.SMSG_PLAY_OBJECT_SOUND, b.array());
    }

    void run(boolean run) {
        npc.motion.running(run);
    }

    /** Counts while the NPC is not in a fight. */
    void after(int ms, EscortPlan.Step then) {
        laters.add(new Later(ms, then, false));
    }

    /** Counts in a fight too. */
    void afterAll(int ms, EscortPlan.Step then) {
        laters.add(new Later(ms, then, true));
    }

    void faction(int id) {
        npc.setFaction(id);
        npc.scriptedFaction = true;
        show(UpdateFields.UNIT_FIELD_FACTIONTEMPLATE);
    }

    void stand(int state) {
        npc.posture.applyStandState(state);
        show(UpdateFields.UNIT_FIELD_BYTES_1);
    }

    void emoteBy(Creature who, int emote) {
        if (who != null) {
            acts().emote(who, emote);
        }
    }

    void emote(int emote) {
        acts().emote(npc, emote);
    }

    void cast(Unit target, int spell) {
        acts().tryCast(npc, target, spell);
    }

    void face(float o) {
        MoveCommands.face(map, npc, o);
    }

    void facePlayer() {
        Player p = player();
        if (p != null) {
            face((float) Math.atan2(p.y - npc.y, p.x - npc.x));
        }
    }

    void face(Creature who) {
        if (who != null) {
            face((float) Math.atan2(who.y - npc.y, who.x - npc.x));
        }
    }

    /** SetGoState on the nearest object of its kind. */
    void door(int entry, double range, boolean open) {
        GameObject go = object(entry, range);
        if (go != null) {
            Doors.set(map, go, open ? GameObjectUse.STATE_ACTIVE : GameObjectUse.STATE_READY);
        }
    }

    /** Players can use the nearest object of its kind, or not any more. */
    void unlock(int entry, double range, boolean usable) {
        GameObject go = object(entry, range);
        if (go != null) {
            ObjectActions.flag(map, go, GameObjectUse.GO_FLAG_NO_INTERACT, !usable);
        }
    }

    /** Objects that only a script brings appear for a while. */
    void appear(int entry, double range, int seconds) {
        List.copyOf(map.gameObjects.values()).stream()
                .filter(o -> o.entry == entry && !o.spawned && npc.distance2d(o) <= range)
                .forEach(o -> SpawnCommands.respawn(world, map, o, seconds));
    }

    void faceObject(int entry, double range) {
        GameObject go = object(entry, range);
        if (go != null) {
            face((float) Math.atan2(go.y - npc.y, go.x - npc.x));
        }
    }

    private GameObject object(int entry, double range) {
        return map.gameObjects.values().stream()
                .filter(o -> o.entry == entry && o.spawned && npc.distance2d(o) <= range)
                .min(Comparator.comparingDouble(npc::distance2d)).orElse(null);
    }

    /** ForcedDespawn: the escort is over, and the NPC comes back at its own place. */
    void despawn(int ms) {
        followers.forEach(c -> SpawnCommands.forcedDespawn(world, map, c, ms));
        followers.clear();
        leaving = true;
        ended();
        npc.post = null;
        SpawnCommands.forcedDespawn(world, map, npc, ms);
        if (plan.backAtOnce && ms == 0) {
            npc.respawnAtMs = world.nowMs();
        }
        over = ms == 0;
    }

    /** End: it stays where it is and nobody can fail any more. */
    void end() {
        npc.scriptedMotion(MotionMaster.IDLE, 0, List.of());
        npc.motion.moveIdle();
        over = true;
    }

    void show(Creature who, int... fields) {
        acts().show(who, fields);
    }

    /** What it goes on doing (UNIT_NPC_EMOTESTATE); 0 stops. */
    void pose(int emoteState) {
        npc.setInt(UpdateFields.UNIT_NPC_EMOTESTATE, emoteState);
        show(UpdateFields.UNIT_NPC_EMOTESTATE);
    }

    void show(int... fields) {
        acts().show(npc, fields);
    }

    private CreatureCasts acts() {
        return new CreatureCasts(world, map);
    }
}
