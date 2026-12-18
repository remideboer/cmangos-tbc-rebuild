package org.tbc.launcher;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.TimeUnit;

/** Stops a previous launcher's auth or world JVM that is still holding its port. */
final class StaleJavaProcesses {
    private StaleJavaProcesses() {
    }

    static void stop(String jarRelative) {
        long self = ProcessHandle.current().pid();
        for (long pid : pids(query(), jarRelative)) {
            if (pid <= 0 || pid == self) {
                continue;
            }
            taskkill(pid);
        }
    }

    /** Command line is a {@code java -jar} of this server jar, not a classpath mention. */
    static boolean commandMatches(String commandLine, String jarRelative) {
        if (commandLine == null || jarRelative == null || jarRelative.isEmpty()) {
            return false;
        }
        String norm = commandLine.replace('\\', '/');
        String needle = jarRelative.replace('\\', '/');
        return norm.contains("-jar " + needle);
    }

    static List<Long> pids(String output, String jarRelative) {
        List<Long> ids = new ArrayList<>();
        if (output == null) {
            return ids;
        }
        for (String line : output.split("\\R")) {
            int bar = line.indexOf('|');
            if (bar <= 0) {
                continue;
            }
            if (!commandMatches(line.substring(bar + 1), jarRelative)) {
                continue;
            }
            try {
                ids.add(Long.parseLong(line.substring(0, bar).trim()));
            } catch (NumberFormatException ignored) {
                // not a process id
            }
        }
        return ids;
    }

    private static String query() {
        try {
            Process process = new ProcessBuilder("powershell.exe", "-NoProfile", "-NonInteractive", "-Command",
                    "Get-CimInstance Win32_Process -Filter \"Name='java.exe'\" | ForEach-Object { "
                            + "if ($null -ne $_.CommandLine) { '{0}|{1}' -f $_.ProcessId, $_.CommandLine } }")
                    .redirectErrorStream(true)
                    .start();
            String out = new String(process.getInputStream().readAllBytes(), StandardCharsets.UTF_8);
            process.waitFor(10, TimeUnit.SECONDS);
            return out;
        } catch (IOException e) {
            return "";
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            return "";
        }
    }

    private static void taskkill(long pid) {
        try {
            new ProcessBuilder("taskkill", "/F", "/PID", Long.toString(pid))
                    .redirectErrorStream(true)
                    .start()
                    .waitFor(5, TimeUnit.SECONDS);
        } catch (IOException ignored) {
            // start still tries to bind and reports the port
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
        }
    }
}
