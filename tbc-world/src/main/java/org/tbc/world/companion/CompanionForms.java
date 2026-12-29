package org.tbc.world.companion;

import org.tbc.world.entity.Creature;
import org.tbc.world.entity.Player;
import org.tbc.world.entity.Unit;
import org.tbc.world.map.GameMap;
import org.tbc.world.spell.AuraRemoval;
import org.tbc.world.world.Broadcaster;
import org.tbc.world.world.World;

/** What the form of a companion druid keeps it from. docs/features/companion-parity.md. */
public final class CompanionForms {
    private CompanionForms() {
    }

    /** Whether a companion can use {@code spell} without another form. It never changes form for a spell by itself. */
    public static boolean fits(World world, Player snap, Creature body, int spell) {
        return world.spells.rules.posture.companionError(snap, body.shapeshiftForm(), spell) == 0;
    }

    /** What the player hears about a spell it orders. An animal can leave its form for it, like a player. */
    static int refusal(World world, Player snap, Creature body, int spell) {
        return fits(world, snap, body, spell) ? 0
                : world.spells.rules.posture.companionError(snap, Unit.FORM_NONE, spell);
    }

    /** A second click on the form it is in ends it. */
    static boolean click(World world, Companion companion, Creature body, int spell) {
        if (companion.snapshot().clazz != Player.CLASS_DRUID || !body.hasAura(spell) || !AuraRemoval.isForm(world.spells, spell)) {
            return false;
        }
        leave(world, body, spell);
        return true;
    }

    /** Out of the form when {@code spell} does not fit it. */
    static void leaveFor(World world, Companion companion, Creature body, int spell) {
        if (!fits(world, companion.snapshot(), body, spell)) {
            body.auras.stream().map(Unit.Aura::spellId).filter(id -> AuraRemoval.isForm(world.spells, id)).findFirst()
                    .ifPresent(form -> leave(world, body, form));
        }
    }

    private static void leave(World world, Creature body, int form) {
        AuraRemoval.drop(world.spells, body, form,
                Broadcaster.nearbyAndSelfSink(world.mapOf(body), body, GameMap.VISIBILITY));
    }
}
