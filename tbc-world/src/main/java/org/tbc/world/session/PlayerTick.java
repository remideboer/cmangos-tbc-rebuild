package org.tbc.world.session;

import org.tbc.common.WowBuffer;
import org.tbc.world.entity.Player;
import org.tbc.world.net.wow8606.Opcodes;
import org.tbc.world.world.Broadcaster;
import org.tbc.world.world.Hazards;
import org.tbc.world.world.World;

/**
 * What a player in the world needs at every step: save now and then, keep the clocks equal, regenerate, swing, look
 * around, drown or burn, and the score of a battleground.
 *
 * <p>Changes when: a player needs something else at every step. The rule itself belongs in the class that it calls.
 * <p>Works with: {@link WorldSession} (calls it while the player is there), {@link PlayerCombatTick} (swings),
 * {@link NearbyReveal} (what comes into view), {@link Hazards} (water, lava and falling), {@link Broadcaster} (the new
 * values).
 */
final class PlayerTick {
    private PlayerTick() {
    }

    static void step(WorldSession s, World world, int diff) {
        Player player = s.player();
        if (player.online && player.nextSaveMs > 0) {
            if (diff >= player.nextSaveMs) {
                org.tbc.world.companion.CompanionSaves.party(world, player);
                player.nextSaveMs = world.config.saveIntervalMs();
            } else {
                player.nextSaveMs -= diff;
            }
        }
        if (player.nextTimeSyncMs > 0 && world.nowMs() >= player.nextTimeSyncMs) {
            player.timeSyncCounter++;
            WowBuffer b = new WowBuffer(4);
            b.putU32(player.timeSyncCounter);
            s.send(Opcodes.SMSG_TIME_SYNC_REQ, b.array());
            player.nextTimeSyncMs = world.nowMs() + 10_000;
        }
        if (player.alive()) {
            int[] regen = player.recovery.regenerateAll(diff);
            if (regen.length > 0) {
                Broadcaster.ownValues(player, regen);
                org.tbc.world.classless.ClasslessPowerAddon.pushIfPowerFields(s, regen);
            }
            Broadcaster.ownValues(player, player.rest.updateRestBonus(world.nowMs() / 1000));
        }
        if (player.duel.duelCountdownStartMs != 0 && world.nowMs() >= player.duel.duelCountdownStartMs + 3000) {
            player.duel.promoteDuel(world.nowMs());
        }
        PlayerCombatTick.swings(s, world);
        NearbyReveal.lookAround(s, world);
        Hazards.step(world, s, diff);
        if (player.mapId == 529) {
            world.ab.advance(world.nowMs());
            BattlegroundHandler.worldStates(s, world.ab.drainWorldStates());
        }
        if (player.mapId == 30) {
            world.av.advance(world.nowMs());
            BattlegroundHandler.worldStates(s, world.av.drainWorldStates());
        }
        if (player.mapId == 566) {
            world.ey.advance(world.nowMs());
            BattlegroundHandler.worldStates(s, world.ey.drainWorldStates());
        }
    }
}
