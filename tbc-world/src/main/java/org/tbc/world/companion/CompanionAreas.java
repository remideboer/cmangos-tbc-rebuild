package org.tbc.world.companion;

import org.tbc.world.companion.role.CompanionRole;
import org.tbc.world.entity.Creature;
import org.tbc.world.entity.Player;
import org.tbc.world.entity.Unit;
import org.tbc.world.map.GameMap;
import org.tbc.world.spell.AreaTargets;
import org.tbc.world.spell.SpellCastTargets;
import org.tbc.world.spell.SpellEngine;
import org.tbc.world.spell.SpellInfo;
import org.tbc.world.world.World;

import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;

/**
 * When a companion uses an area spell without an order: never where it would wake an enemy that is not fighting, or end
 * a Polymorph or a Sap, and a blast or a patch only for more than one enemy. A tank uses those on a single enemy too.
 */
final class CompanionAreas {
    private CompanionAreas() {
    }

    static boolean wise(World world, Player owner, Creature prey, SpellInfo sp) {
        var rules = world.spells.rules;
        Creature body = owner.companion.worldBody();
        // Hellfire and Arcane Missiles: the blast is another spell than the channel.
        SpellInfo second = rules.channeled(sp.id())
                ? world.spells.catalog.info(world.spells.catalog.triggerSpellId(sp.id())) : null;
        boolean patch = rules.ground.covers(sp.id());
        if (!patch && !rules.area.covers(sp.id()) && (second == null || !rules.area.covers(second.id()))) {
            return true;
        }
        GameMap map = world.mapOf(body);
        Set<Unit> reached = new LinkedHashSet<>(rules.ground.foes(world.spells, map, body, prey, sp));
        addReached(world, map, body, prey, sp, reached);
        if (second != null) {
            addReached(world, map, body, prey, second, reached);
        }
        reached.removeIf(u -> !(u instanceof Creature) || u.playerControlled());
        if (reached.stream().anyMatch(u -> u != prey && letBe(world, (Creature) u))) {
            return false;
        }
        boolean blast = patch || sp.maxRange() <= 0f && hurts(world, second == null ? sp : second);
        return !blast || reached.size() > 1 || owner.companion.role() == CompanionRole.TANK;
    }

    private static void addReached(World world, GameMap map, Creature body, Creature prey, SpellInfo sp,
            Set<Unit> reached) {
        AreaTargets area = world.spells.rules.area;
        if (area.covers(sp.id())) {
            area.of(world.spells, map, body, prey, sp, SpellCastTargets.unit(prey.guid)).stream()
                    .filter(hit -> !hit.silent()).forEach(hit -> reached.add(hit.unit()));
        }
    }

    /** It is not in a fight, or something holds it that a blow ends. */
    private static boolean letBe(World world, Creature foe) {
        return !foe.inCombat || world.spells.rules.breaks.endsWithAnyBlow(foe);
    }

    private static boolean hurts(World world, SpellInfo sp) {
        List<SpellInfo> more = world.spells.catalog.extraEffectsOf(sp.id());
        return CompanionChannel.hurts(world, sp) || sp.effect() == SpellEngine.EFFECT_SCHOOL_DAMAGE
                || more != null && more.stream().anyMatch(e -> e.effect() == SpellEngine.EFFECT_SCHOOL_DAMAGE);
    }
}
