package org.tbc.world.spell;

import org.tbc.world.entity.Creature;
import org.tbc.world.entity.Player;
import org.tbc.world.entity.Unit;
import org.tbc.world.map.GameMap;

import java.util.Collection;

/** Heals behind a cast bar that has not run out yet. See docs/features/companion-heals-underway.md. */
public final class HealsUnderway {
    private HealsUnderway() {
    }

    private record Cast(Unit healer, SpellEngine.SpellInfo heal, Unit aim, SpellCastTargets targets) {
    }

    /** What {@code healers} are about to heal {@code friend} for, without their gear and without a critical heal. */
    public static int on(SpellEngine eng, GameMap map, Collection<? extends Unit> healers, Unit friend) {
        int sum = 0;
        for (Unit healer : healers) {
            Cast cast = castOf(eng, map, healer);
            if (cast != null && cast.heal != null && cast.aim != null
                    && cast.heal.effect() == SpellEngine.EFFECT_HEAL && reaches(eng, map, cast, friend)) {
                sum += Math.max(0, (cast.heal.minDmg() + cast.heal.maxDmg()) / 2);
            }
        }
        return sum;
    }

    private static Cast castOf(SpellEngine eng, GameMap map, Unit healer) {
        if (healer instanceof Player p) {
            SpellCastBar.PendingCast cast = eng.castBar.of(p);
            return cast == null ? null : new Cast(p, cast.sp(), cast.target(), cast.targets());
        }
        Creature.Casting cast = healer instanceof Creature c ? c.casting : null;
        if (cast == null) {
            return null;
        }
        Unit aim = map.creatures.get(cast.target());
        return new Cast(healer, eng.info(cast.spell()), aim != null ? aim : map.players.get(cast.target()),
                SpellCastTargets.unit(cast.target()));
    }

    private static boolean reaches(SpellEngine eng, GameMap map, Cast cast, Unit friend) {
        if (!eng.rules.area.covers(cast.heal.id())) {
            return cast.aim == friend;
        }
        return eng.rules.area.of(eng, map, cast.healer, cast.aim, cast.heal, cast.targets).stream()
                .anyMatch(hit -> hit.unit() == friend);
    }
}
