package org.tbc.launcher;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledOnOs;
import org.junit.jupiter.api.condition.OS;
import org.junit.jupiter.api.io.TempDir;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.TimeUnit;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** Runs the real build.bat in an empty folder, with a stand-in for Maven that waits until the test lets it go. */
@EnabledOnOs(OS.WINDOWS)
class BuildLockTest {
    private static final String BUSY = "Another build.bat is running in this folder.";

    @TempDir
    Path home;

    @BeforeEach
    void setUp() throws IOException {
        Files.copy(Path.of("..", "build.bat"), home.resolve("build.bat"));
        Files.createDirectories(home.resolve("content/addons"));
        Files.writeString(home.resolve("content/install-addons.bat"), "@exit /b 0\r\n");
        Files.createDirectories(home.resolve("maven/bin"));
        Files.writeString(home.resolve("maven/bin/mvn.cmd"), String.join("\r\n",
                "@echo off",
                "echo run>> runs.txt",
                "if exist fail.txt exit /b 1",
                ":wait",
                "if not exist go.txt ( ping -n 2 127.0.0.1 >nul & goto :wait )",
                "for %%M in (auth world admin editor launcher) do (",
                "  if not exist tbc-%%M\\target mkdir tbc-%%M\\target",
                "  echo jar> tbc-%%M\\target\\tbc-%%M-0.1.0-SNAPSHOT.jar",
                ")",
                "echo exe> TbcLauncher.exe",
                "exit /b 0",
                ""));
    }

    @Test
    void secondBuildIsRefusedWhileTheFirstRunsAndAllowedAfterIt() throws Exception {
        Process first = build("first.log", "-DskipTests");
        try {
            awaitRuns(1);
            Process second = build("second.log");
            assertEquals(2, exitCode(second));
            String log = Files.readString(home.resolve("second.log"));
            assertTrue(log.contains(BUSY), log);
            assertTrue(log.contains("  started "), log);
            assertTrue(log.contains("arguments: -DskipTests"), log);
            assertEquals(1, runs());
            assertTrue(first.isAlive());
        } finally {
            Files.writeString(home.resolve("go.txt"), "");
        }
        assertEquals(0, exitCode(first));
        assertEquals(0, exitCode(build("third.log")));
        assertEquals(2, runs());
    }

    @Test
    void killedBuildLeavesNoLockBehind() throws Exception {
        Process killed = build("killed.log");
        awaitRuns(1);
        List<ProcessHandle> children = killed.descendants().toList();
        killed.destroyForcibly().waitFor();
        children.forEach(ProcessHandle::destroyForcibly);
        for (ProcessHandle child : children) {
            child.onExit().get(10, TimeUnit.SECONDS);
        }
        Files.writeString(home.resolve("go.txt"), "");
        assertEquals(0, exitCode(build("next.log")));
    }

    @Test
    void failedBuildStillReportsFailure() throws Exception {
        Files.writeString(home.resolve("fail.txt"), "");
        assertEquals(1, exitCode(build("failed.log")));
        String log = Files.readString(home.resolve("failed.log"));
        assertTrue(log.contains("Build failed."));
        assertFalse(log.contains(BUSY));
    }

    private Process build(String log, String... args) throws IOException {
        List<String> command = new ArrayList<>(List.of("cmd.exe", "/c", ".\\build.bat"));
        command.addAll(List.of(args));
        ProcessBuilder builder = new ProcessBuilder(command)
                .directory(home.toFile())
                .redirectErrorStream(true)
                .redirectOutput(home.resolve(log).toFile());
        builder.environment().put("MAVEN_HOME", home.resolve("maven").toString());
        builder.environment().put("CONTENT_CLIENT_DATA", home.toString());
        builder.environment().remove("CONTENT_INSTALL_ADDONS");
        return builder.start();
    }

    private static int exitCode(Process process) throws InterruptedException {
        assertTrue(process.waitFor(20, TimeUnit.SECONDS), "build.bat did not end");
        return process.exitValue();
    }

    private int runs() throws IOException {
        Path file = home.resolve("runs.txt");
        return Files.exists(file) ? Files.readAllLines(file).size() : 0;
    }

    private void awaitRuns(int count) throws Exception {
        long end = System.nanoTime() + TimeUnit.SECONDS.toNanos(20);
        while (runs() < count) {
            assertTrue(System.nanoTime() < end, "Maven was not started");
            Thread.sleep(50);
        }
    }
}
