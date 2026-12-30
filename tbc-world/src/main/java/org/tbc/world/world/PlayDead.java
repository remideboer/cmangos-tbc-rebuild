package org.tbc.world.world;

import org.tbc.common.WowBuffer;
import org.tbc.world.ai.MotionMaster;
import org.tbc.world.combat.CombatPackets;
import org.tbc.world.entity.Creature;
import org.tbc.world.entity.Player;
import org.tbc.world.entity.Posture;
import org.tbc.world.entity.Unit;
import org.tbc.world.map.GameMap;
import org.tbc.world.net.wow8606.Opcodes;
import org.tbc.world.net.wow8606.UpdateFields;

/**
 * A creature that only seems to die (UnitAI::JustPreventedDeath). The fight goes on: it keeps its enemies, but does nothing,
 * and nobody can target it.
 */
public final class PlayDead {
    private static final int STAND_STATE_DEAD = 7;
    private static final int OUT_OF_REACH = Unit.UNIT_FLAG_IMMUNE_TO_NPC | Unit.UNIT_FLAG_UNINTERACTIBLE;

    private PlayDead() {
    }

    public static void lieDown(World world, GameMap map, Creature c, int sound) {
        NpcCastBar.stop(world, map, c);
        NpcChannel.stop(world, map, c);
        CrowdControl.release(world, map, c);
        DeathAuras.clear(world, map, c);
        CrowdControl.stand(world, map, c);
        c.motion.moveIdle();
        if (c.victim != 0) {
            Broadcaster.nearby(map, c, GameMap.VISIBILITY, Opcodes.SMSG_ATTACKSTOP,
                    CombatPackets.encodeAttackStop(c.guid, c.victim, false));
        }
        c.playsDead = true;
        c.react = Creature.REACT_PASSIVE;
        c.holdsBack = true;
        c.setGuid(UpdateFields.UNIT_FIELD_TARGET, 0L);
        c.setInt(UpdateFields.UNIT_FIELD_FLAGS, c.getInt(UpdateFields.UNIT_FIELD_FLAGS) | OUT_OF_REACH);
        c.posture.applyStandState(STAND_STATE_DEAD);
        Broadcaster.fields(map, c, UpdateFields.UNIT_FIELD_TARGET, UpdateFields.UNIT_FIELD_TARGET + 1,
                UpdateFields.UNIT_FIELD_HEALTH, UpdateFields.UNIT_FIELD_FLAGS, UpdateFields.UNIT_FIELD_BYTES_1);
        if (sound != 0) {
            WowBuffer b = new WowBuffer(4);
            b.putU32(sound);
            Broadcaster.nearby(map, c, GameMap.VISIBILITY, Opcodes.SMSG_PLAY_SOUND, b.array());
        }
        for (Player p : map.players()) {
            if (p.foeGuid() == c.guid) {
                world.spells.interruptAutoRepeat(p.guid);
            }
            if (p.engagedGuid == c.guid) {
                p.engagedGuid = 0;
            }
        }
        KillRewardService.stopAttackers(world, map, c);
    }

    public static void standUp(GameMap map, Creature c) {
        c.posture.applyStandState(Posture.UNIT_STAND_STATE_STAND);
        Broadcaster.fields(map, c, UpdateFields.UNIT_FIELD_BYTES_1, UpdateFields.UNIT_FIELD_HEALTH);
    }

    /** {@link #fightOn} for a body that nobody sees. */
    public static void forget(Creature c) {
        c.playsDead = false;
        c.react = Creature.REACT_AGGRESSIVE;
        c.setInt(UpdateFields.UNIT_FIELD_FLAGS, c.getInt(UpdateFields.UNIT_FIELD_FLAGS) & ~OUT_OF_REACH);
    }

    /** From now on it can be hit again; in a fight it goes for its victim. */
    public static void fightOn(World world, GameMap map, Creature c) {
        forget(c);
        Broadcaster.fields(map, c, UpdateFields.UNIT_FIELD_FLAGS);
        Unit victim = world.maps.unitByGuid(map, c.victim);
        if (c.inCombat && victim != null && c.motion.type() != MotionMaster.CHASE) {
            c.motion.moveChase(victim);
        }
    }
}
