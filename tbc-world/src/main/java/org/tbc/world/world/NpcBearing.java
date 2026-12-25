package org.tbc.world.world;

import org.tbc.world.ai.MotionMaster;
import org.tbc.world.dbscript.UnitCommands;
import org.tbc.world.entity.Creature;
import org.tbc.world.entity.Unit;
import org.tbc.world.map.GameMap;
import org.tbc.world.net.wow8606.UpdateBuilder;
import org.tbc.world.net.wow8606.UpdateFields;
import org.tbc.world.spell.AddonAuras;

/**
 * Creatures that wear auras from their spawn, or with a row in creature_addon or creature_template_addon: they get up to fight, and take their place, their
 * mount and their auras back when they are home again (HomeMovementGenerator → LoadCreatureAddon).
 */
public final class NpcBearing {
    private NpcBearing() {}

    /** The auras go on when the first player comes near: before the client gets to see the creature. */
    public static void settle(World world, GameMap m, Creature c) {
        if (!c.addonAurasDue || !c.alive()) {
            return;
        }
        c.addonAurasDue = false;
        if (c.pet || c.playerControlledPet) {
            return;
        }
        SheetDiff look = SheetDiff.of(c);
        AddonAuras.give(world.spells, m, c, world.nowMs());
        look.send(m);
    }

    static void tick(World world, GameMap m, Creature c) {
        if (c.addonRenew) {
            respawned(world, m, c);
        }
        settle(world, m, c);
        StealthDetection.tick(world, m, c);
        if (c.addon == null) {
            return;
        }
        if (c.inCombat && !c.outOfPose) {
            c.outOfPose = true;
            SheetDiff look = SheetDiff.of(c);
            c.addon.readyToFight(c);
            look.send(m);
        } else if (c.outOfPose && !c.inCombat && !c.evading && c.motion.type() != MotionMaster.HOME) {
            c.outOfPose = false;
            SheetDiff look = SheetDiff.of(c);
            c.addon.pose(c);
            look.send(m);
            c.addonAurasDue = true;
        }
    }

    /**
     * Back from the dead. What an aura did to its looks went with the respawn, so its auras start again; and a body
     * that never left the view of the client has to be told how it stands.
     */
    private static void respawned(World world, GameMap m, Creature c) {
        c.addonRenew = false;
        c.auras.stream().map(Unit.Aura::spellId).filter(c::wears).toList()
                .forEach(spell -> UnitCommands.removeAura(world, m, c, spell));
        c.addonAurasDue = true;
        if (c.addon == null) {
            return;
        }
        c.addon.pose(c);
        var look = UpdateBuilder.maybeCompress(UpdateBuilder.values(c, UpdateFields.UNIT_FIELD_MOUNTDISPLAYID,
                UpdateFields.UNIT_FIELD_FLAGS, UpdateFields.UNIT_FIELD_BYTES_1, UpdateFields.UNIT_FIELD_BYTES_2,
                UpdateFields.UNIT_NPC_EMOTESTATE));
        Broadcaster.nearby(m, c, GameMap.VISIBILITY, look.opcode(), look.payload());
    }
}
