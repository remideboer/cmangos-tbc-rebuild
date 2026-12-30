package org.tbc.world.session;

import org.tbc.world.combat.AutoShot;
import org.tbc.world.combat.Combat;
import org.tbc.world.combat.MeleeReach;
import org.tbc.world.entity.Creature;
import org.tbc.world.entity.Player;
import org.tbc.world.map.GameMap;
import org.tbc.world.net.wow8606.Opcodes;
import org.tbc.world.net.wow8606.UpdateFields;
import org.tbc.world.world.World;

/**
 * The swings of a player at every step: main hand, off hand and Auto Shot, whether each is due, and why one fails.
 *
 * <p>Changes when: the time or the conditions of a swing of a player change.
 * <p>Works with: {@link MeleeReach} (can the blow reach), {@link AutoShot} (takes over at a distance), {@link World}
 * (carries the blow out).
 */
final class PlayerCombatTick {
    private PlayerCombatTick() {
    }

    private static void extraAttacks(WorldSession s, World world, Player player) {
        Creature c = meleeTarget(player, world);
        if (c != null && MeleeReach.canReachWithMeleeAttack(player, c)) {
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
        if (range != AutoShot.RANGE_SHOT && player.victim != 0 && isMainhandSwingDue(player, world.nowMs())) {
            Creature c = meleeTarget(player, world);
            if (c != null) {
                if (!MeleeReach.canReachWithMeleeAttack(player, c)) {
                    sendSwingError(s, Combat.SWING_ERROR_NOT_IN_RANGE);
                    retrySwingIn(player, world, Combat.SWING_ERROR_RETRY_MS);
                } else if (!MeleeReach.hasMeleeFacing(player, c)) {
                    sendSwingError(s, Combat.SWING_ERROR_BAD_FACING);
                    retrySwingIn(player, world, Combat.SWING_ERROR_RETRY_MS);
                } else {
                    player.lastSwingError = Combat.SWING_ERROR_NONE;
                    world.meleeHit(player, c);
                    player.lastMeleeMs = world.nowMs();
                }
            } else {
                Player opp = world.maps.playerByGuid(player.victim);
                if (opp != null && opp == player.duel.duelOpponent && opp.alive()) {
                    if (!MeleeReach.canReachWithMeleeAttack(player, opp)) {
                        sendSwingError(s, Combat.SWING_ERROR_NOT_IN_RANGE);
                        retrySwingIn(player, world, Combat.SWING_ERROR_RETRY_MS);
                    } else if (!MeleeReach.hasMeleeFacing(player, opp)) {
                        sendSwingError(s, Combat.SWING_ERROR_BAD_FACING);
                        retrySwingIn(player, world, Combat.SWING_ERROR_RETRY_MS);
                    } else {
                        player.lastSwingError = Combat.SWING_ERROR_NONE;
                        world.playerMeleeHit(player, opp);
                        player.lastMeleeMs = world.nowMs();
                    }
                }
            }
        }
        if (range != AutoShot.RANGE_SHOT && player.victim != 0 && player.hasOffhandWeapon()
                && player.lastOffhandMeleeMs + swingDelayMs(player, true) <= world.nowMs()) {
            Creature c = meleeTarget(player, world);
            if (c != null && MeleeReach.hasMeleeFacing(player, c)) {
                world.meleeHitOffhand(player, c);
                player.lastOffhandMeleeMs = world.nowMs();
            }
        }
        if (range != AutoShot.RANGE_MELEE) {
            AutoShot.repeat(world, player, s::send);
        }
    }

    static int swingDelayMs(Player player, boolean offhand) {
        int delay = player.getInt(UpdateFields.UNIT_FIELD_BASEATTACKTIME + (offhand ? 1 : 0));
        return delay > 0 ? delay : 2000;
    }

    /**
     * CMaNGOS isAttackReady(BASE): timer 0 means ready. We use {@code lastMeleeMs == 0} for the
     * armed-ready state from CombatHandler; after a hit {@code lastMeleeMs} is the
     * swing timestamp and the full weapon delay must elapse.
     */
    private static boolean isMainhandSwingDue(Player player, long nowMs) {
        if (player.lastMeleeMs == 0L) {
            return true;
        }
        return player.lastMeleeMs + swingDelayMs(player, false) <= nowMs;
    }

    static void retrySwingIn(Player player, World world, int ms) {
        long now = world.nowMs();
        player.lastMeleeMs = now - swingDelayMs(player, false) + ms;
        player.lastOffhandMeleeMs = now - swingDelayMs(player, true) + ms;
    }

    /** CMaNGOS Player::SendAttackSwingBadFacingAttack — only when the error changes. */
    static void sendSwingError(WorldSession s, int error) {
        Player player = s.player();
        if (error == player.lastSwingError) {
            return;
        }
        player.lastSwingError = error;
        if (error == Combat.SWING_ERROR_BAD_FACING) {
            s.send(Opcodes.SMSG_ATTACKSWING_BADFACING, new byte[0]);
        } else if (error == Combat.SWING_ERROR_NOT_IN_RANGE) {
            s.send(Opcodes.SMSG_ATTACKSWING_NOTINRANGE, new byte[0]);
        }
    }

    private static Creature meleeTarget(Player player, World world) {
        GameMap map = world.map(player.mapId, player.instanceId);
        Creature c = map.creatures.get(player.victim);
        if (c != null && c.alive()) {
            return c;
        }
        for (Creature near : map.nearbyCreatures(player, MeleeReach.meleeRange(player) + MeleeReach.MELEE_LEEWAY)) {
            if (near.victim == player.guid || player.victim == near.guid) {
                return near;
            }
        }
        return null;
    }
}
