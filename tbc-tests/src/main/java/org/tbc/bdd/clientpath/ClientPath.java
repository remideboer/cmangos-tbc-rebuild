package org.tbc.bdd.clientpath;

import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Optional;

/** One exported 8606 client choreography: S2C triggers → C2S replies. */
public final class ClientPath {
    private final String id;
    private final String tp;
    private final boolean uiVisible;
    private final String source;
    private final String ghidra;
    private final Map<Integer, PayloadKind> reactions;

    public ClientPath(String id, String tp, boolean uiVisible, String source, String ghidra,
                      Map<Integer, PayloadKind> reactions) {
        this.id = id;
        this.tp = tp;
        this.uiVisible = uiVisible;
        this.source = source;
        this.ghidra = ghidra;
        this.reactions = Collections.unmodifiableMap(new LinkedHashMap<>(reactions));
    }

    public String id() {
        return id;
    }

    public String tp() {
        return tp;
    }

    public boolean uiVisible() {
        return uiVisible;
    }

    public String source() {
        return source;
    }

    public String ghidra() {
        return ghidra;
    }

    public boolean reactsTo(int s2cOpcode) {
        return reactions.containsKey(s2cOpcode);
    }

    public Optional<PayloadKind> payloadFor(int s2cOpcode) {
        return Optional.ofNullable(reactions.get(s2cOpcode));
    }

    public Map<Integer, PayloadKind> reactions() {
        return reactions;
    }
}
