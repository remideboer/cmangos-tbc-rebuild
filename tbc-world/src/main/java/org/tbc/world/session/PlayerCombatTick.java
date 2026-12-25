package org.tbc.world.session;

import org.tbc.world.combat.AutoShot;
import org.tbc.world.combat.Combat;
import org.tbc.world.entity.Creature;
import org.tbc.world.entity.Player;
import org.tbc.world.world.World;

/** Player mainhand, offhand, and Auto Shot swings. Moved out of {@link WorldSession} so that file stays small. */
final class PlayerCombatTick {
    private PlayerCombatTick() {
    }

    private static void extraAttacks(WorldSession s, World world, Player player) {
        Creature c = s.meleeTarget(world);
        if (c != null && Combat.canReachWithMeleeAttack(player, c)) {
            player.useExtraAttacks(() -> {
                world.meleeHit(player, c);
                return c.alive();
            });
        }
    }

    static void swings(WorldSession s, World world) {
        Player player = s.player();
        if (player == null) {
            return;
        }
        // CMaNGOS Unit::UpdateMeleeAttackingState / IsNonMeleeSpellCasted: channel skips melee and Auto Shot.
        if (player.channeling) {
            player.repeat.lower();
            return;
        }
        if (player.extraAttacks() > 0 && player.victim != 0) {
            extraAttacks(s, world, player);
        }
        int range = AutoShot.switchRange(world, player, s::send);
        if (range != AutoShot.RANGE_SHOT && player.victim != 0 && s.isMainhandSwingDue(world.nowMs())) {
            Creature c = s.meleeTarget(world);
            if (c != null) {
                if (!Combat.canReachWithMeleeAttack(player, c)) {
                    s.sendSwingError(Combat.SWING_ERROR_NOT_IN_RANGE);
                    s.retrySwingIn(world, Combat.SWING_ERROR_RETRY_MS);
                } else if (!Combat.hasMeleeFacing(player, c)) {
                    s.sendSwingError(Combat.SWING_ERROR_BAD_FACING);
                    s.retrySwingIn(world, Combat.SWING_ERROR_RETRY_MS);
                } else {
                    player.lastSwingError = Combat.SWING_ERROR_NONE;
                    world.meleeHit(player, c);
                    player.lastMeleeMs = world.nowMs();
                }
            } else {
                Player opp = world.playerByGuid(player.victim);
                if (opp != null && opp == player.duelOpponent && opp.alive()) {
                    if (!Combat.canReachWithMeleeAttack(player, opp)) {
                        s.sendSwingError(Combat.SWING_ERROR_NOT_IN_RANGE);
                        s.retrySwingIn(world, Combat.SWING_ERROR_RETRY_MS);
                    } else if (!Combat.hasMeleeFacing(player, opp)) {
                        s.sendSwingError(Combat.SWING_ERROR_BAD_FACING);
                        s.retrySwingIn(world, Combat.SWING_ERROR_RETRY_MS);
                    } else {
                        player.lastSwingError = Combat.SWING_ERROR_NONE;
                        world.playerMeleeHit(player, opp);
                        player.lastMeleeMs = world.nowMs();
                    }
                }
            }
        }
        if (range != AutoShot.RANGE_SHOT && player.victim != 0 && player.hasOffhandWeapon()
                && player.lastOffhandMeleeMs + s.swingDelayMs(true) <= world.nowMs()) {
            Creature c = s.meleeTarget(world);
            if (c != null && Combat.hasMeleeFacing(player, c)) {
                world.meleeHitOffhand(player, c);
                player.lastOffhandMeleeMs = world.nowMs();
            }
        }
        if (range != AutoShot.RANGE_MELEE) {
            AutoShot.repeat(world, player, s::send);
        }
    }
}
