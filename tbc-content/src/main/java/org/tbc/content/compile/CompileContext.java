package org.tbc.content.compile;

import org.tbc.content.dbc.DbcBinding;
import org.tbc.content.dbc.WdbcFile;
import org.tbc.content.mpq.ClientMpq;

import java.io.IOException;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/**
 * What the parts of one build share: the client files that are open, the SQL so far, and where things are.
 *
 * <p>Changes when: a kind of content needs something else from the build.
 * <p>Works with: {@link ContentCompiler} (makes it, and writes the result), {@code ContentDomain} (each kind of
 * content changes the files through it), {@link ClientMpq} (files out of the client itself).
 */
public final class CompileContext {
    /** Archives of the client, the one that wins first. */
    private static final List<String> CLIENT_ARCHIVES = List.of("patch-2.MPQ", "patch.MPQ", "expansion.MPQ", "common.MPQ");

    private final Path baseDbcDir;
    private final Path clientData;
    private final Path outDir;
    private final Map<String, DbcBinding> bindings;
    private final Map<String, WdbcFile> dbcs = new LinkedHashMap<>();
    private final List<String> sqlStatements = new ArrayList<>();
    private final List<String> touchedDbcs = new ArrayList<>();
    private final Map<String, byte[]> clientFiles = new LinkedHashMap<>();

    /** {@code clientData} is the Data folder of the client, or null when there is none. */
    public CompileContext(Path baseDbcDir, Path clientData, Path outDir, Map<String, DbcBinding> bindings) {
        this.baseDbcDir = baseDbcDir;
        this.clientData = clientData;
        this.outDir = outDir;
        this.bindings = bindings;
    }

    public Path baseDbcDir() {
        return baseDbcDir;
    }

    public Path outDir() {
        return outDir;
    }

    public DbcBinding requireBinding(String dbcName) {
        DbcBinding b = bindings.get(dbcName.toLowerCase(Locale.ROOT));
        if (b == null) {
            throw new IllegalStateException("no binding for DBC '" + dbcName + "'");
        }
        return b;
    }

    public WdbcFile requireDbc(String dbcName) {
        String key = dbcName.toLowerCase(Locale.ROOT);
        WdbcFile existing = dbcs.get(key);
        if (existing != null) {
            return existing;
        }
        DbcBinding binding = requireBinding(dbcName);
        Path canonical = baseDbcDir.resolve(binding.dbcName() + ".dbc");
        if (!canonical.toFile().isFile()) {
            throw new IllegalStateException("base DBC missing: " + canonical
                    + " (set --base-dbc to DataDir/dbc)");
        }
        try {
            WdbcFile loaded = WdbcFile.load(canonical);
            if (loaded.fieldCount() != binding.fieldCount()) {
                throw new IllegalStateException(canonical + " fieldCount=" + loaded.fieldCount()
                        + " but binding has " + binding.fieldCount());
            }
            dbcs.put(key, loaded);
            markTouched(binding.dbcName());
            return loaded;
        } catch (java.io.IOException e) {
            throw new IllegalStateException("failed to load " + canonical + ": " + e.getMessage(), e);
        }
    }

    public void markTouched(String dbcName) {
        DbcBinding b = requireBinding(dbcName);
        if (!touchedDbcs.contains(b.dbcName())) {
            touchedDbcs.add(b.dbcName());
        }
    }

    public void addSql(String statement) {
        sqlStatements.add(statement);
    }

    public List<String> sqlStatements() {
        return List.copyOf(sqlStatements);
    }

    public List<String> touchedDbcs() {
        return List.copyOf(touchedDbcs);
    }

    public boolean hasClientData() {
        return clientData != null;
    }

    /** A file as the stock client sees it, out of its archives. */
    public byte[] readClientFile(String name) throws IOException {
        for (String archive : CLIENT_ARCHIVES) {
            Path path = clientData.resolve(archive);
            if (path.toFile().isFile() && ClientMpq.contains(path, name)) {
                return ClientMpq.read(path, name);
            }
        }
        throw new IOException("not in the archives under " + clientData);
    }

    /** A file for the patch that is not a DBC. */
    public void addClientFile(String name, byte[] bytes) {
        clientFiles.put(name, bytes);
    }

    public Map<String, byte[]> clientFiles() {
        return clientFiles;
    }

    public Map<String, WdbcFile> dbcs() {
        return dbcs;
    }
}
