package org.tbc.world.world;

import org.tbc.world.ai.DbScriptStore;
import org.tbc.world.ai.EventAi;
import org.tbc.world.ai.MotionMaster;
import org.tbc.world.ai.NpcEvents;
import org.tbc.world.ai.ScriptedCreatureAI;
import org.tbc.world.dbscript.DbScripts;
import org.tbc.world.entity.Creature;
import org.tbc.world.entity.Player;
import org.tbc.world.entity.Unit;
import org.tbc.world.map.GameMap;
import org.tbc.world.map.LineOfSight;
import org.tbc.world.map.SurroundingTiles;
import org.tbc.world.net.wow8606.Opcodes;

/**
 * One step of every living creature: senses, AI, evade, motion and blows, and nothing for a creature that no player is
 * near (CMaNGOS Map::Update). Dead ones are in {@link CreatureLifecycle}; {@link World} goes through the maps.
 *
 * <p>Changes when: the order of the parts of a step changes, or a new part is added.
 * <p>Works with: {@link EventAi} and {@link ScriptedCreatureAI} (decide), {@link MotionMaster} (moves),
 * {@link CrowdControl} (who cannot act), {@link Allies} (who comes to help), {@link LineOfSight} (whether it sees a
 * player).
 */
public final class CreatureTickService {
    private CreatureTickService() {}

    public static void tickAlive(World world, GameMap m, Creature c, int diff) {
        // CompanionBehavior already advances the visible PetAI body through mmap/vmap.
        if (c == null) {
            return;
        }
        if (!world.surfaces().tiles().ready(c.mapId, c.x, c.y, SurroundingTiles.CREATURE_YARDS)) {
            return; // stands still until it is known what is around it
        }
        if (c.totem) {
            TotemCombat.tick(world, m, c, diff);
            return;
        }
        if (c.playerControlledPet) {
            PetCombat.tickControlled(world, m, c, diff);
            return;
        }
        // Corpse decay is CreatureLifecycle. A dead body must not chase or face.
        if (!c.alive() && (c.corpseExpireAtMs > 0 || c.corpseRemoved)) {
            if (c.motion.type() != MotionMaster.IDLE) {
                c.motion.moveIdle();
            }
            return;
        }
        CrowdControl.tick(world, m, c);
        Allies.tick(world, m, c);
        Guardians.tick(world, m, c);
        NpcBearing.tick(world, m, c);
        boolean listens = NpcTalks.listens(world, m, c, diff);
        LineOfSight los = world.surfaces().lineOfSight();
        if (c.eventAi != null) {
            c.eventAi.lineOfSight(los::canEngage);
        }
        NpcCastBar.tick(world, m, c);
        NpcChannel.tick(world, m, c);
        if (!c.afterSpawn.isEmpty()) {
            var first = c.afterSpawn;
            c.afterSpawn = java.util.List.of();
            first.forEach(todo -> todo.accept(new CreatureCasts(world, m)));
        }
        NpcEvents.prepare(c);
        boolean roaming = c.motion.type() == MotionMaster.RANDOM || c.motion.type() == MotionMaster.WAYPOINT
                || c.motion.type() == MotionMaster.POINT || c.motion.type() == MotionMaster.CONFUSED;
        boolean combatPulse = c.inCombat || c.evading || c.motion.type() == MotionMaster.HOME || roaming
                || c.casting != null || NpcEvents.busy(c);
        if (!combatPulse) {
            if (c.nextUpdateMs > 0) {
                c.nextUpdateMs -= diff;
            }
            if (c.nextUpdateMs > 0) {
                c.skippedMs += diff;
                return;
            }
        }
        int aiDiff = diff + c.skippedMs;
        c.skippedMs = 0;
        if (!c.inCombat && !c.evading && c.script == null && !NpcEvents.heard(c)
                && !roaming && c.motion.type() != MotionMaster.HOME
                && (c.ai == null || !c.ai.aggroOnSight())) {
            return;
        }
        EventAi.SpellCast sink = new CreatureCasts(world, m);
        if (!c.inCombat && !c.evading && c.ai != null && !CrowdControl.helpless(c)) {
            c.ai.updateOoc(c, m.nearbyPlayers(c, GameMap.VISIBILITY),
                    m.nearbyCreatures(c, GameMap.VISIBILITY), world.factions, los::canEngage, target -> {
                        if (target instanceof Player pl) {
                            EngageService.creatureStarts(world, c, pl);
                        } else if (target instanceof Creature foe) {
                            world.engage(c, foe);
                        }
                    });
        }
        if (c.inCombat && !CrowdControl.helpless(c)) {
            Unit leashVictim = world.maps.unitByGuid(m, c.victim);
            if (leashVictim == null) {
                // Whoever it fought is gone (a companion that was sent away): on to the next it hates.
                world.retargetOrEvadeAfterLostUnit(m, c, null, sink);
            } else if (world.combat.shouldEvade(c, leashVictim, world.nowMs(),
                    world.instances.isDungeon(m.mapId))) {
                world.enterEvadeMode(m, c, sink);
            } else if (!c.rooted() && !c.busyCasting() && world.combat.tickUnreachableEvade(c, leashVictim, diff)) {
                EvadeService.outOfReach(world, m, c, sink);
            }
        }
        if (c.inCombat) {
            EvadeService.spareImmune(world, m, c);
            NpcCastCheck.regenerate(m, c, diff);
        }
        TrainingDummies.tick(world, m, c, sink);
        Unit victimUnit = world.maps.unitByGuid(m, c.victim);
        boolean fleeing = Fleeing.tick(world, m, c, victimUnit);
        boolean helpless = !fleeing && CrowdControl.helpless(c);
        if (fleeing) {
            victimUnit = null;
        } else if (!helpless) {
            VictimFollow.tick(m, c, victimUnit);
        }
        if (c.holdsBack) {
            // UnitAI::AttackStart did nothing, so there is no victim to cast at or to hit.
            victimUnit = null;
        }
        if (fleeing || helpless && c.eventAi == null) {
            // No casts and no script steps until it can fight again. EventAI keeps its own timers running.
            c.meleeCooldownMs = Math.max(0, c.meleeCooldownMs - diff);
        } else if (c.ai != null) {
            c.ai.update(c, victimUnit, aiDiff, sink, () -> world.enterEvadeMode(m, c, sink));
        } else if (c.eventAi != null) {
            Unit killedBy = victimUnit;
            c.eventAi.whenKilled(dead -> SpellHits.diedByScript(world, m, dead, killedBy));
            c.eventAi.update(c, victimUnit, aiDiff, sink, () -> world.enterEvadeMode(m, c, sink));
        }
        if (!fleeing && !helpless) {
            NpcEvents.update(c, aiDiff, sink);
        }
        if (c.script != null && c.inCombat && !helpless && !(c.ai instanceof ScriptedCreatureAI)) {
            Unit scriptVictim = m.players.values().stream().findFirst().orElse(null);
            c.script.update(c, scriptVictim, diff, (cr, t, spell) -> {
                if (t != null && spell == 36300) {
                    t.auras.add(new Unit.Aura(36300, 30_000, t.auras.size() + 1));
                }
            });
        }
        if (!listens && (c.inCombat || roaming || c.motion.type() == MotionMaster.HOME)
                && (c.motion.frightened() || !CrowdControl.held(c) && !NpcCastBar.rooted(world, c))) {
            float ox = c.x;
            float oy = c.y;
            c.motion.bindNavigation(world.pathFinder(), los);
            byte[] spline = c.motion.update(c, diff, world.surfaces());
            m.reindex(c, ox, oy);
            if (c.active) {
                // It walks into the sight of players who stand still.
                world.updateObjectVisibility(c);
            }
            if (spline != null) {
                Broadcaster.nearby(m, c, GameMap.VISIBILITY, Opcodes.SMSG_MONSTER_MOVE, spline);
            }
            int movementScript = c.motion.takeArrivedScript();
            if (movementScript != 0) {
                DbScripts.start(world, m, DbScriptStore.CREATURE_MOVEMENT, movementScript, c, c);
            }
            if (c.motion.takePointArrived()) {
                DbScripts.pointReached(world, m, c);
            }
            if (c.motion.homeArrived(c)) {
                world.combat.finishEvade(c, sink);
                c.startOocMotion();
                Allies.home(world, m, c);
            }
        }
        if (helpless || c.busyCasting()) {
            c.meleeCooldownMs = Math.max(0, c.meleeCooldownMs - diff);
        } else if (c.inCombat) {
            world.creatureMeleeIfReady(c, victimUnit, diff);
        }
        if (!helpless && !c.inCombat && c.eventAi != null && c.eventAi.hasOocLos()) {
            for (Player pl : m.nearbyPlayers(c, GameMap.VISIBILITY)) {
                c.eventAi.onOocLos(c, pl, sink, los::canEngage);
            }
        }
        if (!c.inCombat && !c.evading && c.motion.type() != MotionMaster.HOME) {
            c.nextUpdateMs = roaming
                    ? Creature.RANDOM_UPDATE_MS
                    : Creature.IDLE_UPDATE_MS;
        }
    }

    public static void processMapScripts(World world, GameMap m, int diff) {
        if (m.instance != null) {
            m.instance.tick(diff);
        }
        DbScripts.process(world, m, diff);
        m.escorts.tick(diff);
        org.tbc.world.spell.Gathering.tickRespawn(world, m);
        WorldTraps.update(world, m);
    }
}
