package org.tbc.world.spell;

import org.tbc.common.WowBuffer;
import org.tbc.world.entity.AuraAnswers;
import org.tbc.world.entity.Creature;
import org.tbc.world.entity.Player;
import org.tbc.world.entity.Unit;
import org.tbc.world.net.wow8606.Opcodes;
import org.tbc.world.net.wow8606.UpdateBuilder;
import org.tbc.world.net.wow8606.UpdateFields;

import java.util.function.BiConsumer;

/** Auras that hurt whoever strikes their holder, such as Thorns (CMaNGOS Unit::DealMeleeDamage). */
public final class DamageShields {
    private DamageShields() {
    }

    /** Resolve send from the player in the hit (attacker first, else victim). */
    public static void proc(Unit victim, Unit attacker, DamageThreat threat) {
        BiConsumer<Integer, byte[]> send = playerSend(attacker);
        if (send == null) {
            send = playerSend(victim);
        }
        proc(victim, attacker, send, threat);
    }

    /**
     * After a damaging melee hit on {@code victim}, reflect each DAMAGE_SHIELD onto {@code attacker}.
     * Sends {@code SMSG_SPELLDAMAGESHIELD} (raw GUIDs) + attacker HEALTH when {@code send} is non-null.
     */
    public static void proc(Unit victim, Unit attacker, BiConsumer<Integer, byte[]> send) {
        proc(victim, attacker, send, new DamageThreat());
    }

    private static void proc(Unit victim, Unit attacker, BiConsumer<Integer, byte[]> send, DamageThreat threat) {
        if (victim == null || attacker == null || !attacker.alive()) {
            return;
        }
        for (AuraAnswers.DamageShield shield : victim.answers.damageShields()) {
            if (shield.amount() <= 0 || !attacker.alive()) {
                continue;
            }
            if (attacker.immunities.isImmuneToDamage(shield.schoolMask())) {
                if (send != null) {
                    send.accept(Opcodes.SMSG_SPELLORDAMAGE_IMMUNE,
                            PeriodicAuraTicks.encodeImmune(victim.guid, attacker.guid, shield.spellId()));
                }
                continue;
            }
            int before = attacker.health();
            attacker.setHealth(before - shield.amount());
            int dealt = before - attacker.health();
            if (attacker instanceof Creature c) {
                c.threatManager.add(victim, threat.of(victim, dealt, shield.spellId(), shield.schoolMask()));
            }
            if (send == null) {
                continue;
            }
            send.accept(Opcodes.SMSG_SPELLDAMAGESHIELD,
                    encode(victim.guid, attacker.guid, shield.spellId(), dealt, shield.schoolMask()));
            if (dealt > 0) {
                var hp = UpdateBuilder.maybeCompress(
                        UpdateBuilder.values(attacker, UpdateFields.UNIT_FIELD_HEALTH));
                send.accept(hp.opcode(), hp.payload());
            }
        }
    }

    private static BiConsumer<Integer, byte[]> playerSend(Unit u) {
        if (u instanceof Player p && p.session != null) {
            return p.session::send;
        }
        return null;
    }

    /** SMSG_SPELLDAMAGESHIELD — raw victim + attacker GUIDs, spellId, damage, schoolMask. */
    static byte[] encode(long victim, long attacker, int spellId, int damage, int schoolMask) {
        WowBuffer b = new WowBuffer(28);
        b.putU64(victim);
        b.putU64(attacker);
        b.putU32(spellId);
        b.putU32(damage);
        b.putU32(schoolMask);
        return b.array();
    }
}
