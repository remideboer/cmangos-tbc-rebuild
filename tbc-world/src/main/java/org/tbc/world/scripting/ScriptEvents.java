package org.tbc.world.scripting;

import java.util.Set;

/** The names of the events that a script can listen to. */
public final class ScriptEvents {
    static final String AGGRO = "on_aggro";
    static final String KILL = "on_kill";
    static final String DEATH = "on_death";
    static final String EVADE = "on_evade";
    static final String EMOTE = "on_emote";
    static final String SPELL_HIT = "on_spell_hit";

    public static final Set<String> ALL = Set.of(AGGRO, KILL, DEATH, EVADE, EMOTE, SPELL_HIT);

    private ScriptEvents() {
    }
}
