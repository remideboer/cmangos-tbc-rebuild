package org.tbc.world.spell;

import org.tbc.common.WowBuffer;
import org.tbc.world.entity.Unit;
import org.tbc.world.net.wow8606.Opcodes;
import org.tbc.world.net.wow8606.UpdateFields;
import org.tbc.world.net.wow8606.UpdateBuilder;

import java.util.function.BiConsumer;

/**
 * Amplitude ticks for HoT / OBS health auras (CMaNGOS Aura::PeriodicTick).
 * Kept out of {@link SpellEngine} to respect the architecture line ratchet.
 */
final class PeriodicAuraTicks {
    private PeriodicAuraTicks() {
    }

    /**
     * SPELL_AURA_PERIODIC_HEAL — skip dead/full; ModifyHealth; SMSG_PERIODICAURALOG (amount only).
     */
    static void tickPeriodicHeal(Unit caster, Unit target, SpellEngine.SpellInfo sp,
                                 BiConsumer<Integer, byte[]> send) {
        if (!target.alive() || target.health() >= target.maxHealth()) {
            return;
        }
        int amount = (sp.minDmg() + sp.maxDmg()) / 2;
        if (amount <= 0) {
            return;
        }
        int before = target.health();
        target.setHealth(before + amount);
        int gained = target.health() - before;
        send.accept(Opcodes.SMSG_PERIODICAURALOG,
                encodePeriodicHealLog(target.guid, caster.guid, sp.id(), gained));
        var hp = UpdateBuilder.maybeCompress(UpdateBuilder.values(target, UpdateFields.UNIT_FIELD_HEALTH));
        send.accept(hp.opcode(), hp.payload());
    }

    /** SMSG_PERIODICAURALOG for PERIODIC_HEAL / OBS_MOD_HEALTH — amount only after auraId. */
    static byte[] encodePeriodicHealLog(long target, long caster, int spellId, int heal) {
        WowBuffer b = new WowBuffer(48);
        b.putPackedGuid(target);
        b.putPackedGuid(caster);
        b.putU32(spellId);
        b.putU32(1);
        b.putU32(AuraEngine.SPELL_AURA_PERIODIC_HEAL);
        b.putU32(heal);
        return b.array();
    }

    static byte[] encodePeriodicDamageLog(long target, long caster, SpellEngine.SpellInfo sp, int damage) {
        WowBuffer b = new WowBuffer(64);
        b.putPackedGuid(target);
        b.putPackedGuid(caster);
        b.putU32(sp.id());
        b.putU32(1);
        b.putU32(SpellEngine.SPELL_AURA_PERIODIC_DAMAGE);
        b.putU32(damage);
        b.putU32(sp.school());
        b.putU32(0);
        b.putU32(0);
        return b.array();
    }
}
