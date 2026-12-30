package org.tbc.world.companion;

import org.tbc.world.entity.Creature;
import org.tbc.world.entity.Player;
import org.tbc.world.entity.Unit;
import org.tbc.world.spell.AuraSlots;
import org.tbc.world.spell.Judgement;
import org.tbc.world.spell.SpellEngine;
import org.tbc.world.spell.SpellInfo;
import org.tbc.world.world.World;

import java.util.List;

/**
 * Puts the auras of a companion's spell on whoever is hit, and shows their icons.
 *
 * <p>Changes when: another part of a companion's spell has to leave an aura, or the client needs to be told in another
 * way.
 */
public final class CompanionSpellAuras {
    /** Primary effect plus spell_template effects 2 and 3. Damage is the sum of hit effects. */
    static int applyCompanionSpell(World world, Player owner, Creature body, Creature prey, int spellId,
            SpellInfo sp, long now) {
        if (Judgement.isJudgement(spellId) && owner.companion != null) {
            int judged = Judgement.apply(world.spells, owner.companion.snapshot(), prey, now);
            Judgement.spend(world.spells, body, (op, payload) -> CompanionViewers.sendToCombatViewers(world, owner, body, prey, op, payload));
            return Math.max(0, judged);
        }
        int dmg = 0;
        int got = world.spells.apply(body, prey, sp, now);
        if (isCombatDamageEffect(sp.effect()) && got > 0) {
            dmg += got;
        }
        List<SpellInfo> extras = world.spells.catalog.extraEffectsOf(spellId);
        if (extras == null) {
            return dmg;
        }
        for (int i = 0; i < extras.size(); i++) {
            SpellInfo extra = extras.get(i);
            Unit unit = world.spells.rules.auraTargets.unitFor(spellId, i + 1, body, prey, prey);
            int extraDmg = world.spells.apply(body, unit, extra, now);
            if (isCombatDamageEffect(extra.effect()) && extraDmg > 0) {
                dmg += extraDmg;
            }
        }
        return dmg;
    }

    /** Aura icon for the hit's debuff. The client only shows a slot that was sent. */
    static void publishCompanionAuras(World world, Player owner, Creature body, Creature prey,
            int spellId, SpellInfo sp) {
        java.util.function.BiConsumer<Integer, byte[]> send = (op, payload) ->
                CompanionViewers.sendToCombatViewers(world, owner, body, prey, op, payload);
        if (isAuraEffect(sp.effect())) {
            sendAuraIcon(world, body, prey, sp, send);
        }
        List<SpellInfo> extras = world.spells.catalog.extraEffectsOf(spellId);
        if (extras == null) {
            return;
        }
        for (SpellInfo extra : extras) {
            if (isAuraEffect(extra.effect())) {
                sendAuraIcon(world, body, prey, extra, send);
            }
        }
    }

    private static void sendAuraIcon(World world, Creature body, Creature prey, SpellInfo sp,
            java.util.function.BiConsumer<Integer, byte[]> send) {
        int dur = sp.durationMs();
        if (dur <= 0) {
            SpellInfo primary = world.spells.catalog.info(sp.id());
            if (primary != null && primary.durationMs() > 0) {
                dur = primary.durationMs();
            }
        }
        AuraSlots.sendApply(prey, body, sp.id(), dur, dur, send);
    }

    static boolean isAuraEffect(int effect) {
        return effect == SpellEngine.EFFECT_APPLY_AURA;
    }

    static boolean isCombatDamageEffect(int effect) {
        return effect == SpellEngine.EFFECT_SCHOOL_DAMAGE
                || effect == SpellEngine.EFFECT_WEAPON_DAMAGE
                || effect == SpellEngine.EFFECT_WEAPON_DAMAGE_NOSCHOOL
                || effect == SpellEngine.EFFECT_NORMALIZED_WEAPON_DMG;
    }

    static boolean isHealEffect(int effect) {
        return effect == SpellEngine.EFFECT_HEAL;
    }

    /** Buff or HoT: the ally gets a visible aura slot after the cast. */
    static boolean appliesFriendlyAura(SpellInfo sp) {
        return org.tbc.world.companion.role.CompanionAbilityTags.isBuff(sp)
                || org.tbc.world.companion.role.CompanionAbilityTags.has(sp,
                        org.tbc.world.companion.role.AbilityTag.HOT);
    }

    private CompanionSpellAuras() {
    }
}
