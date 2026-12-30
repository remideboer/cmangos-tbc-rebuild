package org.tbc.world.spell;

import org.tbc.common.WowBuffer;
import org.tbc.world.combat.Relations;
import org.tbc.world.entity.Player;
import org.tbc.world.entity.Unit;
import org.tbc.world.map.GameMap;
import org.tbc.world.net.wow8606.Opcodes;
import org.tbc.world.net.wow8606.UpdateFields;
import org.tbc.world.spell.SpellEngine.SpellInfo;
import org.tbc.world.world.Broadcaster;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ThreadLocalRandom;
import java.util.function.BiConsumer;
import java.util.function.Predicate;

/**
 * Spell::EffectDispel, EffectDispelMechanic and EffectStealBeneficialBuff: a dispel takes only what is of its kind,
 * and of magic only what harms a friend or helps an enemy. An aura whose caster resists dispels can stay.
 *
 * <p>Changes when: something else can be dispelled or stolen.
 * <p>Works with: {@code UnitEffects} (calls it for the effects), {@link AuraFarewells} (auras that strike back),
 * {@link Relations} (friend or enemy), {@link ConsumedAuras} and {@link ItemProcs} (take auras off with it),
 * {@link SpellMods} (resistance by talents).
 */
public final class SpellDispel {
    private static final int MAGIC = 1;
    private static final int POISON = 4;
    /** DISPEL_ALL: magic, curse, disease and poison. */
    private static final int ALL = 7;
    /** RemoveAurasDueToSpellBySteal. */
    private static final int STOLEN_AT_MOST_MS = 120_000;
    /** Devour Magic of the felhunter, and what it heals by. */
    private static final Map<Integer, Integer> MEALS = Map.of(19505, 19658, 19731, 19732, 19734, 19733, 19736, 19735,
            27276, 27278, 27277, 27279);

    private SpellDispel() {}

    /** Effect 38; {@code misc} is the DispelType. */
    public static void cast(SpellEngine e, Unit caster, Unit target, SpellInfo sp, long nowMs) {
        List<Integer> gone = run(e, caster, target, sp, nowMs,
                a -> dispellable(e, caster, target, a.spellId(), sp.misc()));
        SpellInfo meal = gone.isEmpty() ? null : e.info(MEALS.getOrDefault(sp.id(), 0));
        if (meal != null) {
            var before = caster.heals.mark();
            e.apply(caster, caster, meal, nowMs);
            send(e, caster, caster).accept(Opcodes.SMSG_SPELLHEALLOG, SpellCastPackets.encodeHealLog(caster.guid, caster.guid, meal.id(),
                    caster.heals.since(before), caster.heals.critSince(before)));
        }
    }

    /** Effect 108; {@code misc} is the mechanic. */
    public static void mechanic(SpellEngine e, Unit caster, Unit target, SpellInfo sp, long nowMs) {
        int mechanic = sp.misc();
        if (mechanic > 0) {
            run(e, caster, target, sp, nowMs,
                    a -> a.mechanic() == mechanic || e.rules.immunity.has(a.spellId(), 1 << mechanic - 1));
        }
    }

    /** Effect 126: the buff goes on for the thief, two minutes at most. */
    public static void steal(SpellEngine e, Unit thief, Unit target, SpellInfo sp, long nowMs) {
        if (thief == null || target == null || thief == target) {
            return;
        }
        List<Unit.Aura> before = List.copyOf(target.auras);
        BiConsumer<Integer, byte[]> send = send(e, thief, target);
        for (int spell : pick(e, target, sp, a -> ofKind(e, a.spellId(), sp.misc())
                && e.rules.auraTargets.positive(a.spellId()), new ArrayList<>())) {
            Unit.Aura taken = before.stream().filter(a -> a.spellId() == spell).findFirst().orElseThrow();
            take(e, target, spell);
            send.accept(Opcodes.SMSG_SPELLSTEALLOG, SpellMiscPackets.encodeSpellStealLog(target, thief, sp.id(), spell));
            give(e, thief, taken, nowMs);
        }
    }

    private static void give(SpellEngine e, Unit thief, Unit.Aura taken, long nowMs) {
        SpellInfo buff = e.info(taken.spellId());
        if (buff == null) {
            thief.auras.add(taken);
            return;
        }
        e.apply(thief, thief, buff, nowMs);
        List<SpellInfo> extras = e.extraEffectsOf(buff.id());
        for (int i = 0; extras != null && i < extras.size(); i++) {
            e.apply(thief, thief, extras.get(i), nowMs);
        }
        long left = taken.expireAtMs() == 0 ? STOLEN_AT_MOST_MS
                : Math.min(STOLEN_AT_MOST_MS, Math.max(1, taken.expireAtMs() - nowMs));
        thief.auras.replaceAll(a -> a.spellId() != buff.id() ? a : new Unit.Aura(a.spellId(), (int) left, a.stacks(),
                a.mechanic(), nowMs + left, a.amplitudeMs(), a.nextTickAtMs(), a.casterGuid()));
        if (thief.hasAura(buff.id())) {
            AuraSlots.sendApply(thief, thief, buff.id(), (int) left, (int) left, send(e, thief, thief));
        }
    }

    /** SpellAuraHolder::IsDispellableByMask. */
    private static boolean dispellable(SpellEngine e, Unit caster, Unit target, int spell, int kind) {
        if (!ofKind(e, spell, kind)) {
            return false;
        }
        return kind == 0 || e.rules.immunity.auras.dispel(spell) != MAGIC
                || e.rules.auraTargets.positive(spell) == hostile(e, caster, target);
    }

    private static boolean hostile(SpellEngine e, Unit caster, Unit target) {
        return caster instanceof Player p ? !e.rules.friendly(p, target)
                : caster != target && Relations.canAttack(caster, target, e.rules.factions);
    }

    /** Kind 0 is a dispel without a kind, which takes anything. */
    private static boolean ofKind(SpellEngine e, int spell, int kind) {
        int own = e.rules.immunity.auras.dispel(spell);
        return kind == 0 || (kind == ALL ? own >= MAGIC && own <= POISON : own == kind);
    }

    private static int count(SpellInfo sp) {
        return Math.max(1, (sp.minDmg() + sp.maxDmg()) / 2);
    }

    private static List<Integer> run(SpellEngine e, Unit caster, Unit target, SpellInfo sp, long nowMs,
            Predicate<Unit.Aura> fits) {
        List<Integer> kept = new ArrayList<>();
        List<Integer> gone = target == null ? List.of() : pick(e, target, sp, fits, kept);
        BiConsumer<Integer, byte[]> send = send(e, caster, target);
        if (!gone.isEmpty()) {
            send.accept(Opcodes.SMSG_SPELLDISPELLOG,
                    encodeLog(target.guid, caster.guid, sp.id(), gone.stream().distinct().toList()));
            for (int spell : gone) {
                target.auras.stream().filter(a -> a.spellId() == spell).findFirst().ifPresent(a -> {
                    boolean last = !take(e, target, spell);
                    AuraFarewells.dispelled(e, e.effectMap, caster, target, a, last, nowMs);
                });
            }
        }
        if (!kept.isEmpty()) {
            send.accept(Opcodes.SMSG_DISPEL_FAILED, encodeFailed(caster.guid, target.guid, sp.id(), kept));
        }
        return gone;
    }

    /** One application less, or the end of the aura: then false. */
    static boolean take(SpellEngine e, Unit target, int spell) {
        if (!AuraModifiers.peel(e, target, spell)) {
            OneTarget.drop(e, target, spell);
            return false;
        }
        Unit.Aura a = target.auras.stream().filter(x -> x.spellId() == spell).findFirst().orElseThrow();
        int slot = AuraSlots.slotOf(target, spell);
        if (slot >= 0) {
            Drains.show(target, UpdateFields.UNIT_FIELD_AURAAPPLICATIONS + slot / 4, send(e, target, target));
        }
        SpellInfo sp = e.info(a.spellId());
        if (sp != null) {
            AuraStatPackets.send(target, sp, send(e, target, target));
        }
        return true;
    }

    /** Spell::ProcessDispelList: any of them, or the last one for a dispel without a kind. {@code kept} gets what resisted. */
    private static List<Integer> pick(SpellEngine e, Unit target, SpellInfo sp, Predicate<Unit.Aura> fits,
            List<Integer> kept) {
        List<Unit.Aura> left = new ArrayList<>(target.auras.stream().filter(fits).toList());
        List<Integer> gone = new ArrayList<>();
        Map<Unit.Aura, Integer> taken = new HashMap<>();
        for (int i = 0; i < count(sp) && !left.isEmpty(); i++) {
            Unit.Aura a = left.get(sp.misc() == 0 ? left.size() - 1 : ThreadLocalRandom.current().nextInt(left.size()));
            int stack = e.rules.enchants.stackLimit(a.spellId()) > 1 ? a.stacks() : 1;
            if (taken.merge(a, 1, Integer::sum) >= stack) {
                left.remove(a);
            }
            int resist = resists(e, target, a);
            (resist > 0 && e.missRoll.getAsDouble() * 100 < resist ? kept : gone).add(a.spellId());
        }
        return gone;
    }

    /** SPELLMOD_RESIST_DISPEL_CHANCE of whoever cast the aura, such as Contagion, and its aura 178. */
    private static int resists(SpellEngine e, Unit target, Unit.Aura aura) {
        Unit caster = AuraFarewells.casterOf(e.effectMap, aura, target);
        return caster == null ? 0 : caster.dispelResistBonus()
                + SpellMods.apply(caster, aura.spellId(), SpellModifiers.SPELLMOD_RESIST_DISPEL_CHANCE, 0);
    }

    private static BiConsumer<Integer, byte[]> send(SpellEngine e, Unit caster, Unit target) {
        return e.effectMap != null ? Broadcaster.messageToSetSink(e.effectMap, caster, target, GameMap.VISIBILITY)
                : e.effectSend != null ? e.effectSend : (op, payload) -> { };
    }

    static byte[] encodeLog(long victim, long caster, int spell, List<Integer> gone) {
        WowBuffer b = new WowBuffer(32 + gone.size() * 5);
        b.putPackedGuid(victim);
        b.putPackedGuid(caster);
        b.putU32(spell);
        b.putU8(0);
        b.putU32(gone.size());
        for (int id : gone) {
            b.putU32(id);
            b.putU8(0);
        }
        return b.array();
    }

    static byte[] encodeFailed(long caster, long victim, int spell, List<Integer> kept) {
        WowBuffer b = new WowBuffer(20 + kept.size() * 4);
        b.putU64(caster);
        b.putU64(victim);
        b.putU32(spell);
        kept.forEach(b::putU32);
        return b.array();
    }
}
