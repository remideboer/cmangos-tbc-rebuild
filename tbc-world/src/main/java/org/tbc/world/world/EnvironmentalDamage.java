package org.tbc.world.world;

import org.tbc.common.WowBuffer;
import org.tbc.world.combat.Resistance;
import org.tbc.world.entity.Player;
import org.tbc.world.map.GameMap;
import org.tbc.world.net.wow8606.Opcodes;
import org.tbc.world.net.wow8606.UpdateBuilder;
import org.tbc.world.net.wow8606.UpdateFields;
import org.tbc.world.session.DeathHandler;
import org.tbc.world.spell.SchoolAbsorbs;

/** Player::EnvironmentalDamage: hurt by the world itself, by nobody. */
final class EnvironmentalDamage {
    /** EnviromentalDamage, as the client knows them. The server's own FALL_TO_VOID goes out as a fall. */
    static final int EXHAUSTED = 0;
    static final int DROWNING = 1;
    static final int FALL = 2;
    static final int LAVA = 3;
    private static final int FIRE = 0x4;

    private EnvironmentalDamage() {
    }

    /** Only lava has a school: fire shields take it, and who is immune to fire feels nothing. */
    static void deal(World world, Player p, int type, int amount) {
        if (!p.alive() || p.gmMode || type == LAVA && p.isImmuneToDamage(FIRE)) {
            return;
        }
        int resisted = type == LAVA ? Resistance.resisted(Resistance.percent(null, p, FIRE, false), amount,
                1 - world.spells.missRoll.getAsDouble(), true) : 0;
        int absorbed = type == LAVA ? SchoolAbsorbs.consume(p, FIRE, amount - resisted) : 0;
        int damage = amount - resisted - absorbed;
        if (type != LAVA && damage >= p.health()) {
            damage -= SpiritOfRedemption.spared(p, damage);
        }
        GameMap map = world.map(p.mapId, p.instanceId);
        if (!p.isStanding()) {
            p.stand();
        }
        log(map, p, type, damage, absorbed, resisted);
        p.setHealth(p.health() - damage);
        var health = UpdateBuilder.maybeCompress(UpdateBuilder.values(p, UpdateFields.UNIT_FIELD_HEALTH));
        Broadcaster.nearbyAndSelf(map, p, GameMap.VISIBILITY, health.opcode(), health.payload());
        if (!p.alive()) {
            DuelService.interrupt(p);
            DeathHandler.killPlayer(p.session, world, type == FALL);
            MeleeHitService.haterLoses(world, map, null, p);
        }
    }

    static void log(GameMap map, Player p, int type, int damage, int absorbed, int resisted) {
        WowBuffer log = new WowBuffer(21);
        log.putU64(p.guid);
        log.putU8(type);
        log.putU32(damage);
        log.putU32(absorbed);
        log.putU32(resisted);
        Broadcaster.nearbyAndSelf(map, p, GameMap.VISIBILITY, Opcodes.SMSG_ENVIRONMENTALDAMAGELOG, log.array());
    }
}
