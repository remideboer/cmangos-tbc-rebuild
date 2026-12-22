package org.tbc.world.content;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.tbc.world.combat.Factions;
import org.tbc.world.entity.Unit;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;

/**
 * Load-time check of creature_template fields the spawn applies: ExtraFlags bits outside the cMaNGOS enum,
 * UnitFlags bits the server normally sets itself, and a Faction without a FactionTemplate row.
 */
public final class CreatureTemplateCheck {
    private static final Logger log = LoggerFactory.getLogger(CreatureTemplateCheck.class);
    /** Runtime-owned UnitFlags bits that a template should not carry. */
    static final int SUSPECT_UNIT_FLAGS = CreatureTemplateFields.RUNTIME_UNIT_FLAGS | Unit.UNIT_FLAG_TAXI_FLIGHT
            | Unit.UNIT_FLAG_SKINNABLE;

    private CreatureTemplateCheck() {
    }

    /** One line per finding: "entry name: what". Factions null skips the faction part. */
    static List<String> findings(Map<Integer, CreatureTemplate> creatures, Map<Integer, Integer> unitFlags,
                                 Factions factions) {
        List<String> out = new ArrayList<>();
        creatures.values().stream().sorted((a, b) -> Integer.compare(a.entry(), b.entry())).forEach(t -> {
            int unknownExtra = t.extraFlags() & ~CreatureTemplateFields.KNOWN_EXTRA_FLAGS;
            if (unknownExtra != 0) {
                out.add(t.entry() + " '" + t.name() + "': unknown ExtraFlags bits 0x" + Integer.toHexString(unknownExtra));
            }
            int suspect = unitFlags.getOrDefault(t.entry(), 0) & SUSPECT_UNIT_FLAGS;
            if (suspect != 0) {
                out.add(t.entry() + " '" + t.name() + "': runtime UnitFlags bits 0x" + Integer.toHexString(suspect));
            }
            if (factions != null && factions.get(t.faction()) == null) {
                out.add(t.entry() + " '" + t.name() + "': unknown faction " + t.faction());
            }
        });
        return out;
    }

    public static void run(ObjectMgr m, Factions factions) {
        List<String> found = findings(m.creatures, m.models.unitFlags, factions);
        for (String f : found) {
            log.warn("creature_template {}", f);
        }
        log.info("creature template check: {} findings in {} entries ({} with UnitFlags, {} invisible)",
                found.size(), m.creatures.size(), m.models.unitFlags.size(),
                m.creatures.values().stream()
                        .filter(t -> (t.extraFlags() & org.tbc.world.entity.Creature.CREATURE_EXTRA_FLAG_INVISIBLE) != 0)
                        .count());
    }
}
