package org.tbc.world.world;

import org.tbc.common.WowBuffer;
import org.tbc.world.ai.EventAi.CastResult;
import org.tbc.world.ai.NpcEvents;
import org.tbc.world.entity.Creature;
import org.tbc.world.entity.Unit;
import org.tbc.world.map.GameMap;
import org.tbc.world.net.wow8606.Opcodes;
import org.tbc.world.net.wow8606.UpdateFields;
import org.tbc.world.spell.SpellCastPackets;
import org.tbc.world.spell.SpellCastTargets;
import org.tbc.world.spell.SpellEngine;

/**
 * SPELL_STATE_CASTING of a creature: it stands still behind a cast bar, neither hits nor starts another spell, and
 * the spell lands at the end, unless something interrupts it.
 */
final class NpcCastBar {
    private static final int HELPLESS = Unit.UNIT_FLAG_STUNNED | Unit.UNIT_FLAG_CONFUSED | Unit.UNIT_FLAG_FLEEING;

    private NpcCastBar() {
    }

    /** @param target null when the spell finds its own */
    static void start(World world, GameMap m, Creature c, Unit target, int spell, int castMs) {
        c.casting = new Creature.Casting(spell, target == null ? 0L : target.guid, world.nowMs() + castMs);
        c.castInterrupted = false;
        SpellCastTargets shown = target == null ? new SpellCastTargets() : SpellCastTargets.unit(target.guid);
        Broadcaster.nearby(m, c, GameMap.VISIBILITY, Opcodes.SMSG_SPELL_START,
                SpellCastPackets.encodeStart(c.guid, spell, 0, castMs, shown));
        if (rooted(world, c)) {
            CrowdControl.stand(world, m, c);
        }
    }

    /** It may not walk now. */
    static boolean rooted(World world, Creature c) {
        return c.busyCasting() && world.spells.rules.interrupts.rooted(c.castingSpell());
    }

    static void tick(World world, GameMap m, Creature c) {
        if (c.castInterrupted) {
            c.castInterrupted = false;
            NpcChannel.stop(world, m, c);
            stop(world, m, c);
        }
        if (rooted(world, c)) {
            CrowdControl.stand(world, m, c);
        }
        Creature.Casting cast = c.casting;
        if (cast == null) {
            return;
        }
        Unit target = cast.target() == 0L ? null : world.maps.unitByGuid(m, cast.target());
        if (!able(world, c, cast.spell()) || cast.target() != 0L && (target == null || !target.alive())) {
            stop(world, m, c);
            return;
        }
        if (world.nowMs() < cast.untilMs()) {
            return;
        }
        if (NpcCastCheck.finish(world, c, target == null ? c : target, cast.spell()) != CastResult.OK) {
            stop(world, m, c);
            return;
        }
        c.casting = null;
        NpcCastCheck.pay(world, m, c, cast.spell());
        CreatureCasts.finish(world, m, c, target, cast.spell());
    }

    /** Spell::cancel: SMSG_SPELL_FAILURE and SMSG_SPELL_FAILED_OTHER take the cast bar away. */
    static void stop(World world, GameMap m, Creature c) {
        Creature.Casting cast = c.casting;
        if (cast == null) {
            return;
        }
        c.casting = null;
        WowBuffer other = new WowBuffer(16);
        other.putPackedGuid(c.guid);
        other.putU32(cast.spell());
        WowBuffer failure = new WowBuffer(16);
        failure.putPackedGuid(c.guid);
        failure.putU32(cast.spell());
        failure.putU8(SpellEngine.SPELL_FAILED_INTERRUPTED);
        Broadcaster.nearby(m, c, GameMap.VISIBILITY, Opcodes.SMSG_SPELL_FAILURE, failure.array());
        Broadcaster.nearby(m, c, GameMap.VISIBILITY, Opcodes.SMSG_SPELL_FAILED_OTHER, other.array());
        NpcEvents.castInterrupted(c, world.maps.unitByGuid(m, c.victim), cast.spell(), new CreatureCasts(world, m));
    }

    private static boolean able(World world, Creature c, int spell) {
        return c.alive() && !c.evading && (c.getInt(UpdateFields.UNIT_FIELD_FLAGS) & HELPLESS) == 0
                && !NpcCastCheck.prevented(world, c, spell);
    }
}
