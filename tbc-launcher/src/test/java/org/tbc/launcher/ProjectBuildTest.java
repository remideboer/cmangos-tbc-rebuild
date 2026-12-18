package org.tbc.launcher;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.CopyOnWriteArrayList;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class ProjectBuildTest {
    @TempDir
    Path home;
    private RecordingStarter starter;
    private ProjectBuild build;

    @BeforeEach
    void setUp() {
        starter = new RecordingStarter();
        build = new ProjectBuild(home, starter);
    }

    @Test
    void runWhenBuildBatMissingShouldThrow() {
        LauncherException e = assertThrows(LauncherException.class, () -> build.run(line -> { }));
        assertEquals("Missing build.bat.", e.getMessage());
        assertTrue(starter.calls.isEmpty());
    }

    @Test
    void runShouldSpawnBuildBatInHomeAndForwardOutput() throws Exception {
        Files.writeString(home.resolve("build.bat"), "@echo off\n");
        starter.stdout = "packaged\n";
        List<String> lines = new CopyOnWriteArrayList<>();
        build.run(lines::add);
        assertEquals(1, starter.calls.size());
        StartCall call = starter.calls.get(0);
        assertEquals(List.of("cmd.exe", "/c", "build.bat"), call.command);
        assertEquals(home.toAbsolutePath().normalize(), call.workDir);
        assertEquals(home.resolve("logs").resolve("build.log").toAbsolutePath().normalize(),
                call.logFile.toAbsolutePath().normalize());
        assertTrue(call.pipeOutput);
        assertEquals(List.of("packaged"), lines);
    }

    @Test
    void runWhenExitNonZeroShouldThrow() throws Exception {
        Files.writeString(home.resolve("build.bat"), "@echo off\n");
        starter.exitCode = 1;
        LauncherException e = assertThrows(LauncherException.class, () -> build.run(line -> { }));
        assertEquals("Build failed.", e.getMessage());
    }

    @Test
    void runWhenStartFailsShouldThrow() throws Exception {
        Files.writeString(home.resolve("build.bat"), "@echo off\n");
        starter.fail = new IOException("boom");
        LauncherException e = assertThrows(LauncherException.class, () -> build.run(line -> { }));
        assertEquals("Could not start build: boom", e.getMessage());
    }

    @Test
    void runWhenWaitInterruptedShouldThrow() throws Exception {
        Files.writeString(home.resolve("build.bat"), "@echo off\n");
        starter.interruptWait = true;
        LauncherException e = assertThrows(LauncherException.class, () -> build.run(line -> { }));
        assertEquals("Build interrupted.", e.getMessage());
        assertTrue(Thread.interrupted());
    }

    private static final class RecordingStarter implements ProcessStarter {
        final List<StartCall> calls = new ArrayList<>();
        String stdout = "";
        int exitCode;
        IOException fail;
        boolean interruptWait;

        @Override
        public Process start(List<String> command, Path workDir, Path logFile, boolean pipeOutput) throws IOException {
            if (fail != null) {
                throw fail;
            }
            calls.add(new StartCall(List.copyOf(command), workDir, logFile, pipeOutput));
            return new FakeProcess(stdout, exitCode, interruptWait);
        }
    }

    private record StartCall(List<String> command, Path workDir, Path logFile, boolean pipeOutput) {
    }

    private static final class FakeProcess extends Process {
        private final byte[] stdout;
        private final int exitCode;
        private final boolean interruptWait;
        private InputStream in;

        FakeProcess(String stdout, int exitCode, boolean interruptWait) {
            this.stdout = stdout.getBytes(java.nio.charset.StandardCharsets.UTF_8);
            this.exitCode = exitCode;
            this.interruptWait = interruptWait;
        }

        @Override
        public OutputStream getOutputStream() {
            return new ByteArrayOutputStream();
        }

        @Override
        public synchronized InputStream getInputStream() {
            if (in == null) {
                in = new ByteArrayInputStream(stdout);
            }
            return in;
        }

        @Override
        public InputStream getErrorStream() {
            return new ByteArrayInputStream(new byte[0]);
        }

        @Override
        public int waitFor() throws InterruptedException {
            if (interruptWait) {
                throw new InterruptedException();
            }
            return exitCode;
        }

        @Override
        public int exitValue() {
            return exitCode;
        }

        @Override
        public void destroy() {
        }
    }
}
