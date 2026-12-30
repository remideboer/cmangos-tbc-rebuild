package org.tbc.world.spell;

import org.tbc.common.WowBuffer;
import org.tbc.world.combat.CritRules;
import org.tbc.world.entity.Player;
import org.tbc.world.entity.Unit;
import org.tbc.world.net.wow8606.Opcodes;
import org.tbc.world.net.wow8606.UpdateFields;
import org.tbc.world.net.wow8606.UpdateBuilder;
import org.tbc.world.spell.effects.TriggerEffects;
import org.tbc.world.training.FreeEquipment;

import java.util.function.BiConsumer;

/**
 * What an aura does by the second: damage, healing, mana, or a share of the health (CMaNGOS Aura::PeriodicTick).
 *
 * <p>Changes when: a tick is worth something else, or a new kind of aura ticks. When it ticks is decided in
 * {@link SpellEngine}.
 * <p>Works with: {@link SpellEngine} (calls it when a tick is due), {@link CritRules} and {@link ScriptedAmounts} (how
 * much it is), {@link SchoolAbsorbs} (shields that take it), {@link AuraFarewells} (auras whose last tick is special),
 * {@code CasterArmorPolicy} (a Hero in heavy armor).
 */
public final class PeriodicAuraTicks {
    private PeriodicAuraTicks() {
    }

    /**
     * Dispatch amplitude ticks owned by this type. Returns true when {@code sp.aura} was handled.
     */
    static boolean tickKnown(SpellEngine eng, Unit caster, Unit target, SpellEngine.SpellInfo sp,
                             BiConsumer<Integer, byte[]> send) {
        if (eng.rules.immunity.auras.toTick(target, sp)) {
            send.accept(Opcodes.SMSG_SPELLORDAMAGE_IMMUNE, encodeImmune(caster.guid, target.guid, sp.id()));
            return true;
        }
        if (sp.aura() == SpellEngine.SPELL_AURA_PERIODIC_DAMAGE) {
            tickPeriodicDamage(eng, caster, target, sp, send);
            return true;
        }
        if (sp.aura() == AuraEngine.SPELL_AURA_PERIODIC_HEAL) {
            tickPeriodicHeal(eng, caster, target, sp, send);
            return true;
        }
        if (sp.aura() == AuraEngine.SPELL_AURA_OBS_MOD_HEALTH) {
            tickObsModHealth(eng, caster, target, sp, send);
            return true;
        }
        if (sp.aura() == AuraEngine.SPELL_AURA_OBS_MOD_MANA) {
            tickObsModMana(caster, target, sp, send);
            return true;
        }
        if (sp.aura() == AuraEngine.SPELL_AURA_PERIODIC_TRIGGER_SPELL) {
            if (!FrenziedRegeneration.tick(eng, target, sp, send)) {
                tickPeriodicTriggerSpell(eng, caster, target, sp);
            }
            return true;
        }
        if (sp.aura() == AuraEngine.SPELL_AURA_PERIODIC_TRIGGER_SPELL_WITH_VALUE) {
            tickPeriodicTriggerSpellWithValue(eng, caster, target, sp);
            return true;
        }
        if (sp.aura() == AuraEngine.SPELL_AURA_PERIODIC_DUMMY) {
            tickPeriodicDummy(eng, caster, target, sp);
            return true;
        }
        if (sp.aura() == AuraEngine.SPELL_AURA_PERIODIC_ENERGIZE) {
            tickPeriodicEnergize(caster, target, sp, send);
            return true;
        }
        if (sp.aura() == AuraEngine.SPELL_AURA_PERIODIC_LEECH) {
            tickPeriodicLeech(eng, caster, target, sp, send);
            return true;
        }
        if (sp.aura() == AuraEngine.SPELL_AURA_PERIODIC_MANA_LEECH) {
            tickPeriodicManaLeech(eng, caster, target, sp, send);
            return true;
        }
        if (sp.aura() == AuraEngine.SPELL_AURA_POWER_BURN_MANA) {
            eng.rules.drains.tickBurn(eng, caster, target, sp, send);
            return true;
        }
        if (sp.aura() == AuraEngine.SPELL_AURA_PERIODIC_HEALTH_FUNNEL) {
            tickPeriodicHealthFunnel(caster, target, sp, send);
            return true;
        }
        if (sp.aura() == AuraEngine.SPELL_AURA_PERIODIC_DAMAGE_PERCENT) {
            tickPeriodicDamagePercent(caster, target, sp, send);
            return true;
        }
        if (sp.aura() == AuraEngine.SPELL_AURA_MOD_REGEN) {
            tickModRegen(target, sp, send);
            return true;
        }
        if (sp.aura() == AuraEngine.SPELL_AURA_MOD_POWER_REGEN) {
            tickModPowerRegen(target, sp, send);
            return true;
        }
        return false;
    }

    /** SMSG_SPELLORDAMAGE_IMMUNE: raw guids, and 0 for no debug log. */
    static byte[] encodeImmune(long caster, long target, int spell) {
        WowBuffer b = new WowBuffer(21);
        b.putU64(caster);
        b.putU64(target);
        b.putU32(spell);
        b.putU8(0);
        return b.array();
    }

    /** HandleModRegen PeriodicTick → ModifyHealth(amount). */
    private static void tickModRegen(Unit target, SpellEngine.SpellInfo sp, BiConsumer<Integer, byte[]> send) {
        if (!target.alive()) {
            return;
        }
        int amount = (sp.minDmg() + sp.maxDmg()) / 2;
        if (amount <= 0) {
            return;
        }
        target.setHealth(target.health() + amount);
        var hp = UpdateBuilder.maybeCompress(UpdateBuilder.values(target, UpdateFields.UNIT_FIELD_HEALTH));
        send.accept(hp.opcode(), hp.payload());
    }

    /** HandleModPowerRegen PeriodicTick → ModifyPower for matching power type (mana drinks). */
    private static void tickModPowerRegen(Unit target, SpellEngine.SpellInfo sp, BiConsumer<Integer, byte[]> send) {
        if (!target.alive() || !(target instanceof Player p) || p.powerType != 0) {
            return;
        }
        int amount = (sp.minDmg() + sp.maxDmg()) / 2;
        if (amount <= 0) {
            return;
        }
        p.setPower(p.power() + amount);
        var pwr = UpdateBuilder.maybeCompress(UpdateBuilder.values(p, UpdateFields.UNIT_FIELD_POWER1));
        send.accept(pwr.opcode(), pwr.payload());
    }

    /** SPELL_AURA_PERIODIC_DAMAGE — DoT tick; SMSG_PERIODICAURALOG. */
    static void tickPeriodicDamage(SpellEngine eng, Unit caster, Unit target, SpellEngine.SpellInfo sp,
                                   BiConsumer<Integer, byte[]> send) {
        int dmg = AuraFarewells.agony(eng, target, sp, target.applied.tick(sp));
        if (caster instanceof Player cp) {
            dmg = org.tbc.world.classless.CasterArmorPolicy.scaleCasterAmount(
                    cp, dmg, sp, eng.wiring().objectMgr());
        }
        dmg = CritRules.tick(target, ScriptedAmounts.worsened(eng, caster, target, sp,
                ScriptedAmounts.mangled(eng, target, sp, FreeEquipment.spell(caster, sp, dmg))) * WeaponEnchants.stacks(target, sp.id()));
        int[] absorbed = new int[1];
        int before = target.health();
        DamageRage.taken(caster, target, SchoolAbsorbs.deal(caster, target, sp.school(), dmg, eng.rules.resists.part(eng, caster, target, sp, true),
                a -> absorbed[0] = a));
        int dealt = before - target.health();
        send.accept(Opcodes.SMSG_PERIODICAURALOG, encodePeriodicDamageLog(target.guid, caster.guid, sp, dealt,
                SpellEngine.SPELL_AURA_PERIODIC_DAMAGE, absorbed[0], eng.rules.resists.last()));
        eng.rules.damageThreat.hit(caster, target, dealt, sp, false);
        eng.rules.procs.ticked(caster, target, sp, dealt, absorbed[0]);
        var hp = UpdateBuilder.maybeCompress(UpdateBuilder.values(target, UpdateFields.UNIT_FIELD_HEALTH));
        send.accept(hp.opcode(), hp.payload());
    }

    /**
     * SPELL_AURA_PERIODIC_DAMAGE_PERCENT — skip dead; pdamage = maxHealth * amount / 100;
     * SMSG_PERIODICAURALOG like PERIODIC_DAMAGE with auraId 89.
     */
    static void tickPeriodicDamagePercent(Unit caster, Unit target, SpellEngine.SpellInfo sp,
                                          BiConsumer<Integer, byte[]> send) {
        if (!target.alive()) {
            return;
        }
        int percent = (sp.minDmg() + sp.maxDmg()) / 2;
        if (percent <= 0) {
            return;
        }
        int dmg = target.maxHealth() * percent / 100;
        if (dmg <= 0) {
            return;
        }
        int before = target.health();
        target.setHealth(before - dmg);
        int dealt = before - target.health();
        send.accept(Opcodes.SMSG_PERIODICAURALOG,
                encodePeriodicDamageLog(target.guid, caster.guid, sp, dealt,
                        AuraEngine.SPELL_AURA_PERIODIC_DAMAGE_PERCENT));
        var hp = UpdateBuilder.maybeCompress(UpdateBuilder.values(target, UpdateFields.UNIT_FIELD_HEALTH));
        send.accept(hp.opcode(), hp.payload());
    }

    /**
     * SPELL_AURA_PERIODIC_HEALTH_FUNNEL — both alive; damage caster, heal aura target by dealt
     * (roles reversed vs PERIODIC_LEECH).
     */
    static void tickPeriodicHealthFunnel(Unit caster, Unit target, SpellEngine.SpellInfo sp,
                                         BiConsumer<Integer, byte[]> send) {
        if (!target.alive() || !caster.alive()) {
            return;
        }
        int amount = (sp.minDmg() + sp.maxDmg()) / 2;
        if (amount <= 0) {
            return;
        }
        int beforeVictim = caster.health();
        caster.setHealth(beforeVictim - amount);
        int dealt = beforeVictim - caster.health();
        if (dealt <= 0) {
            return;
        }
        int beforeBenef = target.health();
        target.setHealth(beforeBenef + dealt);
        send.accept(Opcodes.SMSG_PERIODICAURALOG,
                encodePeriodicHealthFunnelLog(caster.guid, caster.guid, sp, dealt));
        var casHp = UpdateBuilder.maybeCompress(UpdateBuilder.values(caster, UpdateFields.UNIT_FIELD_HEALTH));
        send.accept(casHp.opcode(), casHp.payload());
        var tgtHp = UpdateBuilder.maybeCompress(UpdateBuilder.values(target, UpdateFields.UNIT_FIELD_HEALTH));
        send.accept(tgtHp.opcode(), tgtHp.payload());
    }

    /**
     * SPELL_AURA_PERIODIC_LEECH — both alive; damage target by amount; heal caster by dealt
     * times EffectMultipleValue; SMSG_PERIODICAURALOG like PERIODIC_DAMAGE.
     */
    static void tickPeriodicLeech(SpellEngine eng, Unit caster, Unit target, SpellEngine.SpellInfo sp,
                                  BiConsumer<Integer, byte[]> send) {
        if (!target.alive() || !caster.alive()) {
            return;
        }
        int amount = FreeEquipment.spell(caster, sp, target.applied.tick(sp));
        if (amount <= 0) {
            return;
        }
        int beforeVictim = target.health();
        int[] absorbed = new int[1];
        DamageRage.taken(caster, target, SchoolAbsorbs.deal(caster, target, sp.school(), CritRules.tick(target, amount),
                eng.rules.resists.part(eng, caster, target, sp, true), a -> absorbed[0] = a));
        int dealt = beforeVictim - target.health();
        if (dealt <= 0) {
            return;
        }
        int beforeCaster = caster.health();
        caster.setHealth(beforeCaster + eng.rules.drains.leeched(eng, caster, sp, dealt));
        eng.rules.procs.ticked(caster, target, sp, dealt, absorbed[0]);
        send.accept(Opcodes.SMSG_PERIODICAURALOG,
                encodePeriodicDamageLog(target.guid, caster.guid, sp, dealt, AuraEngine.SPELL_AURA_PERIODIC_LEECH,
                        absorbed[0], eng.rules.resists.last()));
        var vicHp = UpdateBuilder.maybeCompress(UpdateBuilder.values(target, UpdateFields.UNIT_FIELD_HEALTH));
        send.accept(vicHp.opcode(), vicHp.payload());
        var casHp = UpdateBuilder.maybeCompress(UpdateBuilder.values(caster, UpdateFields.UNIT_FIELD_HEALTH));
        send.accept(casHp.opcode(), casHp.payload());
    }

    /**
     * SPELL_AURA_PERIODIC_TRIGGER_SPELL — cast EffectTriggerSpell (triggerSpells map) as nested apply.
     */
    static void tickPeriodicTriggerSpell(SpellEngine eng, Unit caster, Unit target,
                                         SpellEngine.SpellInfo sp) {
        int triggerId = eng.triggerSpellId(sp.id());
        if (triggerId == 0) {
            return;
        }
        SpellEngine.SpellInfo nested = eng.info(triggerId);
        if (nested == null) {
            return;
        }
        if (caster != target || !eng.rules.channels.strike(eng, caster, sp, nested)) {
            Unit chosen = HunterTame.triggerTarget(eng, caster, target, nested);
            if (!eng.rules.resists.whole(eng, caster, chosen, nested)) {
                eng.apply(caster, chosen, nested);
            }
        }
    }

    /**
     * SPELL_AURA_PERIODIC_TRIGGER_SPELL_WITH_VALUE — CMaNGOS TriggerSpellWithValue:
     * nested CastCustomSpell basePoints = aura amount.
     */
    static void tickPeriodicTriggerSpellWithValue(SpellEngine eng, Unit caster, Unit target,
                                                  SpellEngine.SpellInfo sp) {
        int triggerId = eng.triggerSpellId(sp.id());
        if (triggerId == 0) {
            return;
        }
        int amount = (sp.minDmg() + sp.maxDmg()) / 2;
        TriggerEffects.triggerSpellWithValue(eng, caster, target, triggerId, amount);
    }

    /**
     * SPELL_AURA_PERIODIC_DUMMY — CMaNGOS Aura::PeriodicDummyTick.
     * Haunting Spirits 7057: roll_chance_i(33) CastSpell(target, amount).
     */
    static void tickPeriodicDummy(SpellEngine eng, Unit caster, Unit target,
                                  SpellEngine.SpellInfo sp) {
        if (sp.id() == 7057) {
            if (eng.missRoll.getAsDouble() * 100 >= 33) {
                return;
            }
            int triggerId = (sp.minDmg() + sp.maxDmg()) / 2;
            if (triggerId <= 0) {
                return;
            }
            SpellEngine.SpellInfo nested = eng.info(triggerId);
            if (nested == null) {
                return;
            }
            eng.apply(caster != null ? caster : target, target, nested);
        }
    }

    /**
     * SPELL_AURA_PERIODIC_HEAL — skip dead/full; ModifyHealth; SMSG_PERIODICAURALOG (amount only).
     */
    static void tickPeriodicHeal(SpellEngine eng, Unit caster, Unit target, SpellEngine.SpellInfo sp,
                                 BiConsumer<Integer, byte[]> send) {
        if (!target.alive() || target.health() >= target.maxHealth()) {
            return;
        }
        int amount = FreeEquipment.spell(caster, sp, target.applied.tick(sp)) * WeaponEnchants.stacks(target, sp.id());
        if (amount <= 0) {
            return;
        }
        int before = target.health();
        target.setHealth(before + amount);
        send.accept(Opcodes.SMSG_PERIODICAURALOG,
                encodePeriodicHealLog(target.guid, caster.guid, sp.id(),
                        AuraEngine.SPELL_AURA_PERIODIC_HEAL, amount));
        eng.rules.healThreat.tick(caster, target, target.health() - before, sp);
        eng.rules.procs.healingTicked(caster, target, sp, amount, target.health() - before);
        var hp = UpdateBuilder.maybeCompress(UpdateBuilder.values(target, UpdateFields.UNIT_FIELD_HEALTH));
        send.accept(hp.opcode(), hp.payload());
    }

    /**
     * SPELL_AURA_OBS_MOD_HEALTH — skip dead/full; heal = maxHealth * amount / 100;
     * SMSG_PERIODICAURALOG auraId 20 + amount.
     */
    static void tickObsModHealth(SpellEngine eng, Unit caster, Unit target, SpellEngine.SpellInfo sp,
                                 BiConsumer<Integer, byte[]> send) {
        if (!target.alive() || target.health() >= target.maxHealth()) {
            return;
        }
        int percent = (sp.minDmg() + sp.maxDmg()) / 2;
        if (percent <= 0) {
            return;
        }
        int amount = target.maxHealth() * percent / 100;
        int before = target.health();
        target.setHealth(before + amount);
        send.accept(Opcodes.SMSG_PERIODICAURALOG,
                encodePeriodicHealLog(target.guid, caster.guid, sp.id(),
                        AuraEngine.SPELL_AURA_OBS_MOD_HEALTH, amount));
        eng.rules.healThreat.tick(caster, target, target.health() - before, sp);
        var hp = UpdateBuilder.maybeCompress(UpdateBuilder.values(target, UpdateFields.UNIT_FIELD_HEALTH));
        send.accept(hp.opcode(), hp.payload());
    }

    /** SMSG_PERIODICAURALOG for PERIODIC_HEAL / OBS_MOD_HEALTH — amount only after auraId. */
    static byte[] encodePeriodicHealLog(long target, long caster, int spellId, int auraId, int heal) {
        WowBuffer b = new WowBuffer(48);
        b.putPackedGuid(target);
        b.putPackedGuid(caster);
        b.putU32(spellId);
        b.putU32(1);
        b.putU32(auraId);
        b.putU32(heal);
        return b.array();
    }

    /**
     * SPELL_AURA_PERIODIC_ENERGIZE — skip dead / non-positive / bad Power / max 0;
     * ModifyPower; SMSG_PERIODICAURALOG (powerType, amount).
     */
    static void tickPeriodicEnergize(Unit caster, Unit target, SpellEngine.SpellInfo sp,
                                     BiConsumer<Integer, byte[]> send) {
        if (!target.alive()) {
            return;
        }
        // What a pet gets out of its food depends on the food.
        int amount = target.scriptedAuraAmounts.getOrDefault(sp.id(), (sp.minDmg() + sp.maxDmg()) / 2);
        if (amount <= 0) {
            return;
        }
        int power = sp.misc();
        if (power < 0 || power >= AuraEngine.MAX_POWERS) {
            return;
        }
        int maxField = UpdateFields.UNIT_FIELD_MAXPOWER1 + power;
        int max = target.getInt(maxField);
        if (max == 0) {
            return;
        }
        int field = UpdateFields.UNIT_FIELD_POWER1 + power;
        int cur = target.getInt(field);
        int next = Math.min(max, cur + amount);
        target.setInt(field, next);
        send.accept(Opcodes.SMSG_PERIODICAURALOG,
                encodePeriodicEnergizeLog(target.guid, caster.guid, sp.id(),
                        AuraEngine.SPELL_AURA_PERIODIC_ENERGIZE, power, amount));
        var pwr = UpdateBuilder.maybeCompress(UpdateBuilder.values(target, field));
        send.accept(pwr.opcode(), pwr.payload());
    }

    /**
     * SPELL_AURA_OBS_MOD_MANA — skip dead / zero percent / max mana 0;
     * mana += maxMana * percent / 100; SMSG_PERIODICAURALOG auraId 21 + powerType + amount.
     */
    static void tickObsModMana(Unit caster, Unit target, SpellEngine.SpellInfo sp,
                               BiConsumer<Integer, byte[]> send) {
        if (!target.alive()) {
            return;
        }
        int percent = (sp.minDmg() + sp.maxDmg()) / 2;
        if (percent <= 0) {
            return;
        }
        int max = target.getInt(UpdateFields.UNIT_FIELD_MAXPOWER1);
        if (max == 0) {
            return;
        }
        int amount = max * percent / 100;
        int field = UpdateFields.UNIT_FIELD_POWER1;
        int cur = target.getInt(field);
        target.setInt(field, Math.min(max, cur + amount));
        send.accept(Opcodes.SMSG_PERIODICAURALOG,
                encodePeriodicEnergizeLog(target.guid, caster.guid, sp.id(),
                        AuraEngine.SPELL_AURA_OBS_MOD_MANA, sp.misc(), amount));
        var pwr = UpdateBuilder.maybeCompress(UpdateBuilder.values(target, field));
        send.accept(pwr.opcode(), pwr.payload());
    }

    /** SMSG_PERIODICAURALOG for PERIODIC_ENERGIZE / OBS_MOD_MANA — powerType then amount. */
    static byte[] encodePeriodicEnergizeLog(long target, long caster, int spellId, int auraId,
                                            int powerType, int amount) {
        WowBuffer b = new WowBuffer(48);
        b.putPackedGuid(target);
        b.putPackedGuid(caster);
        b.putU32(spellId);
        b.putU32(1);
        b.putU32(auraId);
        b.putU32(powerType);
        b.putU32(amount);
        return b.array();
    }

    static byte[] encodePeriodicDamageLog(long target, long caster, SpellEngine.SpellInfo sp, int damage) {
        return encodePeriodicDamageLog(target, caster, sp, damage, SpellEngine.SPELL_AURA_PERIODIC_DAMAGE);
    }

    static byte[] encodePeriodicDamageLog(long target, long caster, SpellEngine.SpellInfo sp, int damage,
                                          int auraId) {
        return encodePeriodicDamageLog(target, caster, sp, damage, auraId, 0, 0);
    }

    private static byte[] encodePeriodicDamageLog(long target, long caster, SpellEngine.SpellInfo sp, int damage,
                                                  int auraId, int absorbed, int resisted) {
        WowBuffer b = new WowBuffer(64);
        b.putPackedGuid(target);
        b.putPackedGuid(caster);
        b.putU32(sp.id());
        b.putU32(1);
        b.putU32(auraId);
        b.putU32(damage);
        b.putU32(sp.school());
        b.putU32(absorbed);
        b.putU32(resisted);
        return b.array();
    }

    /** SMSG_PERIODICAURALOG for PERIODIC_HEALTH_FUNNEL — damage on caster (heal is separate). */
    static byte[] encodePeriodicHealthFunnelLog(long victim, long caster, SpellEngine.SpellInfo sp, int damage) {
        WowBuffer b = new WowBuffer(64);
        b.putPackedGuid(victim);
        b.putPackedGuid(caster);
        b.putU32(sp.id());
        b.putU32(1);
        b.putU32(AuraEngine.SPELL_AURA_PERIODIC_HEALTH_FUNNEL);
        b.putU32(damage);
        b.putU32(sp.school());
        b.putU32(0);
        b.putU32(0);
        return b.array();
    }

    /**
     * SPELL_AURA_PERIODIC_MANA_LEECH — both alive; misc = power type; drain target, gain caster
     * × EffectMultipleValue when caster has max power; SMSG_PERIODICAURALOG powerType + amount + float multiplier.
     */
    static void tickPeriodicManaLeech(SpellEngine eng, Unit caster, Unit target, SpellEngine.SpellInfo sp,
                                      BiConsumer<Integer, byte[]> send) {
        if (!target.alive() || !caster.alive()) {
            return;
        }
        int power = sp.misc();
        if (power < 0 || power >= AuraEngine.MAX_POWERS) {
            return;
        }
        if (target instanceof Player tp && tp.powerType != power) {
            return;
        }
        int amount = (sp.minDmg() + sp.maxDmg()) / 2;
        if (amount <= 0) {
            return;
        }
        int field = UpdateFields.UNIT_FIELD_POWER1 + power;
        int maxField = UpdateFields.UNIT_FIELD_MAXPOWER1 + power;
        int cur = target.getInt(field);
        int drain = Math.min(amount, cur);
        if (drain <= 0) {
            return;
        }
        target.setInt(field, cur - drain);
        float multiplier = caster.getInt(maxField) > 0 ? eng.rules.drains.drained(eng, caster, sp) : 0.0f;
        int gain = (int) (drain * multiplier);
        if (gain > 0) {
            int casterCur = caster.getInt(field);
            int casterMax = caster.getInt(maxField);
            caster.setInt(field, Math.min(casterMax, casterCur + gain));
        }
        send.accept(Opcodes.SMSG_PERIODICAURALOG,
                encodePeriodicManaLeechLog(target.guid, caster.guid, sp.id(), power, drain, multiplier));
        var tgtPwr = UpdateBuilder.maybeCompress(UpdateBuilder.values(target, field));
        send.accept(tgtPwr.opcode(), tgtPwr.payload());
        if (gain > 0) {
            var casPwr = UpdateBuilder.maybeCompress(UpdateBuilder.values(caster, field));
            send.accept(casPwr.opcode(), casPwr.payload());
            ClassTalents.feed(eng, caster, sp, gain, ClassTalents.FED_BY_DRAIN, send);
        }
    }

    static byte[] encodePeriodicManaLeechLog(long target, long caster, int spellId, int powerType,
                                             int amount, float multiplier) {
        WowBuffer b = new WowBuffer(48);
        b.putPackedGuid(target);
        b.putPackedGuid(caster);
        b.putU32(spellId);
        b.putU32(1);
        b.putU32(AuraEngine.SPELL_AURA_PERIODIC_MANA_LEECH);
        b.putU32(powerType);
        b.putU32(amount);
        b.putFloat(multiplier);
        return b.array();
    }

    /**
     * Amplitude tick: PERIODIC_DAMAGE / HoTs / food-drink. Eat/drink on the world pulse uses
     * {@link EatDrink} so a full call here is one completed period.
     */
    public static void tick(SpellEngine eng, Unit caster, Unit target, SpellEngine.SpellInfo sp, BiConsumer<Integer, byte[]> send) {
        if (caster == null || target == null || sp == null || send == null) {
            return;
        }
        tickKnown(eng, caster, target, sp, send);
    }
}
