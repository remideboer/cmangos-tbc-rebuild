package org.tbc.world.content;

import org.tbc.world.ai.EventAi;
import org.tbc.world.ai.EventAiStore;
import org.tbc.world.ai.FactorySelector;
import org.tbc.world.entity.Creature;
import org.tbc.world.script.ScriptRegistry;
import org.tbc.world.spell.SpellEngine;

import java.util.List;

/** What a creature thinks with by its creature_template row: its AI, its EventAI rows, and a script from outside. */
public final class CreatureBrains {
    private static final int GARRICK_PADFOOT = 103;
    private static final int SLAIN_OUTRUNNER = 17849;

    private CreatureBrains() {
    }

    public static void assign(Creature c, EventAiStore store, ScriptRegistry scripts) {
        FactorySelector.selectAI(c, scripts);
        List<EventAi.Script> rows = store.scriptsFor(c.entry, c.spawnId);
        if (rows.isEmpty() && c.entry == GARRICK_PADFOOT) {
            rows = List.of(EventAi.Script.aggroCast(7164));
        } else if (rows.isEmpty() && c.entry == SLAIN_OUTRUNNER) {
            // ACID Slain Outrunner — Permanent Feign Death on spawn (in-memory / missing SQL row).
            rows = List.of(EventAi.Script.spawnedCast(SpellEngine.PERMANENT_FEIGN_DEATH,
                    EventAi.CAST_FORCE_TARGET_SELF | EventAi.CAST_AURA_NOT_PRESENT));
        }
        if (!rows.isEmpty()) {
            if (c.eventAi == null) {
                c.eventAi = new EventAi();
            }
            c.eventAi.load(rows);
        }
        if (scripts != null) {
            scripts.host.bind(c);
        }
    }
}
