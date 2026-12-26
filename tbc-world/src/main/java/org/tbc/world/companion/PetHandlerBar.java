package org.tbc.world.companion;

import org.tbc.world.session.PetHandler;

import java.util.List;

/** Pet action-bar layout helpers for companions (CMaNGOS CharmInfo::InitPetActionBar). */
public final class PetHandlerBar {
    public static final int MAX = PetHandler.MAX_ACTION_BAR;
    /** Pet spell slots 3..6 (CMaNGOS CharmInfo). */
    public static final int SPELL_SLOT_START = 3;
    public static final int SPELL_SLOT_END = 7;
    static final int ACT_COMMAND = PetHandler.ACT_COMMAND;
    static final int ACT_REACTION = PetHandler.ACT_REACTION;
    public static final int ACT_ENABLED = PetHandler.ACT_ENABLED;
    static final int ACT_DISABLED = PetHandler.ACT_DISABLED;
    /** Unit.h CommandStates — Attack / Follow / Stay. */
    public static final int COMMAND_STAY = PetHandler.COMMAND_STAY;
    static final int COMMAND_FOLLOW = PetHandler.COMMAND_FOLLOW;
    static final int COMMAND_ATTACK = PetHandler.COMMAND_ATTACK;
    /** Unit.h ReactStates — Passiveive / Defensive / Aggressive. */
    public static final int REACT_PASSIVE = PetHandler.REACT_PASSIVE;
    static final int REACT_DEFENSIVE = PetHandler.REACT_DEFENSIVE;
    static final int REACT_AGGRESSIVE = PetHandler.REACT_AGGRESSIVE;

    private PetHandlerBar() {}

    /** The bar of a possessed creature: attack, and its spells, none of which can go on automatic. */
    public static void seedPossessed(int[] bar, List<Integer> spells) {
        bar[0] = COMMAND_ATTACK | ACT_COMMAND << 24;
        for (int i = 0; i < Math.min(spells.size(), MAX - SPELL_SLOT_START); i++) {
            bar[SPELL_SLOT_START + i] = spells.get(i) | PetHandler.ACT_PASSIVE << 24;
        }
    }

    /**
     * CMaNGOS Unit.cpp InitPetActionBar: Attack/Follow/Stay; slots 3–6 ACT_DISABLED;
     * Aggressive/Defensive/Passive. No Dismiss on the default bar.
     */
    public static void seedDefaults(int[] bar) {
        for (int i = 0; i < 3; i++) {
            bar[i] = (COMMAND_ATTACK - i) | (ACT_COMMAND << 24);
        }
        for (int i = SPELL_SLOT_START; i < SPELL_SLOT_END; i++) {
            bar[i] = ACT_DISABLED << 24;
        }
        for (int i = 0; i < 3; i++) {
            bar[7 + i] = (REACT_AGGRESSIVE - i) | (ACT_REACTION << 24);
        }
    }
}
