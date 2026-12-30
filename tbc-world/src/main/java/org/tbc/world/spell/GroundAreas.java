package org.tbc.world.spell;

import org.tbc.common.WowBuffer;
import org.tbc.world.entity.Creature;
import org.tbc.world.entity.DynamicObject;
import org.tbc.world.entity.Guid;
import org.tbc.world.entity.Player;
import org.tbc.world.entity.Unit;
import org.tbc.world.map.GameMap;
import org.tbc.world.net.wow8606.Opcodes;
import org.tbc.world.net.wow8606.UpdateBuilder;
import org.tbc.world.net.wow8606.UpdateFields;
import org.tbc.world.spell.AreaTargets.Point;
import org.tbc.world.spell.effects.SummonEffects;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.atomic.AtomicInteger;

/**
 * Effect 27 (Spell::EffectPersistentAA, DynamicObject::Update): a patch of ground that burns, slows or heals whoever
 * stands on it, such as Consecration, Flamestrike and Blizzard. The aura comes with the first step onto the patch and
 * goes with the last.
 *
 * <p>Changes when: such a patch has to choose or treat its targets in another way.
 * <p>Works with: {@link DynamicObject} (the patch as the client sees it), {@link AreaTargets} (who stands on it),
 * {@link Channels} (a patch that ends with the channel), {@link AuraSlots} and {@link AuraRemoval} (the aura of who
 * stands on it).
 */
public final class GroundAreas {
    /** TARGET_LOCATION_CASTER_DEST: the patch lies at the feet of the caster. */
    private static final int CASTER_DEST = 18;
    /** Friends on the patch: at a spot, or at the patch itself. */
    private static final Set<Integer> FRIENDS = Set.of(29, 30, 31);

    /** One spell. {@code radius} has a place for each of the three effects, in yards. */
    public record Row(float[] radius, boolean atCaster, boolean friendly) {
        static Row of(int a, int b, float[] radius) {
            return new Row(radius, a == CASTER_DEST, FRIENDS.contains(b != 0 ? b : a));
        }
    }

    private static final class Area {
        private final DynamicObject patch;
        private final Unit caster;
        private final GameMap map;
        private final SpellInfo spell;
        private final boolean friendly;
        private final long placedMs;
        private final long untilMs;
        private final List<SpellInfo> effects = new ArrayList<>();
        private final Set<Unit> inside = new LinkedHashSet<>();
        private final Set<Long> viewers = new HashSet<>();

        private Area(DynamicObject patch, Unit caster, GameMap map, SpellInfo spell, boolean friendly, long nowMs,
                int lastsMs) {
            this.patch = patch;
            this.caster = caster;
            this.map = map;
            this.spell = spell;
            this.friendly = friendly;
            this.placedMs = nowMs;
            this.untilMs = nowMs + lastsMs;
        }

        private boolean by(Unit unit, int spellId) {
            return caster == unit && spell.id() == spellId;
        }

        /** The caster left the map, or the time is up. */
        private boolean over(long nowMs) {
            return nowMs >= untilMs || (caster instanceof Player ? map.players.get(caster.guid)
                    : map.creatures.get(caster.guid)) != caster;
        }
    }

    private final Map<Integer, Row> rows = new HashMap<>();
    private final List<Area> areas = new ArrayList<>();
    private final AtomicInteger nextGuid = new AtomicInteger();
    private Point aim;

    public void put(int spell, Row row) {
        rows.put(spell, row);
    }

    /** Blizzard, Consecration: a patch that is meant for enemies. */
    public boolean covers(int spell) {
        Row row = rows.get(spell);
        return row != null && !row.friendly();
    }

    /** The enemies that a patch of this spell at {@code target} would lie under. */
    public List<Unit> foes(SpellEngine e, GameMap map, Unit caster, Unit target, SpellInfo sp) {
        if (!covers(sp.id())) {
            return List.of();
        }
        float widest = 0f;
        for (float yards : rows.get(sp.id()).radius()) {
            widest = Math.max(widest, yards);
        }
        return e.rules.area.foes(e, map, caster, sp, Point.of(atCaster(sp.id()) ? caster : target),
                SpellMods.radius(caster, sp.id(), widest));
    }

    /** Whether a patch of an enemy of {@code unit} reaches this place. */
    public boolean burns(SpellEngine e, GameMap map, Unit unit, float x, float y) {
        return areas.stream().anyMatch(a -> !a.friendly && a.map == map && a.patch.radius > 0f
                && Math.hypot(a.patch.x - x, a.patch.y - y) <= a.patch.radius && !e.rules.friendly(a.caster, unit));
    }

    boolean atCaster(int spell) {
        Row row = rows.get(spell);
        return row != null && row.atCaster();
    }

    /** Where the cast in progress puts its patch; null = at its target. Returns the place that held before. */
    Point aim(Point at) {
        Point before = aim;
        aim = at;
        return before;
    }

    /** The spot on the ground that the cast in progress was aimed at, or null. */
    Point aimed() {
        return aim;
    }

    /** The patch lies here from now on, and takes effect at once. */
    public void place(SpellEngine e, Unit caster, Unit target, SpellInfo effect, long nowMs) {
        SpellInfo spell = e.catalog.info(effect.id());
        Row row = rows.get(effect.id());
        Point at = aim != null ? aim : Point.of(target == null || atCaster(effect.id()) ? caster : target);
        List<SpellInfo> extras = e.catalog.extraEffectsOf(effect.id());
        int index = extras == null ? 0 : Math.max(0, extras.indexOf(effect) + 1);
        float radius = row == null ? 0f : SpellMods.radius(caster, effect.id(), row.radius()[index]);
        if (spell == null || row == null || e.effectMap == null || nowMs <= 0) {
            SummonEffects.persistentAreaAura(caster, effect.id(), at.x(), at.y(), at.z(), radius);
            return;
        }
        // Hurricane and Frost Trap have two effects on the same patch.
        Area area = areas.stream().filter(a -> a.by(caster, spell.id()) && a.placedMs == nowMs).findFirst().orElse(null);
        if (area == null) {
            SummonEffects.persistentAreaAura(caster, spell.id(), at.x(), at.y(), at.z(), radius);
            DynamicObject patch = caster.lastDynObject();
            patch.guid = Guid.HIGH_DYNAMICOBJECT | nextGuid.incrementAndGet();
            patch.setInt(UpdateFields.DYNAMICOBJECT_CASTTIME, (int) nowMs);
            area = new Area(patch, caster, e.effectMap, spell, row.friendly(), nowMs,
                    e.combo.durationMs(e, spell, caster));
            areas.add(area);
        }
        area.effects.add(effect);
    }

    /** The patch of this spell, or 0. */
    long guidOf(Unit caster, int spell) {
        return areas.stream().filter(a -> a.by(caster, spell)).mapToLong(a -> a.patch.guid).findFirst().orElse(0L);
    }

    /** A cast at the patch of this spell; null when there is none. */
    public SpellCastTargets aimedAt(Unit caster, int spell) {
        Point patch = placeOf(caster, spell);
        if (patch == null) {
            return null;
        }
        SpellCastTargets at = new SpellCastTargets();
        at.dest(patch.x(), patch.y(), patch.z());
        return at;
    }

    Point placeOf(Unit caster, int spell) {
        return areas.stream().filter(a -> a.by(caster, spell)).map(a -> new Point(a.patch.x, a.patch.y, a.patch.z))
                .findFirst().orElse(null);
    }

    /** Unit::RemoveDynObject: the channel behind the patch stopped. */
    public void remove(SpellEngine e, Unit caster, int spell) {
        for (Area area : List.copyOf(areas)) {
            if (area.by(caster, spell)) {
                end(e, area);
            }
        }
    }

    void update(SpellEngine e, long nowMs) {
        for (Area area : List.copyOf(areas)) {
            if (area.over(nowMs)) {
                end(e, area);
            } else {
                show(area);
                step(e, area, nowMs);
            }
        }
    }

    private void step(SpellEngine e, Area area, long nowMs) {
        Point center = new Point(area.patch.x, area.patch.y, area.patch.z);
        List<Unit> now = area.patch.radius <= 0f ? List.of() : area.friendly
                ? AreaTargets.friends(e, area.map, area.caster, center, area.patch.radius)
                : e.rules.area.foes(e, area.map, area.caster, area.spell, center, area.patch.radius);
        for (Unit unit : List.copyOf(area.inside)) {
            if (!now.contains(unit)) {
                leave(e, area, unit);
            }
        }
        for (Unit unit : now) {
            if (!area.inside.contains(unit)) {
                enter(e, area, unit, nowMs);
            }
        }
    }

    private static void enter(SpellEngine e, Area area, Unit unit, long nowMs) {
        List<SpellInfo> effects = area.effects.stream()
                .filter(effect -> !e.rules.immunity.stops(e, area.caster, unit, effect)).toList();
        if (effects.isEmpty()) {
            return;
        }
        area.inside.add(unit);
        int before = unit.health();
        int spell = area.spell.id();
        effects.forEach(effect -> AuraLanding.land(e, area.caster, unit, effect, nowMs));
        int total = (int) (area.untilMs - area.placedMs);
        unit.auras.replaceAll(a -> a.spellId() != spell ? a : new Unit.Aura(spell, total, a.stacks(), a.mechanic(),
                area.untilMs, a.amplitudeMs(), a.nextTickAtMs(), a.casterGuid()));
        AuraSlots.sendApply(unit, area.caster, spell, total, (int) (area.untilMs - nowMs),
                (op, payload) -> broadcast(area.map, unit, op, payload));
        effects.forEach(effect -> AuraStatPackets.send(unit, effect,
                (op, payload) -> broadcast(area.map, unit, op, payload)));
        if (area.caster instanceof Player player && unit instanceof Creature creature) {
            e.rules.scripts.struck(player, creature, before, spell);
        }
    }

    /** Another patch of the same spell may still reach the unit; then the aura stays. */
    private void leave(SpellEngine e, Area area, Unit unit) {
        area.inside.remove(unit);
        int spell = area.spell.id();
        if (unit.hasAura(spell) && areas.stream().noneMatch(a -> a.spell.id() == spell && a.inside.contains(unit))) {
            AuraRemoval.drop(e, unit, spell, (op, payload) -> broadcast(area.map, unit, op, payload));
        }
    }

    private void end(SpellEngine e, Area area) {
        areas.remove(area);
        List.copyOf(area.inside).forEach(unit -> leave(e, area, unit));
        WowBuffer guid = new WowBuffer(8);
        guid.putU64(area.patch.guid);
        for (long viewer : area.viewers) {
            Player player = area.map.players.get(viewer);
            if (player != null && player.session != null) {
                player.session.send(Opcodes.SMSG_GAMEOBJECT_DESPAWN_ANIM, guid.array());
                player.session.send(Opcodes.SMSG_DESTROY_OBJECT, guid.array());
            }
        }
    }

    /** Whoever comes near sees it too; the client itself forgets a patch that is out of range. */
    private static void show(Area area) {
        for (Player player : area.map.players()) {
            boolean near = Point.of(player).to(area.patch) <= GameMap.VISIBILITY;
            if (player.session != null && near && area.viewers.add(player.guid)) {
                var create = UpdateBuilder.maybeCompress(UpdateBuilder.createDynamicObject(area.patch));
                player.session.send(create.opcode(), create.payload());
            }
        }
    }

    /** SendMessageToSet: the unit, when it is a player, and everyone around it. */
    static void broadcast(GameMap map, Unit unit, int opcode, byte[] payload) {
        Set<Player> viewers = new LinkedHashSet<>(map.nearbyPlayers(unit, GameMap.VISIBILITY));
        if (unit instanceof Player self) {
            viewers.add(self);
        }
        for (Player viewer : viewers) {
            if (viewer.session != null) {
                viewer.session.send(opcode, payload);
            }
        }
    }
}
