package org.tbc.world.spell;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.tbc.world.combat.AbilityTable;
import org.tbc.world.combat.MainhandWeaponStats;
import org.tbc.world.combat.MeleeTable;
import org.tbc.world.entity.AuraAnswers;
import org.tbc.world.entity.Creature;
import org.tbc.world.entity.Player;
import org.tbc.world.entity.Unit;
import org.tbc.world.map.GameMap;
import org.tbc.world.net.wow8606.Opcodes;
import org.tbc.world.net.wow8606.UpdateFields;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.function.BiConsumer;

/**
 * What a landed swing sets off: the holy damage of Seal of Righteousness, the auras that cast at a swing, and the
 * ability that waited for this swing, such as Heroic Strike.
 *
 * <p>Changes when: a swing has to set off something else. The auras in general are in {@link Procs}.
 * <p>Works with: {@link SpellEngine} (calls it at a swing), {@link MeleeAbility} (the ability that waited),
 * {@link Procs} (the other auras), {@link MainhandWeaponStats} (speed and damage of the weapon), {@link SpellCleu}
 * (the combat log).
 */
public final class SpellMeleeProcs {
    private static final Logger log = LoggerFactory.getLogger(SpellMeleeProcs.class);

    /** UnitAuraProcHandler.cpp Seal of Righteousness rank → triggered spell. */
    private static final Map<Integer, Integer> SEAL_OF_RIGHTEOUSNESS_TRIGGERS = Map.of(
            20154, 25742,
            21084, 25741,
            20287, 25740,
            20288, 25739,
            20289, 25738,
            20290, 25737,
            20291, 25736,
            20292, 25735,
            20293, 25713,
            27155, 27156);

    /** Libram of Divine Purpose. */
    private static final int DIVINE_PURPOSE = 43743;
    private static final int DIVINE_PURPOSE_POWER = 94;

    private SpellMeleeProcs() {}

    static int sealOfRighteousnessTrigger(int auraId) {
        return SEAL_OF_RIGHTEOUSNESS_TRIGGERS.getOrDefault(auraId, 0);
    }

    public static boolean isSealOfRighteousness(int spellId) {
        return sealOfRighteousnessTrigger(spellId) != 0;
    }

    /**
     * Client one-formula tip base (no holy SP):
     * {@code 1.2*($m1*1.2*1.03*$MWS/100)+0.03*($MW+$mw)/2+1} — trunc toward zero.
     */
    static int sealOfRighteousnessTipBase(int m1, float mwsSec, float mwbMax, float mwbMin) {
        float damage = 1.2f * (m1 * 1.2f * 1.03f * mwsSec / 100.0f)
                + 0.03f * (mwbMax + mwbMin) / 2f
                + 1f;
        return Math.max(0, (int) damage);
    }

    /**
     * Seal of Righteousness holy damage — single formula for every mainhand (no 1H/2H / $HND
     * branch). Tip base from {@link #sealOfRighteousnessTipBase} plus holy SP from
     * {@link Player#holySpellPower()} when non-zero.
     */
    static int sealOfRighteousnessDamage(Player attacker, SpellInfo seal) {
        int m1 = (seal.minDmg() + seal.maxDmg()) / 2;
        MainhandWeaponStats w = MainhandWeaponStats.from(attacker);
        float speed = w.speedSec();
        float damage = 1.2f * (m1 * 1.2f * 1.03f * speed / 100.0f)
                + 0.03f * (w.damageMax() + w.damageMin()) / 2f
                + 1f;
        int holySp = attacker.holySpellPower() + (attacker.gear.spells.contains(DIVINE_PURPOSE) ? DIVINE_PURPOSE_POWER : 0);
        if (holySp != 0) {
            damage += holySp * (0.108f * speed);
        }
        return Math.max(0, (int) damage);
    }

    /**
     * Landing melee swing. Seal of Righteousness casts its rank trigger as holy damage.
     * What {@link ProcRules} knows is left to {@link Procs}. Any other aura 42 with {@link SpellEngine#PROC_FLAG_DEAL_MELEE_SWING} casts EffectTriggerSpell1.
     * {@code missed} suppresses both.
     */
    public static void procMelee(SpellEngine eng, Unit attacker, GameMap map, Unit victim, boolean missed,
                          BiConsumer<Integer, byte[]> send) {
        if (missed) {
            return;
        }
        List<Unit.Aura> held = new ArrayList<>(attacker.auras);
        for (Unit.Aura aura : held) {
            int sealTrigger = sealOfRighteousnessTrigger(aura.spellId());
            if (sealTrigger != 0) {
                SpellInfo seal = eng.catalog.info(aura.spellId());
                int dmg = sealOfRighteousnessDamage(Procs.character(attacker), seal);
                MainhandWeaponStats w = MainhandWeaponStats.from(Procs.character(attacker));
                log.info("SoR proc spell={} amount={} speed={} avg={} unitMin={} unitMax={} unitDelay={} holy={}",
                        aura.spellId(), (seal.minDmg() + seal.maxDmg()) / 2, w.speedSec(), w.avgDamage(),
                        attacker.getFloat(UpdateFields.UNIT_FIELD_MINDAMAGE),
                        attacker.getFloat(UpdateFields.UNIT_FIELD_MAXDAMAGE),
                        attacker.getInt(UpdateFields.UNIT_FIELD_BASEATTACKTIME),
                        dmg);
                SpellCleu.landProc(eng, attacker, map, victim, sealTrigger, 2, dmg, send);
                continue;
            }
            if (eng.rules.procRules.of(aura.spellId()) != null) {
                continue;
            }
            SpellInfo sp = eng.catalog.info(aura.spellId());
            if ((eng.catalog.procFlags(aura.spellId()) & SpellEngine.PROC_FLAG_DEAL_MELEE_SWING) != 0) {
                SpellCleu.landMeleeProcTrigger(eng, attacker, map, victim, sp,
                        eng.catalog.triggerSpellId(aura.spellId()), send);
            }
        }
        for (AuraAnswers.ProcTriggerDamage ptd : attacker.answers.procTriggerDamages()) {
            if (eng.rules.procRules.of(ptd.spellId()) != null) {
                continue;
            }
            SpellCleu.landProc(eng, attacker, map, victim, ptd.spellId(), ptd.schoolMask(), ptd.amount(), send);
        }
    }

    /**
     * Unit::AttackerStateUpdate CURRENT_MELEE_SPELL path: cast() on the next mainhand swing —
     * TakePower, weapon+bonus damage (already applied by Combat.swing), SPELL_GO + damage log.
     */
    public static void finishNextMeleeSwing(SpellEngine eng, Player caster, GameMap map, Unit target, int spellId,
                                     int castCount, MeleeTable.Result swing, long nowMs,
                                     BiConsumer<Integer, byte[]> send) {
        if (caster == null || target == null || send == null || spellId == 0) {
            return;
        }
        SpellInfo sp = eng.catalog.info(spellId);
        if (sp == null) {
            return;
        }
        caster.cooldowns.addSpell(sp.id(), sp.recoveryMs(), nowMs);
        SpellPowerCost.takePower(caster, sp, send);
        SpellCastTargets targets = new SpellCastTargets();
        targets.mask = SpellCastTargets.UNIT;
        targets.unitGuid = target.guid;
        BiConsumer<Integer, byte[]> toSet = SpellCleu.sink(map, caster, target, send);
        MeleeAbility.Hit hit = new MeleeAbility.Hit(AbilityTable.missInfo(swing.outcome()), swing.damage(), 0,
                swing.blocked(), swing.outcome() == MeleeTable.Outcome.CRIT);
        Map<Unit, MeleeAbility.Hit> all = new LinkedHashMap<>();
        all.put(target, hit);
        Map<Creature, Integer> others = cleave(eng, caster, map, target, sp, targets, nowMs, all);
        List<Long> hits = new ArrayList<>();
        Map<Long, Integer> misses = new LinkedHashMap<>();
        all.forEach((unit, result) -> {
            if (result.landed()) {
                hits.add(unit.guid);
            } else {
                misses.put(unit.guid, result.missInfo());
            }
        });
        toSet.accept(Opcodes.SMSG_SPELL_GO,
                SpellCastPackets.encodeGo(caster.guid, hits, misses, sp.id(), nowMs, targets));
        all.forEach((unit, result) -> {
            if (!result.landed() || result.damage() > 0) {
                MeleeAbility.publish(caster.guid, unit, sp, result, toSet);
            }
        });
        others.forEach((unit, before) -> {
            eng.rules.procs.fire(eng, map, Procs.cleft(eng, caster, unit, sp, all.get(unit)), nowMs);
            eng.rules.scripts.struck(caster, unit, before, sp.id());
        });
    }

    /** The units that Cleave hits besides {@code target}, with their health before. Their hits go into {@code all}. */
    private static Map<Creature, Integer> cleave(SpellEngine eng, Player caster, GameMap map, Unit target,
            SpellInfo sp, SpellCastTargets targets, long nowMs, Map<Unit, MeleeAbility.Hit> all) {
        Map<Creature, Integer> others = new LinkedHashMap<>();
        if (!eng.rules.area.covers(sp.id())) {
            return others;
        }
        for (AreaTargets.Hit reached : eng.rules.area.of(eng, map, caster, target, sp, targets)) {
            Unit unit = reached.unit();
            if (unit != target && !reached.silent()) {
                if (unit instanceof Creature c) {
                    others.put(c, c.health());
                }
                all.put(unit, MeleeAbility.strike(eng, caster, new AreaTargets.Shot(unit, reached.mask(), true), sp,
                        nowMs));
            }
        }
        return others;
    }

    /** One seal at a time: drop every Seal of Righteousness rank icon and holder. */
    static void dropSeal(Unit target) {
        for (int id : SEAL_OF_RIGHTEOUSNESS_TRIGGERS.keySet()) {
            int slot = AuraSlots.slotOf(target, id);
            if (slot >= 0) {
                AuraSlots.clearVisible(target, slot);
            }
        }
        for (int i = target.auras.size() - 1; i >= 0; i--) {
            if (isSealOfRighteousness(target.auras.get(i).spellId())) {
                target.auras.remove(i);
            }
        }
    }
}
