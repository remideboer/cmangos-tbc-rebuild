package org.tbc.world.spell;

import org.tbc.world.combat.Armor;
import org.tbc.world.entity.AuraAnswers;
import org.tbc.world.entity.Creature;
import org.tbc.world.entity.Unit;
import org.tbc.world.map.GameMap;
import org.tbc.world.net.wow8606.Opcodes;
import org.tbc.world.net.wow8606.UpdateBuilder;
import org.tbc.world.net.wow8606.UpdateFields;

import java.util.List;
import java.util.function.BiConsumer;

/**
 * Unit::HandleProcTriggerDamageAuraProc: auras that hurt the other side of a blow without a spell of their own, such as
 * Holy Shield, Blessing of Sanctuary, shield spikes and the Lightning Shield of an enemy.
 */
final class ProcDamage {
    private ProcDamage() {
    }

    /** Effect {@code index} of {@code rule} answers a blow between {@code owner} and {@code other}. */
    static boolean strike(SpellEngine e, GameMap map, ProcRules.Rule rule, int index, Unit owner, Unit other) {
        SpellInfo aura = effect(e, rule.id(), index);
        if (aura == null || !other.alive() || e.rules.friendly(owner, other)) {
            return false;
        }
        int base = owner.answers.procTriggerDamages().stream().filter(d -> d.spellId() == rule.id())
                .mapToInt(AuraAnswers.ProcTriggerDamage::amount).findFirst().orElse((aura.minDmg() + aura.maxDmg()) / 2);
        SpellInfo sp = new SpellInfo(rule.id(), SpellEngine.EFFECT_SCHOOL_DAMAGE, 0, aura.school(), 0, base, base, 0f)
                .withBonusScaling(aura.bonusCoefficient(), aura.attackPowerCoefficient(), aura.maxLevel(),
                        aura.spellLevel());
        BiConsumer<Integer, byte[]> toSet = SpellCleu.sink(map, owner, other, Procs.wire(owner));
        int miss = e.rules.immunity.whole(e, owner, other, sp) ? SpellEngine.SPELL_MISS_IMMUNE
                : e.rules.resists.whole(e, owner, other, sp) ? SpellEngine.SPELL_MISS_RESIST : 0;
        if (miss != 0) {
            toSet.accept(Opcodes.SMSG_SPELLLOGMISS,
                    SpellCastPackets.encodeSpellLogMiss(sp.id(), owner.guid, other.guid, miss));
            return true;
        }
        land(e, map, sp, base, owner, other, toSet);
        return true;
    }

    private static void land(SpellEngine e, GameMap map, SpellInfo sp, int base, Unit owner, Unit other,
            BiConsumer<Integer, byte[]> toSet) {
        boolean outer = e.rules.traits.takeCrit();
        int amount = e.rules.traits.damage(e, owner, other, sp,
                base + SpellBonusScaling.damageBonus(e, owner, other, sp));
        boolean crit = e.rules.traits.takeCrit();
        e.rules.traits.keepCrit(outer);
        int[] absorbed = {0};
        int dealt = DamageRage.taken(owner, other, SchoolAbsorbs.deal(owner, other, sp.school(), Armor.reduce(owner, other, amount, sp.school()),
                e.rules.resists.part(e, owner, other, sp, false), a -> absorbed[0] = a));
        toSet.accept(Opcodes.SMSG_SPELLNONMELEEDAMAGELOG, SpellCastPackets.encodeDamageLog(other.guid, owner.guid, sp,
                dealt, absorbed[0], e.rules.resists.last(), 0, crit));
        var hp = UpdateBuilder.maybeCompress(UpdateBuilder.values(other, UpdateFields.UNIT_FIELD_HEALTH));
        toSet.accept(hp.opcode(), hp.payload());
        if (other.alive()) {
            e.rules.damageThreat.settle(owner, other, dealt, sp);
        } else if (owner instanceof Creature killer && Procs.enemy(killer)) {
            e.rules.scripts.felled(map, killer, other);
        }
    }

    private static SpellInfo effect(SpellEngine e, int spell, int index) {
        if (index == 0) {
            return e.catalog.info(spell);
        }
        List<SpellInfo> extras = e.catalog.extraEffectsOf(spell);
        return extras == null || extras.size() < index ? null : extras.get(index - 1);
    }
}
