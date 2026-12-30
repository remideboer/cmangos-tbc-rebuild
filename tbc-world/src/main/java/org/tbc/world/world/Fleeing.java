package org.tbc.world.world;

import org.tbc.world.ai.MotionMaster;
import org.tbc.world.combat.CombatPackets;
import org.tbc.world.entity.Creature;
import org.tbc.world.entity.Unit;
import org.tbc.world.map.GameMap;
import org.tbc.world.net.wow8606.Opcodes;
import org.tbc.world.net.wow8606.UpdateBuilder;
import org.tbc.world.net.wow8606.UpdateFields;
import org.tbc.world.spell.AuraEngine;
import org.tbc.world.spell.SpellInfo;

/**
 * A creature in combat that carries UNIT_FLAG_FLEEING runs around in fright and does not fight: by a fear spell, or
 * by itself at low health. CMaNGOS Unit::SetFleeing, UnitAI::DoFlee and UnitAI::TimedFleeingEnded.
 */
public final class Fleeing {
    /** CreatureFamilyFleeDelay. */
    static final int PANIC_MS = 10_000;

    private Fleeing() {
    }

    /** Runs away by itself. @return false when something keeps it here */
    static boolean panic(World world, Creature c) {
        if (!c.alive() || !c.inCombat || c.evading || (c.getInt(UpdateFields.UNIT_FIELD_FLAGS)
                & (Unit.UNIT_FLAG_CONFUSED | Unit.UNIT_FLAG_FLEEING)) != 0) {
            return false;
        }
        for (Unit.Aura aura : c.auras) {
            SpellInfo sp = world.spells.catalog.info(aura.spellId());
            if (sp != null && sp.aura() == AuraEngine.SPELL_AURA_PREVENTS_FLEEING) {
                return false;
            }
        }
        c.control.setFleeing(true);
        c.panicUntilMs = world.nowMs() + PANIC_MS;
        return true;
    }

    /** @return true while the creature is running and may not fight */
    static boolean tick(World world, GameMap m, Creature c, Unit victim) {
        if (c.panicUntilMs != 0 && (!c.inCombat || world.nowMs() >= c.panicUntilMs)) {
            c.panicUntilMs = 0;
            if (c.control.fearAuraCount() == 0) {
                c.control.setFleeing(false);
                show(m, c, UpdateFields.UNIT_FIELD_FLAGS);
            }
        }
        boolean afraid = c.inCombat && (c.getInt(UpdateFields.UNIT_FIELD_FLAGS) & Unit.UNIT_FLAG_FLEEING) != 0;
        boolean running = c.motion.type() == MotionMaster.FLEE;
        if (afraid && !running) {
            start(world, m, c);
        } else if (!afraid && running) {
            end(world, m, c, victim);
        }
        return afraid;
    }

    /** A corpse is not afraid, and neither is what respawns from it. */
    static void dead(GameMap m, Creature c) {
        c.panicUntilMs = 0;
        if ((c.getInt(UpdateFields.UNIT_FIELD_FLAGS) & Unit.UNIT_FLAG_FLEEING) != 0) {
            c.control.setFleeing(false);
            show(m, c, UpdateFields.UNIT_FIELD_FLAGS);
        }
    }

    private static void start(World world, GameMap m, Creature c) {
        c.motion.moveFlee(c);
        dropTarget(world, m, c);
    }

    /** AbstractRandomMovementGenerator::Initialize. */
    static void dropTarget(World world, GameMap m, Creature c) {
        c.setGuid(UpdateFields.UNIT_FIELD_TARGET, 0L);
        show(m, c, UpdateFields.UNIT_FIELD_FLAGS, UpdateFields.UNIT_FIELD_TARGET, UpdateFields.UNIT_FIELD_TARGET + 1);
        if (c.victim != 0) {
            Broadcaster.nearby(m, c, GameMap.VISIBILITY, Opcodes.SMSG_ATTACKSTOP,
                    CombatPackets.encodeAttackStop(c.guid, c.victim, false));
        }
    }

    /** Back to the fight, from where it stands now. */
    static void end(World world, GameMap m, Creature c, Unit victim) {
        byte[] stop = c.motion.stop(c, world.surfaces());
        Broadcaster.nearby(m, c, GameMap.VISIBILITY, Opcodes.SMSG_MONSTER_MOVE, stop);
        if (!c.inCombat || victim == null || !victim.alive() || c.holdsBack) {
            c.startOocMotion();
            return;
        }
        c.setGuid(UpdateFields.UNIT_FIELD_TARGET, victim.guid);
        show(m, c, UpdateFields.UNIT_FIELD_TARGET, UpdateFields.UNIT_FIELD_TARGET + 1);
        if (c.strikes()) {
            Broadcaster.nearby(m, c, GameMap.VISIBILITY, Opcodes.SMSG_ATTACKSTART,
                    CombatPackets.encodeAttackStart(c.guid, victim.guid));
        }
        if (c.chases()) {
            c.motion.moveChase(victim);
        }
    }

    private static void show(GameMap m, Creature c, int... fields) {
        var update = UpdateBuilder.maybeCompress(UpdateBuilder.values(c, fields));
        Broadcaster.nearby(m, c, GameMap.VISIBILITY, update.opcode(), update.payload());
    }
}
