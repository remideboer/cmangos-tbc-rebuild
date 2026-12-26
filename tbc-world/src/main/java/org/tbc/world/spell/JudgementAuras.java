package org.tbc.world.spell;

import org.tbc.world.entity.Player;
import org.tbc.world.entity.Unit;
import org.tbc.world.map.GameMap;
import org.tbc.world.spell.SpellEngine.SpellInfo;

import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * The judgements that stay on an enemy. Light and Wisdom give health or mana to whoever strikes it
 * (JudgementOfLightIntermediate, JudgementOfWisdomIntermediate), and the blows of the paladin keep all of them there
 * (Unit::DealMeleeDamage).
 */
final class JudgementAuras {
    /** The debuff, and the spell that the one who strikes casts on itself. */
    private static final Map<Integer, Integer> GIFTS = Map.of(20185, 20267, 20344, 20341, 20345, 20342, 20346, 20343,
            27162, 27163, 20186, 20268, 20354, 20352, 20355, 20353, 27164, 27165);
    private static final Set<Integer> JUSTICE_AND_CRUSADER = Set.of(20184, 31896, 21183, 20188, 20300, 20301, 20302,
            20303, 27159);
    private static final int CRUSADER_STRIKE = 35395;
    /** Best rank first. */
    private static final List<Integer> SANCTIFIED = List.of(31878, 31877, 31876);
    private static final int MANA_OF_SEAL = 31930;
    private static final int MANA_PERCENT = 80;

    private JudgementAuras() {
    }

    private static boolean is(int spell) {
        return GIFTS.containsKey(spell) || JUSTICE_AND_CRUSADER.contains(spell);
    }

    static void answer(SpellEngine e, GameMap map, Procs.Blow blow, long nowMs) {
        Unit striker = blow.from();
        if (Procs.character(striker) == null) {
            return;
        }
        SpellRules.Row spell = blow.spell() == null ? null : e.rules.of(blow.spell().id());
        for (Unit.Aura aura : List.copyOf(blow.to().auras)) {
            if (!is(aura.spellId()) || Procs.over(aura, nowMs)) {
                continue;
            }
            Integer gift = GIFTS.get(aura.spellId());
            ProcRules.Rule rule = e.rules.procRules.of(aura.spellId());
            if (gift != null && e.info(gift) != null && rule != null && striker.alive() && !blow.second()
                    && ProcRules.answers(rule, 0, blow, blow.takes(), spell)
                    && (rule.chance() >= 100 || e.missRoll.getAsDouble() * 100 < rule.chance())) {
                e.rules.enchants.land(e, striker, map, striker, e.info(gift), nowMs, Procs.wire(striker));
            }
            renew(map, blow, striker, aura, nowMs);
        }
    }

    /** Sanctified Judgement: a chance on most of the mana that the seal cost. */
    static void sanctified(SpellEngine e, Unit caster, SpellInfo seal, long nowMs) {
        if (!(caster instanceof Player p) || seal == null || e.info(MANA_OF_SEAL) == null) {
            return;
        }
        int chance = SANCTIFIED.stream().filter(p.spells::contains).findFirst().map(e::info).map(TriggeredSpells::worth)
                .orElse(0);
        int mana = SpellMods.apply(p, seal.id(), SpellModifiers.SPELLMOD_COST, seal.mana()) * MANA_PERCENT / 100;
        if (mana > 0 && chance > 0 && (chance >= 100 || e.missRoll.getAsDouble() * 100 < chance)) {
            e.rules.enchants.land(e, p, e.effectMap, p, TriggeredSpells.exactly(e.info(MANA_OF_SEAL), mana), nowMs,
                    Procs.wire(p));
        }
    }

    private static void renew(GameMap map, Procs.Blow blow, Unit striker, Unit.Aura aura, long nowMs) {
        boolean crusader = blow.spell() != null && blow.spell().id() == CRUSADER_STRIKE;
        boolean swing = (blow.deals() & ProcRules.DEAL_SWING) != 0 && (aura.casterGuid() == striker.guid
                || aura.casterGuid() == Procs.character(striker).guid);
        int at = blow.to().auras.indexOf(aura);
        if (blow.amount() <= 0 || !crusader && !swing || aura.durationMs() <= 0 || at < 0) {
            return;
        }
        blow.to().auras.set(at, new Unit.Aura(aura.spellId(), aura.durationMs(), aura.stacks(), aura.mechanic(),
                nowMs + aura.durationMs(), aura.amplitudeMs(), aura.nextTickAtMs(), aura.casterGuid()));
        AuraSlots.sendApply(blow.to(), striker, aura.spellId(), aura.durationMs(), aura.durationMs(),
                SpellCleu.sink(map, striker, blow.to(), Procs.wire(striker)));
    }

    /** Judgement of Vengeance: the damage once for each Holy Vengeance of the paladin on the target. */
    static SpellInfo vengeance(Unit caster, Unit target, SpellInfo judgement) {
        int stacks = holyVengeance(caster, target);
        return stacks == 0 ? null : new SpellInfo(judgement.id(), judgement.effect(), judgement.aura(), judgement.school(),
                judgement.mana(), judgement.minDmg() * stacks, judgement.maxDmg() * stacks, judgement.maxRange(),
                judgement.misc(), judgement.equippedItemClass())
                .withBonusScaling(judgement.bonusCoefficient(), judgement.attackPowerCoefficient(), judgement.maxLevel(),
                        judgement.spellLevel());
    }

    static int holyVengeance(Unit caster, Unit target) {
        return target.auras.stream().filter(a -> a.spellId() == DummyProcs.HOLY_VENGEANCE
                && a.casterGuid() == caster.guid).mapToInt(Unit.Aura::stacks).findFirst().orElse(0);
    }
}
