package org.tbc.world.spell;

import org.tbc.world.entity.Player;
import org.tbc.world.entity.Unit;
import org.tbc.world.net.wow8606.UpdateBuilder;
import org.tbc.world.net.wow8606.UpdateFields;

import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import java.util.function.BiConsumer;

/**
 * Food and drink: which auras they are, the health or mana they give bit by bit, so that the bar rises while somebody
 * sits, and the Well Fed that some food leaves.
 *
 * <p>Changes when: eating or drinking gives something else, or at another pace.
 * <p>Works with: {@link AuraHolderRefresh} (starts the time), {@code AuraPulseService} (calls it at every step of the
 * world), {@code CompanionEatDrink} (asks which auras are food).
 */
public final class EatDrink {

    private EatDrink() {
    }

    /** Food/drink: STANDING_CANCELS plus MOD_REGEN or MOD_POWER_REGEN. Client shows amount per 5s. */
    public static boolean is(SpellEngine e, SpellInfo sp) {
        if (sp == null || (sp.aura() != AuraEngine.SPELL_AURA_MOD_REGEN
                && sp.aura() != AuraEngine.SPELL_AURA_MOD_POWER_REGEN)) {
            return false;
        }
        return (e.catalog.auraInterruptFlags(sp.id()) & SpellEngine.AURA_INTERRUPT_FLAG_STANDING_CANCELS) != 0;
    }

    /**
     * Whole periods of eat/drink pay {@code amount}. Partial time pays {@code amount * elapsed / 5s}
     * so the health bar rises through the buff instead of one lump at the end.
     */
    static int gain(int amount, int periodMs, long elapsedMs) {
        if (amount <= 0 || periodMs <= 0 || elapsedMs <= 0) {
            return 0;
        }
        return (int) ((long) amount * elapsedMs / periodMs);
    }

    /**
     * Credit eat/drink since the aura's nextTick (last credit time). Returns true so the periodic
     * pulse does not also add a full amplitude lump.
     */
    public static boolean accrue(Unit target, Unit.Aura aura, SpellInfo sp, long now,
                                 BiConsumer<Integer, byte[]> send) {
        if (target == null || aura == null || sp == null || !target.alive()) {
            return true;
        }
        int idx = -1;
        for (int i = 0; i < target.auras.size(); i++) {
            if (target.auras.get(i).spellId() == aura.spellId()
                    && target.auras.get(i).nextTickAtMs() == aura.nextTickAtMs()) {
                idx = i;
                break;
            }
        }
        if (idx < 0) {
            return true;
        }
        int amount = (sp.minDmg() + sp.maxDmg()) / 2;
        long elapsed = now - aura.nextTickAtMs();
        int gain = gain(amount, SpellEngine.FOOD_AMPLITUDE_MS, elapsed);
        if (gain <= 0) {
            return true;
        }
        boolean food = sp.aura() == AuraEngine.SPELL_AURA_MOD_REGEN;
        boolean mana = sp.aura() == AuraEngine.SPELL_AURA_MOD_POWER_REGEN && hasPool(target);
        if (!food && !mana) {
            return true;
        }
        long consumed = (long) gain * SpellEngine.FOOD_AMPLITUDE_MS / amount;
        target.auras.set(idx, aura.withNextTick(aura.nextTickAtMs() + consumed));
        if (food) {
            target.setHealth(target.health() + gain);
            if (send != null) {
                var hp = UpdateBuilder.maybeCompress(UpdateBuilder.values(target, UpdateFields.UNIT_FIELD_HEALTH));
                send.accept(hp.opcode(), hp.payload());
            }
            return true;
        }
        target.setPower(target.power() + gain);
        if (send != null) {
            var pwr = UpdateBuilder.maybeCompress(UpdateBuilder.values(target, UpdateFields.UNIT_FIELD_POWER1));
            send.accept(pwr.opcode(), pwr.payload());
        }
        return true;
    }

    /** What {@code food} leaves on whoever keeps eating it, or null for plain food. */
    public static SpellInfo wellFed(SpellEngine e, int food) {
        SpellInfo bite = bite(e, food);
        return bite == null ? null : e.catalog.info(e.catalog.triggerSpellId(food));
    }

    /** The effect of the food that casts Well Fed after a while, ten seconds in 2.4.3. */
    private static SpellInfo bite(SpellEngine e, int food) {
        List<SpellInfo> extras = e.catalog.extraEffectsOf(food);
        return extras == null ? null : extras.stream()
                .filter(x -> x.aura() == AuraEngine.SPELL_AURA_PERIODIC_TRIGGER_SPELL && x.amplitudeMs() > 0)
                .findFirst().orElse(null);
    }

    /** Well Fed lands once in a meal. One that is left from an earlier meal starts over. */
    public static void feed(SpellEngine e, Unit eater, Unit.Aura meal, long now, BiConsumer<Integer, byte[]> send) {
        SpellInfo fed = wellFed(e, meal.spellId());
        if (fed == null || !eater.alive()) {
            return;
        }
        long due = meal.expireAtMs() - meal.durationMs() + bite(e, meal.spellId()).amplitudeMs();
        if (now < due || since(eater, fed.id()) >= due) {
            return;
        }
        e.apply(eater, eater, fed, now);
        if (since(eater, fed.id()) < due) {
            // Something better holds its place, and then its other stats stay away too.
            return;
        }
        List<SpellInfo> stats = new ArrayList<>(List.of(fed));
        for (SpellInfo extra : Objects.requireNonNullElse(e.catalog.extraEffectsOf(fed.id()), List.<SpellInfo>of())) {
            e.apply(eater, eater, extra, now);
            stats.add(extra);
        }
        if (send != null) {
            AuraSlots.sendApply(eater, eater, fed.id(), fed.durationMs(), fed.durationMs(), send);
            stats.forEach(stat -> AuraStatPackets.send(eater, stat, send));
        }
    }

    /** When the aura landed, or before everything when it is not there. */
    private static long since(Unit unit, int spell) {
        return unit.auras.stream().filter(a -> a.spellId() == spell)
                .mapToLong(a -> a.expireAtMs() - a.durationMs()).max().orElse(Long.MIN_VALUE);
    }

    /** Whoever stands up stops eating and drinking. */
    public static void stop(SpellEngine e, Unit target, BiConsumer<Integer, byte[]> send) {
        AuraRemoval.removeWithInterruptFlags(e, target, SpellEngine.AURA_INTERRUPT_FLAG_STANDING_CANCELS, send);
    }

    /** A drink only gives mana to who uses mana at all. */
    private static boolean hasPool(Unit target) {
        if (target.maxPower() <= 0) {
            return false;
        }
        if (target instanceof Player player) {
            return player.powerType == Player.POWER_MANA;
        }
        int power = (target.getInt(UpdateFields.UNIT_FIELD_BYTES_0) >>> 24) & 0xFF;
        return power == Unit.POWER_MANA;
    }
}
