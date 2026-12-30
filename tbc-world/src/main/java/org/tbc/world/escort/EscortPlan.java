package org.tbc.world.escort;

import org.tbc.world.ai.WaypointNode;
import org.tbc.world.ai.WaypointStore;
import org.tbc.world.entity.Unit;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * What an NPC does after its quest was accepted: the way it goes, and the steps at the points of that way. Points
 * count from 1, as in script_waypoint and waypoint_path.
 *
 * <p>Changes when: a plan needs a new kind of step or property. How it is carried out is in {@link Escort}.
 * <p>Works with: {@link Escort} (carries it out), {@link WaypointStore} and {@link WaypointNode} (the way from the
 * database), {@link EscortBook} (finds it by quest).
 */
public final class EscortPlan {
    /** One moment of the story. */
    @FunctionalInterface
    public interface Step {
        void run(Escort e);
    }

    /** Is it where it wanted to go? */
    @FunctionalInterface
    interface Goal {
        boolean reached(Escort e);
    }

    static final Step NOTHING = e -> { };
    static final int IMMUNE_TO_NPC = Unit.UNIT_FLAG_IMMUNE_TO_NPC;
    static final int IMMUNE_TO_ALL = Unit.UNIT_FLAG_IMMUNE_TO_NPC | Unit.UNIT_FLAG_IMMUNE_TO_PLAYER;

    final int quest;
    private int sharedPath;
    /** What a follower is brought to; null for an NPC that leads the way itself. */
    Goal goal;
    /** It stays where it is: somebody to fight, or to defend. */
    boolean stays;
    /** Who the quest is about, when that is not the one who gives it; 0 = the giver. */
    int performer;
    /** At {@code hurtPct} it gives up; until then nothing kills it, and a fight that ends otherwise is lost. */
    boolean yields;
    /** The quest is done some other way, and the NPC goes on serving everybody. */
    boolean aside;
    /** How far the group may be away; 0 = as far as from any other. */
    private double leash;
    /** Over as soon as the player dies. */
    boolean ordeal;
    /** How near the NPC an object has to be used. */
    double objectRange = 10;
    boolean runs;
    boolean backAtOnce;
    int faction;
    /** Unit flags the NPC loses for the time of the escort. */
    int exposed;
    Step start = NOTHING;
    private final Map<Integer, Step> reached = new HashMap<>();
    private final Map<Integer, Step> leaving = new HashMap<>();
    Step aggro = NOTHING;
    int hurtPct;
    Step hurt = NOTHING;
    /** The fight ended without its death. */
    Step calm = NOTHING;
    Step last = NOTHING;
    boolean nearStart;
    private final Map<Integer, Step> used = new HashMap<>();
    int hitBySpell;
    Step hit = NOTHING;
    final List<Spell> spells = new ArrayList<>();
    private int firstPoint = 1;
    private int lastPoint = Integer.MAX_VALUE;

    /** A spell of its fights. {@code belowPct}: only when it has less health than this. */
    record Spell(int id, int firstMs, int againMs, boolean onSelf, int belowPct) {
    }

    private EscortPlan(int quest) {
        this.quest = quest;
    }

    static EscortPlan escort(int quest) {
        return new EscortPlan(quest);
    }

    /** The NPC follows the player; {@code there} once it is within {@code range} of somebody of this kind. */
    static EscortPlan follow(int quest, int entry, double range, Step there) {
        return follow(quest, e -> e.nearest(entry, range) != null, there);
    }

    static EscortPlan follow(int quest, Goal goal, Step there) {
        EscortPlan plan = new EscortPlan(quest).last(there);
        plan.goal = goal;
        return plan;
    }

    /** The NPC waits, fights and talks at its own place. */
    static EscortPlan stand(int quest) {
        EscortPlan plan = new EscortPlan(quest);
        plan.stays = true;
        return plan;
    }

    /** Somebody near the quest giver plays the part. */
    EscortPlan performedBy(int entry) {
        performer = entry;
        return this;
    }

    /** The first time a fight brings it to this share of its health it surrenders. */
    EscortPlan yields(int pct, Step step) {
        return yields(pct, NOTHING, step);
    }

    /** {@code before}: while those on its side are still there. */
    EscortPlan yields(int pct, Step before, Step step) {
        yields = true;
        return hurt(pct, e -> {
            before.run(e);
            e.surrender();
            step.run(e);
        });
    }

    EscortPlan aside() {
        aside = true;
        return this;
    }

    EscortPlan leash(double yards) {
        leash = yards;
        return this;
    }

    EscortPlan ordeal() {
        ordeal = true;
        return this;
    }

    /** waypoint_path id; without it the way is that of the NPC in script_waypoint. */
    EscortPlan path(int id) {
        sharedPath = id;
        return this;
    }

    /** Only these points of the way; they count from 1 again. */
    EscortPlan part(int from, int to) {
        firstPoint = from;
        lastPoint = to;
        return this;
    }

    EscortPlan running() {
        runs = true;
        return this;
    }

    /** Back at its place right after the last point, not after its respawn time. */
    EscortPlan backAtOnce() {
        backAtOnce = true;
        return this;
    }

    /** Creature::SetFactionTemporary, and the immunities it drops. */
    EscortPlan faction(int id, int exposed) {
        faction = id;
        this.exposed = exposed;
        return this;
    }

    EscortPlan start(Step step) {
        start = step;
        return this;
    }

    /** WaypointReached. */
    EscortPlan at(int point, Step step) {
        reached.put(point, step);
        return this;
    }

    /** WaypointStart: it sets off for this point. */
    EscortPlan towards(int point, Step step) {
        leaving.put(point, step);
        return this;
    }

    /** One of these when it gets into a fight. */
    EscortPlan battleCry(int... texts) {
        return aggro(e -> e.sayOneOf(texts.length, texts));
    }

    /** It gets into a fight. */
    EscortPlan aggro(Step step) {
        aggro = step;
        return this;
    }

    /** The first time a fight brings it to this share of its health. */
    EscortPlan hurt(int pct, Step step) {
        hurtPct = pct;
        hurt = step;
        return this;
    }

    EscortPlan calm(Step step) {
        calm = step;
        return this;
    }

    /** At the last point, however many there are. */
    EscortPlan last(Step step) {
        last = step;
        return this;
    }

    /** Only when the NPC stands at the first point of this way: it can start at several places. */
    EscortPlan nearStart() {
        nearStart = true;
        return this;
    }

    /** A player uses an object of this kind near the NPC. */
    EscortPlan used(int object, Step step) {
        used.put(object, step);
        return this;
    }

    /** The same for an object that stands farther off. */
    EscortPlan used(int object, double range, Step step) {
        objectRange = range;
        return used(object, step);
    }

    /** Somebody casts this spell at the NPC. */
    EscortPlan hitBy(int spell, Step step) {
        hitBySpell = spell;
        hit = step;
        return this;
    }

    /** At what it fights, first after {@code firstMs} and then every {@code againMs}. */
    EscortPlan casts(int spell, int firstMs, int againMs) {
        spells.add(new Spell(spell, firstMs, againMs, false, 100));
        return this;
    }

    EscortPlan castsOnSelf(int spell, int firstMs, int againMs) {
        spells.add(new Spell(spell, firstMs, againMs, true, 100));
        return this;
    }

    EscortPlan healsSelf(int spell, int belowPct, int againMs) {
        spells.add(new Spell(spell, 0, againMs, true, belowPct));
        return this;
    }

    /** How far the group may be away. */
    double leash() {
        return leash > 0 ? leash : goal == null ? Escort.MAX_PLAYER_DISTANCE : Escort.MAX_LEADER_DISTANCE;
    }

    List<WaypointNode> way(WaypointStore store, int entry) {
        if (stays) {
            return List.of();
        }
        List<WaypointNode> way = sharedPath == 0 ? store.escortPath(entry) : store.sharedPath(sharedPath);
        return way.size() < firstPoint ? List.of() : way.subList(firstPoint - 1, Math.min(lastPoint, way.size()));
    }

    Step reached(int point) {
        return reached.getOrDefault(point, NOTHING);
    }

    Step used(int object) {
        return used.getOrDefault(object, NOTHING);
    }

    Step leaving(int point) {
        return leaving.getOrDefault(point, NOTHING);
    }
}
