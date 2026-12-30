package org.tbc.world.world;

import org.tbc.world.entity.Creature;
import org.tbc.world.entity.Player;
import org.tbc.world.entity.Unit;
import org.tbc.world.map.GameMap;
import org.tbc.world.net.wow8606.Opcodes;
import org.tbc.world.net.wow8606.UpdateBuilder;
import org.tbc.world.net.wow8606.UpdateFields;
import org.tbc.world.spell.DamageRage;
import org.tbc.world.spell.MeleeAbility;
import org.tbc.world.spell.SpellEngine;
import org.tbc.world.spell.SpellInfo;

import java.util.function.BiConsumer;

/**
 * Soul Link and Blessing of Sacrifice: a part of the damage goes to another unit. CMaNGOS Unit::DealDamage with
 * SPLIT_DAMAGE, from the one it was meant for: the bearer can die of it, and loses what ends by damage. It delays no
 * cast, and friends do not get into a fight by it.
 */
public final class SharedDamage {
    private SharedDamage() {
    }

    /** False when {@code bearer} is not on the map of {@code victim}. */
    public static boolean land(World world, GameMap map, Unit victim, Unit bearer, int spell, int damage, int school) {
        if (world.maps.unitByGuid(map, bearer.guid) != bearer) {
            return false;
        }
        BiConsumer<Integer, byte[]> toSet = Broadcaster.messageToSetSink(map, victim, bearer, GameMap.VISIBILITY);
        if (bearer.immunities.isImmuneToDamage(school)) {
            toSet.accept(Opcodes.SMSG_SPELLLOGMISS, MeleeAbility.encodeImmune(spell, victim.guid, bearer.guid));
            return true;
        }
        // Unit::DealDamageMods: it shows as absorbed, and the health stays.
        boolean spared = bearer instanceof Creature c && c.evading || bearer instanceof Player p && p.taxiRide != null;
        int taken = spared ? 0 : damage;
        toSet.accept(Opcodes.SMSG_SPELLNONMELEEDAMAGELOG, MeleeAbility.encodeDamageLog(bearer.guid, victim.guid,
                new SpellInfo(spell, SpellEngine.EFFECT_SCHOOL_DAMAGE, 0, school, 0, damage, damage, 0f),
                taken, damage - taken, 0, false));
        if (taken > 0) {
            hurt(world, map, victim, bearer, spell, taken, toSet);
        }
        return true;
    }

    private static void hurt(World world, GameMap map, Unit victim, Unit bearer, int spell, int damage,
            BiConsumer<Integer, byte[]> toSet) {
        SpellEngine spells = world.spells;
        int left = damage;
        if (bearer instanceof Player p) {
            if (!p.posture.isStanding()) {
                p.posture.stand();
            }
            if (damage >= p.health()) {
                left -= SpiritOfRedemption.spared(p, damage);
            }
        }
        spells.rules.endings.hurt(spells, bearer, left, spell);
        if (bearer instanceof Player p) {
            spells.rules.channels.shared(spells, p);
        }
        bearer.setHealth(bearer.health() - left);
        DamageRage.taken(victim, bearer, left);
        var health = UpdateBuilder.maybeCompress(UpdateBuilder.values(bearer, UpdateFields.UNIT_FIELD_HEALTH));
        toSet.accept(health.opcode(), health.payload());
        if (bearer.alive()) {
            return;
        }
        if (bearer instanceof Player p) {
            MeleeHitService.playerDied(world, map, null, p);
        } else {
            SpellHits.diedByScript(world, map, (Creature) bearer, null);
        }
    }
}
