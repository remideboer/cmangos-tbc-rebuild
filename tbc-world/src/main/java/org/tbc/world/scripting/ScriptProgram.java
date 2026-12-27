package org.tbc.world.scripting;

import java.util.List;

/**
 * All loaded scripts together. Values go in and out as null, Boolean, Long, Double, String, {@link ScriptedNpc},
 * {@link UnitRef}, a Map of names to these, or an object of the engine that the host only hands back.
 */
public interface ScriptProgram extends AutoCloseable {
    List<ScriptSpec> npcs();

    /** What a script of {@code npc} gets as {@code self}. */
    Object open(ScriptedNpc npc);

    /** @throws ScriptFault when the script fails or takes too long */
    void fire(ScriptSpec spec, String event, Object self, Object... args);

    /** Runs a function that a script gave to a timer. @return what it returned @throws ScriptFault as {@link #fire} */
    Object run(Object function);

    @Override
    void close();
}
