package org.tbc.world.spell;

import org.tbc.world.entity.Seed;
import org.tbc.world.entity.Unit;
import org.tbc.world.spell.SpellEngine.SpellInfo;

import java.util.List;
import java.util.Map;

/**
 * Seed of Corruption: a curse of damage that bursts once its holder has lost enough health (SeedOfCorruption and
 * SeedOfCorruptionNpc of CMaNGOS). The second effect says how much that is.
 */
public final class SeedSpells {
    public static final int WARLOCK = 27243;
    private static final int WARLOCK_BURST = 27285;
    private static final int NPC_BURST = 32865;
    /** The database gives the burst of creatures no damage; this is the guess of CMaNGOS. */
    private static final int NPC_BURST_DAMAGE = 2_000;
    private static final Map<Integer, Integer> BURSTS = Map.of(WARLOCK, WARLOCK_BURST, 32863, NPC_BURST,
            36123, NPC_BURST, 38252, NPC_BURST, 39367, NPC_BURST, 44141, 43991);

    private SeedSpells() {
    }

    /** {@code sp} came on, or came on again: the count starts anew. */
    static void planted(SpellEngine e, Unit holder, SpellInfo sp) {
        List<SpellInfo> extras = e.extraEffectsOf(sp.id());
        if (sp.durationMs() > 0 && extras != null && !extras.isEmpty() && BURSTS.containsKey(sp.id())) {
            holder.seed = new Seed(sp.id(), TriggeredSpells.worth(extras.get(0)));
        }
    }

    /** What {@code seed} bursts into, or null when the database does not have it. */
    public static SpellInfo burst(SpellEngine e, int seed) {
        SpellInfo burst = e.info(BURSTS.get(seed));
        return burst == null || seed == WARLOCK ? burst : TriggeredSpells.exactly(burst, NPC_BURST_DAMAGE);
    }
}
