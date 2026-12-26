package org.tbc.world.spell;

import org.tbc.world.entity.Player;
import org.tbc.world.entity.Unit;
import org.tbc.world.spell.SpellEngine.SpellInfo;

import java.util.List;
import java.util.Map;

/**
 * Blessing of Light: who has it gets more health from Holy Light (its first effect) and Flash of Light (the second). And
 * the librams for those two heals, which are scripts in CMaNGOS as well.
 */
final class BlessingOfLight {
    private static final int PALADIN = 10;
    private static final long BLESSING = 0x10000000L;
    private static final long HOLY_LIGHT = 0x80000000L;
    private static final long FLASH_OF_LIGHT = 0x40000000L;
    /** Libram of Souls Redeemed. Flash of Light gets half. */
    private static final int SOULS_REDEEMED = 38320;
    /** Libram of Light and Libram of Divinity: healing done with Flash of Light. */
    private static final Map<Integer, Integer> FLASHES = Map.of(28851, 83, 28853, 53);

    private BlessingOfLight() {
    }

    static int benefit(SpellEngine e, Unit healer, Unit target, SpellInfo heal) {
        boolean holyLight = is(e, heal.id(), HOLY_LIGHT);
        if (!holyLight && !is(e, heal.id(), FLASH_OF_LIGHT)) {
            return 0;
        }
        int more = 0;
        for (Unit.Aura aura : target.auras) {
            SpellInfo first = is(e, aura.spellId(), BLESSING) ? e.info(aura.spellId()) : null;
            List<SpellInfo> second = e.extraEffectsOf(aura.spellId());
            if (first != null && first.aura() == SpellEngine.SPELL_AURA_DUMMY && second != null) {
                int libram = wears(healer, SOULS_REDEEMED) ? TriggeredSpells.worth(e.info(SOULS_REDEEMED)) : 0;
                more += holyLight ? TriggeredSpells.worth(first) + libram
                        : TriggeredSpells.worth(second.get(0)) + libram / 2;
            }
        }
        return more;
    }

    static int libram(SpellEngine e, Unit healer, SpellInfo heal) {
        return !is(e, heal.id(), FLASH_OF_LIGHT) ? 0 : FLASHES.entrySet().stream()
                .filter(l -> wears(healer, l.getKey())).mapToInt(Map.Entry::getValue).sum();
    }

    private static boolean is(SpellEngine e, int spell, long flags) {
        SpellRules.Row row = e.rules.of(spell);
        return row.family() == PALADIN && (row.familyFlags() & flags) != 0;
    }

    private static boolean wears(Unit healer, int spell) {
        Player p = ThreatModifiers.characterOf(healer);
        return p != null && p.gear.spells.contains(spell);
    }
}
