package org.tbc.world.scripting.lua;

import org.luava.binding.JavaCapability;
import org.luava.runtime.LuaBoolean;
import org.luava.runtime.LuaException;
import org.luava.runtime.LuaNil;
import org.luava.runtime.LuaState;
import org.luava.runtime.LuaTable;
import org.luava.runtime.LuaUserdata;
import org.luava.runtime.LuaValue;
import org.luava.runtime.Varargs;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.tbc.world.scripting.NpcApi;
import org.tbc.world.scripting.ScriptEvents;
import org.tbc.world.scripting.ScriptFault;
import org.tbc.world.scripting.ScriptFile;
import org.tbc.world.scripting.ScriptProgram;
import org.tbc.world.scripting.ScriptSpec;
import org.tbc.world.scripting.ScriptedNpc;
import org.tbc.world.scripting.UnitRef;

import java.io.IOException;
import java.io.InputStream;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.Supplier;

/**
 * The scripts as Lua sees them: one LuaState with our prelude and all script files, and the way for values between Lua
 * and Java.
 *
 * <p>Changes when: the Lua library changes, or a value has to cross in another way. Everything else is independent of
 * the language.
 * <p>Works with: {@link LuavaEngine} (makes it), {@link NpcApi} (the functions that a script can call),
 * {@link ScriptSpec} (the scripts it found), {@link ScriptFault} (a mistake, with file and line).
 */
final class LuavaProgram implements ScriptProgram {
    /** Per call into Lua, so an endless loop ends. */
    private static final long MAX_STEPS = 100_000;
    /** For what takes few steps and much time, such as building long texts. */
    private static final Duration MAX_TIME = Duration.ofMillis(200);
    private static final long MAX_TEXT_BYTES = 1 << 20;
    private static final long MAX_MEMORY_BYTES = 64L << 20;
    private static final Logger log = LoggerFactory.getLogger(LuavaProgram.class);

    private final LuaState state = new LuaState();
    private final NpcApi api;
    private final Map<Object, ScriptSpec> npcs = new LinkedHashMap<>();
    /** The file that is being loaded; a script names an NPC only then. */
    private String loading;

    LuavaProgram(List<ScriptFile> files, NpcApi api) {
        this.api = api;
        try {
            state.sandbox().maxAllocationBytes(MAX_TEXT_BYTES).maxMemoryBytes(MAX_MEMORY_BYTES)
                    .instructionLimit(MAX_STEPS).timeout(MAX_TIME);
            prelude();
            for (ScriptFile file : files) {
                loading = file.name();
                attempt(() -> state.call("__start",
                        state.compile(file.source(), "@" + file.name(), state.call("__environment"))));
            }
            loading = null;
        } catch (RuntimeException e) {
            state.close();
            throw e;
        }
    }

    private void prelude() {
        state.registerFunction("__host", args -> host(args));
        state.registerFunction("__define", args -> define(args));
        state.registerFunction("__log", args -> {
            log.info("{}: {}", loading == null ? "script" : loading, args[0].toLuaString());
            return LuaNil.NIL;
        });
        state.set("__npc_methods", String.join(" ", NpcApi.NPC_METHODS));
        state.set("__unit_methods", String.join(" ", NpcApi.UNIT_METHODS));
        state.set("__events", String.join(" ", ScriptEvents.ALL));
        try (InputStream in = LuavaProgram.class.getResourceAsStream("/scripting/prelude.lua")) {
            state.eval(new String(in.readAllBytes(), StandardCharsets.UTF_8), "@prelude.lua");
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }

    @Override
    public List<ScriptSpec> npcs() {
        return List.copyOf(npcs.values());
    }

    @Override
    public Object open(ScriptedNpc npc) {
        return attempt(() -> state.call("__open", handle(npc)));
    }

    @Override
    public void fire(ScriptSpec spec, String event, Object self, Object... args) {
        attempt(() -> state.call("__fire", spec.key, event, self, toLua(args, 0), toLua(args, 1)));
    }

    @Override
    public Object run(Object function) {
        return toJava(LuaValue.firstValue(attempt(() -> state.call("__run", function))));
    }

    @Override
    public void close() {
        state.close();
    }

    private static LuaValue attempt(Supplier<LuaValue> body) {
        try {
            return body.get();
        } catch (LuaException e) {
            // A tail call such as return self:cast(...) left no line of its own, and that of the prelude helps nobody.
            throw new ScriptFault(e.getMessage().replaceFirst("^prelude\\.lua:\\d+: ", ""));
        }
    }

    /** __define(key, replaces, events). @return a problem, or nil */
    private LuaValue define(LuaValue... args) {
        Object key = toJava(args[0]);
        if (loading == null) {
            return LuaValue.valueOf("creature: only while the file is loaded");
        }
        if (npcs.containsKey(key)) {
            return LuaValue.valueOf("creature: " + key + " already has a script in " + npcs.get(key).file);
        }
        String events = args[2].toLuaString();
        npcs.put(key, new ScriptSpec(key, loading, args[1].toBoolean(),
                events.isEmpty() ? Set.of() : Set.of(events.split(" "))));
        return LuaNil.NIL;
    }

    /** __host(handle, method, ...). @return the result, or nil and a problem for the script to raise on its own line */
    private LuaValue host(LuaValue... args) {
        try {
            List<Object> given = new ArrayList<>();
            for (int i = 2; i < args.length; i++) {
                given.add(toJava(args[i]));
            }
            return toLua(api.call(toJava(args[0]), args[1].toLuaString(), given));
        } catch (ScriptFault e) {
            return Varargs.of(LuaNil.NIL, LuaValue.valueOf(e.getMessage()));
        } catch (RuntimeException e) {
            log.error("a script called {}", args[1].toLuaString(), e);
            return Varargs.of(LuaNil.NIL, LuaValue.valueOf(args[1].toLuaString() + ": the server failed, see world.log"));
        }
    }

    /** A Java object that a script can hold and hand back, and of which it can reach nothing. */
    private static LuaUserdata handle(Object target) {
        return LuaUserdata.capability(target);
    }

    private static LuaValue toLua(Object[] args, int i) {
        return i < args.length ? toLua(args[i]) : LuaNil.NIL;
    }

    private static LuaValue toLua(Object v) {
        return switch (v) {
            case null -> LuaNil.NIL;
            case Boolean b -> LuaValue.valueOf(b.booleanValue());
            case Long n -> LuaValue.valueOf(n.longValue());
            case Double d -> LuaValue.valueOf(d.doubleValue());
            case String s -> LuaValue.valueOf(s);
            case UnitRef ref -> handle(ref);
            default -> throw new IllegalArgumentException("no Lua value for " + v.getClass());
        };
    }

    private static Object toJava(LuaValue v) {
        if (v == null || v.isNil()) {
            return null;
        }
        if (v instanceof LuaBoolean) {
            return v.toBoolean();
        }
        if (v.isInteger()) {
            return v.toLong();
        }
        if (v.isFloat()) {
            return v.toDouble();
        }
        if (v.isString()) {
            return v.toLuaString();
        }
        if (v instanceof LuaUserdata handle) {
            return handle.getJavaInstance() instanceof JavaCapability hidden ? hidden.target() : null;
        }
        if (v instanceof LuaTable table) {
            Map<Object, Object> named = new HashMap<>();
            table.forEach((key, value) -> named.put(toJava(key), toJava(value)));
            return named;
        }
        return v;
    }
}
