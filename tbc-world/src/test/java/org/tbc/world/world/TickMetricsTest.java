package org.tbc.world.world;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.tbc.common.WowBuffer;
import org.tbc.world.companion.CompanionConfig;
import org.tbc.world.entity.Creature;
import org.tbc.world.entity.Player;
import org.tbc.world.entity.Unit;
import org.tbc.world.net.wow8606.Opcodes;
import org.tbc.world.session.PacketSink;
import org.tbc.world.session.WorldSession;

import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** Tick diagnostics, and what they show for companion aura changes. */
class TickMetricsTest {
    private static final World.Account ACC = new World.Account(1, "PLAYER", new byte[40], 3, 1, "Win", "x86");

    @AfterEach
    void off() {
        TickMetrics.configure(false, 100, 60);
        CompanionConfig.reset();
    }

    @Test
    void tickerShouldRecordEveryStepAndPercentiles() {
        TickMetrics.configure(true, 100, 60);
        WorldTicker t = new WorldTicker().step("a", d -> { }).step("b", d -> busy(2));
        for (int i = 0; i < 100; i++) {
            t.tick(50);
        }
        Map<String, long[]> last = TickMetrics.lastTick();
        assertEquals(1, last.get("a")[0]);
        assertTrue(last.get("b")[1] >= 2_000_000L, "b ran ~2 ms");
        long[] p = TickMetrics.percentiles();
        assertTrue(p[0] >= 2_000_000L && p[0] <= p[1] && p[1] <= p[2] && p[2] <= p[3]);
    }

    @Test
    void endOnAnotherThreadShouldNotTouchTheTickSections() throws Exception {
        TickMetrics.configure(true, 100, 60);
        TickMetrics.tickBegin();
        Thread t = new Thread(() -> TickMetrics.end("save.db.offline", TickMetrics.begin()));
        t.start();
        t.join();
        assertTrue(TickMetrics.lastTick().isEmpty(), "background time is not world-thread tick time");
        TickMetrics.tickEnd();
    }

    /** Boot-time map placement runs on the main thread before the world thread exists: labelled boot, no race. */
    @Test
    void endBeforeTheFirstTickShouldBeBootTime() {
        TickMetrics.configure(true, 100, 60);
        TickMetrics.end("mapSpawns", TickMetrics.begin());
        assertTrue(TickMetrics.backgroundNames().contains("boot.mapSpawns"), TickMetrics.backgroundNames().toString());
    }

    @Test
    void offShouldRecordNothing() {
        TickMetrics.configure(false, 100, 60);
        new WorldTicker().step("a", d -> { }).tick(50);
        assertTrue(TickMetrics.lastTick().isEmpty());
        assertEquals(0L, TickMetrics.begin());
    }

    /**
     * Before: every aura add / remove on a companion body was a full synchronous character save (20 here).
     * Now the changes only mark the snapshot; CompanionSaves.flush saves it once, then waits MIN_INTERVAL_MS.
     */
    @Test
    void companionAuraChangesShouldBeDeferredToOneSave() {
        World world = World.inMemory();
        WorldSession s = new WorldSession(new PacketSink() {
            @Override
            public void send(int opcode, byte[] payload) {
            }

            @Override
            public void close() {
            }
        }, 1);
        s.injectAccount(ACC);
        Player created = world.characters.create(ACC.id(), "Owner", 1, 1, 0, 1, 1, 1, 1, 0, world.objectMgr);
        WowBuffer g = new WowBuffer(8);
        g.putU64(created.guid);
        s.handle(world, Opcodes.CMSG_PLAYER_LOGIN, g.array());
        Player owner = s.player();
        Player alt = world.characters.create(ACC.id(), "Alt", 1, 1, 0, 1, 1, 1, 1, 0, world.objectMgr);
        world.characters.save(alt);
        world.companions.summon(world, owner, "Alt");
        Creature body = owner.companion.worldBody();
        Player snap = owner.companion.snapshot();

        TickMetrics.configure(true, 100, 60);
        TickMetrics.tickBegin();
        for (int i = 0; i < 10; i++) {
            body.auras.add(new Unit.Aura(1243, 1_800_000, 1));
            body.auras.removeIf(a -> a.spellId() == 1243);
        }
        body.auras.add(new Unit.Aura(1243, 1_800_000, 1));
        assertEquals(0, TickMetrics.lastTick().getOrDefault("save.copy.offline", new long[2])[0],
                "no save inside the aura change");
        assertTrue(snap.companionSavePending);
        assertEquals(snap, org.tbc.world.companion.CompanionSaves.flush(world, owner, 1_000));
        // one save = two detached copies: the in-memory snapshot and the one handed to CharacterSaveWriter
        assertEquals(2, TickMetrics.lastTick().get("save.copy.offline")[0]);
        TickMetrics.tickEnd();
        assertTrue(world.characters.storedByName("Alt").hasAura(1243), "the aura reached the stored character");

        body.auras.removeIf(a -> a.spellId() == 1243);
        assertEquals(null, org.tbc.world.companion.CompanionSaves.flush(world, owner, 5_000), "within 10 s");
        assertEquals(snap, org.tbc.world.companion.CompanionSaves.flush(world, owner, 11_000));
    }

    private static void busy(long ms) {
        long end = System.nanoTime() + ms * 1_000_000L;
        while (System.nanoTime() < end) {
            Thread.onSpinWait();
        }
    }
}
