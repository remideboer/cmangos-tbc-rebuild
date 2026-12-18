package org.tbc.launcher;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.function.Consumer;

/** Runs {@code build.bat} in the server home and waits until it exits. */
public final class ProjectBuild {
    static final String SCRIPT = "build.bat";

    private final Path home;
    private final ProcessStarter starter;

    public ProjectBuild(Path home, ProcessStarter starter) {
        this.home = home.toAbsolutePath().normalize();
        this.starter = starter;
    }

    public void run(Consumer<String> onLine) {
        if (!Files.isRegularFile(home.resolve(SCRIPT))) {
            throw new LauncherException("Missing build.bat.");
        }
        Path log = home.resolve("logs").resolve("build.log");
        Process process;
        try {
            process = starter.start(List.of("cmd.exe", "/c", SCRIPT), home, log, true);
        } catch (IOException e) {
            throw new LauncherException("Could not start build: " + e.getMessage(), e);
        }
        Thread pump = ProcessLogPump.start("build", process, log, onLine);
        int code;
        try {
            code = process.waitFor();
            pump.join();
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            process.destroyForcibly();
            throw new LauncherException("Build interrupted.");
        }
        if (code != 0) {
            throw new LauncherException("Build failed.");
        }
    }
}
