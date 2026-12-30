package org.tbc.world.entity;

/**
 * The ability that waits for the next swing of a character, such as Heroic Strike.
 *
 * <p>Changes when: such an ability is queued or used up in another way.
 */
public final class NextSwing {
    public boolean nextMeleeSwingQueued;
    private int nextMeleeBonus;
    /** CURRENT_MELEE_SPELL id while SPELL_ATTR_ON_NEXT_SWING is preparing (Heroic Strike, etc.). */
    private int nextMeleeSpellId;
    private int nextMeleeCastCount;

    public void queueNextMeleeSwing() {
        queueNextMeleeSwing(0);
    }

    public void queueNextMeleeSwing(int bonusDamage) {
        nextMeleeSwingQueued = true;
        nextMeleeBonus = bonusDamage;
    }

    /**
     * Spell::prepare for ON_NEXT_SWING — queue CURRENT_MELEE_SPELL; cast() lands on the next mainhand swing.
     */
    public void queueNextMeleeSpell(int spellId, int castCount, int bonusDamage) {
        nextMeleeSwingQueued = true;
        nextMeleeSpellId = spellId;
        nextMeleeCastCount = castCount;
        nextMeleeBonus = bonusDamage;
    }

    public boolean hasNextMeleeSwingQueued() {
        return nextMeleeSwingQueued;
    }

    public boolean hasNextMeleeSpellQueued() {
        return nextMeleeSwingQueued && nextMeleeSpellId != 0;
    }

    public int peekNextMeleeSpellId() {
        return nextMeleeSpellId;
    }

    public int peekNextMeleeCastCount() {
        return nextMeleeCastCount;
    }

    public int consumeNextMeleeSwing() {
        int bonus = nextMeleeBonus;
        nextMeleeSwingQueued = false;
        nextMeleeBonus = 0;
        nextMeleeSpellId = 0;
        nextMeleeCastCount = 0;
        return bonus;
    }

    public int queuedNextMeleeBonus() {
        return nextMeleeSwingQueued ? nextMeleeBonus : 0;
    }
}
