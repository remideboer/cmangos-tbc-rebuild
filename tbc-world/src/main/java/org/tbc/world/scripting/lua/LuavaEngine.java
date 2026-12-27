package org.tbc.world.scripting.lua;

import org.tbc.world.scripting.NpcApi;
import org.tbc.world.scripting.ScriptEngine;
import org.tbc.world.scripting.ScriptFile;
import org.tbc.world.scripting.ScriptProgram;

import java.util.List;

/** Lua 5.4 by Luava. Only this package knows it. */
public final class LuavaEngine implements ScriptEngine {
    @Override
    public String extension() {
        return ".lua";
    }

    @Override
    public ScriptProgram load(List<ScriptFile> files, NpcApi api) {
        return new LuavaProgram(files, api);
    }
}
