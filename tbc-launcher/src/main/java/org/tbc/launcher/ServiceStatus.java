package org.tbc.launcher;

import java.util.Optional;
import java.util.function.LongSupplier;

/** Auth/World/MySQL lights. No Swing. Yellow starts when a live process first misses its port. */
public final class ServiceStatus {
    public static final long DEFAULT_TIMEOUT_MS = 60_000L;

    private final long timeoutMs;
    private final LongSupplier clock;
    private final PortProbe ports;
    private Long authWaitFrom;
    private Long worldWaitFrom;
    private boolean authWasAlive;
    private boolean worldWasAlive;

    public ServiceStatus(long timeoutMs, LongSupplier clock, PortProbe ports) {
        this.timeoutMs = timeoutMs;
        this.clock = clock;
        this.ports = ports;
    }

    public StatusView mysql(String host, int port) {
        if (ports.reachable(host, port)) {
            return new StatusView(Light.ONLINE, "MySQL online at " + host + ":" + port);
        }
        return new StatusView(Light.DOWN, "MySQL down at " + host + ":" + port);
    }

    public StatusView mysql(String loginHost, int loginPort, String worldHost, int worldPort) {
        StatusView login = mysql(loginHost, loginPort);
        if (loginHost.equals(worldHost) && loginPort == worldPort) {
            return login;
        }
        StatusView worldDb = mysql(worldHost, worldPort);
        if (login.light() == Light.ONLINE && worldDb.light() == Light.ONLINE) {
            return new StatusView(Light.ONLINE,
                    "MySQL online at " + loginHost + ":" + loginPort
                            + " and " + worldHost + ":" + worldPort);
        }
        if (login.light() == Light.DOWN) {
            return login;
        }
        return worldDb;
    }

    public StatusView auth(ProcessProbe process, String host, int port) {
        Wait wait = evaluate("Auth", process, host, port, authWasAlive, authWaitFrom);
        authWasAlive = wait.wasAlive;
        authWaitFrom = wait.waitFrom;
        return wait.view;
    }

    public StatusView world(ProcessProbe process, String host, int port) {
        Wait wait = evaluate("World", process, host, port, worldWasAlive, worldWaitFrom);
        worldWasAlive = wait.wasAlive;
        worldWaitFrom = wait.waitFrom;
        return wait.view;
    }

    public Optional<String> mysqlStartWarning(StatusView mysql) {
        return mysqlStartWarningOf(mysql);
    }

    public static Optional<String> mysqlStartWarningOf(StatusView mysql) {
        if (mysql.light() == Light.ONLINE) {
            return Optional.empty();
        }
        return Optional.of("MySQL is not reachable. Start MySQL first (order: MySQL → auth → world).");
    }

    private Wait evaluate(String name, ProcessProbe process, String host, int port,
            boolean wasAlive, Long waitFrom) {
        if (!process.present() || !process.alive()) {
            return new Wait(downProcess(name, process), false, null);
        }
        if (ports.reachable(host, port)) {
            return new Wait(new StatusView(Light.ONLINE, name + " online on " + host + ":" + port),
                    true, null);
        }
        long now = clock.getAsLong();
        Long started = waitFrom;
        if (!wasAlive || started == null) {
            started = now;
        }
        if (now - started >= timeoutMs) {
            long seconds = timeoutMs / 1000L;
            return new Wait(new StatusView(Light.DOWN,
                    name + " not reachable on " + host + ":" + port + " within " + seconds + "s"),
                    true, started);
        }
        return new Wait(new StatusView(Light.STARTING,
                name + " starting, waiting for " + host + ":" + port),
                true, started);
    }

    private static StatusView downProcess(String name, ProcessProbe process) {
        Integer code = process.exitCode();
        if (code != null) {
            return new StatusView(Light.DOWN, name + " exited with code " + code);
        }
        return new StatusView(Light.DOWN, name + " down");
    }

    private record Wait(StatusView view, boolean wasAlive, Long waitFrom) {
    }
}
