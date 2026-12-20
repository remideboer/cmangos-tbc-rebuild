package org.tbc.launcher;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class ServiceStatusTest {
    private final MutablePortProbe ports = new MutablePortProbe();
    private final MutableClock clock = new MutableClock(1_000L);
    private final ServiceStatus status = new ServiceStatus(60_000L, clock, ports);

    @Test
    void givenMysqlUnreachableWhenEvaluateThenDownWithHostPortTooltip() {
        ports.mysqlOk = false;
        StatusView mysql = status.mysql("127.0.0.1", 3306);
        assertEquals(Light.DOWN, mysql.light());
        assertTrue(mysql.tooltip().contains("127.0.0.1:3306"), mysql.tooltip());
        assertTrue(ServiceStatus.mysqlStartWarningOf(mysql).isPresent());
        assertTrue(ServiceStatus.mysqlStartWarningOf(mysql).get().contains("MySQL"),
                ServiceStatus.mysqlStartWarningOf(mysql).get());
    }

    @Test
    void givenMysqlReachableWhenEvaluateThenOnlineAndNoStartWarning() {
        ports.mysqlOk = true;
        StatusView mysql = status.mysql("127.0.0.1", 3306);
        assertEquals(Light.ONLINE, mysql.light());
        assertTrue(mysql.tooltip().toLowerCase().contains("online"), mysql.tooltip());
        assertTrue(ServiceStatus.mysqlStartWarningOf(mysql).isEmpty());
    }

    @Test
    void givenAuthAlivePortClosedWhenEvaluateThenStartingThenDownAfterTimeout() {
        ProcessProbe auth = ProcessProbe.running();
        ports.authOk = false;
        StatusView starting = status.auth(auth, "127.0.0.1", 3724);
        assertEquals(Light.STARTING, starting.light());
        clock.nowMs = 1_000L + 59_999L;
        assertEquals(Light.STARTING, status.auth(auth, "127.0.0.1", 3724).light());
        clock.nowMs = 1_000L + 60_000L;
        StatusView timedOut = status.auth(auth, "127.0.0.1", 3724);
        assertEquals(Light.DOWN, timedOut.light());
        assertTrue(timedOut.tooltip().contains("60"), timedOut.tooltip());
    }

    @Test
    void givenAuthAlivePortOpenWhenEvaluateThenOnline() {
        ports.authOk = true;
        StatusView auth = status.auth(ProcessProbe.running(), "127.0.0.1", 3724);
        assertEquals(Light.ONLINE, auth.light());
        assertTrue(auth.tooltip().contains("3724"), auth.tooltip());
    }

    @Test
    void givenAuthMissingWhenEvaluateThenDown() {
        StatusView auth = status.auth(ProcessProbe.absent(), "127.0.0.1", 3724);
        assertEquals(Light.DOWN, auth.light());
        assertFalse(auth.tooltip().contains("exit"), auth.tooltip());
    }

    @Test
    void givenWorldExitedWhenEvaluateThenDownWithExitCodeInTooltip() {
        StatusView world = status.world(ProcessProbe.exited(1), "127.0.0.1", 8085);
        assertEquals(Light.DOWN, world.light());
        assertTrue(world.tooltip().contains("1"), world.tooltip());
        assertTrue(world.tooltip().toLowerCase().contains("exit"), world.tooltip());
    }

    @Test
    void givenWrongPortAliveWhenPortNeverOpensThenYellowThenRedAfterTimeout() {
        ProcessProbe world = ProcessProbe.running();
        ports.worldOk = false;
        assertEquals(Light.STARTING, status.world(world, "127.0.0.1", 18085).light());
        clock.nowMs += 60_000L;
        StatusView down = status.world(world, "127.0.0.1", 18085);
        assertEquals(Light.DOWN, down.light());
        assertTrue(down.tooltip().contains("18085") || down.tooltip().contains("60"), down.tooltip());
    }

    @Test
    void givenStartingThenPortOpensWhenEvaluateThenOnline() {
        ProcessProbe auth = ProcessProbe.running();
        ports.authOk = false;
        assertEquals(Light.STARTING, status.auth(auth, "127.0.0.1", 3724).light());
        ports.authOk = true;
        assertEquals(Light.ONLINE, status.auth(auth, "127.0.0.1", 3724).light());
    }

    private static final class MutableClock implements java.util.function.LongSupplier {
        long nowMs;

        MutableClock(long nowMs) {
            this.nowMs = nowMs;
        }

        @Override
        public long getAsLong() {
            return nowMs;
        }
    }

    private static final class MutablePortProbe implements PortProbe {
        boolean mysqlOk;
        boolean authOk;
        boolean worldOk;

        @Override
        public boolean reachable(String host, int port) {
            if (port == 3306) {
                return mysqlOk;
            }
            if (port == 3724) {
                return authOk;
            }
            if (port == 8085 || port == 18085) {
                return worldOk;
            }
            return false;
        }
    }
}
