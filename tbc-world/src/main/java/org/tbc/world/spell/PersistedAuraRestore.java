package org.tbc.world.spell;

import org.tbc.world.entity.Player;
import org.tbc.world.entity.Unit;

import java.util.ArrayList;
import java.util.List;
import java.util.function.BiConsumer;

/**
 * Puts back the auras that a character had at logout: what ran out is left out, the modifiers and icons come back, and
 * the client hears the time that is left once it knows the player.
 */
public final class PersistedAuraRestore {
    private PersistedAuraRestore() {}

    /**
     * Player::_LoadAuras after character_aura / PlayerPersist copy: drop holders that expired while
     * offline, re-apply modifiers and visible slots so create-self shows buffs/stances.
     * Does not clear unrelated slots (ON_EQUIP from applyCreateFields).
     */
    public static void restore(SpellEngine eng, Unit target, long nowMs) {
        if (target == null) {
            return;
        }
        ArrayList<Unit.Aura> kept = new ArrayList<>();
        for (Unit.Aura a : target.auras) {
            if (a.durationMs() > 0 && a.expireAtMs() <= 0 && nowMs > 0) {
                // Timed holder missing expire clock (e.g. apply with nowMs 0) — full duration from now.
                a = new Unit.Aura(a.spellId(), a.durationMs(), a.stacks(), a.mechanic(),
                        nowMs + a.durationMs(), a.amplitudeMs(),
                        a.amplitudeMs() > 0 ? nowMs + a.amplitudeMs() : 0, a.casterGuid());
            }
            if (a.expireAtMs() > 0 && nowMs > 0 && a.expireAtMs() <= nowMs) {
                int slot = AuraSlots.slotOf(target, a.spellId());
                if (slot >= 0) {
                    AuraSlots.clearVisible(target, slot);
                }
                continue;
            }
            kept.add(a);
        }
        // Characters saved before a new stance ended the old one can have two.
        List<Unit.Aura> forms = kept.stream().filter(a -> AuraRemoval.isForm(eng, a.spellId())).toList();
        if (forms.size() > 1) {
            kept.removeAll(forms.subList(0, forms.size() - 1));
        }
        target.auras.clear();
        for (Unit.Aura a : kept) {
            if (target.hasAura(a.spellId())) {
                // The form has already brought it.
                continue;
            }
            target.auras.add(a);
            target.applied.begin(a.spellId());
            SpellEngine.SpellInfo sp = eng.info(a.spellId());
            boolean own = a.casterGuid() == target.guid;
            if (sp != null) {
                AuraModifiers.restore(eng, target, sp, own);
                List<SpellEngine.SpellInfo> extras = eng.extraEffectsOf(a.spellId());
                if (extras != null) {
                    for (int i = 0; i < extras.size(); i++) {
                        if (eng.rules.auraTargets.reaches(a.spellId(), i + 1, a.casterGuid() == target.guid)) {
                            AuraModifiers.restore(eng, target, extras.get(i), own);
                        }
                    }
                }
            }
            if (AuraSlots.slotOf(target, a.spellId()) < 0) {
                AuraSlots.applyVisible(target, a.spellId(), Math.max(1, target.level), a.stacks(),
                        eng.rules.auraTargets);
            }
            eng.rules.consumed.begin(target, a.spellId());
            Procs.showCharges(eng, target, a.spellId());
        }
        target.applied.restored();
        Judgement.refreshSealAuraState(target);
    }

    /**
     * SpellAuraHolder::SendAuraDuration after create-self — remaining ms for timed restored buffs.
     * Without this the client shows 0s and treats the aura as permanent.
     */
    public static void sendDurations(Unit target, long nowMs, BiConsumer<Integer, byte[]> send) {
        if (!(target instanceof Player) || send == null || nowMs <= 0) {
            return;
        }
        for (Unit.Aura a : target.auras) {
            if (a.expireAtMs() <= nowMs) {
                continue;
            }
            int remain = (int) Math.min(Integer.MAX_VALUE, a.expireAtMs() - nowMs);
            int max = a.durationMs() > 0 ? a.durationMs() : remain;
            AuraSlots.sendApply(target, null, a.spellId(), max, remain, send);
        }
    }
}
