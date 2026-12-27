package org.tbc.launcher;

import java.io.IOException;
import java.nio.charset.Charset;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Optional;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * {@code realmlist.wtf} in the client folder. The client runs its SET lines after {@code WTF/Config.wtf},
 * so this file decides. Every other line stays as it is.
 */
public final class RealmlistFile {
    static final String NAME = "realmlist.wtf";
    /** One char per byte, so bytes this class does not understand survive a save. */
    private static final Charset BYTES = StandardCharsets.ISO_8859_1;
    /** The client skips a UTF-8 byte order mark and every line that does not begin with SET. */
    private static final Pattern LINE = Pattern.compile(
            "(?im)(?:^|\\A\u00EF\u00BB\u00BF)set[ \\t]+realmlist[ \\t]+(\"[^\"\\r\\n]*\"|[^\\s\"]+)[^\\r\\n]*");

    private final Path path;

    private RealmlistFile(Path path) {
        this.path = path;
    }

    public static RealmlistFile besideClient(Path exe) {
        return new RealmlistFile(exe.toAbsolutePath().normalize().resolveSibling(NAME));
    }

    public Path path() {
        return path;
    }

    /** The server the client would use; empty when the file names none, or none that can exist. */
    public Optional<Realmlist> read() throws IOException {
        String value = null;
        Matcher m = LINE.matcher(content());
        while (m.find()) {
            value = m.group(1).replace("\"", "").trim();
        }
        if (value == null) {
            return Optional.empty();
        }
        int colon = value.indexOf(':');
        try {
            return Optional.of(colon < 0
                    ? Realmlist.parse(value, "")
                    : Realmlist.parse(value.substring(0, colon), value.substring(colon + 1)));
        } catch (IllegalArgumentException e) {
            return Optional.empty();
        }
    }

    /** Replaces the value of the deciding line, or adds a line. */
    public void write(Realmlist realmlist) throws IOException {
        String text = content();
        int start = -1;
        int end = -1;
        Matcher m = LINE.matcher(text);
        while (m.find()) {
            start = m.start(1);
            end = m.end();
        }
        String next;
        if (start >= 0) {
            next = text.substring(0, start) + realmlist.value() + text.substring(end);
        } else {
            String gap = text.isEmpty() || text.endsWith("\n") ? "" : "\r\n";
            next = text + gap + "set realmlist " + realmlist.value() + "\r\n";
        }
        Files.write(path, next.getBytes(BYTES));
    }

    private String content() throws IOException {
        return Files.exists(path) ? new String(Files.readAllBytes(path), BYTES) : "";
    }
}
