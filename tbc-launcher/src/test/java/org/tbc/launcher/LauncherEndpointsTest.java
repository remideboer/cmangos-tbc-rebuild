package org.tbc.launcher;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.nio.file.Files;
import java.nio.file.Path;

import static org.junit.jupiter.api.Assertions.assertEquals;

class LauncherEndpointsTest {
    @TempDir
    Path home;

    @Test
    void givenLocalConfWhenLoadThenPortsAndMysqlHostComeFromLocalOverride() throws Exception {
        Files.createDirectories(home.resolve("conf"));
        Files.writeString(home.resolve(ServerProcessService.REALMD),
                "LoginDatabaseInfo = \"10.0.0.1;3306;u;p;tbcrealmd\"\nRealmServerPort = 3724\n");
        Files.writeString(home.resolve(ServerProcessService.MANGOSD),
                "WorldDatabaseInfo = \"10.0.0.1;3306;u;p;tbcmangos\"\nWorldServerPort = 8085\n");
        Files.writeString(home.resolve(ServerProcessService.LOCAL_REALMD),
                "LoginDatabaseInfo = \"192.168.1.9;3307;u;p;tbcrealmd\"\nRealmServerPort = 3725\nBindIP = 0.0.0.0\n");
        Files.writeString(home.resolve(ServerProcessService.LOCAL_MANGOSD),
                "WorldDatabaseInfo = \"192.168.1.9;3308;u;p;tbcmangos\"\nWorldServerPort = 8086\nBindIP = 0.0.0.0\n");
        Files.writeString(home.resolve("conf").resolve("local-launcher.conf"),
                "status.timeout.seconds=12\n");

        LauncherEndpoints ep = LauncherEndpoints.load(home);
        assertEquals("127.0.0.1", ep.authHost());
        assertEquals(3725, ep.authPort());
        assertEquals("127.0.0.1", ep.worldHost());
        assertEquals(8086, ep.worldPort());
        assertEquals("192.168.1.9", ep.mysqlHost());
        assertEquals(3307, ep.mysqlPort());
        assertEquals("192.168.1.9", ep.worldMysqlHost());
        assertEquals(3308, ep.worldMysqlPort());
        assertEquals(12_000L, ep.startTimeoutMs());
    }

    @Test
    void givenOnlyDistConfWhenLoadThenAuthAndWorldDefaultsFromThoseFiles() throws Exception {
        Files.createDirectories(home.resolve("conf"));
        Files.writeString(home.resolve(ServerProcessService.REALMD),
                "LoginDatabaseInfo = \"127.0.0.1;3306;u;p;tbcrealmd\"\nRealmServerPort = 3724\n");
        Files.writeString(home.resolve(ServerProcessService.MANGOSD),
                "WorldDatabaseInfo = \"127.0.0.1;3306;u;p;tbcmangos\"\nWorldServerPort = 8085\n");

        LauncherEndpoints ep = LauncherEndpoints.load(home);
        assertEquals(3724, ep.authPort());
        assertEquals(8085, ep.worldPort());
        assertEquals(3306, ep.mysqlPort());
        assertEquals(60_000L, ep.startTimeoutMs());
    }
}
