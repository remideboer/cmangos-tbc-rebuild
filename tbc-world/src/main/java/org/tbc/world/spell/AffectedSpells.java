package org.tbc.world.spell;

import org.tbc.world.gamedata.GameData;
import org.tbc.world.gamedata.SpellTables;
import org.tbc.world.gamedata.SpellTemplate;

import java.util.HashMap;
import java.util.Map;

/**
 * Which spells an effect of a talent changes, as a mask on their family.
 *
 * <p>Changes when: the game data names the spells of a talent in another way.
 * <p>Works with: {@link SpellTables} (the list of the server), {@link SpellTemplate} (what the client says),
 * {@link SpellMods}, {@link ThreatModifiers} and {@link SpellWatchers} (ask it).
 */
final class AffectedSpells {
    private final Map<String, Long> affects = new HashMap<>();

    AffectedSpells(GameData data) {
        for (SpellTables.Affected row : data.tables().affected()) {
            SpellTemplate talent = data.spells().find(row.talent());
            if (talent != null) {
                affects.put(talent.id() + ":" + row.effect(), row.spells());
                // The list has rank 1 only; talents are missing from the list of ranks, so ranks go by name.
                affects.putIfAbsent(byName(talent, row.effect()), row.spells());
            }
        }
    }

    /** The list of the server for this rank, else the mask of the client, else the list for another rank. */
    long by(SpellTemplate talent, int effect) {
        long own = talent.effect(effect).itemAsMask();
        return affects.getOrDefault(talent.id() + ":" + effect,
                own != 0 ? own : affects.getOrDefault(byName(talent, effect), 0L));
    }

    private static String byName(SpellTemplate talent, int effect) {
        return talent.name() + talent.family().id() + ":" + effect;
    }
}
