package org.tbc.world.spell;

import org.tbc.world.content.ObjectMgr;
import org.tbc.world.content.SkillLineAbility;
import org.tbc.world.entity.Unit;

import java.util.concurrent.ThreadLocalRandom;
import java.util.concurrent.atomic.AtomicLong;
import java.util.function.Consumer;
import java.util.function.DoubleSupplier;
import java.util.function.IntSupplier;
import java.util.function.LongSupplier;

/**
 * Collaborators the world wires into {@link SpellEngine}. {@link #defaults()} are the domain-unit-test values:
 * no-op visibility updater, seeded SkillLineAbility, no ObjectMgr, random irand(1,1000) skill rolls, spells that always do the middle of their range.
 */
public record SpellWiring(Consumer<Unit> visibilityUpdater, SkillLineAbility skillLineAbilities, ObjectMgr objectMgr,
                          LongSupplier nextItemGuid, IntSupplier craftSkillRoll, IntSupplier gatherSkillRoll,
                          DoubleSupplier amountRoll) {
    /** Every spell does the middle of its range. */
    private static final double MIDDLE = Math.nextDown(0.5);

    public static SpellWiring defaults() {
        AtomicLong seq = new AtomicLong(1);
        return new SpellWiring(u -> { }, SkillLineAbility.seeded(), null, seq::getAndIncrement,
                () -> ThreadLocalRandom.current().nextInt(1, 1001),
                () -> ThreadLocalRandom.current().nextInt(1, 1001), () -> MIDDLE);
    }

    public SpellWiring withVisibilityUpdater(Consumer<Unit> v) {
        return new SpellWiring(v, skillLineAbilities, objectMgr, nextItemGuid, craftSkillRoll, gatherSkillRoll,
                amountRoll);
    }

    public SpellWiring withSkillLineAbilities(SkillLineAbility s) {
        return new SpellWiring(visibilityUpdater, s, objectMgr, nextItemGuid, craftSkillRoll, gatherSkillRoll,
                amountRoll);
    }

    public SpellWiring withObjectMgr(ObjectMgr m) {
        return new SpellWiring(visibilityUpdater, skillLineAbilities, m, nextItemGuid, craftSkillRoll, gatherSkillRoll,
                amountRoll);
    }

    public SpellWiring withNextItemGuid(LongSupplier next) {
        return new SpellWiring(visibilityUpdater, skillLineAbilities, objectMgr, next, craftSkillRoll, gatherSkillRoll,
                amountRoll);
    }

    /** In-memory world / tests: every UpdateSkillPro roll succeeds. */
    public SpellWiring alwaysSucceedSkillRolls() {
        return new SpellWiring(visibilityUpdater, skillLineAbilities, objectMgr, nextItemGuid, () -> 1, () -> 1, amountRoll);
    }

    /** For play: a spell does anything within its range. */
    public SpellWiring withRandomAmounts() {
        return withAmountRoll(() -> ThreadLocalRandom.current().nextDouble());
    }

    SpellWiring withAmountRoll(DoubleSupplier roll) {
        return new SpellWiring(visibilityUpdater, skillLineAbilities, objectMgr, nextItemGuid, craftSkillRoll, gatherSkillRoll,
                roll);
    }

    /** Any whole number from {@code min} to {@code max}, each as likely as the next. */
    int rolled(int min, int max) {
        return max <= min ? (min + max) / 2 : min + (int) (amountRoll.getAsDouble() * (max - min + 1));
    }
}
