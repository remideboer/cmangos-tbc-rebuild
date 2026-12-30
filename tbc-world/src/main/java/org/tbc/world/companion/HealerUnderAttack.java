package org.tbc.world.companion;

import org.tbc.world.ai.MotionMaster;
import org.tbc.world.ai.Waypoint;
import org.tbc.world.companion.role.CompanionActionSelector;
import org.tbc.world.companion.role.CompanionRole;
import org.tbc.world.companion.role.HealRestraint;
import org.tbc.world.entity.Creature;
import org.tbc.world.entity.Player;
import org.tbc.world.entity.Unit;
import org.tbc.world.net.wow8606.UpdateBuilder;
import org.tbc.world.spell.SpellInfo;
import org.tbc.world.world.World;

import java.util.List;
import java.util.Optional;

/**
 * What a healer does when an enemy goes for it: Fade, then run to the tank and wait there until somebody takes the enemy
 * over. docs/features/companion-healer-with-aggro.md
 *
 * <p>Changes when: a healer has to answer an enemy that is after it in another way.
 * <p>Works with: {@link CompanionBehavior} (asks it first), {@link GroupTank} (to whom), {@link SafeSpot} (where),
 * {@link HealRestraint} (how much it heals meanwhile), {@link HealerPlace} (where it stands when nobody is after it).
 */
final class HealerUnderAttack {
    private static final int SEARCH_AGAIN_MS = 3_000;
    private static final float THERE = 1.5f;

    private HealerUnderAttack() {
    }

    /** Whether an enemy is after it, and who the tank is; before anything else is decided. */
    static void look(World world, Player owner, Companion companion, Creature body) {
        companion.hunters = List.of();
        companion.restraint = HealRestraint.NONE;
        companion.tank = null;
        boolean awake = companion.role() == CompanionRole.HEALER && owner.pet.reactState != PetHandlerBar.REACT_PASSIVE;
        List<Creature> foes = awake ? GroupTank.enemies(world.mapOf(body), body) : List.of();
        if (foes.isEmpty()) {
            companion.refuge = null;
            return;
        }
        companion.tank = GroupTank.of(owner, companion, body, foes);
        if (companion.requestedSpellId() == 0 && companion.orderedFoe == 0) {
            companion.hunters = foes.stream().filter(c -> c.victim == body.guid).toList();
        }
        if (companion.hunters.isEmpty()) {
            companion.refuge = null;
        } else if (companion.tank != null) {
            companion.restraint = HealRestraint.QUICK;
        }
    }

    /** With a tank to go to there is no need to run away, not even at the brink of death. */
    static boolean staysNearTank(World world, Player owner, Companion companion, Creature body) {
        return companion.role() == CompanionRole.HEALER && !companion.fleeing && body.inCombat && companion.tank != null
                && follows(owner) && (companion.hunters.isEmpty() || place(world, owner, companion, body) != null);
    }

    /** True when this step is used: it faded, or it is on its way. */
    static boolean answers(World world, Player owner, Companion companion, Creature body, int diff) {
        if (companion.hunters.isEmpty() || companion.isCasting()) {
            return false;
        }
        Optional<SpellInfo> fade = companion.castCooldownMs > 0 || owner.session == null ? Optional.empty()
                : CompanionActionSelector.fade(world, owner);
        if (fade.isPresent()) {
            CompanionAllyCasts.startOnItself(world, owner, body, fade.get());
            return true;
        }
        Waypoint to = follows(owner) && companion.tank != null ? place(world, owner, companion, body) : null;
        if (to == null) {
            return false;
        }
        HealerPlace.enter(world, owner, companion, body, hunter(companion, body));
        boolean walking = body.motion.type() == MotionMaster.POINT;
        if (Math.hypot(to.x() - body.x, to.y() - body.y) <= THERE) {
            if (walking) {
                CompanionBehavior.advanceChase(world, owner, body, diff);
            }
            return false;
        }
        companion.restraint = HealRestraint.RUNNING;
        if (CompanionAllyCasts.tryStartAllyHeal(world, owner, body)) {
            companion.onItsWay = false;
            return true;
        }
        if (!walking && companion.onItsWay) {
            // Something holds it up: here will do.
            companion.refuge = new Waypoint(body.x, body.y, body.z);
            return false;
        }
        if (!walking) {
            HealerPlace.halt(world, owner, body);
            companion.onItsWay = true;
            body.motion.movePoint(to.x(), to.y(), to.z(), Float.NaN, UpdateBuilder.RUN);
        }
        CompanionBehavior.advanceChase(world, owner, body, diff);
        return true;
    }

    /** It waits at the place: no walk to a friend, and no attack that binds the enemy more. */
    static boolean waits(Companion companion) {
        return !companion.hunters.isEmpty() && companion.refuge != null;
    }

    private static boolean follows(Player owner) {
        return owner.pet.commandState == PetHandlerBar.COMMAND_FOLLOW;
    }

    private static Creature hunter(Companion companion, Creature body) {
        return companion.hunters.stream().filter(c -> c.guid == body.victim).findFirst().orElse(companion.hunters.get(0));
    }

    private static Waypoint place(World world, Player owner, Companion companion, Creature body) {
        if (companion.refuge != null
                && SafeSpot.stillGood(world, owner, body, companion.refuge, companion.tank, companion.hunters)) {
            return companion.refuge;
        }
        if (world.nowMs() >= companion.noRefugeUntilMs) {
            companion.noRefugeUntilMs = world.nowMs() + SEARCH_AGAIN_MS;
            HealerPlace.halt(world, owner, body);
            companion.onItsWay = false;
            companion.refuge = SafeSpot.near(world, owner, body, companion.tank, companion.hunters);
        }
        return companion.refuge;
    }
}
