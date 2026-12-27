package org.tbc.world.escort;

/** FACTION_ESCORT_*: who may attack the NPC on its way, and whether it picks fights itself. */
final class EscortFactions {
    static final int ALLIANCE_NEUTRAL_PASSIVE = 10;
    static final int HORDE_NEUTRAL_PASSIVE = 33;
    static final int NEUTRAL_PASSIVE = 113;
    static final int ALLIANCE_NEUTRAL_ACTIVE = 231;
    static final int HORDE_NEUTRAL_ACTIVE = 232;
    static final int NEUTRAL_ACTIVE = 250;
    static final int FRIEND_PASSIVE = 290;
    static final int FRIEND_ACTIVE = 495;
    static final int ALLIANCE_PASSIVE = 774;
    static final int HORDE_PASSIVE = 775;

    private EscortFactions() {}
}
