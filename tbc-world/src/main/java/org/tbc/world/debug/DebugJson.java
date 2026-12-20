package org.tbc.world.debug;

/** Tiny JSON helpers for lab inspect payloads. No extra dependency. */
final class DebugJson {
    private DebugJson() {
    }

    static String quote(String s) {
        if (s == null) {
            return "\"\"";
        }
        StringBuilder b = new StringBuilder(s.length() + 2);
        b.append('"');
        for (int i = 0; i < s.length(); i++) {
            char c = s.charAt(i);
            switch (c) {
                case '"' -> b.append("\\\"");
                case '\\' -> b.append("\\\\");
                case '\n' -> b.append("\\n");
                case '\r' -> b.append("\\r");
                case '\t' -> b.append("\\t");
                default -> b.append(c);
            }
        }
        b.append('"');
        return b.toString();
    }

    static String field(String json, String key) {
        if (json == null || key == null) {
            return null;
        }
        String needle = "\"" + key + "\"";
        int i = json.indexOf(needle);
        if (i < 0) {
            return null;
        }
        int colon = json.indexOf(':', i + needle.length());
        if (colon < 0) {
            return null;
        }
        int p = colon + 1;
        while (p < json.length() && Character.isWhitespace(json.charAt(p))) {
            p++;
        }
        if (p >= json.length()) {
            return null;
        }
        if (json.charAt(p) == '"') {
            StringBuilder b = new StringBuilder();
            for (int n = p + 1; n < json.length(); n++) {
                char c = json.charAt(n);
                if (c == '\\' && n + 1 < json.length()) {
                    b.append(json.charAt(n + 1));
                    n++;
                    continue;
                }
                if (c == '"') {
                    return b.toString();
                }
                b.append(c);
            }
            return b.toString();
        }
        int end = p;
        while (end < json.length() && ",}] \n\r\t".indexOf(json.charAt(end)) < 0) {
            end++;
        }
        return json.substring(p, end);
    }

    static Integer intField(String json, String key) {
        String v = field(json, key);
        if (v == null || v.isEmpty()) {
            return null;
        }
        try {
            return Integer.parseInt(v.trim());
        } catch (NumberFormatException e) {
            return null;
        }
    }
}
