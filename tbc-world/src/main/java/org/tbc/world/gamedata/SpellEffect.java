package org.tbc.world.gamedata;

/**
 * One of the effects of a spell: what it does, to whom, and how much.
 *
 * <p>Changes when: a rule needs something about an effect that is not here yet.
 *
 * @param kind the SPELL_EFFECT_* number; 0 is no effect
 * @param aura the SPELL_AURA_* number for an effect that puts an aura on somebody
 * @param perLevel what every level of the caster adds
 * @param perComboPoint what every combo point adds
 * @param periodMs time between two ticks
 * @param item the item it makes; for a talent the low half of the spells that it changes
 * @param trigger the spell it casts or teaches
 * @param targetA who or where, first half of the pair of the client
 * @param targetB who or where, second half
 * @param radius row of SpellRadius.dbc
 * @param multiple how much of a drain comes back to the caster
 * @param nextTarget what is left of the amount for the next target of a chain
 * @param ofSpellPower part of the spell power that counts
 * @param ofAttackPower part of the attack power that counts
 */
public record SpellEffect(int kind, int aura, int basePoints, int baseDice, int dieSides, float perLevel,
                          float perComboPoint, int periodMs, int misc, int miscB, int item, int trigger, int mechanic,
                          int targetA, int targetB, int radius, int chainTargets, float multiple, float nextTarget,
                          float ofSpellPower, float ofAttackPower) {

    /** The amount in the tooltip of an effect without dice. */
    public int amount() {
        return basePoints + baseDice;
    }

    /** {@link #item} as a set of spells: an unsigned number. */
    public long itemAsMask() {
        return Integer.toUnsignedLong(item);
    }
}
