package org.tbc.world.spell;

import org.tbc.world.entity.Creature;
import org.tbc.world.entity.Unit;
import org.tbc.world.gamedata.SpellTemplate;
import org.tbc.world.gamedata.SpellTemplates;

import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;

/** Which creatures a spell may be aimed at: Polymorph no elementals, Sap nobody who is already fighting. */
public final class TargetLimits {
    /** SPELL_ATTR_EX_ONLY_PEACEFUL_TARGETS. */
    private static final int ATTR_EX_ONLY_PEACEFUL_TARGETS = 0x00000100;
    /** Dismiss Pet, Taming Lesson and Control Robot: Spell::CheckTargetCreatureType skips them. */
    private static final Set<Integer> ANY_TYPE = Set.of(2641, 23356, 30009);

    private final Map<Integer, Integer> types = new HashMap<>();
    private final Set<Integer> peaceful = new HashSet<>();

    /** {@code typeMask} has bit n-1 for creature type n; 0 is every type. */
    public void put(int spell, int typeMask, boolean onlyPeaceful) {
        if (typeMask != 0 && !ANY_TYPE.contains(spell)) {
            types.put(spell, typeMask);
        }
        if (onlyPeaceful) {
            peaceful.add(spell);
        }
    }

    /** Spell::CheckCast. 0 when the spell may go to this target. */
    int castError(Unit target, int spell) {
        if (!(target instanceof Creature c)) {
            return 0;
        }
        int allowed = types.getOrDefault(spell, 0);
        if (allowed != 0 && c.creatureType > 0 && (allowed & 1 << c.creatureType - 1) == 0) {
            return SpellEngine.SPELL_FAILED_BAD_TARGETS;
        }
        return peaceful.contains(spell) && c.inCombat ? DummySpells.SPELL_FAILED_TARGET_AFFECTING_COMBAT : 0;
    }

    void load(SpellTemplates spells) {
        for (SpellTemplate s : spells) {
            boolean peaceful = (s.attributes().ex() & ATTR_EX_ONLY_PEACEFUL_TARGETS) != 0;
            if (peaceful || s.demands().creatureTypes() != 0) {
                put(s.id(), s.demands().creatureTypes(), peaceful);
            }
        }
    }
}
