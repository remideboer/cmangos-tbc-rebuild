package org.tbc.world.spell;

import java.sql.Connection;
import java.sql.ResultSet;
import java.sql.Statement;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.ThreadLocalRandom;
import java.util.stream.IntStream;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.tbc.world.combat.Combat;
import org.tbc.world.combat.Relations;
import org.tbc.world.entity.Creature;
import org.tbc.world.entity.Entity;
import org.tbc.world.entity.Player;
import org.tbc.world.entity.Unit;
import org.tbc.world.map.GameMap;
import org.tbc.world.net.wow8606.UpdateFields;
import org.tbc.world.spell.SpellEngine.SpellInfo;

/**
 * Spells with more than one target (Spell::FillTargetMap): everyone around the caster or a spot, in a cone, in the
 * party, or a chain that jumps from one unit to the next. A spell without a row here has one target.
 *
 * <p>Changes when: the database can name the targets of a spell in another way, or a new shape is needed.
 * <p>Works with: {@link SpellEngine} and {@code CreatureCasts} (ask it at a cast), {@link PartyMembers} (the group),
 * {@link Relations} (friend or enemy), {@link SpellCastTargets} (the spot that was clicked), {@link SpellMods}
 * (talents for a wider area or more jumps).
 */
public final class AreaTargets {
    private static final Logger log = LoggerFactory.getLogger(AreaTargets.class);
    private static final int EFFECTS = 3;
    /** SpellTargetDefines.h. */
    private static final int UNIT_CASTER = 1;
    private static final int UNIT_ENEMY = 6;
    private static final int CASTER_DEST = 18;
    private static final int CASTER_SRC = 22;
    private static final int UNIT_CHAIN_HEAL = 45;
    private static final int FRIEND_AND_PARTY = 37;
    private static final int RAID_AND_CLASS = 61;
    private static final int RAID = 56;
    private static final int AT_TARGET = 53;
    private static final int FRIENDS_AT_CASTER = 30;
    private static final int FRIENDS_AT_DEST = 31;
    private static final Set<Integer> FOES_AT_CASTER = Set.of(15, 36);
    private static final Set<Integer> FOES_AT_DEST = Set.of(16);
    private static final Set<Integer> FOES_IN_CONE = Set.of(24, 54);
    /** Every creature that spell_script_target names: around the caster, around the spot, and in a cone. */
    private static final int NAMED_AT_CASTER = 7;
    private static final int NAMED_AT_DEST = 8;
    private static final int NAMED_IN_CONE = 60;
    private static final Set<Integer> NAMED = Set.of(NAMED_AT_CASTER, NAMED_AT_DEST, NAMED_IN_CONE);
    private static final Set<Integer> PARTY = Set.of(20, 33, 34);
    /** Targets of one unit: the one the caster chose. */
    private static final Set<Integer> CHOSEN = Set.of(UNIT_ENEMY, 21, 25, 35, UNIT_CHAIN_HEAL, 57);
    private static final Set<Integer> CHAINS = Set.of(UNIT_ENEMY, UNIT_CHAIN_HEAL);

    private static final int ATTR_EX2_CHAIN_FROM_CASTER = 0x1000;
    private static final int DMG_CLASS_MELEE = 2;
    private static final double JUMP_YARDS = 10;
    /** Radius index 28 means "unlimited"; CMaNGOS looks 200 yards far then. */
    private static final float UNLIMITED = 50_000f;
    private static final float UNLIMITED_SEARCH = 200f;
    private static final int DEFAULT_CONE = 60;
    /** Room for the combat reach of a large creature, which counts from its edge. */
    private static final double LARGEST_REACH = 30;

    /** One spell. Every array has a place for each of the three effects; {@code radius} is in yards. */
    public record Row(int[] a, int[] b, float[] radius, int[] chain, float[] multiplier, int maxTargets,
                      boolean chainFromCaster, boolean melee) {
        private boolean chains(int i) {
            return chain[i] > 1 && CHAINS.contains(a[i]);
        }

        private boolean spreads(int i) {
            return chains(i) || area(a[i]) || area(b[i]);
        }

        private static boolean area(int target) {
            return FOES_AT_CASTER.contains(target) || FOES_AT_DEST.contains(target) || FOES_IN_CONE.contains(target)
                    || NAMED.contains(target) || PARTY.contains(target) || target == FRIEND_AND_PARTY || target == RAID_AND_CLASS
                    || target == RAID || target == FRIENDS_AT_DEST || target == FRIENDS_AT_CASTER;
        }
    }

    /**
     * One unit and the effects that reach it (bit 0 to 2). {@code scale} shrinks the later jumps of a chain. A
     * {@code silent} hit is an effect without a unit, such as a trigger: it runs once, on the caster, and is not listed.
     */
    public record Hit(Unit unit, int mask, float scale, boolean silent) {
    }

    static final int ALL = 7;

    /** The effects of {@code mask} at one unit. Outside an {@code area}, some of them belong to the caster. */
    record Shot(Unit target, int mask, boolean area) {
        boolean has(int effect) {
            return (mask & 1 << effect) != 0;
        }

        Unit unit(SpellEngine e, int spell, int effect, Unit caster) {
            return area ? target : HunterTame.effectUnit(e, spell, effect, caster, target);
        }
    }

    /** VMapManager2::isInLineOfSight from a point to a unit. */
    @FunctionalInterface
    public interface Sight {
        boolean clear(float x, float y, float z, Unit unit);
    }

    record Point(float x, float y, float z) {
        static Point of(Unit u) {
            return new Point(u.x, u.y, u.z);
        }

        double to(Entity u) {
            return Math.sqrt(sq(x - u.x) + sq(y - u.y) + sq(z - u.z));
        }

        private static double sq(double d) {
            return d * d;
        }
    }

    private final Map<Integer, Row> rows = new HashMap<>();
    /** By first rank, as spell_cone stores them. */
    private final Map<Integer, Integer> cones = new HashMap<>();
    private final Map<Integer, Integer> firstRanks = new HashMap<>();
    private final Map<Integer, Float> partyAuras = new HashMap<>();
    /** The world sets it; without maps nothing is in the way. */
    public Sight sight = (x, y, z, unit) -> true;
    private Point source;
    private float scale = 1f;

    /** Ignores a spell with one target. */
    public void put(int spell, Row row) {
        if (IntStream.range(0, EFFECTS).anyMatch(row::spreads)) {
            rows.put(spell, row);
        }
    }

    /** How far the aura of its caster reaches the party. */
    public void putPartyAura(int spell, float yards) {
        partyAuras.put(spell, yards);
    }

    /** In yards; 0 for a spell that is no party aura. */
    float partyAura(int spell) {
        return partyAuras.getOrDefault(spell, 0f);
    }

    public void putCone(int spell, int degrees) {
        cones.put(spell, degrees);
    }

    public boolean covers(int spell) {
        return rows.containsKey(spell);
    }

    /** The amount after the jumps so far. */
    int scaled(int amount) {
        return scale == 1f ? amount : (int) (amount * scale);
    }

    /** Runs the effects of one hit with its share of the damage. */
    public void land(Hit hit, Runnable effects) {
        float before = scale;
        scale = hit.scale();
        try {
            effects.run();
        } finally {
            scale = before;
        }
    }

    /** What {@code cast} does around its caster happens around {@code spot}: the spell of a trap. */
    void from(Point spot, Runnable cast) {
        source = spot;
        try {
            cast.run();
        } finally {
            source = null;
        }
    }

    private Point around(Unit caster) {
        return source != null ? source : Point.of(caster);
    }

    /** Everyone the spell reaches, each once, in the order the client gets them. */
    public List<Hit> of(SpellEngine e, GameMap map, Unit caster, Unit chosen, SpellInfo sp, SpellCastTargets at) {
        Row row = rows.get(sp.id());
        List<SpellInfo> extras = e.extraEffectsOf(sp.id());
        Map<Unit, Integer> masks = new LinkedHashMap<>();
        Map<Unit, Float> scales = new HashMap<>();
        Map<List<Number>, List<Unit>> found = new HashMap<>();
        int silent = 0;
        for (int i = 0; i < EFFECTS; i++) {
            SpellInfo effect = i == 0 ? sp : extras != null && i <= extras.size() ? extras.get(i - 1) : null;
            if (effect == null || effect.effect() == 0) {
                continue;
            }
            // A patch of ground looks for its own units, for as long as it lies there.
            if (effect.effect() == SpellEngine.EFFECT_PERSISTENT_AREA_AURA || !aimsAtUnits(row, i)) {
                silent |= 1 << i;
                continue;
            }
            int index = i;
            // Effects with the same target share it, so a limit of two targets stuns and slows the same two.
            List<Unit> units = found.computeIfAbsent(
                    List.of(row.a[i], row.b[i], row.radius[i], row.chain[i]),
                    k -> units(e, map, caster, chosen, sp, row, index, at));
            float share = 1f;
            for (Unit unit : units) {
                masks.merge(unit, 1 << i, (x, y) -> x | y);
                scales.putIfAbsent(unit, share);
                share *= row.chains(i) ? (float) SpellMods.apply(caster, sp.id(),
                        SpellModifiers.SPELLMOD_EFFECT_PAST_FIRST, (double) row.multiplier[i]) : 1f;
            }
        }
        List<Hit> hits = new ArrayList<>();
        masks.forEach((unit, mask) -> hits.add(new Hit(unit, mask, scales.get(unit), false)));
        if (silent != 0) {
            hits.add(new Hit(caster, silent, 1f, true));
        }
        return hits;
    }

    /** The target block of SMSG_SPELL_GO: the spot that the server filled in. */
    public SpellCastTargets shown(int spell, Unit caster, Unit chosen, SpellCastTargets at) {
        Row row = rows.get(spell);
        SpellCastTargets out = at.copy();
        if (row.a[0] == CASTER_SRC) {
            Point middle = around(caster);
            out.source(middle.x, middle.y, middle.z);
        } else if (row.a[0] == CASTER_DEST) {
            out.dest(caster.x, caster.y, caster.z);
        } else if (row.a[0] == AT_TARGET) {
            out.dest(chosen.x, chosen.y, chosen.z);
        }
        return out;
    }

    private static boolean aimsAtUnits(Row row, int i) {
        return row.spreads(i) || row.a[i] == UNIT_CASTER || row.a[i] == 0 && row.b[i] == 0
                || CHOSEN.contains(row.a[i]) || CHOSEN.contains(row.b[i]);
    }

    private List<Unit> units(SpellEngine e, GameMap map, Unit caster, Unit chosen, SpellInfo sp, Row row, int i,
            SpellCastTargets at) {
        if (row.chains(i)) {
            return chain(e, map, caster, chosen, sp, row, i);
        }
        if (!row.spreads(i)) {
            return List.of(row.a[i] == UNIT_CASTER ? caster : chosen);
        }
        int target = Row.area(row.a[i]) ? row.a[i] : row.b[i];
        float radius = row.radius[i] > 0f ? SpellMods.radius(caster, sp.id(), row.radius[i]) : sp.maxRange();
        double reach = radius >= UNLIMITED ? UNLIMITED_SEARCH : radius;
        List<Unit> units;
        if (FOES_AT_CASTER.contains(target)) {
            units = foes(e, map, caster, sp, around(caster), reach);
        } else if (FOES_AT_DEST.contains(target)) {
            units = foes(e, map, caster, sp, dest(e, sp, row.a[i], caster, chosen, at), reach);
        } else if (FOES_IN_CONE.contains(target)) {
            units = foes(e, map, caster, sp, Point.of(caster), reach);
            units.removeIf(u -> !inCone(caster, u, reach, cone(sp.id())));
        } else if (NAMED.contains(target)) {
            units = e.rules.scriptTargets.creatures(map, caster, sp.id(), i, target == NAMED_AT_DEST
                    ? dest(e, sp, row.a[i], caster, chosen, at) : around(caster), reach);
            units.removeIf(u -> target == NAMED_IN_CONE && !inCone(caster, u, reach, cone(sp.id())));
        } else if (target == FRIENDS_AT_CASTER) {
            units = friends(e, map, caster, around(caster), reach);
            units.removeIf(u -> u != caster && !assists(e, caster, u));
        } else if (target == FRIENDS_AT_DEST) {
            units = friends(e, map, caster, dest(e, sp, row.a[i], caster, chosen, at), reach);
        } else if (target == FRIEND_AND_PARTY || target == RAID_AND_CLASS) {
            units = around(PartyMembers.of(chosen, target == RAID_AND_CLASS, map), chosen, reach);
            if (target == RAID_AND_CLASS) {
                units.removeIf(u -> classOf(u) != classOf(chosen));
            }
        } else {
            units = around(PartyMembers.of(caster, target == RAID, map), caster, reach);
        }
        if (row.maxTargets > 0 && units.size() > row.maxTargets) {
            Collections.shuffle(units, ThreadLocalRandom.current());
            return List.copyOf(units.subList(0, row.maxTargets));
        }
        return units;
    }

    private static int classOf(Unit unit) {
        Player character = ThreatModifiers.characterOf(unit);
        return character == null ? 0 : character.clazz;
    }

    private static List<Unit> around(List<Unit> party, Unit center, double radius) {
        List<Unit> out = new ArrayList<>(party);
        out.removeIf(u -> !u.alive() || u != center && (u.mapId != center.mapId
                || center.distance3d(u) - reach(u) - reach(center) > radius));
        return out;
    }

    private static Point dest(SpellEngine e, SpellInfo sp, int a, Unit caster, Unit chosen, SpellCastTargets at) {
        SpellDestinations.Place fixed = e.rules.destinations.of(sp.id());
        if (a == CASTER_DEST) {
            return Point.of(caster);
        }
        if (fixed != null) {
            return new Point(fixed.x(), fixed.y(), fixed.z());
        }
        return (at.mask & SpellCastTargets.DEST_LOCATION) != 0 ? new Point(at.destX, at.destY, at.destZ)
                : Point.of(chosen);
    }

    /** The radius of the first effect in yards, 0 when it has none. */
    public float radius(int spell) {
        Row row = rows.get(spell);
        return row == null ? 0f : row.radius[0];
    }

    /** SPELL_TARGETS_AOE_ATTACKABLE within {@code radius}; a creature counts from its edge for a player. */
    List<Unit> foes(SpellEngine e, GameMap map, Unit caster, SpellInfo sp, Point center, double radius) {
        boolean player = ThreatModifiers.characterOf(caster) != null;
        List<Unit> out = nearby(map, caster, center, radius);
        List<Unit> own = PartyMembers.of(caster, true, map);
        out.removeIf(u -> own.contains(u) || !hostile(e, caster, u) || e.rules.targets.castError(u, sp.id()) != 0
                || center.to(u) > radius + (player && !u.playerControlled() ? reach(u) : 0f)
                || !seen(sp, center, u));
        out.sort(Comparator.comparingDouble(center::to));
        return out;
    }

    static List<Unit> friends(SpellEngine e, GameMap map, Unit caster, Point center, double radius) {
        List<Unit> out = nearby(map, caster, center, radius);
        out.add(caster);
        out.removeIf(u -> hostile(e, caster, u) || center.to(u) > radius);
        return out;
    }

    /** Unit::CanAssistSpell: the other side of a player is no friend, nor is a bystander. */
    private static boolean assists(SpellEngine e, Unit caster, Unit unit) {
        return caster.playerControlled() == unit.playerControlled()
                && (e.rules.factions == null || e.rules.factions.isFriend(caster, unit));
    }

    private static List<Unit> nearby(GameMap map, Unit caster, Point center, double radius) {
        double range = Math.hypot(center.x() - caster.x, center.y() - caster.y) + radius + LARGEST_REACH;
        List<Unit> out = new ArrayList<>(map.nearbyCreatures(caster, range));
        out.addAll(map.nearbyPlayers(caster, range));
        // SetAOEImmune: totems are left out.
        out.removeIf(u -> u == caster || !u.alive() || u instanceof Creature c && c.totem);
        return out;
    }

    /** Unit::CanAttackSpell for an area: it never hits a bystander by accident. */
    private static boolean hostile(SpellEngine e, Unit caster, Unit target) {
        if (target instanceof Creature c && c.evading) {
            return false;
        }
        Player mine = ThreatModifiers.characterOf(caster);
        Player theirs = ThreatModifiers.characterOf(target);
        if (e.rules.factions == null) {
            return theirs == null || mine == null;
        }
        if (theirs == null) {
            return Relations.canAttack(caster, target, e.rules.factions);
        }
        if (mine == null) {
            return Relations.canAttack(caster, target, e.rules.factions)
                    && (caster.playerControlled() || e.rules.factions.isHostile(caster, target));
        }
        return mine.duelOpponent == target
                || mine.pvpFlagged && theirs.pvpFlagged && Relations.canAttack(caster, target, e.rules.factions);
    }

    private boolean seen(SpellInfo sp, Point from, Unit unit) {
        return SpellLosRules.ignoresLos(sp.id()) || sight.clear(from.x(), from.y(), from.z(), unit);
    }

    private int cone(int spell) {
        return cones.getOrDefault(firstRanks.getOrDefault(spell, spell), DEFAULT_CONE);
    }

    /** A negative angle is the cone behind the caster. The cone gets as high as half its length. */
    private static boolean inCone(Unit caster, Unit target, double radius, int degrees) {
        float arc = (float) Math.toRadians(Math.abs(degrees));
        boolean faced = degrees >= 0 ? Combat.hasInArc(caster, target, arc)
                : !Combat.hasInArc(caster, target, (float) (2 * Math.PI) - arc);
        double height = radius / 2 * Math.min(caster.distance2d(target), radius) / radius;
        return faced && caster.distance3d(target) - reach(caster) - reach(target) <= radius
                && Math.abs(target.z - caster.z) - reach(target) <= height;
    }

    /** SCHEME_CLOSEST_CHAIN and SCHEME_LOWEST_HP_CHAIN: each jump starts where the last one landed. */
    private List<Unit> chain(SpellEngine e, GameMap map, Unit caster, Unit chosen, SpellInfo sp, Row row, int i) {
        boolean heals = row.a[i] == UNIT_CHAIN_HEAL;
        int most = SpellMods.apply(caster, sp.id(), SpellModifiers.SPELLMOD_JUMP_TARGETS, row.chain[i]);
        double range = most * JUMP_YARDS;
        List<Unit> left;
        if (heals) {
            List<Unit> party = PartyMembers.of(caster, true, map);
            left = party.contains(chosen) ? around(party, chosen, range)
                    : friends(e, map, caster, Point.of(chosen), range);
        } else {
            left = foes(e, map, caster, sp, Point.of(row.chainFromCaster ? caster : chosen),
                    row.melee ? sp.maxRange() : range);
        }
        left.removeIf(u -> u == chosen || !heals && hiddenFrom(caster, u, map));
        List<Unit> out = new ArrayList<>(List.of(chosen));
        while (out.size() < most) {
            Unit last = out.getLast();
            Comparator<Unit> nearest = Comparator.comparingDouble(last::distance3d);
            Unit next = left.stream().filter(u -> last.distance3d(u) <= JUMP_YARDS && seen(sp, Point.of(last), u))
                    .min(heals ? Comparator.comparingDouble(AreaTargets::healthShare).thenComparing(nearest) : nearest)
                    .orElse(null);
            if (next == null) {
                break;
            }
            left.remove(next);
            out.add(next);
        }
        return out;
    }

    /** A pet or companion sees what its master sees. */
    private static boolean hiddenFrom(Unit caster, Unit unit, GameMap map) {
        Player master = caster instanceof Creature body ? PartyMembers.ownerOf(body, map) : null;
        return unit.separatedFrom(caster) && (master == null || unit.separatedFrom(master));
    }

    private static double healthShare(Unit u) {
        return (double) u.health() / Math.max(1, u.maxHealth());
    }

    private static float reach(Unit u) {
        return u.getFloat(UpdateFields.UNIT_FIELD_COMBATREACH);
    }

    /** An area for named creatures without a name reaches nobody by itself. */
    private static int[] known(int[] targets, boolean names) {
        return names ? targets : IntStream.of(targets).map(t -> NAMED.contains(t) ? 0 : t).toArray();
    }

    /** {@code radii} is SpellRadius.dbc: index to yards. Own query, so an export without these columns still loads. */
    void load(Connection c, Map<Integer, Float> radii, GroundAreas ground, Leaps leaps, SpellScriptTargets named) {
        try (Statement st = c.createStatement();
             ResultSet rs = st.executeQuery("SELECT Id, EffectImplicitTargetA1, EffectImplicitTargetA2, "
                     + "Effect1, Effect2, Effect3, EffectImplicitTargetA3, EffectImplicitTargetB1, EffectImplicitTargetB2, EffectImplicitTargetB3, "
                     + "EffectRadiusIndex1, EffectRadiusIndex2, EffectRadiusIndex3, EffectChainTarget1, "
                     + "EffectChainTarget2, EffectChainTarget3, DmgMultiplier1, DmgMultiplier2, DmgMultiplier3, "
                     + "MaxAffectedTargets, AttributesEx2, DmgClass FROM spell_template")) {
            while (rs.next()) {
                int[] index = three(rs, "EffectRadiusIndex");
                float[] radius = new float[EFFECTS];
                float[] multiplier = new float[EFFECTS];
                for (int i = 0; i < EFFECTS; i++) {
                    radius[i] = radii.getOrDefault(index[i], 0f);
                    multiplier[i] = rs.getFloat("DmgMultiplier" + (i + 1));
                }
                List<Integer> effects = List.of(rs.getInt("Effect1"), rs.getInt("Effect2"), rs.getInt("Effect3"));
                leaps.read(rs.getInt("Id"), effects, three(rs, "EffectImplicitTargetB"), radius);
                if (effects.get(0) == SpellEngine.EFFECT_APPLY_AREA_AURA_PARTY) {
                    putPartyAura(rs.getInt("Id"), radius[0]);
                }
                int patch = effects.indexOf(SpellEngine.EFFECT_PERSISTENT_AREA_AURA);
                if (patch >= 0) {
                    ground.put(rs.getInt("Id"), GroundAreas.Row.of(three(rs, "EffectImplicitTargetA")[patch],
                            three(rs, "EffectImplicitTargetB")[patch], radius));
                }
                boolean names = named.namesCreatures(rs.getInt("Id"));
                put(rs.getInt("Id"), new Row(known(three(rs, "EffectImplicitTargetA"), names),
                        known(three(rs, "EffectImplicitTargetB"), names),
                        radius, three(rs, "EffectChainTarget"), multiplier, rs.getInt("MaxAffectedTargets"),
                        (SpellTemplateLoader.sqlInt(rs, "AttributesEx2") & ATTR_EX2_CHAIN_FROM_CASTER) != 0,
                        rs.getInt("DmgClass") == DMG_CLASS_MELEE));
            }
            log.info("loaded area targets of {} spells", rows.size());
        } catch (Exception e) {
            log.warn("area targets not loaded, every spell hits one unit: {}", e.getMessage());
        }
        pairs(c, "SELECT Id, ConeDegrees FROM spell_cone", cones);
        pairs(c, "SELECT spell_id, first_spell FROM spell_chain", firstRanks);
    }

    private static void pairs(Connection c, String sql, Map<Integer, Integer> into) {
        try (Statement st = c.createStatement(); ResultSet rs = st.executeQuery(sql)) {
            while (rs.next()) {
                into.put(rs.getInt(1), rs.getInt(2));
            }
        } catch (Exception e) {
            log.warn("cones of area spells not loaded: {}", e.getMessage());
        }
    }

    private static int[] three(ResultSet rs, String column) throws java.sql.SQLException {
        int[] out = new int[EFFECTS];
        for (int i = 0; i < EFFECTS; i++) {
            out[i] = SpellTemplateLoader.sqlInt(rs, column + (i + 1));
        }
        return out;
    }
}
