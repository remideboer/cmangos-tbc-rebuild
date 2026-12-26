package org.tbc.world.spell;

import org.tbc.world.entity.Player;
import org.tbc.world.map.GameMap;

import java.util.Arrays;

/** Set bonuses that last as long as something else of their owner does. CMaNGOS asks every few seconds. */
final class SetBonuses {
    /** Skyshatter Regalia: spell damage, crit and attack power while a totem of each element stands. */
    private static final int SKYSHATTER = 38443;
    private static final int TOTEMIC_MASTERY = 38437;
    /** The Earthshatterer: Lightning Shield brings this along, and it goes when the shield does. */
    private static final int EARTHSHATTERER = 28820;
    private static final int FAMILY_SHAMAN = 11;
    private static final long LIGHTNING_SHIELD = 0x400L;

    private SetBonuses() {
    }

    static void step(SpellEngine e, GameMap map, Player p, long nowMs) {
        boolean mastery = p.gear.spells.contains(SKYSHATTER) && Arrays.stream(p.totems).allMatch(guid -> guid != 0);
        if (mastery != p.hasAura(TOTEMIC_MASTERY)) {
            if (mastery) {
                TalentAuras.give(e, map, p, TOTEMIC_MASTERY, 0, nowMs);
            } else {
                AuraRemoval.drop(e, p, TOTEMIC_MASTERY, Procs.wire(p));
            }
        }
        if (p.hasAura(EARTHSHATTERER) && p.auras.stream().noneMatch(a -> lightningShield(e, a.spellId()))) {
            AuraRemoval.drop(e, p, EARTHSHATTERER, Procs.wire(p));
        }
    }

    private static boolean lightningShield(SpellEngine e, int spell) {
        SpellRules.Row row = e.rules.of(spell);
        return row.family() == FAMILY_SHAMAN && (row.familyFlags() & LIGHTNING_SHIELD) != 0;
    }
}
