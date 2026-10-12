package org.tbc.world.companion.role;

import org.tbc.world.spell.AuraEngine;
import org.tbc.world.spell.SpellEngine;

import java.util.EnumSet;
import java.util.Set;

/** Classify companion bar spells from SpellInfo effects/auras. */
public final class CompanionAbilityTags {
    private CompanionAbilityTags() {}

    public static Set<AbilityTag> tags(SpellEngine.SpellInfo sp) {
        EnumSet<AbilityTag> out = EnumSet.noneOf(AbilityTag.class);
        if (sp == null) {
            return out;
        }
        int effect = sp.effect();
        int aura = sp.aura();
        if (effect == SpellEngine.EFFECT_HEAL || effect == SpellEngine.EFFECT_HEAL_PCT
                || effect == SpellEngine.EFFECT_HEAL_MAX_HEALTH) {
            out.add(AbilityTag.HEAL);
        }
        if (aura == AuraEngine.SPELL_AURA_PERIODIC_HEAL) {
            out.add(AbilityTag.HOT);
        }
        if (effect == SpellEngine.EFFECT_SCHOOL_DAMAGE) {
            out.add(AbilityTag.SCHOOL_DAMAGE);
        }
        if (effect == SpellEngine.EFFECT_WEAPON_DAMAGE
                || effect == SpellEngine.EFFECT_WEAPON_DAMAGE_NOSCHOOL
                || effect == SpellEngine.EFFECT_WEAPON_PERCENT_DAMAGE) {
            out.add(AbilityTag.WEAPON_DAMAGE);
        }
        if (aura == SpellEngine.SPELL_AURA_PERIODIC_DAMAGE) {
            out.add(AbilityTag.PERIODIC_DAMAGE);
        }
        if (effect == SpellEngine.EFFECT_ATTACK_ME || aura == AuraEngine.SPELL_AURA_MOD_TAUNT) {
            out.add(AbilityTag.TAUNT);
            out.add(AbilityTag.THREAT);
        }
        if (effect == SpellEngine.EFFECT_THREAT || aura == AuraEngine.SPELL_AURA_MOD_THREAT) {
            out.add(AbilityTag.THREAT);
        }
        return out;
    }

    public static boolean has(SpellEngine.SpellInfo sp, AbilityTag tag) {
        return tags(sp).contains(tag);
    }
}
