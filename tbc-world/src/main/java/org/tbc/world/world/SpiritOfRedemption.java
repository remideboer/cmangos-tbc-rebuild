package org.tbc.world.world;

import org.tbc.world.dbscript.UnitCommands;
import org.tbc.world.entity.Player;
import org.tbc.world.map.GameMap;
import org.tbc.world.net.wow8606.UpdateBuilder;
import org.tbc.world.net.wow8606.UpdateFields;
import org.tbc.world.session.DeathHandler;
import org.tbc.world.spell.CastInterrupt;
import org.tbc.world.spell.TalentAuras;

import java.util.List;

/**
 * The talent of a priest (Unit::Kill, Aura::HandleSpiritOfRedemption): a deadly blow leaves a spirit that nobody can
 * hurt, that cannot move, and that heals for free until the spell ends. Only then the priest is dead. The equipment
 * suffers from the blow, not from the end.
 */
public final class SpiritOfRedemption {
    /** Unattackable, free holy spells and rooted; pacified, immune and dead at its end. */
    private static final List<Integer> OF_THE_SPIRIT = List.of(27792, 27795);

    private SpiritOfRedemption() {
    }

    /** Once per world step for every player. */
    public static void step(World world, Player p) {
        if (p.redemption == Player.Redemption.STRUCK) {
            rise(world, p);
        } else if (p.redemption == Player.Redemption.SPIRIT && !p.hasAura(TalentAuras.SPIRIT)) {
            fall(world, p);
        }
    }

    /** A fall kills a priest the same way; Cheat Death does not see it. */
    static int spared(Player p, int damage) {
        return p.spells.contains(TalentAuras.SPIRIT_OF_REDEMPTION) && p.deathWard != null ? p.deathWard.applyAsInt(damage) : 0;
    }

    /** Whoever leaves the world as a spirit leaves it dead (WorldSession::LogoutPlayer). */
    static void leaveWorld(World world, Player p) {
        if (p.redemption == Player.Redemption.NONE || p.session == null) {
            return;
        }
        fall(world, p);
        DeathHandler.repop(p.session, world);
    }

    private static void rise(World world, Player p) {
        GameMap map = world.mapOf(p);
        p.redemption = Player.Redemption.SPIRIT;
        CastInterrupt.stop(world.spells, p);
        p.posture.stand();
        DeathAuras.clear(world, p);
        DeathHandler.gearSuffers(p.session, p);
        MeleeHitService.haterLoses(world, map, null, p);
        TalentAuras.give(world.spells, map, p, TalentAuras.SPIRIT, 0, world.nowMs());
        OF_THE_SPIRIT.forEach(spell -> TalentAuras.give(world.spells, map, p, spell, 0, world.nowMs()));
        p.setHealth(p.maxHealth());
        show(map, p);
    }

    private static void fall(World world, Player p) {
        GameMap map = world.mapOf(p);
        p.redemption = Player.Redemption.NONE;
        if (p.ghost) {
            return;
        }
        UnitCommands.removeAura(world, map, p, TalentAuras.SPIRIT);
        OF_THE_SPIRIT.forEach(spell -> UnitCommands.removeAura(world, map, p, spell));
        p.setHealth(0);
        DeathHandler.killPlayer(p.session, world, false);
        show(map, p);
    }

    private static void show(GameMap map, Player p) {
        var life = UpdateBuilder.maybeCompress(UpdateBuilder.values(p, UpdateFields.UNIT_FIELD_HEALTH,
                UpdateFields.UNIT_FIELD_POWER1, UpdateFields.UNIT_FIELD_FLAGS));
        Broadcaster.nearbyAndSelf(map, p, GameMap.VISIBILITY, life.opcode(), life.payload());
    }
}
