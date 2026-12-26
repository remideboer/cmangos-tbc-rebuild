package org.tbc.world.entity;

/**
 * The kinds of item a character wears, as item_template subclasses. Rebuilt at every gear change.
 * {@code armor}: the heaviest of cloth 1, leather 2, mail 3 and plate 4, 0 for none. The weapons are -1 for an empty hand.
 */
public record WornKinds(int armor, boolean shield, int mainHand, int offHand, int ranged) {
    public static final int EMPTY = -1;
    public static final WornKinds NOTHING = new WornKinds(0, false, EMPTY, EMPTY, EMPTY);

    /** {@code hand}: an attack type of {@link Unit}. */
    public int weapon(int hand) {
        return hand == Unit.BASE_ATTACK ? mainHand : hand == Unit.OFF_ATTACK ? offHand : ranged;
    }
}
