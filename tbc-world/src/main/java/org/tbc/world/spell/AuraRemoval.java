package org.tbc.world.spell;

import java.util.ArrayList;
import java.util.List;
import java.util.function.BiConsumer;

import org.tbc.world.entity.Player;
import org.tbc.world.entity.Unit;
import org.tbc.world.net.wow8606.UpdateBuilder;
import org.tbc.world.net.wow8606.UpdateFields;

/**
 * Takes an aura off a unit: its modifiers, its icon, and what depends on it (CMaNGOS RemoveAurasWithInterruptFlags and
 * RemoveAura).
 *
 * <p>Changes when: something else has to be cleaned up with an aura. Why an aura ends is decided by its callers.
 * <p>Works with: {@link AuraEndings}, {@link Channels} and {@link Forms} (some of the callers), {@link AuraSlots} (the
 * icon), {@link DummySpells} and {@link ItemProcs} (auras with something of their own to clean up).
 */
public final class AuraRemoval {

    private AuraRemoval() {
    }

    /** Reverse the modifiers when a timed holder expires or is cancelled. */
    public static void unapply(SpellEngine engine, Unit target, int spellId) {
        if (target == null) {
            return;
        }
        engine.rules.sheets.touch(target);
        endCompanions(engine, target, spellId);
        ItemProcs.ended(engine, target, spellId);
        boolean rode = target.isMounted();
        undo(engine, target, spellId);
        DummyProcs.endCombustion(target, spellId);
        if (rode && !target.isMounted()) {
            engine.rules.mounts.left(engine, target);
        }
        if (isForm(engine, spellId)) {
            engine.rules.forms.leave(engine, target);
        }
    }

    private static void undo(SpellEngine engine, Unit target, int spellId) {
        List<SpellInfo> held = target.applied.of(spellId);
        if (held != null) {
            target.applied.end(spellId);
            engine.rules.interrupts.ended(target, spellId);
            engine.rules.diminishing.ended(engine, target, spellId);
            target.scriptedAuraAmounts.remove(spellId);
            held.forEach(e -> engine.auras().unapply(target, e));
            if (held.stream().anyMatch(AuraLanding::affectsVisibility)) {
                engine.wiring().visibilityUpdater().accept(target);
            }
            return;
        }
        SpellInfo sp = engine.catalog.info(spellId);
        boolean vis = false;
        if (sp != null) {
            engine.auras().unapply(target, DummySpells.appliedRow(target, sp));
            vis = AuraLanding.affectsVisibility(sp);
        }
        List<SpellInfo> extras = engine.catalog.extraEffectsOf(spellId);
        if (extras != null) {
            for (SpellInfo e : extras) {
                engine.auras().unapply(target, e);
                vis = vis || AuraLanding.affectsVisibility(e);
            }
        }
        if (vis) {
            engine.wiring().visibilityUpdater().accept(target);
        }
    }

    /** The lasting aura a form triggered ends with that form, such as the crit of Moonkin Form. */
    private static void endCompanions(SpellEngine engine, Unit target, int spellId) {
        List<SpellInfo> extras = isForm(engine, spellId) ? engine.catalog.extraEffectsOf(spellId) : null;
        if (extras == null) {
            return;
        }
        for (SpellInfo e : extras) {
            if (e.effect() == SpellEngine.EFFECT_TRIGGER_SPELL && target.hasAura(e.misc())) {
                drop(engine, target, e.misc(), target instanceof Player p && p.session != null ? p.session::send : null);
            }
        }
    }

    /**
     * CMaNGOS Unit::RemoveAurasWithInterruptFlags — drop holders whose Spell.dbc AuraInterruptFlags overlap
     * {@code flags}.
     */
    public static void removeWithInterruptFlags(SpellEngine engine, Unit target, int flags,
            BiConsumer<Integer, byte[]> send) {
        if (target == null || flags == 0) {
            return;
        }
        ArrayList<Integer> drop = new ArrayList<>();
        for (Unit.Aura a : target.auras) {
            int mask = engine.catalog.auraInterruptFlags(a.spellId());
            if ((mask & flags) != 0) {
                drop.add(a.spellId());
            }
        }
        for (int spellId : drop) {
            drop(engine, target, spellId, send);
        }
    }

    /**
     * Aura::HandleAuraModShapeshift: a new stance or form ends the one before. Without this both icons stay, and
     * ending the old one later would take the new form with it.
     */
    static void leaveOtherForms(SpellEngine engine, Unit target, int newForm, BiConsumer<Integer, byte[]> send) {
        for (Unit.Aura a : List.copyOf(target.auras)) {
            if (a.spellId() != newForm && isForm(engine, a.spellId())) {
                drop(engine, target, a.spellId(), send);
            }
        }
    }

    public static boolean isForm(SpellEngine engine, int spellId) {
        SpellInfo sp = engine.catalog.info(spellId);
        List<SpellInfo> extras = engine.catalog.extraEffectsOf(spellId);
        return sp != null && sp.aura() == AuraEngine.SPELL_AURA_MOD_SHAPESHIFT
                || extras != null && extras.stream().anyMatch(e -> e.aura() == AuraEngine.SPELL_AURA_MOD_SHAPESHIFT);
    }

    public static void drop(SpellEngine engine, Unit target, int spellId, BiConsumer<Integer, byte[]> send) {
        int slot = AuraSlots.slotOf(target, spellId);
        cancel(target, spellId);
        unapply(engine, target, spellId);
        if (slot >= 0) {
            AuraSlots.clearVisible(target, slot);
        }
        if (send != null) {
            sendValues(engine, target, spellId, send);
            if (slot >= 0) {
                var upd = UpdateBuilder.maybeCompress(
                        UpdateBuilder.values(target,
                                UpdateFields.UNIT_FIELD_AURA + slot,
                                UpdateFields.UNIT_FIELD_AURAFLAGS + slot / 4,
                                UpdateFields.UNIT_FIELD_AURALEVELS + slot / 4,
                                UpdateFields.UNIT_FIELD_AURAAPPLICATIONS + slot / 4));
                send.accept(upd.opcode(), upd.payload());
            }
        }
    }

    /** CMSG_CANCEL_AURA — unapply auras of e spell id (spell.md). */
    public static void cancel(Unit target, int spellId) {
        if (target == null || spellId <= 0) {
            return;
        }
        target.auras.removeIf(a -> a.spellId() == spellId);
        if (Judgement.isSeal(spellId)) {
            Judgement.refreshSealAuraState(target);
        }
    }

    /**
     * After {@link #unapply}: push sheet fields so the client drops buffed stats
     * (CMSG_CANCEL_AURA / AURA_REMOVE_BY_EXPIRE / dispel). Same fields as when it came: {@link AuraStatPackets}.
     */
    public static void sendValues(SpellEngine engine, Unit target, int spellId, BiConsumer<Integer, byte[]> send) {
        if (target == null || send == null || spellId <= 0) {
            return;
        }
        SpellInfo sp = engine.catalog.info(spellId);
        if (sp != null) {
            AuraStatPackets.send(target, sp, send);
        }
        List<SpellInfo> extras = engine.catalog.extraEffectsOf(spellId);
        if (extras != null) {
            for (SpellInfo e : extras) {
                AuraStatPackets.send(target, e, send);
            }
        }
    }
}
