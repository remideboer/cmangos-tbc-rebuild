package org.tbc.world.companion;

import org.tbc.world.entity.Creature;
import org.tbc.world.entity.Pet;
import org.tbc.world.entity.Player;
import org.tbc.world.map.GameMap;
import org.tbc.world.map.SurfaceQuery;
import org.tbc.world.map.SurfaceResult;
import org.tbc.world.session.TradeHandler;
import org.tbc.world.world.CombatLeaveService;
import org.tbc.world.world.Teleports;
import org.tbc.world.world.World;

import java.util.ArrayList;
import java.util.List;

/**
 * Companions go to the inn with the Hearthstone of their owner, and along with a flight path, however far away they
 * stand. They keep what they have: health, mana, auras, cooldowns, role and orders. The dead do not travel. See
 * docs/features/companions-hearthstone.md and companions-flight-paths.md.
 *
 * <p>Changes when: a companion has to come along, or stay behind, on another kind of journey.
 * <p>Works with: {@code ItemUseHandler} (the Hearthstone), {@code TaxiFlight} (the landing), {@code WorldSession}
 * (arrival on another map), {@link CompanionService} (takes the body off the map and puts it back),
 * {@link SurfaceQuery} (a place to stand).
 */
public final class CompanionTravel {
    private CompanionTravel() {
    }

    /** The Hearthstone is done: {@code owner} and the living companions leave for the inn of {@code owner}. */
    public static void hearth(World world, Player owner) {
        board(world, owner);
        try {
            Teleports.teleport(world, owner, owner.bindMap, owner.bindX, owner.bindY, owner.bindZ, owner.o);
        } finally {
            world.arrivals.whenRead(owner.session, owner.mapId, owner.x, owner.y, () -> land(world, owner));
        }
    }

    /** The living companions leave the map and wait for {@link #land}, where their owner arrives. */
    static void board(World world, Player owner) {
        GameMap from = world.map(owner.mapId, owner.instanceId);
        List<Companion> along = living(owner);
        for (Companion c : along) {
            c.leaving = true;
            letGo(world, owner, c);
            CompanionService.takeOffMap(world, owner, c.worldBody());
        }
        along.forEach(c -> CombatLeaveService.forget(world, from, c.worldBody()));
        if (!along.isEmpty() && owner.trade != null && owner.trade.companionTrade) {
            TradeHandler.cancelCompanionTrade(owner);
        }
    }

    /** Who left with {@code owner} stands beside {@code owner} again, also after a flight path. */
    public static void land(World world, Player owner) {
        if (owner.companions == null) {
            return;
        }
        for (Companion c : owner.companions) {
            if (c != null && c.leaving) {
                c.leaving = false;
                place(world, owner, c);
            }
        }
    }

    /** The loading screen is over: the client forgot the pet bar and whom the player leads. */
    public static void arrived(Player owner) {
        boolean any = false;
        for (Companion c : owner.companions) {
            if (c != null && c.arriving) {
                c.arriving = false;
                any = true;
            }
        }
        if (any) {
            CompanionService.relinkStockPet(owner);
        }
    }

    private static List<Companion> living(Player owner) {
        List<Companion> found = new ArrayList<>();
        for (Companion c : owner.companions) {
            if (c != null && !c.leaving && c.pet() != null && c.worldBody() != null && c.worldBody().alive()) {
                found.add(c);
            }
        }
        return found;
    }

    /** Out of the fight, and not back to the enemy that the owner still has as its victim. Stay remains Stay. */
    private static void letGo(World world, Player owner, Companion c) {
        Creature body = c.worldBody();
        Pet pet = c.pet();
        long prey = body.victim != 0 ? body.victim : pet.victim;
        CompanionService.acting(owner, c, () -> CompanionBehavior.leaveCombat(world, owner, body, prey));
        c.clearRequestedSpell();
        pet.victim = 0;
        pet.assistVictim = 0;
        pet.holdAssistGuid = owner.foeGuid();
        body.motion.moveIdle();
    }

    private static void place(World world, Player owner, Companion c) {
        Creature body = c.worldBody();
        float[] at = spot(world, owner, c.snapshot(), CompanionService.slotOf(owner, c), body.inhabitType);
        body.mapId = owner.mapId;
        body.relocate(at[0], at[1], at[2], owner.o);
        body.spawnX = body.x;
        body.spawnY = body.y;
        body.spawnZ = body.z;
        body.spawnO = body.o;
        c.hasBroadcastPos = false;
        c.followBlocked = false;
        c.noWayUntilMs = 0;
        world.map(owner.mapId, owner.instanceId).add(body);
        c.arriving = owner.teleportPending;
        if (!c.arriving) {
            CompanionService.revealBody(world, owner, body);
        }
    }

    /** Its own place behind the owner, or that of the owner itself when a wall or a drop is in between. */
    static float[] spot(World world, Player owner, Player snap, int slot, int inhabitType) {
        float[] own = {owner.x, owner.y, owner.z};
        SurfaceQuery surfaces = world.surfaces();
        if (surfaces == null) {
            return own;
        }
        float[] at = CompanionService.spawnFollow(owner, snap, slot);
        SurfaceResult ground = surfaces.query(owner.mapId, at[0], at[1], at[2], inhabitType);
        at[2] = SurfaceQuery.resolveOrHint(ground, at[2]);
        boolean open = !ground.blocksGroundMove() && Math.abs(at[2] - owner.z) <= CompanionService.FOLLOW_DIST
                && surfaces.lineOfSight().clearMove(owner.mapId, own[0], own[1], own[2], at[0], at[1], at[2]);
        return open ? at : own;
    }
}
