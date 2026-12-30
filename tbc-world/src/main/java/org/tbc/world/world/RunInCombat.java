package org.tbc.world.world;

import org.tbc.common.WowBuffer;
import org.tbc.world.Deviation;
import org.tbc.world.entity.CombatRun;
import org.tbc.world.entity.CombatRun.Change;
import org.tbc.world.entity.Player;
import org.tbc.world.map.GameMap;
import org.tbc.world.net.wow8606.MovementInfo;
import org.tbc.world.net.wow8606.Opcodes;

/**
 * Custom: a character in walk mode runs as long as it is in combat, and walks again after it. Walking is a state of the
 * client, so this tells the client to change over. docs/features/run-in-combat.md
 *
 * <p>Changes when: the rules for it change, or the way in which a client can be told.
 * <p>Works with: {@link SessionTicks} (asks every step), {@code MovementHandler} (tells how the client moves),
 * {@link CombatRun} (what is remembered).
 */
public final class RunInCombat {
    private static final int IN_THE_AIR = MovementInfo.MOVEFLAG_FALLING | MovementInfo.MOVEFLAG_JUMPING
            | MovementInfo.MOVEFLAG_FALLINGFAR;

    private RunInCombat() {
    }

    /** Every step of the world: notices the start and the end of a fight, and tells a client that stands still. */
    static void step(GameMap map, Player p) {
        CombatRun run = p.combatRun;
        if (p.inCombat != run.fighting) {
            run.fighting = p.inCombat;
            if (p.inCombat) {
                run.next = Deviation.RUN_IN_COMBAT.on() && run.wanted && walks(p) ? Change.RUN : Change.NONE;
            } else {
                run.next = run.walkedBefore ? Change.WALK : Change.NONE;
                run.walkedBefore = false;
            }
        }
        if (run.next != Change.NONE && (p.movement.moveFlags & MovementInfo.MOVEFLAG_MASK_MOVING_OR_TURN) == 0) {
            change(map, p, true);
        }
    }

    /** The client told how it moves; {@code opcode} says what changed. An answer now has the place where it is now. */
    public static void moved(GameMap map, Player p, int opcode) {
        CombatRun run = p.combatRun;
        if (opcode == Opcodes.MSG_MOVE_SET_WALK_MODE || opcode == Opcodes.MSG_MOVE_SET_RUN_MODE && run.next == Change.RUN) {
            // The player pressed the walk key.
            run.next = Change.NONE;
            run.walkedBefore = false;
        } else if (run.next != Change.NONE) {
            change(map, p, false);
        }
    }

    private static void change(GameMap map, Player p, boolean stands) {
        if ((p.movement.moveFlags & IN_THE_AIR) != 0 || Fright.steers(p) || p.taxiRide != null || p.teleportPending) {
            return;
        }
        CombatRun run = p.combatRun;
        boolean runs = run.next == Change.RUN;
        run.next = Change.NONE;
        run.walkedBefore = runs;
        if (walks(p) != runs) {
            return; // it does so already
        }
        p.movement.moveFlags ^= MovementInfo.MOVEFLAG_WALK_MODE;
        int opcode = runs ? Opcodes.MSG_MOVE_SET_RUN_MODE : Opcodes.MSG_MOVE_SET_WALK_MODE;
        WowBuffer how = new WowBuffer(64);
        p.movement.write(how, true, p.guid, p.movement.stime);
        if (stands) {
            WowBuffer who = new WowBuffer(9);
            who.putPackedGuid(p.guid);
            Broadcaster.toPlayer(p, runs ? Opcodes.SMSG_SPLINE_MOVE_SET_RUN_MODE
                    : Opcodes.SMSG_SPLINE_MOVE_SET_WALK_MODE, who.array());
            Broadcaster.nearby(map, p, GameMap.VISIBILITY, opcode, how.array());
        } else {
            Broadcaster.nearbyAndSelf(map, p, GameMap.VISIBILITY, opcode, how.array());
        }
    }

    private static boolean walks(Player p) {
        return (p.movement.moveFlags & MovementInfo.MOVEFLAG_WALK_MODE) != 0;
    }
}
