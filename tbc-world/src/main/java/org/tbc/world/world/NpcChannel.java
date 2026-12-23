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

    static void start(World world, GameMap map, Creature c, Unit target, SpellEngine.SpellInfo sp) {
        c.channelInCombat = c.inCombat;
        c.channelUntilMs = sp.durationMs() > 0 ? world.nowMs() + sp.durationMs() : Long.MAX_VALUE;
        show(world, map, c, target.guid, sp.id());
    }

    /** The time is up, or the caster died or got into a fight. */
    static void tick(World world, GameMap map, Creature c) {
        if (c.channelUntilMs != 0 && (!c.alive() || c.inCombat && !c.channelInCombat
                || world.nowMs() >= c.channelUntilMs)) {
            stop(world, map, c);
        }
    }

    /** Unit::InterruptSpell(CURRENT_CHANNELED_SPELL): the channel and what it does to the caster end. */
    public static void stop(World world, GameMap map, Creature c) {
        int spell = c.getInt(UpdateFields.UNIT_CHANNEL_SPELL);
        if (spell == 0) {
            return;
        }
        c.channelUntilMs = 0;
        show(world, map, c, 0, 0);
        UnitCommands.removeAura(world, map, c, spell);
    }

    private static void show(World world, GameMap map, Creature c, long target, int spell) {
        c.setGuid(UpdateFields.UNIT_FIELD_CHANNEL_OBJECT, target);
        c.setInt(UpdateFields.UNIT_CHANNEL_SPELL, spell);
        new CreatureCasts(world, map).show(c, UpdateFields.UNIT_FIELD_CHANNEL_OBJECT,
                UpdateFields.UNIT_FIELD_CHANNEL_OBJECT + 1, UpdateFields.UNIT_CHANNEL_SPELL);
    }
}
