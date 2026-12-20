package org.tbc.launcher;

import org.tbc.common.Conf;

import java.io.IOException;
import java.io.InputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Properties;

/** Ports and MySQL hosts from the same conf files the launcher already starts. */
public record LauncherEndpoints(
        String mysqlHost,
        int mysqlPort,
        String worldMysqlHost,
        int worldMysqlPort,
        String authHost,
        int authPort,
        String worldHost,
        int worldPort,
        long startTimeoutMs) {

    public static final String TIMEOUT_KEY = "status.timeout.seconds";
    public static final int DEFAULT_TIMEOUT_SECONDS = 60;

    public static LauncherEndpoints load(Path home) {
        Path authConf = resolveConf(home, ServerProcessService.LOCAL_REALMD, ServerProcessService.REALMD);
        Path worldConf = resolveConf(home, ServerProcessService.LOCAL_MANGOSD, ServerProcessService.MANGOSD);
        Conf auth = loadConf(authConf, "Realmd_");
        Conf world = loadConf(worldConf, "Mangosd_");
        Conf.DbInfo login = auth.db("LoginDatabaseInfo");
        Conf.DbInfo worldDb = world.db("WorldDatabaseInfo");
        return new LauncherEndpoints(
                login.host(),
                login.port(),
                worldDb.host(),
                worldDb.port(),
                probeHost(auth.get("BindIP", "0.0.0.0")),
                auth.getInt("RealmServerPort", 3724),
                probeHost(world.get("BindIP", "0.0.0.0")),
                world.getInt("WorldServerPort", 8085),
                timeoutMs(home));
    }

    static String probeHost(String bindIp) {
        if (bindIp == null || bindIp.isBlank() || "0.0.0.0".equals(bindIp) || "::".equals(bindIp)) {
            return "127.0.0.1";
        }
        return bindIp.trim();
    }

    private static Path resolveConf(Path home, String preferred, String fallback) {
        Path local = home.resolve(preferred);
        if (Files.isRegularFile(local)) {
            return local;
        }
        return home.resolve(fallback);
    }

    private static Conf loadConf(Path file, String envPrefix) {
        try {
            return Conf.load(file, envPrefix);
        } catch (IOException e) {
            throw new LauncherException("Could not load " + file + ": " + e.getMessage(), e);
        }
    }

    private static long timeoutMs(Path home) {
        Path settings = home.resolve("conf").resolve(ClientLauncher.SETTINGS_FILE);
        if (!Files.isRegularFile(settings)) {
            return DEFAULT_TIMEOUT_SECONDS * 1000L;
        }
        Properties props = new Properties();
        try (InputStream in = Files.newInputStream(settings)) {
            props.load(in);
        } catch (IOException e) {
            return DEFAULT_TIMEOUT_SECONDS * 1000L;
        }
        String raw = props.getProperty(TIMEOUT_KEY);
        if (raw == null || raw.isBlank()) {
            return DEFAULT_TIMEOUT_SECONDS * 1000L;
        }
        try {
            int seconds = Integer.parseInt(raw.trim());
            if (seconds <= 0) {
                return DEFAULT_TIMEOUT_SECONDS * 1000L;
            }
            return seconds * 1000L;
        } catch (NumberFormatException e) {
            return DEFAULT_TIMEOUT_SECONDS * 1000L;
        }
    }
}
