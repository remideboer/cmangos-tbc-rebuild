package org.tbc.world.living;

/** A fact the situation machine can see. Unknown kinds leave the state alone. */
public enum Fact {
    CAMP_CLEARED,
    RUMOR,
    /** The first player of a group entered this zone. */
    GROUP_ENTERED,
    /** The first creature in the zone died while the situation is active. */
    CAMP_BLOODIED,
    /** Everyone who was here died. The situation stays active. */
    GROUP_WIPED,
    /** The last player left the zone. */
    GROUP_LEFT
}
