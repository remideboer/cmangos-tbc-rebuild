package org.tbc;

import org.junit.jupiter.api.Assumptions;
import org.tbc.common.DbPool;

import java.io.File;
import java.io.IOException;
import java.io.InputStream;
import java.net.ServerSocket;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.SQLException;
import java.sql.Statement;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Comparator;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.TimeUnit;
import java.util.stream.Stream;

/**
 * An empty MySQL 8 for tests, with data of its own in a temporary directory. H2 does not refuse all that MySQL refuses,
 * and has no triggers in SQL. It never touches a MySQL that already runs. Without a mysqld on the path or in the usual
 * place of Windows the tests that ask for it are skipped; the variable TBC_TEST_MYSQLD names one elsewhere.
 */
public final class MySqlServer {
    private static final int START_SECONDS = 60;
    private static String url;
    private static boolean tried;

    private MySqlServer() {}

    /** A new, empty database. */
    public static synchronized DbPool database(String name) throws Exception {
        if (!tried) {
            tried = true;
            Path mysqld = find();
            if (mysqld != null) {
                url = start(mysqld);
            }
        }
        Assumptions.assumeTrue(url != null, "no mysqld on this computer");
        String database = name + "_" + UUID.randomUUID().toString().substring(0, 8);
        try (Connection c = connect(); Statement st = c.createStatement()) {
            st.execute("CREATE DATABASE " + database + " CHARACTER SET utf8mb4");
        }
        return new DbPool(url + database + "?" + OPTIONS, "root", "", database);
    }

    /** Those of Conf.DbInfo. */
    private static final String OPTIONS =
            "useSSL=false&allowPublicKeyRetrieval=true&characterEncoding=utf8&rewriteBatchedStatements=true";

    private static Connection connect() throws SQLException {
        return DriverManager.getConnection(url + "?" + OPTIONS, "root", "");
    }

    private static Path find() throws IOException {
        String named = System.getenv("TBC_TEST_MYSQLD");
        if (named != null) {
            return Path.of(named);
        }
        for (String dir : System.getenv().getOrDefault("PATH", "").split(File.pathSeparator)) {
            for (String file : List.of("mysqld", "mysqld.exe")) {
                if (!dir.isBlank() && Files.isExecutable(Path.of(dir, file))) {
                    return Path.of(dir, file);
                }
            }
        }
        for (String dir : List.of("/usr/sbin", "C:\\Program Files\\MySQL")) {
            Path root = Path.of(dir);
            if (Files.isDirectory(root)) {
                try (Stream<Path> files = Files.walk(root, 3)) {
                    Path found = files.filter(f -> f.getFileName().toString().matches("mysqld(\\.exe)?")).findFirst()
                            .orElse(null);
                    if (found != null) {
                        return found;
                    }
                }
            }
        }
        return null;
    }

    private static String start(Path mysqld) throws Exception {
        Path home = Files.createTempDirectory("tbc-mysql");
        Path data = home.resolve("data");
        List<String> base = new ArrayList<>(List.of(mysqld.toString(), "--no-defaults", "--datadir=" + data));
        if ("root".equals(System.getProperty("user.name"))) {
            base.add("--user=mysql");
            Files.setPosixFilePermissions(home,
                    java.nio.file.attribute.PosixFilePermissions.fromString("rwxrwxrwx"));
        }
        Path log = home.resolve("log");
        run(base, log, "--initialize-insecure").waitFor(START_SECONDS, TimeUnit.SECONDS);
        int port;
        try (ServerSocket free = new ServerSocket(0)) {
            port = free.getLocalPort();
        }
        Process server = run(base, log, "--port=" + port, "--bind-address=127.0.0.1", "--mysqlx=OFF",
                "--skip-log-bin", "--innodb-flush-log-at-trx-commit=0", "--innodb-doublewrite=0",
                "--innodb-file-per-table=0", "--socket=" + home.resolve("s"));
        Runtime.getRuntime().addShutdownHook(new Thread(() -> stop(server, home)));
        String started = "jdbc:mysql://127.0.0.1:" + port + "/";
        long until = System.nanoTime() + TimeUnit.SECONDS.toNanos(START_SECONDS);
        while (true) {
            try (Connection c = DriverManager.getConnection(started + "?" + OPTIONS, "root", "")) {
                return started;
            } catch (SQLException e) {
                if (!server.isAlive() || System.nanoTime() > until) {
                    throw new IllegalStateException(mysqld + " does not start: " + Files.readString(log), e);
                }
                Thread.sleep(100);
            }
        }
    }

    private static Process run(List<String> base, Path log, String... more) throws IOException {
        List<String> command = new ArrayList<>(base);
        command.addAll(Arrays.asList(more));
        return new ProcessBuilder(command).redirectErrorStream(true)
                .redirectOutput(ProcessBuilder.Redirect.appendTo(log.toFile())).start();
    }

    private static void stop(Process server, Path home) {
        server.destroy();
        try {
            server.waitFor(START_SECONDS, TimeUnit.SECONDS);
            try (Stream<Path> files = Files.walk(home)) {
                files.sorted(Comparator.reverseOrder()).forEach(f -> f.toFile().delete());
            }
        } catch (IOException | InterruptedException e) {
            Thread.currentThread().interrupt();
        }
    }

    /** Runs the statements of a file on the class path; for one without triggers. */
    public static void load(DbPool pool, String resource) throws Exception {
        try (InputStream in = MySqlServer.class.getResourceAsStream(resource);
             Connection c = pool.get(); Statement st = c.createStatement()) {
            String sql = new String(in.readAllBytes(), StandardCharsets.UTF_8).replaceAll("(?m)^--.*$", "");
            for (String one : sql.split(";\\s*\\n")) {
                if (!one.isBlank()) {
                    st.execute(one);
                }
            }
        }
    }
}
