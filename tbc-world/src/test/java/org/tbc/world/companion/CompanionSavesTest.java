package org.tbc.world.companion;

import org.junit.jupiter.api.Test;
import org.tbc.world.entity.Pet;
import org.tbc.world.entity.Player;
import org.tbc.world.world.World;

import java.util.ArrayList;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;

/** Deferred companion saves: one companion per owner per tick, each at most once per 10 s. */
class CompanionSavesTest {
    @Test
    void flushWhenSeveralCompanionsArePendingShouldSaveOnePerTickAndThrottleEach() {
        World world = World.inMemory();
        Player owner = new Player();
        List<String> saved = new ArrayList<>();
        for (int slot = 0; slot < 4; slot++) {
            Player snap = new Player();
            snap.guid = 100 + slot;
            snap.name = "C" + slot;
            snap.rememberSelfSave(p -> saved.add(p.name));
            snap.companionSavePending = true;
            owner.companions[slot] = new Companion(snap.guid, snap, new Pet());
        }
        for (int tick = 0; tick < 4; tick++) {
            CompanionSaves.flush(world, owner, tick * 50L);
        }
        assertEquals(List.of("C0", "C1", "C2", "C3"), saved, "one per tick");
        saved.clear();
        for (int slot = 0; slot < 4; slot++) {
            owner.companions[slot].snapshot().companionSavePending = true;
        }
        for (int tick = 0; tick < 100; tick++) {
            CompanionSaves.flush(world, owner, 200 + tick * 50L);
        }
        assertEquals(List.of(), saved, "each waits MIN_INTERVAL_MS after its last save");
        CompanionSaves.flush(world, owner, 10_000);
        assertEquals(List.of("C0"), saved);
    }
}
