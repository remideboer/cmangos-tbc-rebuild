package org.tbc.world.content;

import org.tbc.world.entity.Creature;

import java.util.Map;
import java.util.Set;

/** creature_template StaticFlags1 that change what the player sees (CreatureStaticFlags in CMaNGOS). */
public final class CreatureStaticFlags {
    public static final int NO_LOOT = 0x00000004;
    public static final int UNKILLABLE = 0x00000008;
    public static final int SESSILE = 0x00000100;
    /** NO_MELEE_FLEE: used in the data for creatures that never swing. */
    public static final int NO_MELEE = 0x00100000;
    /** ExtraFlags CREATURE_EXTRA_FLAG_NO_MELEE. */
    public static final int EXTRA_NO_MELEE = 0x00020000;

    /**
     * Practice dummies whose row in an older tbc-db lacks flags that the current tbc-db has.
     * Theramore Combat Dummy and Undercity Practice Dummy.
     */
    private static final Map<Integer, Integer> CORRECTIONS = Map.of(
            4952, NO_LOOT | UNKILLABLE | SESSILE,
            5652, SESSILE);

    /** Theramore Combat Dummy, Training Dummy and Advanced Training Dummy. */
    private static final Set<Integer> PRACTICE_TARGETS = Set.of(4952, 17578, 24792);

    private CreatureStaticFlags() {
    }

    static void apply(Creature c, int fromTemplate) {
        int flags = fromTemplate | CORRECTIONS.getOrDefault(c.entry, 0);
        c.noLoot = (flags & NO_LOOT) != 0;
        c.unkillable = (flags & UNKILLABLE) != 0;
        c.meleeEnabled = (flags & NO_MELEE) == 0 && (c.extraFlags & EXTRA_NO_MELEE) == 0;
        c.practiceTarget = PRACTICE_TARGETS.contains(c.entry);
        if ((flags & SESSILE) != 0) {
            c.combatMovement = false;
        }
    }
}
