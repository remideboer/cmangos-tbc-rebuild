package org.tbc.world.scripting;

import java.util.Set;

/** The script of one kind of NPC. */
public final class ScriptSpec {
    static final int MAX_FAULTS = 3;

    /** creature_template entry (Long) or ScriptName (String). */
    public final Object key;
    public final String file;
    /** The standard script of the NPC stands aside. */
    public final boolean replaces;
    private final Set<String> events;
    private int faults;

    public ScriptSpec(Object key, String file, boolean replaces, Set<String> events) {
        this.key = key;
        this.file = file;
        this.replaces = replaces;
        this.events = Set.copyOf(events);
    }

    boolean hears(String event) {
        return events.contains(event) && !off();
    }

    /** It made too many mistakes and waits for the next reload. */
    boolean off() {
        return faults >= MAX_FAULTS;
    }

    int fault() {
        return ++faults;
    }
}
