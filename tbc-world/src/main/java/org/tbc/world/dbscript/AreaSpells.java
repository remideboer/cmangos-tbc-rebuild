package org.tbc.world.dbscript;

import org.tbc.world.entity.Player;
import org.tbc.world.entity.Unit;
import org.tbc.world.map.GameMap;
import org.tbc.world.spell.SpellAreas;
import org.tbc.world.world.Broadcaster;
import org.tbc.world.world.World;

import java.util.Arrays;
import java.util.List;
import java.util.Objects;

/**
 * Player::UpdateZoneDependentAuras and UpdateAreaDependentAuras: spells that come by themselves in an area, such as the
 * Dragonmaw Illusion, and spells that end outside theirs.
 */
public final class AreaSpells {
    private static final int LOOK_EVERY_MS = 1_000;
    /** An aura without a meaning of its own, and the ones that do its work: the looks of a fel orc and their trust. */
    private static final int DRAGONMAW_ILLUSION = 40214;
    private static final List<Integer> DRAGONMAW_PARTS = List.of(40216, 42016);

    private AreaSpells() {
    }

    private record Place(int zone, int area) {
        boolean in(int wanted) {
            return wanted == 0 || wanted == zone || wanted == area;
        }

        /** The grid knows best; a dungeon without one is known by what the client says. */
        static Place of(World world, Player p) {
            int flag = world.terrain.area(p.mapId, p.x, p.y);
            int at = flag != 0 ? flag : p.zoneClient;
            int zone = world.areas.zoneId(at);
            return new Place(zone != 0 ? zone : p.zoneId, world.areas.areaId(at));
        }
    }

    /**
     * Looks once a second, but gives something only after a change of place, quests, health, gear or auras: who clicks such an
     * aura away is without it until then.
     */
    public static void step(World world, GameMap map, Player p) {
        if (world.nowMs() < p.areaLookMs) {
            return;
        }
        p.areaLookMs = world.nowMs() + LOOK_EVERY_MS;
        SpellAreas areas = world.spells.rules.areas;
        Place place = Place.of(world, p);
        int state = Objects.hash(p.mapId, place, p.rewardedQuests.size(), Arrays.hashCode(p.questLogId), p.alive(),
                p.gear.spells,
                areas.all().stream().flatMap(List::stream).mapToInt(r -> Math.abs(r.aura())).filter(p::hasAura).sum());
        if (state != p.areaState) {
            p.areaState = state;
            arrive(world, map, p, place);
            WornAuras.change(world, map, p, spell -> allowed(world, p, spell, place));
        }
        dragonmaw(world, map, p);
    }

    private static void arrive(World world, GameMap map, Player p, Place place) {
        SpellAreas areas = world.spells.rules.areas;
        for (Unit.Aura a : List.copyOf(p.auras)) {
            if (!allowed(world, p, a.spellId(), place)) {
                areas.end(world.spells, p, a.spellId(), Broadcaster.sink(p));
            }
        }
        for (List<SpellAreas.Row> rows : areas.all()) {
            int spell = rows.get(0).spell();
            if (p.alive() && !p.hasAura(spell) && rows.stream().anyMatch(r -> r.given() && fits(world, p, r, place))) {
                world.spells.rules.castOnSelf(world.spells, p, map, spell, world.nowMs());
            }
        }
    }

    private static void dragonmaw(World world, GameMap map, Player p) {
        boolean disguised = p.hasAura(DRAGONMAW_ILLUSION);
        for (int part : DRAGONMAW_PARTS) {
            if (disguised && !p.hasAura(part)) {
                world.spells.rules.castOnSelf(world.spells, p, map, part, world.nowMs());
            } else if (!disguised && p.hasAura(part)) {
                world.spells.rules.areas.end(world.spells, p, part, Broadcaster.sink(p));
            }
        }
    }

    /** SpellMgr::GetSpellAllowedInLocationError, for the two tables that name areas. */
    static boolean allowed(World world, Player p, int spell) {
        SpellAreas areas = world.spells.rules.areas;
        return areas.area(spell) == 0 && areas.of(spell).isEmpty() || allowed(world, p, spell, Place.of(world, p));
    }

    private static boolean allowed(World world, Player p, int spell, Place place) {
        SpellAreas areas = world.spells.rules.areas;
        List<SpellAreas.Row> rows = areas.of(spell);
        return place.in(areas.area(spell)) && (rows.isEmpty() || rows.stream().anyMatch(r -> fits(world, p, r, place)));
    }

    /** SpellArea::IsFitToRequirements. */
    private static boolean fits(World world, Player p, SpellAreas.Row row, Place place) {
        return place.in(row.area()) && (row.aura() == 0 || p.hasAura(Math.abs(row.aura())) == row.aura() > 0)
                && meets(world, p, row.who());
    }

    private static boolean meets(World world, Player p, SpellAreas.Who who) {
        if (who.condition() != 0) {
            return Conditions.met(world.objectMgr.dbScriptData, who.condition(), p, null);
        }
        return (who.gender() == SpellAreas.EITHER_GENDER || who.gender() == ScriptSpace.gender(p))
                && (who.raceMask() == 0 || (who.raceMask() & 1 << p.race - 1) != 0)
                && (who.questStart() == 0 || p.rewardedQuests.contains(who.questStart())
                        || who.alsoWhileActive() && Arrays.stream(p.questLogId).anyMatch(q -> q == who.questStart()))
                && (who.questEnd() == 0 || !p.rewardedQuests.contains(who.questEnd()));
    }
}
