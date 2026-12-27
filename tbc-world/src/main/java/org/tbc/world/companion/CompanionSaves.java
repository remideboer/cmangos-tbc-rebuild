package org.tbc.world.companion;

import org.tbc.world.entity.Player;
import org.tbc.world.world.World;

/**
 * Deferred companion snapshot saves. An aura change on a companion body or an XP award marks the snapshot
 * ({@link Player#companionSavePending}); before, each one ran a full synchronous character save on the world
 * thread (measured ~40 ms each on MySQL, bursts of 70-170 in one tick). Here at most one companion of an owner
 * is saved per tick, each at most once per {@link #MIN_INTERVAL_MS}. Despawn, dismiss and logout still save at
 * once (CompanionService.saveAndClearSlot), so nothing pending is left behind there.
 */
public final class CompanionSaves {
    public static final long MIN_INTERVAL_MS = 10_000;

    private CompanionSaves() {
    }

    /**
     * The periodic save: a player and the companions that are out, in one transaction. They share loot, money and
     * quest items, so after a crash all of them must stand at the same moment.
     */
    public static void party(World world, Player owner) {
        world.characters.together(() -> {
            world.characters.save(owner);
            if (owner.companions == null) {
                return;
            }
            for (Companion c : owner.companions) {
                if (c != null && c.snapshot() != null) {
                    c.snapshot().companionSavePending = false;
                    c.snapshot().nextCompanionSaveMs = world.nowMs() + MIN_INTERVAL_MS;
                    world.characters.save(c.snapshot());
                }
            }
        });
    }

    /** @return the snapshot saved this tick, or null. */
    public static Player flush(World world, Player owner, long nowMs) {
        if (owner == null || owner.companions == null || world == null) {
            return null;
        }
        for (Companion c : owner.companions) {
            Player snap = c == null ? null : c.snapshot();
            if (snap == null || !snap.companionSavePending || nowMs < snap.nextCompanionSaveMs) {
                continue;
            }
            snap.companionSavePending = false;
            snap.nextCompanionSaveMs = nowMs + MIN_INTERVAL_MS;
            snap.saveSelf();
            return snap;
        }
        return null;
    }
}
