package org.tbc.auth;

import ch.qos.logback.classic.LoggerContext;
import ch.qos.logback.classic.joran.JoranConfigurator;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.slf4j.MDC;
import org.tbc.world.session.WorldSession;

import java.nio.file.Files;
import java.nio.file.Path;

import static org.junit.jupiter.api.Assertions.*;

class SwapLabRealmTest {
    @Test
    void labTraceWhenRunningShouldFlushBothDirectionsWithoutAuthMessages(@TempDir Path dir) throws Exception {
        var config = SwapLabRealm.class.getResource("/logback-swap-lab.xml");
        assertNotNull(config, "The interactive lab needs a separate diagnostic log configuration");
        var trace = dir.resolve("swap-lab.log");
        var context = new LoggerContext();
        try {
            context.setMDCAdapter(MDC.getMDCAdapter());
            context.putProperty("swap.trace", trace.toString());
            var loader = new JoranConfigurator();
            loader.setContext(context);
            loader.doConfigure(config);

            context.getLogger(AuthHandler.class).info("private auth diagnostic");
            context.getLogger(WorldSession.class).warn("auth digest fail example");
            context.getLogger(WorldSession.class).info("C2S CMSG_ITEM_QUERY_SINGLE");
            context.getLogger(SwapLabRealm.class).info("S2C SMSG_ACTION_BUTTONS");

            String live = Files.readString(trace);
            assertTrue(live.contains("C2S CMSG_ITEM_QUERY_SINGLE"));
            assertTrue(live.contains("S2C SMSG_ACTION_BUTTONS"));
            assertFalse(live.contains("auth"));
        } finally {
            context.stop();
        }
    }

    @Test
    void startWhenUsingEphemeralPortsShouldIsolateBothListenersAndSeedOnlyTheLabPair() throws Exception {
        try (var realm = new SwapLabRealm()) {
            realm.start(0, 0);
            assertTrue(realm.authAddress().getAddress().isLoopbackAddress());
            assertTrue(realm.worldAddress().getAddress().isLoopbackAddress());
            assertNotEquals(realm.authAddress(), realm.worldAddress());
            var world = realm.world();
            assertNull(world.charsDb);
            assertNull(world.worldDb);
            assertEquals(2, world.characters.enumAccount(1, world.objectMgr).size());
            assertTrue(world.characters.enumAccount(2, world.objectMgr).isEmpty());
            try (var c = world.login.get(); var st = c.createStatement();
                 var rows = st.executeQuery("SELECT address, port, realmflags FROM realmlist")) {
                assertTrue(rows.next());
                assertEquals("127.0.0.1", rows.getString(1));
                assertEquals(realm.worldAddress().getPort(), rows.getInt(2));
                assertEquals(0, rows.getInt(3));
                assertFalse(rows.next());
            }
        }
    }
}
