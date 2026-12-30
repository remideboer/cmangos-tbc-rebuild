package org.tbc.world.spell.effects;

import static org.tbc.world.spell.SpellEngine.EFFECT_BLOCK;
import static org.tbc.world.spell.SpellEngine.EFFECT_DUAL_WIELD;
import static org.tbc.world.spell.SpellEngine.EFFECT_LEARN_SPELL;
import static org.tbc.world.spell.SpellEngine.EFFECT_PARRY;
import static org.tbc.world.spell.SpellEngine.EFFECT_PROFICIENCY;
import static org.tbc.world.spell.SpellEngine.EFFECT_SKILL_STEP;
import static org.tbc.world.spell.SpellEngine.EFFECT_UNLEARN_SPECIALIZATION;

import org.tbc.world.content.SkillRanks;
import org.tbc.world.content.SpellTrainedSkills;
import org.tbc.world.entity.Player;
import org.tbc.world.entity.Unit;
import org.tbc.world.spell.Judgement;
import org.tbc.world.spell.SpellEngine;
import org.tbc.world.spell.SpellEngine.SpellInfo;

/**
 * Effects that teach a character something or take it away: spells, skill tiers, weapon and armor proficiency, dual
 * wield, parry and block.
 *
 * <p>Changes when: a spell effect teaches in another way.
 * <p>Works with: {@link EffectTable} (finds the class for an effect), {@code SpellTrainedSkills} (the skill that comes
 * with a spell), {@code SkillRanks} (the tiers of a skill).
 */
public final class LearningEffects {

    private LearningEffects() {
    }

    static void register(EffectTable t) {
        t.register(EFFECT_DUAL_WIELD, (e, caster, target, sp, now) -> {
            dualWield(target);
            return 0;
        });
        t.register(EFFECT_SKILL_STEP, (e, caster, target, sp, now) -> {
            skillStep(target, sp.misc(), (sp.minDmg() + sp.maxDmg()) / 2);
            return 0;
        });
        t.register(EFFECT_PARRY, (e, caster, target, sp, now) -> {
            enableParry(caster);
            return 0;
        });
        t.register(EFFECT_BLOCK, (e, caster, target, sp, now) -> {
            enableBlock(caster);
            return 0;
        });
        t.register(EFFECT_PROFICIENCY, (e, caster, target, sp, now) -> {
            proficiency(caster, sp.equippedItemClass(), sp.misc());
            return 0;
        });
        t.register(EFFECT_UNLEARN_SPECIALIZATION, (e, caster, target, sp, now) -> {
            unlearnSpecialization(target, sp.misc());
            return 0;
        });
        t.register(EFFECT_LEARN_SPELL, (e, caster, target, sp, now) -> {
            if (Judgement.isJudgement(sp.id())) {
                return Judgement.apply(e, caster, target, now);
            }
            e.rules.petSpells.learn(e, caster, target, sp);
            return 0;
        });
    }

    /** Effect 40 — SPELL_EFFECT_DUAL_WIELD. CMaNGOS SetCanDualWield(true). Dual Wield 674. */
    public static void dualWield(Unit target) {
        if (target == null) {
            return;
        }
        target.setCanDualWield(true);
    }

    /** Effect 22 — SPELL_EFFECT_PARRY. CMaNGOS SetCanParry on m_caster. Parry 3127. */
    public static void enableParry(Unit caster) {
        if (caster == null) {
            return;
        }
        caster.setCanParry(true);
    }

    /** Effect 23 — SPELL_EFFECT_BLOCK. CMaNGOS SetCanBlock on m_caster. Block 107. */
    public static void enableBlock(Unit caster) {
        if (caster == null) {
            return;
        }
        caster.setCanBlock(true);
    }

    /**
     * Effect 60 — SPELL_EFFECT_PROFICIENCY. CMaNGOS AddWeapon/ArmorProficiency on player caster.
     * One-Handed Axes 196 is item class 2 subclass mask 1.
     */
    public static void proficiency(Unit caster, int itemClass, int subClassMask) {
        if (!(caster instanceof Player p) || subClassMask == 0) {
            return;
        }
        if (itemClass == Player.ITEM_CLASS_WEAPON && (p.weaponProficiency() & subClassMask) == 0) {
            p.addWeaponProficiency(subClassMask);
        }
        if (itemClass == Player.ITEM_CLASS_ARMOR && (p.armorProficiency() & subClassMask) == 0) {
            p.addArmorProficiency(subClassMask);
        }
    }

    /** Effect 44 — SPELL_EFFECT_SKILL_STEP. CMaNGOS SetSkillStep(misc, damage). */
    public static void skillStep(Unit target, int skillId, int step) {
        if (target instanceof Player p) {
            org.tbc.world.content.SpellTrainedSkills.show(p, org.tbc.world.content.SkillRanks.raise(p, skillId, step));
        }
    }

    /** Effect 36 — add TriggerSpell / misc to the player's book (spells-and-auras.md). */
    public static void learnSpell(SpellEngine e, Unit target, int spellId) {
        if (!(target instanceof Player p) || spellId <= 0) {
            return;
        }
        if (!p.spells.contains(spellId)) {
            p.spells.add(spellId);
        }
        // Player::addSpell -> UpdateSpellTrainedSkills(spell_id, true): weapon / armor line for the spell.
        org.tbc.world.content.SpellTrainedSkills.applyAndSend(p, e.skillLineAbilities(), spellId);
    }

    /**
     * Effect 133 — SPELL_EFFECT_UNLEARN_SPECIALIZATION. CMaNGOS removeSpell(EffectTriggerSpell).
     * Unlearn Spellfire Tailoring 41299 removes 26797. SpellInfo.misc holds the trigger id.
     */
    public static void unlearnSpecialization(Unit target, int spellId) {
        if (!(target instanceof Player p) || spellId <= 0) {
            return;
        }
        p.removeSpell(spellId);
    }
}
