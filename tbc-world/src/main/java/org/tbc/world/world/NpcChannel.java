package org.tbc.world.world;

import org.tbc.world.dbscript.UnitCommands;
import org.tbc.world.entity.Creature;
import org.tbc.world.entity.Unit;
import org.tbc.world.map.GameMap;
import org.tbc.world.net.wow8606.UpdateFields;
import org.tbc.world.spell.SpellEngine;

/** An NPC that channels: the client draws the beam or the ritual from two fields for as long as they are set. */
public final class NpcChannel {
    private NpcChannel() {}

    public static void start(World world, GameMap map, Creature c, Unit target, SpellEngine.SpellInfo sp) {
        c.channelInCombat = c.inCombat || target.playerControlled();
        c.channelOver = false;
        c.channelBlows = 0;
        c.channelUntilMs = sp.durationMs() > 0 ? world.nowMs() + sp.durationMs() : Long.MAX_VALUE;
        show(world, map, c, target.guid, sp.id());
    }

    /** The time is up, the caster died or got into a fight, or the target of a fight is dead or gone. */
    public static void tick(World world, GameMap map, Creature c) {
        if (c.channelUntilMs == 0) {
            return;
        }
        if (!c.alive() || c.channelOver || c.inCombat && !c.channelInCombat || c.channelInCombat && lost(world, map, c)) {
            stop(world, map, c);
        } else {
            c.channelOver = world.nowMs() >= c.channelUntilMs;
        }
    }

    private static boolean lost(World world, GameMap map, Creature c) {
        Unit target = target(world, map, c);
        return target == null || !target.alive();
    }

    /** Whom it channels at; null when it does not channel. */
    public static Unit target(World world, GameMap map, Creature c) {
        return c.channelUntilMs == 0 ? null : world.unitByGuid(map, c.getGuid(UpdateFields.UNIT_FIELD_CHANNEL_OBJECT));
    }

    /** Unit::InterruptSpell(CURRENT_CHANNELED_SPELL): the channel and what it does to the caster and the target end. */
    public static void stop(World world, GameMap map, Creature c) {
        int spell = c.getInt(UpdateFields.UNIT_CHANNEL_SPELL);
        if (spell == 0) {
            return;
        }
        Unit target = target(world, map, c);
        c.channelUntilMs = 0;
        show(world, map, c, 0, 0);
        world.spells.rules.ground.remove(world.spells, c, spell);
        if (target != null && target != c && target.auras.stream()
                .anyMatch(a -> a.spellId() == spell && a.casterGuid() == c.guid)) {
            UnitCommands.removeAura(world, map, target, spell);
        }
        UnitCommands.removeAura(world, map, c, spell);
    }

    private static void show(World world, GameMap map, Creature c, long target, int spell) {
        c.setGuid(UpdateFields.UNIT_FIELD_CHANNEL_OBJECT, target);
        c.setInt(UpdateFields.UNIT_CHANNEL_SPELL, spell);
        new CreatureCasts(world, map).show(c, UpdateFields.UNIT_FIELD_CHANNEL_OBJECT,
                UpdateFields.UNIT_FIELD_CHANNEL_OBJECT + 1, UpdateFields.UNIT_CHANNEL_SPELL);
    }
}
