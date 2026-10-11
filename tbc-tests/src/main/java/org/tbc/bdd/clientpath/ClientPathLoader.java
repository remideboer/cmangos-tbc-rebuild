package org.tbc.bdd.clientpath;

import org.tbc.world.net.wow8606.Opcodes;

import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.LinkedHashMap;
import java.util.Map;

/** Loads {@code *.path} exports from the classpath ({@code client-paths/}). */
public final class ClientPathLoader {
    private ClientPathLoader() {}

    public static ClientPath load(String resource) {
        InputStream in = ClientPathLoader.class.getClassLoader().getResourceAsStream(resource);
        if (in == null) {
            throw new IllegalArgumentException("missing client-path resource: " + resource);
        }
        try (in) {
            return parse(in);
        } catch (IOException e) {
            throw new IllegalStateException("failed reading " + resource, e);
        }
    }

    static ClientPath parse(InputStream in) throws IOException {
        String id = null;
        String tp = null;
        boolean uiVisible = false;
        String source = "";
        String ghidra = "";
        Map<Integer, PayloadKind> reactions = new LinkedHashMap<>();
        try (BufferedReader r = new BufferedReader(new InputStreamReader(in, StandardCharsets.UTF_8))) {
            String line;
            while ((line = r.readLine()) != null) {
                line = line.trim();
                if (line.isEmpty() || line.startsWith("#")) {
                    continue;
                }
                if (line.startsWith("reaction:")) {
                    String body = line.substring("reaction:".length()).trim();
                    int arrow = body.indexOf("->");
                    if (arrow < 0) {
                        throw new IllegalArgumentException("reaction needs '->': " + line);
                    }
                    String onName = body.substring(0, arrow).trim();
                    String kind = body.substring(arrow + 2).trim();
                    reactions.put(opcodeByName(onName), PayloadKind.parse(kind));
                    continue;
                }
                int colon = line.indexOf(':');
                if (colon < 0) {
                    throw new IllegalArgumentException("bad path line: " + line);
                }
                String key = line.substring(0, colon).trim();
                String value = line.substring(colon + 1).trim();
                switch (key) {
                    case "id" -> id = value;
                    case "tp" -> tp = value;
                    case "ui_visible" -> uiVisible = Boolean.parseBoolean(value);
                    case "source" -> source = value;
                    case "ghidra" -> ghidra = value;
                    default -> throw new IllegalArgumentException("unknown path key: " + key);
                }
            }
        }
        if (id == null || id.isBlank()) {
            throw new IllegalArgumentException("client-path missing id");
        }
        if (tp == null || tp.isBlank()) {
            throw new IllegalArgumentException("client-path missing tp");
        }
        return new ClientPath(id, tp, uiVisible, source, ghidra, reactions);
    }

    static int opcodeByName(String name) {
        for (int i = 0; i < Opcodes.NUM_MSG_TYPES; i++) {
            if (name.equals(Opcodes.name(i))) {
                return i;
            }
        }
        throw new IllegalArgumentException("unknown opcode name: " + name);
    }
}
