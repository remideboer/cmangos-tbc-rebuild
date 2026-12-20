package org.tbc.launcher;

import javax.swing.SwingUtilities;
import java.util.concurrent.Executors;
import java.util.concurrent.ScheduledExecutorService;
import java.util.concurrent.TimeUnit;
import java.util.function.Consumer;

/** Polls MySQL/Auth/World off the EDT and posts snapshots with invokeLater. */
public final class StatusPoller implements AutoCloseable {
    static final long PERIOD_MS = 2000L;

    private final ServerProcessService service;
    private final PortProbe ports;
    private final ScheduledExecutorService exec;
    private volatile StatusSnapshot last;
    private volatile ServiceStatus status;
    private volatile long timeoutMs = ServiceStatus.DEFAULT_TIMEOUT_MS;

    public StatusPoller(ServerProcessService service) {
        this(service, new TcpPortProbe());
    }

    StatusPoller(ServerProcessService service, PortProbe ports) {
        this.service = service;
        this.ports = ports;
        this.exec = Executors.newSingleThreadScheduledExecutor(r -> {
            Thread t = new Thread(r, "launcher-status");
            t.setDaemon(true);
            return t;
        });
        this.status = new ServiceStatus(timeoutMs, System::currentTimeMillis, ports);
    }

    public void start(Consumer<StatusSnapshot> onEdt) {
        exec.scheduleAtFixedRate(() -> tick(onEdt), 0L, PERIOD_MS, TimeUnit.MILLISECONDS);
    }

    public StatusSnapshot last() {
        return last;
    }

    void tick(Consumer<StatusSnapshot> onEdt) {
        StatusSnapshot snap = poll();
        last = snap;
        SwingUtilities.invokeLater(() -> onEdt.accept(snap));
    }

    StatusSnapshot poll() {
        LauncherEndpoints ep = LauncherEndpoints.load(service.home());
        if (ep.startTimeoutMs() != timeoutMs) {
            timeoutMs = ep.startTimeoutMs();
            status = new ServiceStatus(timeoutMs, System::currentTimeMillis, ports);
        }
        StatusView mysql = status.mysql(ep.mysqlHost(), ep.mysqlPort(), ep.worldMysqlHost(), ep.worldMysqlPort());
        StatusView auth = status.auth(ProcessProbe.of(service.authProcess()), ep.authHost(), ep.authPort());
        StatusView world = status.world(ProcessProbe.of(service.worldProcess()), ep.worldHost(), ep.worldPort());
        return new StatusSnapshot(mysql, auth, world);
    }

    @Override
    public void close() {
        exec.shutdownNow();
        try {
            exec.awaitTermination(1L, TimeUnit.SECONDS);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
        }
    }
}
