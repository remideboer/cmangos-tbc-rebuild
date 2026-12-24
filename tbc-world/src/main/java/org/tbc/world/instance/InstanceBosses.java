package org.tbc.world.instance;

import org.tbc.world.ai.UnitAI;

import java.util.Map;
import java.util.function.Supplier;

/** Dungeon bosses that need more than a table of spell timers, by creature_template.ScriptName. */
public final class InstanceBosses {
    private static final Map<String, Supplier<UnitAI>> BY_SCRIPT_NAME = Map.of(
            "boss_mr_smite", MrSmiteAI::new,
            "boss_arugal", ArugalAI::new,
            "mob_arugal_voidwalker", ArugalVoidwalkerAI::new,
            "npc_shadowfang_prisoner", DefensiveAI::new,
            "npc_deathstalker_vincent", DefensiveAI::new);

    private InstanceBosses() {}

    /** @return a new brain, or null when the name is not one of these */
    public static UnitAI create(String scriptName) {
        Supplier<UnitAI> make = BY_SCRIPT_NAME.get(scriptName);
        return make == null ? null : make.get();
    }
}
