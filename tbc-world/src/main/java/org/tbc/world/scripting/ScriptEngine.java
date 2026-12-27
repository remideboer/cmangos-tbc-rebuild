package org.tbc.world.scripting;

import java.util.List;

/** A script language. The rest of the server sees only this and {@link ScriptProgram}. */
public interface ScriptEngine {
    /** Such as {@code .lua}. */
    String extension();

    /** Runs every file once. @throws ScriptFault for the first mistake; nothing is left behind then */
    ScriptProgram load(List<ScriptFile> files, NpcApi api);
}
