package org.tbc.world.companion;

import org.tbc.world.companion.role.CompanionActionSelector;
import org.tbc.world.companion.role.CompanionRole;
import org.tbc.world.entity.Creature;
import org.tbc.world.entity.Player;
import org.tbc.world.spell.DummySpells;
import org.tbc.world.spell.SpellInfo;
import org.tbc.world.world.World;

import java.util.Comparator;
import java.util.List;
import java.util.Objects;
import java.util.Set;
import java.util.stream.Collectors;
import java.util.stream.Stream;

/**
 * A companion with the role Tank frees a healer: it taunts the enemy that goes for one.
 * docs/features/companion-healer-with-aggro.md
 *
 * <p>Changes when: a tank has to help others, or in another way.
 * <p>Works with: {@link CompanionBehavior} (asks it whom to fight), {@link CompanionActionSelector} (which taunt is
 * ready), {@link GroupTank} (the enemies around).
 */
final class TankRescue {
    /** How far a tank leaves its own enemies. */
    private static final float FETCHES = 20f;

    private TankRescue() {
    }

    /** The enemy to taunt first, or {@code target}. An order of the player goes first. */
    static long foe(World world, Player owner, Companion companion, Creature body, long target) {
        boolean ordered = owner.pet.victim != 0 && owner.pet.victim != owner.pet.assistVictim || companion.requestedSpellId() != 0;
        if (target == 0 || companion.role() != CompanionRole.TANK || ordered || companion.isCasting() || companion.castCooldownMs > 0) {
            return target;
        }
        SpellInfo taunt = CompanionActionSelector.taunt(world, owner).filter(sp -> !DummySpells.drawsAttackers(sp.id())).orElse(null);
        if (taunt == null) {
            return target;
        }
        float within = owner.pet.commandState == PetHandlerBar.COMMAND_STAY ? Math.max(5f, taunt.maxRange()) : FETCHES;
        Set<Long> healers = healers(owner).stream().map(h -> h.guid).collect(Collectors.toSet());
        return GroupTank.enemies(world.mapOf(body), body).stream()
                .filter(c -> healers.contains(c.victim) && body.distance2d(c) <= within && !companion.outOfReach.holds(world, body, c))
                .min(Comparator.comparingDouble(body::distance2d)).map(c -> c.guid).orElse(target);
    }

    /** Not for an enemy it already has, nor for another one while a healer needs the taunt. */
    static boolean worthTaunting(World world, Player owner, Creature prey) {
        Creature body = owner.companion.worldBody();
        List<Long> healers = healers(owner).stream().map(h -> h.guid).toList();
        return prey.victim != body.guid && (healers.contains(prey.victim)
                || GroupTank.enemies(world.mapOf(body), body).stream().noneMatch(c -> healers.contains(c.victim)));
    }

    /** Righteous Defense goes to the friend, not to the enemy. True when it was cast. */
    static boolean defends(World world, Player owner, Companion companion, Creature body) {
        if (companion.role() != CompanionRole.TANK || companion.castCooldownMs > 0 || companion.isCasting() || owner.session == null
                || companion.requestedSpellId() != 0 || owner.pet.reactState == PetHandlerBar.REACT_PASSIVE) {
            return false;
        }
        SpellInfo taunt = CompanionActionSelector.taunt(world, owner).filter(sp -> DummySpells.drawsAttackers(sp.id())).orElse(null);
        if (taunt == null) {
            return false;
        }
        List<Creature> foes = GroupTank.enemies(world.mapOf(body), body);
        for (Creature healer : healers(owner)) {
            if (foes.stream().anyMatch(c -> c.victim == healer.guid) && body.distance2d(healer) <= taunt.maxRange()
                    && !CompanionAllyCasts.castBlockedByWall(world, body, healer, taunt.id())) {
                CompanionAllyCasts.startOn(world, owner, body, healer, taunt);
                return true;
            }
        }
        return false;
    }

    private static List<Creature> healers(Player owner) {
        return Stream.of(owner.companions).filter(Objects::nonNull).filter(c -> c.role() == CompanionRole.HEALER)
                .map(Companion::worldBody).filter(b -> b != null && b.alive()).toList();
    }
}
