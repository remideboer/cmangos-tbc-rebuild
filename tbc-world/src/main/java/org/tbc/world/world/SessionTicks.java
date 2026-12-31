package org.tbc.world.world;

import org.tbc.world.companion.CompanionBehavior;
import org.tbc.world.companion.CompanionService;
import org.tbc.world.content.QuestItemWatch;
import org.tbc.world.dbscript.AreaSpells;
import org.tbc.world.entity.Player;
import org.tbc.world.session.WorldSession;
import org.tbc.world.spell.Rebirth;

import java.util.Collection;

/** One step of every connection. A fault of one player costs the others nothing. */
final class SessionTicks {
    private SessionTicks() {
    }

    static void run(World world, Collection<WorldSession> sessions, int diff) {
        EachOnItsOwn each = new EachOnItsOwn();
        for (WorldSession s : sessions) {
            if (waits(each, world, s)) {
                continue;
            }
            each.run(() -> s.processQueue(world));
            if (waits(each, world, s)) {
                continue; // those packets took the player to another place
            }
            each.run(() -> s.tick(world, diff));
            each.run(() -> companion(world, s.player(), diff));
            each.run(() -> StockPets.attend(world, s.player()));
            each.run(() -> PlayerGuardians.attend(world, s.player()));
            each.run(() -> CompanionService.settle(s.player()));
            each.run(() -> talents(world, s.player()));
            each.run(() -> skills(s.player()));
            each.run(() -> questItems(world, s.player()));
        }
        each.rethrow();
    }

    private static boolean waits(EachOnItsOwn each, World world, WorldSession s) {
        boolean[] waits = {false};
        each.run(() -> waits[0] = world.arrivals.holds(s));
        return waits[0];
    }

    private static void talents(World world, Player p) {
        if (p != null && !p.teleportPending) {
            SpiritOfRedemption.step(world, p);
            RunInCombat.step(world.map(p.mapId, p.instanceId), p);
            CalmPace.step(world.map(p.mapId, p.instanceId), p);
            PlayerCamera.attend(world, p);
            MeleeHitService.notice(world, world.map(p.mapId, p.instanceId), p);
            Drink.soberUp(world.map(p.mapId, p.instanceId), p, world.nowMs());
            Rebirth.foresee(world.spells, p, world.nowMs());
            world.spells.rules.talentAuras.tick(world.spells, world.map(p.mapId, p.instanceId), p, world.nowMs());
            AreaSpells.step(world, world.map(p.mapId, p.instanceId), p);
        }
    }

    /** Points of cooking, fishing, gathering and the like; the client writes the line in the chat by itself. */
    private static void skills(Player p) {
        if (p != null && !p.teleportPending) {
            MeleeHitService.sendDirtySkillValues(p);
        }
    }

    /** What was cooked, sent by mail or traded counts for a quest as well as what was looted. */
    private static void questItems(World world, Player p) {
        if (p != null && !p.teleportPending) {
            QuestItemWatch.attend(world.objectMgr, p, world.map(p.mapId, p.instanceId), p.session::send);
        }
    }

    private static void companion(World world, Player owner, int diff) {
        if (owner != null && (owner.companion != null || CompanionService.companionCount(owner) > 0)) {
            long t = TickMetrics.begin();
            CompanionBehavior.tick(world, owner, diff);
            TickMetrics.end("sessions.companionAi", t);
        }
        // Also without companions: the last one may just have left with a part of the items.
        if (owner != null && owner.session != null && !owner.teleportPending) {
            owner.groupQuestLog.tick(world, owner, diff);
        }
    }
}
