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
    static final String RESET = "on_reset";
    static final String LAST_STAND = "on_last_stand";
    static final String ARRIVE = "on_arrive";
    static final String SIGNAL = "on_signal";
    static final String GOSSIP = "on_gossip";
    static final String QUEST_ACCEPT = "on_quest_accept";
    static final String QUEST_REWARD = "on_quest_reward";

    public static final Set<String> ALL = Set.of(AGGRO, KILL, DEATH, EVADE, EMOTE, SPELL_HIT, RESET, LAST_STAND, ARRIVE,
            SIGNAL, GOSSIP, QUEST_ACCEPT, QUEST_REWARD);

    private ScriptEvents() {
    }
}
