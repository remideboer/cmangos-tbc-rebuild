package org.tbc.world.scripting;

/** A mistake in a script. The message is for its author and names the file and the line where the engine knows them. */
public final class ScriptFault extends RuntimeException {
    public ScriptFault(String message) {
        super(message, null, false, false);
    }
}
