package org.tbc.world.companion;

import org.tbc.common.WowBuffer;
import org.tbc.world.ai.MotionMaster;
import org.tbc.world.combat.AutoShot;
import org.tbc.world.combat.Combat;
import org.tbc.world.loot.AreaLoot;
import org.tbc.world.combat.MeleeTable;
import org.tbc.world.companion.role.CompanionRole;
import org.tbc.world.entity.Creature;
import org.tbc.world.entity.Pet;
import org.tbc.world.entity.KeepingStep;
import org.tbc.world.entity.Player;
import org.tbc.world.entity.Unit;
import org.tbc.world.map.CreatureGrounding;
import org.tbc.world.map.GameMap;
import org.tbc.world.map.LineOfSight;
import org.tbc.world.map.SurfaceQuery;
import org.tbc.world.map.SurfaceResult;
import org.tbc.world.net.wow8606.Opcodes;
import org.tbc.world.net.wow8606.UpdateBuilder;
import org.tbc.world.net.wow8606.UpdateFields;
import org.tbc.world.session.PetHandler;
import org.tbc.world.spell.Aftermath;
import org.tbc.world.spell.AuraSlots;
import org.tbc.world.spell.AuraStatPackets;
import org.tbc.world.spell.NpcSpellRules;
import org.tbc.world.spell.PetSpells;
import org.tbc.world.spell.SpellCastTargets;
import org.tbc.world.spell.Judgement;
import org.tbc.world.spell.MeleeAbility;
import org.tbc.world.spell.Procs;
import org.tbc.world.spell.ShadowWordDeath;
import org.tbc.world.spell.SpellCastPackets;
import org.tbc.world.spell.SpellEngine;
import org.tbc.world.spell.TriggeredSpells;
import org.tbc.world.spell.SpellLosRules;
import org.tbc.world.spell.SpellPowerCost;
import org.tbc.world.world.Broadcaster;
import org.tbc.world.world.CrowdControl;
import org.tbc.world.world.CompanionBlows;
import org.tbc.world.world.CreatureCasts;
import org.tbc.world.world.World;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.Comparator;
import java.util.List;
import java.util.Objects;
import java.util.function.Predicate;
import java.util.stream.Stream;

/**
 * What a companion does at every step: follows its owner in peace, and in a fight walks to the enemy, strikes, shoots
 * and casts by itself, after the example of CMaNGOS PetAI.
 *
 * <p>Changes when: a companion has to move or fight in another way. Which spell it takes is chosen in
 * {@code CompanionActionSelector}, on whose order it acts in {@link CompanionOrders} (docs/split-candidates.md).
 * <p>Works with: {@link Companion} (whom it plays), {@code CompanionActionSelector} (the next spell),
 * {@link HealerPlace} (where a healer stands), {@link MotionMaster} (moves the body), {@link SpellEngine} (casts).
 */
public final class CompanionBehavior {
    /**
     * A tighter gate restarts the client spline every yard and the model hitches at high FPS.
     * ~2.5 yd is the follow that stayed smooth while the owner ran.
     */
    private static final float FOLLOW_REPATH_RANGE = 2.5f;
    /** Stop stepping when this close to the commanded follow slot. */
    private static final float FOLLOW_ARRIVAL_RANGE = 0.75f;
    /** Continuous follow block before the body is placed at the owner. */
    static final long FOLLOW_STUCK_MS = 3000;
    /** Within this distance of the owner a blocked body stays put. */
    static final float FOLLOW_STUCK_MIN_YARDS = 5f;
    /**
     * A follow chord this short steps straight when the vmap is clear.
     * Detour is reserved for a longer catch-up or a blocked chord.
     */
    private static final float FOLLOW_DIRECT_YARDS = 8f;
    private static final int AUTO_CAST_GCD_MS = 1500;
    private static final int FACING_SPLINE_ID = 1;
    /** Spells with maxRange above this act like Imp/warlock minions (hold range, no white melee). */
    private static final float RANGED_SPELL_RANGE = 10f;
    private static final float AROUND_ITSELF = 5f;
    /** Combo points at which a companion uses a finishing move by itself. */
    private static final int ENOUGH_POINTS = 5;
    /** Leave combat and run when at or below 20% max health. */
    private static final int FLEE_HEALTH_DENOM = 5;
    private static final float FLEE_YARDS = 18f;

    private CompanionBehavior() {}

    public static void tick(World world, Player owner) {
        tick(world, owner, 50);
    }

    public static void tick(World world, Player owner, int diff) {
        if (owner == null || owner.companions == null) {
            return;
        }
        AreaLoot.tick(world, owner, diff);
        CompanionSaves.flush(world, owner, world.nowMs());
        if (owner.taxiRide != null) {
            CompanionTravel.board(world, owner);
            return;
        }
        for (Companion companion : turns(owner)) {
            if (companion.pet() != null && companion.pet().alive && !companion.arriving
                    && CompanionService.slotOf(owner, companion) >= 0) {
                CompanionService.acting(owner, companion, () -> tickOne(world, owner, companion, diff));
            }
        }
    }

    /**
     * Healers first, the one with the most mana left in front: who chooses first heals most, because the others leave a
     * wound alone that is being closed. The others go by slot.
     */
    private static List<Companion> turns(Player owner) {
        return Stream.of(owner.companions).filter(Objects::nonNull)
                .sorted(Comparator.comparingDouble(c -> c.role() == CompanionRole.HEALER ? -manaLeft(c) : 1)).toList();
    }

    /** From 0 to 1. */
    private static double manaLeft(Companion c) {
        int max = c.snapshot().getInt(UpdateFields.UNIT_FIELD_MAXPOWER1);
        return max <= 0 ? 0 : (double) c.snapshot().getInt(UpdateFields.UNIT_FIELD_POWER1) / max;
    }

    /**
     * Default prey is whoever the played character is attacking. A victim that was not copied from
     * that character is an attack or spell order and stays until Follow, Stay, or Passive.
     * Stay does not chase the owner victim. Defensive and aggressive answer a nearby creature
     * that is hitting the owner, a party member, or a companion body (PetAI AttackedBy).
     */
    private static long assistTarget(World world, Player owner) {
        Pet pet = owner.pet;
        if (pet.reactState == PetHandlerBar.REACT_PASSIVE) {
            return 0;
        }
        if (pet.holdAssistGuid != 0) {
            if (owner.foeGuid() == pet.holdAssistGuid) {
                return 0;
            }
            pet.holdAssistGuid = 0;
        }
        if (pet.victim != 0 && pet.victim != pet.assistVictim) {
            return pet.victim;
        }
        if (pet.commandState != PetHandlerBar.COMMAND_STAY && owner.foeGuid() != 0) {
            return owner.foeGuid();
        }
        return attackerOfParty(world, owner);
    }

    /** First nearby hostile whose current swing target is the owner, a group member, or a companion. */
    private static long attackerOfParty(World world, Player owner) {
        if (world == null || owner == null) {
            return 0;
        }
        GameMap map = world.map(owner.mapId, owner.instanceId);
        long hit = attackerNear(map, owner, owner);
        if (hit != 0) {
            return hit;
        }
        if (owner.companions == null) {
            return 0;
        }
        for (Companion companion : owner.companions) {
            if (companion == null || companion.worldBody() == null || !companion.worldBody().alive()) {
                continue;
            }
            hit = attackerNear(map, companion.worldBody(), owner);
            if (hit != 0) {
                return hit;
            }
        }
        Creature pet = PetSpells.bodyOf(owner);
        return pet == null || !pet.alive() ? 0 : attackerNear(map, pet, owner);
    }

    private static long attackerNear(GameMap map, Unit around, Player owner) {
        for (Creature creature : map.nearbyCreatures(around, CompanionHealPolicy.HOSTILE_SCAN_YARDS)) {
            if (creature == null || creature.evading || creature.playsDead || creature.pet
                    || creature.playerControlledPet) {
                continue;
            }
            if (creature.victim != 0 && defends(owner, creature.victim)) {
                return creature.guid;
            }
        }
        return 0;
    }

    static boolean defends(Player owner, long victimGuid) {
        if (victimGuid == owner.guid || owner.controlledPet() != null && owner.controlledPet().guid == victimGuid) {
            return true;
        }
        if (owner.companions != null) {
            for (Companion companion : owner.companions) {
                if (companion != null && companion.worldBody() != null
                        && companion.worldBody().guid == victimGuid) {
                    return true;
                }
            }
        }
        if (owner.group == null) {
            return false;
        }
        for (Player member : owner.group.members) {
            if (member != null && member.guid == victimGuid) {
                return true;
            }
        }
        return false;
    }

    private static void tickOne(World world, Player owner, Companion companion, int diff) {
        Creature body = companion.worldBody();
        if (body == null) {
            Unit combat = owner.pet.asUnit();
            combat.x = owner.x;
            combat.y = owner.y;
            combat.z = owner.z;
            combat.mapId = owner.mapId;
            return;
        }
        regenerateCompanion(world, owner, companion, body, diff);
        equipHunterAmmo(world, companion);
        companion.sheet.refresh(world, companion.snapshot(), body);
        companion.snapshot().reactives.update(world.nowMs());
        CompanionCallouts.tick(world, owner, companion, world.nowMs());
        if (body.meleeCooldownMs > 0) {
            body.meleeCooldownMs -= Math.max(0, diff);
        }
        if (body.offhandCooldownMs > 0) {
            body.offhandCooldownMs -= Math.max(0, diff);
        }
        if (companion.castCooldownMs > 0) {
            companion.castCooldownMs -= Math.max(0, diff);
        }
        if (CompanionChannel.broken(world, body)) {
            interruptPendingCast(world, owner, body, null);
        }
        if (CrowdControl.holdsPet(world, world.mapOf(body), body, diff)) {
            CompanionChannel.stop(world, body);
            if (companion.isCasting()) {
                interruptPendingCast(world, owner, body, null);
            }
            return;
        }
        if (org.tbc.world.spell.CreatureCharm.charmed(body)) {
            if (body.inCombat || companion.isCasting()) {
                leaveCombat(world, owner, body, owner.pet.victim != 0 ? owner.pet.victim : body.victim);
            }
            return;
        }
        if (owner.pet.retreating) {
            long preyGuid = owner.pet.victim != 0 ? owner.pet.victim : body.victim;
            leaveCombat(world, owner, body, preyGuid);
            followOwner(world, owner, body, diff);
            owner.pet.retreating = false;
            return;
        }
        if (shouldFlee(body)) {
            SpellEngine.SpellInfo ordered = world.spells.info(companion.requestedSpellId());
            if (ordered != null && world.spells.rules.traits.castMs(body, ordered) <= 0) {
                // Last Stand or Lay on Hands on the run.
                tryStartOrderedAllyCast(world, owner, body);
            }
            if (!companion.fleeing) {
                fleeFromCombat(world, owner, body);
                companion.fleeing = true;
            }
            return;
        }
        companion.fleeing = false;

        if (world.spells.rules.rituals.holds(body)) {
            if (assistTarget(world, owner) == 0) {
                return;
            }
            world.spells.rules.rituals.letGo(body);
        }
        boolean free = !body.inCombat && !companion.isCasting() && companion.requestedSpellId() == 0
                && body.channelUntilMs == 0 && owner.pet.commandState == PetHandlerBar.COMMAND_FOLLOW
                && (!CompanionRiding.rides(owner) || assistTarget(world, owner) == 0);
        if (CompanionRiding.update(world, owner, companion, body, free)) {
            followOwner(world, owner, body, diff);
            return;
        }
        // Positive EFFECT_HEAL autocast (self → owner → party and other companions) before hostile victim work.
        if (companion.isCasting()) {
            SpellEngine.SpellInfo pendingSp = world.spells.info(companion.pendingSpellId());
            Unit ally = resolveCastUnit(world, owner, body, companion.pendingTargetGuid());
            if (pendingSp != null && (isFriendlyCast(pendingSp)
                    || ally != null && CompanionOrders.friend(owner, ally))) {
                updatePendingAllyCast(world, owner, body, ally, pendingSp, diff);
                return;
            }
        } else if (tryStartOrderedAllyCast(world, owner, body) || tryStartAllyHeal(world, owner, body)) {
            return;
        } else if (body.channelUntilMs == 0 && tryStartAllyBuff(world, owner, body)) {
            return;
        }

        long target = assistTarget(world, owner);
        boolean detour = false;
        Unit hidden = target == 0 ? null : HealerPlace.wounded(world, owner, body, target);
        boolean back = target != 0 && HealerPlace.staysBack(world, owner, target);
        // Who does not go for the enemy does not have to see it.
        if (target != 0 && hidden == null && (!back || companion.requestedSpellId() != 0)) {
            Creature sight = world.map(owner.mapId, owner.instanceId).creatures.get(target);
            LineOfSight los = world.surfaces() == null ? null : world.surfaces().lineOfSight();
            if (sight != null && sight.alive() && !sight.evading && !mayChase(los, body, sight)
                    && !sameFloorIgnoreLosCast(los, world, owner, body, sight)) {
                detour = CompanionApproach.walksTo(world, companion, body, sight, los);
                if (!detour) {
                    owner.pet.victim = 0;
                    if (body.motion.type() == MotionMaster.CHASE && body.motion.target() == sight) {
                        body.chaseUnreachable = true;
                        body.motion.moveIdle();
                    }
                    target = 0;
                }
            }
        }
        if (target == 0) {
            boolean flagged = body.inCombat || body.victim != 0
                    || (body.getInt(UpdateFields.UNIT_FIELD_FLAGS) & Unit.UNIT_FLAG_IN_COMBAT) != 0;
            if (flagged || companion.isCasting()) {
                // Always clear mid-cast when OOC — flags may already be gone (stopCompanionAttack).
                leaveCombat(world, owner, body, body.victim != 0 ? body.victim : companion.pendingTargetGuid());
            }
            if (CompanionChannel.onItself(body)) {
                return;
            }
            CompanionEatDrink.outOfCombat(world, owner, companion, body);
            if (CompanionEatDrink.resting(world, body)) {
                return;
            }
            if (owner.pet.commandState == PetHandlerBar.COMMAND_FOLLOW) {
                followOwner(world, owner, body, diff);
            }
            return;
        }
        Creature prey = world.map(owner.mapId, owner.instanceId).creatures.get(target);
        if (prey == null || !prey.alive() || prey.evading || prey.playsDead) {
            leaveCombat(world, owner, body, target);
            if (owner.pet.commandState == PetHandlerBar.COMMAND_FOLLOW) {
                followOwner(world, owner, body, diff);
            }
            return;
        }
        if (isFriendlyCompanionTarget(owner, body, prey)) {
            owner.pet.victim = 0;
            companion.clearRequestedSpell();
            leaveCombat(world, owner, body, prey.guid);
            if (owner.pet.commandState == PetHandlerBar.COMMAND_FOLLOW) {
                followOwner(world, owner, body, diff);
            }
            return;
        }
        boolean explicitOrder = owner.pet.victim != 0 && owner.pet.victim != owner.pet.assistVictim;
        if (target != 0 && !explicitOrder) {
            owner.pet.assistVictim = target;
        }
        owner.pet.victim = target;
        CompanionEatDrink.breakForCombat(world, owner, body);
        if (back) {
            HealerPlace.enter(world, owner, companion, body, prey);
        } else {
            if (companion.standsBack) {
                // Now it does attack, and the client has not been told yet.
                companion.standsBack = false;
                body.victim = 0;
            }
            enterCombatIfNeeded(world, owner, companion.snapshot(), body, prey);
        }
        markCombatTarget(body, prey);
        if (companion.isCasting()) {
            updatePendingCast(world, owner, body, prey, diff);
            return;
        }
        if (CompanionChannel.holds(world, body, prey)) {
            return;
        }
        if (hidden != null) {
            HealerPlace.walkTo(world, owner, companion, body, hidden, diff);
            return;
        }
        if (detour) {
            // Nothing can be shot, cast or swung through the obstacle: first around it.
            ensureChasing(body, prey, Math.max(0.5f, Combat.meleeRange(body, prey) * 0.85f));
            advanceChase(world, owner, body, diff);
            return;
        }
        // Armed hunter: Auto Shot from 5–35 yd. Raptor Strike must not close to melee first.
        Player snap = companion.snapshot();
        if (AutoShot.canShoot(world, snap)) {
            if (Combat.canReachWithMeleeAttack(body, prey)) {
                float meleeStop = Math.max(0.5f, Combat.meleeRange(body, prey) * 0.85f);
                ensureChasing(body, prey, meleeStop);
                advanceChase(world, owner, body, diff);
                if (!Combat.hasMeleeFacing(body, prey)) {
                    float o = Combat.angleTo(body.x, body.y, prey.x, prey.y);
                    body.relocate(body.x, body.y, body.z, o);
                    byte[] face = MotionMaster.monsterMoveFacingAngle(body, o, FACING_SPLINE_ID);
                    broadcastMove(world, owner, body, face);
                }
                AutoShot.setSheath(world, body, AutoShot.SHEATH_MELEE, ownerSink(world, owner, body));
                if (body.rangedAutoShot) {
                    // AutoShot.switchRange for players: melee close → ATTACKSTART + melee sheath.
                    body.rangedAutoShot = false;
                    AutoShot.setReadyStance(world, body, 0, ownerSink(world, owner, body));
                    sendToViewers(world, owner, body, Opcodes.SMSG_ATTACKSTART,
                            world.combat.encodeAttackStart(body.guid, prey.guid));
                }
                shootSpell(world, owner, body, prey, sp -> outsideMinimum(world, body, prey, sp));
                world.companionAssistMelee(owner, body, prey);
                world.pulseCompanionCombatAuras(owner);
                return;
            }
            float dist = (float) body.distance2d(prey);
            if (dist > AutoShot.MAX_RANGE) {
                ensureChasing(body, prey, AutoShot.HOLD_RANGE);
                advanceChase(world, owner, body, diff);
            } else if (body.motion.type() == MotionMaster.CHASE) {
                body.motion.moveIdle();
            }
            if (!body.rangedAutoShot) {
                // Leave melee (switchRange): ATTACKSTOP so the client drops the melee swing.
                body.rangedAutoShot = true;
                sendToViewers(world, owner, body, Opcodes.SMSG_ATTACKSTOP,
                        world.combat.encodeAttackStop(body.guid, prey.guid, false));
            }
            AutoShot.setReadyStance(world, body, AutoShot.readyStanceEmote(world, snap),
                    ownerSink(world, owner, body));
            boolean busy = shootSpell(world, owner, body, prey, sp -> sp.maxRange() > Combat.meleeRange(body, prey)
                    && dist <= sp.maxRange() && !world.spells.rules.nextSwing(sp.id())
                    && outsideMinimum(world, body, prey, sp));
            if (!busy && AutoShot.inBand(body, prey)) {
                AutoShot.fire(world, snap, body, prey, owner, ownerSink(world, owner, body));
            }
            return;
        }

        boolean dryHunter = hunterWithoutShot(world, companion.snapshot());
        AutoCastChoice autoCast = autoCastChoice(world, owner, prey);
        if (autoCast != null && !dryHunter) {
            float castRange = Math.max(5f, autoCast.spell().maxRange());
            if (body.distance2d(prey) > castRange) {
                ensureChasing(body, prey, castRange * 0.85f);
                advanceChase(world, owner, body, diff);
                return;
            }
            if (body.motion.type() == MotionMaster.CHASE) {
                body.motion.moveIdle();
            }
            if (tryAutoCast(world, owner, body, prey, autoCast)) {
                return;
            }
            // Next-swing queued on snapshot — fall through to assist melee for yellow CLEU.
        }

        if (back) {
            HealerPlace.keep(world, owner, companion, body, prey, diff);
            return;
        }

        // Imp-style: while a ranged damage spell is known/ready, do not close to melee.
        // A hunter with no bow or no ammo cannot shoot, so that hold would leave them idle.
        if (isRangedCaster(world, owner) && !dryHunter) {
            float hold = rangedHoldDistance(world, owner);
            if (body.distance2d(prey) > hold) {
                ensureChasing(body, prey, hold * 0.85f);
                advanceChase(world, owner, body, diff);
            } else if (body.motion.type() == MotionMaster.CHASE) {
                body.motion.moveIdle();
            }
            return;
        }

        // Hunter-pet style melee: stop inside the swing envelope (not on the meleeRange boundary).
        float meleeStop = Math.max(0.5f, Combat.meleeRange(body, prey) * 0.85f);
        ensureChasing(body, prey, meleeStop);
        advanceChase(world, owner, body, diff);
        if (!Combat.hasMeleeFacing(body, prey) && Combat.canReachWithMeleeAttack(body, prey)) {
            float o = Combat.angleTo(body.x, body.y, prey.x, prey.y);
            body.relocate(body.x, body.y, body.z, o);
            byte[] face = MotionMaster.monsterMoveFacingAngle(body, o, FACING_SPLINE_ID);
            broadcastMove(world, owner, body, face);
        }
        world.companionAssistMelee(owner, body, prey);
        world.pulseCompanionCombatAuras(owner);
    }

    static void ensureChasing(Creature body, Creature prey, float distance) {
        markCombatTarget(body, prey);
        if (body.motion.type() != MotionMaster.CHASE || body.motion.target() != prey
                || Math.abs(body.motion.chaseDistance() - distance) > 0.01f) {
            body.chaseUnreachable = false;
            body.motion.moveChase(prey, distance);
        }
    }

    /** First acquisition / retarget: ATTACKSTART once; later ticks only refresh flags. */
    private static void enterCombatIfNeeded(World world, Player owner, Player snap, Creature body,
                                            Creature prey) {
        boolean alreadyFighting = body.inCombat && body.victim == prey.guid
                && (body.getInt(UpdateFields.UNIT_FIELD_FLAGS) & Unit.UNIT_FLAG_IN_COMBAT) != 0;
        markCombatTarget(body, prey);
        if (alreadyFighting) {
            return;
        }
        // Hunter with Auto Shot out of melee: no SMSG_ATTACKSTART (as AutoShot.begin / EngageService
        // hunterShot). With an attack target the 8606 client picks its melee ready stance and melee
        // weapons for a non-local unit (Unit_C 0061b0c0); the ranged stance comes from the emote state.
        body.rangedAutoShot = AutoShot.canShoot(world, snap)
                && !Combat.canReachWithMeleeAttack(body, prey);
        if (!body.rangedAutoShot) {
            sendToViewers(world, owner, body, Opcodes.SMSG_ATTACKSTART,
                    world.combat.encodeAttackStart(body.guid, prey.guid));
        } else {
            AutoShot.setReadyStance(world, body, AutoShot.readyStanceEmote(world, snap),
                    ownerSink(world, owner, body));
        }
        var vis = UpdateBuilder.maybeCompress(UpdateBuilder.values(body,
                UpdateFields.UNIT_FIELD_TARGET, UpdateFields.UNIT_FIELD_TARGET + 1,
                UpdateFields.UNIT_FIELD_FLAGS));
        sendToViewers(world, owner, body, vis.opcode(), vis.payload());
    }

    /** Owner plus players near the body, each once. */
    static void sendToViewers(World world, Player owner, Creature body, int opcode, byte[] payload) {
        LinkedHashMap<Long, Player> viewers = new LinkedHashMap<>();
        if (owner.session != null) {
            viewers.put(owner.guid, owner);
        }
        GameMap map = world.map(owner.mapId, owner.instanceId);
        for (Player pl : map.nearbyPlayers(body, GameMap.VISIBILITY)) {
            viewers.putIfAbsent(pl.guid, pl);
        }
        for (Player pl : viewers.values()) {
            if (pl.session != null) {
                pl.session.send(opcode, payload);
            }
        }
    }

    /**
     * Owner sink for AutoShot: null when the body's broadcast already reaches the owner, so
     * the owner gets each START / GO / sheath once (a player hunter gets them once too).
     */
    private static java.util.function.BiConsumer<Integer, byte[]> ownerSink(World world, Player owner,
                                                                             Creature body) {
        if (owner.session == null) {
            return null;
        }
        GameMap bodyMap = world.mapOf(body);
        boolean reached = bodyMap == world.mapOf(owner)
                && bodyMap.nearbyPlayers(body, GameMap.VISIBILITY).contains(owner);
        return reached ? null : owner.session::send;
    }

    private static void markCombatTarget(Creature body, Creature prey) {
        holdCombatFlags(body, prey);
    }

    /** Sticky IN_COMBAT + target after a swing / chase tick (no ATTACKSTART). */
    public static void holdCombatFlags(Creature body, Creature prey) {
        if (body == null || prey == null) {
            return;
        }
        body.inCombat = true;
        body.victim = prey.guid;
        body.setGuid(UpdateFields.UNIT_FIELD_TARGET, prey.guid);
        body.setInt(UpdateFields.UNIT_FIELD_FLAGS,
                body.getInt(UpdateFields.UNIT_FIELD_FLAGS) | Unit.UNIT_FLAG_IN_COMBAT);
    }

    static void advanceChase(World world, Player owner, Creature body, int diff) {
        byte[] spline = world.advanceCompanionMotion(owner, body, diff);
        if (spline != null) {
            broadcastMove(world, owner, body, spline);
        }
    }

    static void clearCombatMotion(Creature body) {
        body.victim = 0;
        body.inCombat = false;
        body.setGuid(UpdateFields.UNIT_FIELD_TARGET, 0);
        body.setInt(UpdateFields.UNIT_FIELD_FLAGS,
                body.getInt(UpdateFields.UNIT_FIELD_FLAGS) & ~Unit.UNIT_FLAG_IN_COMBAT);
        if (body.motion.type() == MotionMaster.CHASE || body.motion.type() == MotionMaster.POINT) {
            body.motion.moveIdle();
        }
    }

    static boolean shouldFlee(Creature body) {
        int max = body.maxHealth();
        return max > 0 && body.health() * FLEE_HEALTH_DENOM <= max;
    }

    /**
     * Drop the current victim, clear IN_COMBAT on the wire, and run away from the prey.
     */
    static void fleeFromCombat(World world, Player owner, Creature body) {
        long preyGuid = owner.pet != null ? owner.pet.victim : body.victim;
        Creature prey = preyGuid != 0
                ? world.map(owner.mapId, owner.instanceId).creatures.get(preyGuid) : null;
        if (owner.pet != null) {
            owner.pet.assistVictim = 0;
            owner.pet.victim = 0;
        }
        owner.companion.clearRequestedSpell();
        interruptPendingCast(world, owner, body, prey);
        CompanionChannel.stop(world, body);
        clearCombatMotion(body);
        body.setInt(UpdateFields.UNIT_FIELD_FLAGS,
                body.getInt(UpdateFields.UNIT_FIELD_FLAGS) | Unit.UNIT_FLAG_FLEEING);
        float dx = 1f;
        float dy = 0f;
        if (prey != null) {
            dx = body.x - prey.x;
            dy = body.y - prey.y;
            float len = (float) Math.hypot(dx, dy);
            if (len < 0.05f) {
                dx = 1f;
                dy = 0f;
                len = 1f;
            }
            dx /= len;
            dy /= len;
        }
        float[] dest = fleeDestination(world, body, dx, dy);
        byte[] spline = body.motion.launchMove(body, dest[0], dest[1], dest[2], UpdateBuilder.RUN);
        float ox = body.x;
        float oy = body.y;
        body.relocate(dest[0], dest[1], dest[2], body.o);
        world.map(owner.mapId, owner.instanceId).reindex(body, ox, oy);
        broadcastMove(world, owner, body, spline);
        sendLeaveCombat(world, owner, body, preyGuid);
    }

    /**
     * Shorten the dash until it lands on a vmap floor and crosses no WMO or doodad (CMaNGOS
     * FleeingMovementGenerator stops at GetHitPosition). Stays put when even 1 yd is blocked.
     */
    private static float[] fleeDestination(World world, Creature body, float dx, float dy) {
        SurfaceQuery surfaces = world.surfaces();
        for (float yards = FLEE_YARDS; yards >= 1f; yards /= 2f) {
            float nx = body.x + dx * yards;
            float ny = body.y + dy * yards;
            SurfaceResult ground = surfaces.query(body.mapId, nx, ny, body.z, body.inhabitType);
            float nz = SurfaceQuery.resolveOrHint(ground, body.z);
            if (!ground.blocksGroundMove()
                    && surfaces.lineOfSight().clearMove(body.mapId, body.x, body.y, body.z, nx, ny, nz)) {
                return new float[]{nx, ny, nz};
            }
        }
        return new float[]{body.x, body.y, body.z};
    }

    /** No hostiles left — clear stuck companion IN_COMBAT / victim for nearby viewers. */
    public static void leaveIfStillFighting(World world, Player owner) {
        if (owner == null || owner.companions == null) {
            return;
        }
        for (Companion c : owner.companions) {
            if (c == null) {
                continue;
            }
            Creature body = c.worldBody();
            if (body == null || !body.alive()) {
                continue;
            }
            Pet pet = c.pet();
            boolean fighting = body.inCombat || body.victim != 0
                    || (pet != null && pet.victim != 0)
                    || (body.getInt(UpdateFields.UNIT_FIELD_FLAGS) & Unit.UNIT_FLAG_IN_COMBAT) != 0;
            if (!fighting) {
                continue;
            }
            long prey = body.victim != 0 ? body.victim : (pet != null ? pet.victim : 0);
            leaveCombat(world, owner, body, prey);
        }
    }

    /** Prey died or was dropped: stop melee anim on the 8606 client. */
    public static void leaveCombat(World world, Player owner, Creature body, long preyGuid) {
        Companion c = CompanionService.slotOfBody(owner, body) >= 0
                ? CompanionService.companionAt(owner, CompanionService.slotOfBody(owner, body))
                : owner.companion;
        Pet pet = c != null ? c.pet() : owner.pet;
        if (pet != null && (preyGuid == 0 || pet.victim == preyGuid || !alivePrey(world, owner, pet.victim))) {
            if (pet.assistVictim == pet.victim || pet.assistVictim == preyGuid) {
                pet.assistVictim = 0;
            }
            pet.victim = 0;
        }
        if (c != null) {
            c.fleeing = false;
            c.orderedFoe = 0;
            HealerPlace.halt(world, owner, body);
            c.standsBack = false;
            Creature prey = preyGuid != 0
                    ? world.map(owner.mapId, owner.instanceId).creatures.get(preyGuid) : null;
            as(owner, c, () -> interruptPendingCast(world, owner, body, prey));
        }
        if (body != null) {
            CompanionChannel.stop(world, body);
            body.setInt(UpdateFields.UNIT_FIELD_FLAGS,
                    body.getInt(UpdateFields.UNIT_FIELD_FLAGS) & ~Unit.UNIT_FLAG_FLEEING);
            clearCombatMotion(body);
            body.rangedAutoShot = false;
            AutoShot.setReadyStance(world, body, 0, ownerSink(world, owner, body));
        }
        sendLeaveCombat(world, owner, body, preyGuid);
    }

    /** {@code act} concerns this companion, also when another one is the current one of the owner. */
    static void as(Player owner, Companion companion, Runnable act) {
        Companion before = owner.companion;
        owner.companion = companion;
        try {
            act.run();
        } finally {
            owner.companion = before;
        }
    }

    private static boolean alivePrey(World world, Player owner, long guid) {
        if (guid == 0) {
            return false;
        }
        Creature c = world.map(owner.mapId, owner.instanceId).creatures.get(guid);
        return c != null && c.alive();
    }

    static void sendLeaveCombat(World world, Player owner, Creature body, long preyGuid) {
        if (owner == null || body == null) {
            return;
        }
        byte[] stop = preyGuid != 0 ? world.combat.encodeAttackStop(body.guid, preyGuid, false) : null;
        var vis = UpdateBuilder.maybeCompress(UpdateBuilder.values(body,
                UpdateFields.UNIT_FIELD_TARGET, UpdateFields.UNIT_FIELD_TARGET + 1,
                UpdateFields.UNIT_FIELD_FLAGS));
        LinkedHashMap<Long, Player> viewers = new LinkedHashMap<>();
        if (owner.session != null) {
            viewers.put(owner.guid, owner);
        }
        GameMap map = world.map(owner.mapId, owner.instanceId);
        for (Player pl : map.nearbyPlayers(body, GameMap.VISIBILITY)) {
            viewers.putIfAbsent(pl.guid, pl);
        }
        for (Player pl : viewers.values()) {
            if (pl.session == null) {
                continue;
            }
            if (stop != null) {
                pl.session.send(Opcodes.SMSG_ATTACKSTOP, stop);
            }
            pl.session.send(vis.opcode(), vis.payload());
        }
    }

    /**
     * Try one enabled bar spell (slots 3–6) when mana and range allow.
     * Non-instant spells send SPELL_START and finish on later ticks (real cast time).
     * @return true if a cast was started or is in progress (skip melee this tick)
     */
    static boolean tryAutoCast(World world, Player owner, Creature body, Creature prey, AutoCastChoice choice) {
        Companion companion = owner.companion;
        if (companion.castCooldownMs > 0 || owner.session == null || companion.isCasting()
                || castBlockedByWall(world, body, prey, choice.spellId())) {
            return false;
        }
        if (isFriendlyCompanionTarget(owner, body, prey)) {
            owner.pet.victim = 0;
            companion.clearRequestedSpell();
            return false;
        }
        Player snap = companion.snapshot();
        int spellId = choice.spellId();
        SpellEngine.SpellInfo sp = choice.spell();
        if (world.spells.rules.nextSwing(spellId)) {
            // Queue CURRENT_MELEE_SPELL on the offline snap; power spent on the assist swing.
            snap.queueNextMeleeSpell(spellId, 0, 0);
            if (choice.requested()) {
                companion.clearRequestedSpell();
            }
            return false;
        }
        int spent = takePowerSpent(snap, sp);
        world.spells.takeReagents(snap, spellId);
        mirrorSpentPowerToBody(world, owner, body, snap, sp);
        float o = Combat.angleTo(body.x, body.y, prey.x, prey.y);
        body.relocate(body.x, body.y, body.z, o);
        byte[] face = MotionMaster.monsterMoveFacingAngle(body, o, FACING_SPLINE_ID);
        broadcastMove(world, owner, body, face);

        SpellCastTargets targets = new SpellCastTargets();
        targets.mask = SpellCastTargets.UNIT;
        targets.unitGuid = prey.guid;
        int castMs = world.spells.rules.traits.castMs(body, sp);
        // CMaNGOS PetAI Cast → SpellStart with normal cast time (TRIGGERED_PET_CAST ≠ instant).
        byte[] start = SpellCastPackets.encodeStart(owner.pet.guid, spellId, 0, castMs, targets);
        sendToCombatViewers(world, owner, body, prey, Opcodes.SMSG_SPELL_START, start);
        if (choice.requested()) {
            companion.clearRequestedSpell();
        }
        if (castMs <= 0) {
            finishCast(world, owner, body, prey, spellId, sp);
            companion.castCooldownMs = AUTO_CAST_GCD_MS;
            return true;
        }
        companion.beginCast(spellId, prey.guid, castMs, spent);
        return true;
    }

    private static void updatePendingCast(World world, Player owner, Creature body, Creature prey, int diff) {
        Companion companion = owner.companion;
        if (prey == null || !prey.alive() || prey.guid != companion.pendingTargetGuid()
                || isFriendlyCompanionTarget(owner, body, prey)) {
            interruptPendingCast(world, owner, body, prey);
            return;
        }
        companion.advanceCast(diff);
        if (companion.pendingRemainMs() > 0) {
            return;
        }
        int spellId = companion.pendingSpellId();
        SpellEngine.SpellInfo sp = world.spells.info(spellId);
        companion.clearPendingCast();
        if (sp == null) {
            return;
        }
        finishCast(world, owner, body, prey, spellId, sp);
        companion.castCooldownMs = AUTO_CAST_GCD_MS;
    }

    /** The spell, then the ones it triggers, such as the stun of Intercept. */
    static void finishCast(World world, Player owner, Creature body, Creature prey,
            int spellId, SpellEngine.SpellInfo sp) {
        finishCast(world, owner, body, prey, spellId, sp, null);
    }

    /** {@code spot}: where an area spell falls, or null for at {@code prey}. */
    static void finishCast(World world, Player owner, Creature body, Creature prey,
            int spellId, SpellEngine.SpellInfo sp, SpellCastTargets spot) {
        if (world.spells.rules.area.covers(spellId) || world.spells.rules.ground.covers(spellId)) {
            finishArea(world, owner, body, prey, sp, spot == null ? SpellCastTargets.unit(prey.guid) : spot);
            return;
        }
        for (TriggeredSpells.Later next : world.spells.rules.triggered.collect(
                () -> finishOne(world, owner, body, prey, spellId, sp))) {
            if (next.target() == prey && next.from() != prey && prey.alive() && owner.companion != null) {
                finishCast(world, owner, body, prey, next.spell().id(), next.spell());
            }
        }
    }

    /** An area spell lands on everyone in reach, a friend or an enemy, with threat and a kill for each. */
    private static void finishArea(World world, Player owner, Creature body, Unit target, SpellEngine.SpellInfo sp,
            SpellCastTargets at) {
        Player snap = owner.companion.snapshot();
        snap.cooldowns.add(world.spells.categories.forSpell(sp.id(), sp.recoveryMs()), world.nowMs());
        CreatureCasts.area(world, world.mapOf(body), body, target, sp, at);
        world.spells.rules.finished(world.spells, snap, sp, false);
        if (target instanceof Creature prey && !prey.playerControlledPet) {
            CompanionChannel.start(world, body, prey, sp);
            if (!prey.alive()) {
                leaveCombat(world, owner, body, prey.guid);
            }
        }
    }

    private static void finishOne(World world, Player owner, Creature body, Creature prey,
            int spellId, SpellEngine.SpellInfo sp) {
        if (CompanionScripts.finish(world, owner, body, prey, sp,
                (op, payload) -> sendToCombatViewers(world, owner, body, prey, op, payload))) {
            return;
        }
        SpellCastTargets targets = new SpellCastTargets();
        targets.mask = SpellCastTargets.UNIT;
        targets.unitGuid = prey.guid;
        byte[] go = SpellCastPackets.encodeGo(owner.pet.guid, prey.guid, spellId, world.nowMs(), targets);
        int dmg = 0;
        byte[] damageLog = null;
        byte[] hpPayload = null;
        int hpOpcode = 0;
        long now = world.nowMs();
        Player snap = owner.companion.snapshot();
        // Spell::cast -> AddCooldown (RecoveryTime + category), as SpellCastFinish does for players.
        snap.cooldowns.add(world.spells.categories.forSpell(spellId, sp.recoveryMs()), now);
        MeleeAbility.Hit stopped = MeleeAbility.stopped(world.spells, body, prey, sp);
        if (stopped != null) {
            MeleeAbility.react(snap, prey, stopped, now);
            sendToCombatViewers(world, owner, body, prey, Opcodes.SMSG_SPELL_GO, MeleeAbility.encodeGo(
                    owner.pet.guid, prey.guid, spellId, now, targets, stopped));
            MeleeAbility.publish(owner.pet.guid, prey, sp, stopped,
                    (op, payload) -> sendToCombatViewers(world, owner, body, prey, op, payload));
            world.pullOrRetarget(body, prey, owner);
            CompanionBlows.cast(world, world.mapOf(body), body, prey, sp, 0, false, true);
            return;
        }
        boolean crit = false;
        if (sp.effect() == SpellEngine.EFFECT_POWER_DRAIN) {
            world.spells.rules.drains.power(world.spells, snap, prey, sp);
        } else if (body != null && MeleeAbility.covers(world.spells, sp)) {
            finishStrike(world, owner, body, prey, sp, targets);
            return;
        } else {
            world.spells.rules.traits.takeCrit();
            world.spells.rules.resists.last(0);
            SpellEngine.SpellInfo named = Judgement.named(world.spells, snap, sp);
            dmg = ShadowWordDeath.paid(world.spells, body, prey, spellId, now,
                    () -> applyCompanionSpell(world, owner, body, prey, spellId, sp, now));
            crit = world.spells.rules.traits.takeCrit();
            world.spells.rules.finished(world.spells, snap, sp, false);
            float threat = world.combat.threat.of(body, dmg, spellId, sp.school())
                    + world.combat.threat.bonus(body, spellId, sp.school());
            if (threat > 0f) {
                prey.threatManager.add(body, threat, owner);
                prey.threat += threat;
            }
            if (dmg > 0 || threat > 0f) {
                world.pullOrRetarget(body, prey, owner);
            }
            if (dmg > 0) {
                damageLog = MeleeAbility.encodeDamageLog(prey.guid, owner.pet.guid,
                        named, dmg,
                        world.spells.rules.resists.last(), crit);
                var hp = UpdateBuilder.maybeCompress(UpdateBuilder.values(prey, UpdateFields.UNIT_FIELD_HEALTH));
                hpOpcode = hp.opcode();
                hpPayload = hp.payload();
            }
        }
        sendToCombatViewers(world, owner, body, prey, Opcodes.SMSG_SPELL_GO, go);
        publishCompanionAuras(world, owner, body, prey, spellId, sp);
        aftermath(world, owner, body, prey, sp);
        if (damageLog != null) {
            sendToCombatViewers(world, owner, body, prey, Opcodes.SMSG_SPELLNONMELEEDAMAGELOG, damageLog);
            if (prey.alive() && hpPayload != null) {
                sendToCombatViewers(world, owner, body, prey, hpOpcode, hpPayload);
            }
        }
        CompanionChannel.start(world, body, prey, sp);
        if (dmg > 0 && !prey.alive()) {
            leaveCombat(world, owner, body, prey.guid);
            world.onCreatureKilled(owner, prey);
        } else if (body != null) {
            CompanionBlows.cast(world, world.mapOf(body), body, prey, sp, dmg, crit, false);
        }
    }

    private static void aftermath(World world, Player owner, Creature body, Creature prey, SpellEngine.SpellInfo sp) {
        Aftermath.landed(world.spells, body, world.mapOf(body), prey, sp, world.nowMs(),
                (op, payload) -> sendToCombatViewers(world, owner, body, prey, op, payload));
    }

    /** A weapon ability of the body: SPELL_GO with a possible miss, then the hit, threat and the kill. */
    private static void finishStrike(World world, Player owner, Creature body, Creature prey,
            SpellEngine.SpellInfo sp, SpellCastTargets targets) {
        MeleeAbility.Hit hit = MeleeAbility.strike(world.spells, body, prey, sp, world.nowMs());
        Player snap = owner.companion.snapshot();
        MeleeAbility.react(snap, prey, hit, world.nowMs());
        world.spells.rules.finished(world.spells, snap, sp, !hit.landed());
        sendToCombatViewers(world, owner, body, prey, Opcodes.SMSG_SPELL_GO,
                MeleeAbility.encodeGo(owner.pet.guid, prey.guid, sp.id(), world.nowMs(), targets, hit));
        if (hit.landed()) {
            publishCompanionAuras(world, owner, body, prey, sp.id(), sp);
            aftermath(world, owner, body, prey, sp);
            float threat = world.combat.threat.ability(body, hit, sp);
            prey.threatManager.add(body, threat, owner);
            prey.threat += threat;
        }
        MeleeAbility.publish(owner.pet.guid, prey, sp, hit,
                (op, payload) -> sendToCombatViewers(world, owner, body, prey, op, payload));
        world.pullOrRetarget(body, prey, owner);
        if (!prey.alive()) {
            leaveCombat(world, owner, body, prey.guid);
            world.onCreatureKilled(owner, prey);
        } else {
            CompanionBlows.answers(world, world.mapOf(body), body, prey,
                    Procs.strike(world.spells, body, prey, sp, hit, false));
        }
    }

    /**
     * Spell::SendInterrupted for companion mid-cast cancel — clears client casting anim.
     * CMaNGOS: SMSG_SPELL_FAILURE + SMSG_SPELL_FAILED_OTHER to the set (no SMSG_CAST_RESULT for pets).
     * Caster GUID is the world body (or companion pet), not {@code owner.pet}, so kill /
     * leaveIfStillFighting outside tickOne still clears the correct unit’s cast pose.
     */
    private static void interruptPendingCast(World world, Player owner, Creature body, Creature prey) {
        Companion companion = owner != null ? owner.companion : null;
        if (companion == null) {
            return;
        }
        int spellId = companion.pendingSpellId();
        long casterGuid = body != null ? body.guid
                : (companion.pet() != null ? companion.pet().guid : 0L);
        if (spellId != 0 && world != null && casterGuid != 0) {
            WowBuffer failure = new WowBuffer(16);
            failure.putPackedGuid(casterGuid);
            failure.putU32(spellId);
            failure.putU8(SpellEngine.SPELL_FAILED_INTERRUPTED);
            WowBuffer other = new WowBuffer(16);
            other.putPackedGuid(casterGuid);
            other.putU32(spellId);
            byte[] failBytes = failure.array();
            byte[] otherBytes = other.array();
            for (Player pl : combatViewers(world, owner, body, prey).values()) {
                if (pl.session == null) {
                    continue;
                }
                pl.session.send(Opcodes.SMSG_SPELL_FAILURE, failBytes);
                pl.session.send(Opcodes.SMSG_SPELL_FAILED_OTHER, otherBytes);
            }
        }
        cancelPendingCast(world, companion);
    }

    private static void cancelPendingCast(World world, Companion companion) {
        if (companion == null) {
            return;
        }
        if (companion.pendingSpellId() == 0) {
            companion.clearPendingCast();
            return;
        }
        Player snap = companion.snapshot();
        int refund = companion.pendingManaCost();
        int spellId = companion.pendingSpellId();
        if (refund > 0 && snap != null) {
            SpellEngine.SpellInfo sp = world != null ? world.spells.info(spellId) : null;
            int pt = sp != null ? sp.powerType() : 0;
            if (pt == Player.POWER_RAGE) {
                snap.setRage(snap.rage() + refund);
            } else if (pt == Player.POWER_ENERGY) {
                int cur = snap.getInt(UpdateFields.UNIT_FIELD_POWER4);
                int max = snap.getInt(UpdateFields.UNIT_FIELD_MAXPOWER4);
                snap.setInt(UpdateFields.UNIT_FIELD_POWER4,
                        Math.min(max > 0 ? max : cur + refund, cur + refund));
            } else {
                int cur = snap.getInt(UpdateFields.UNIT_FIELD_POWER1);
                int max = snap.getInt(UpdateFields.UNIT_FIELD_MAXPOWER1);
                snap.setInt(UpdateFields.UNIT_FIELD_POWER1,
                        Math.min(max > 0 ? max : cur + refund, cur + refund));
            }
        }
        companion.clearPendingCast();
    }

    /** Hunter whose ranged slot cannot fire: no bow, gun, or crossbow, or no matching ammo. */
    private static boolean hunterWithoutShot(World world, Player snap) {
        return snap != null && snap.clazz == Player.CLASS_HUNTER && !AutoShot.canShoot(world, snap);
    }

    /** Bagged arrows or bullets become the ammo slot when the hunter has not selected any. */
    private static void equipHunterAmmo(World world, Companion companion) {
        Player snap = companion == null ? null : companion.snapshot();
        if (snap != null && snap.clazz == Player.CLASS_HUNTER) {
            AutoShot.equipCarriedAmmo(world, snap);
        }
    }

    /** True when an enabled combat-damage bar spell has Imp-like ranged maxRange. */
    static boolean isRangedCaster(World world, Player owner) {
        return firstRangedAutoSpell(world, owner) != null;
    }

    private static float rangedHoldDistance(World world, Player owner) {
        SpellEngine.SpellInfo sp = firstRangedAutoSpell(world, owner);
        return sp == null ? 25f : Math.max(5f, sp.maxRange());
    }

    private static SpellEngine.SpellInfo firstRangedAutoSpell(World world, Player owner) {
        if (owner == null || owner.pet == null || world == null) {
            return null;
        }
        Player snap = owner.companion != null ? owner.companion.snapshot() : null;
        for (int i = PetHandlerBar.SPELL_SLOT_START; i < PetHandlerBar.SPELL_SLOT_END; i++) {
            int packed = owner.pet.actionBar[i];
            int act = (packed >>> 24) & 0xFF;
            int spellId = packed & 0xFFFFFF;
            if (spellId == 0 || act != PetHandler.ACT_ENABLED || !owner.pet.spells.contains(spellId)) {
                continue;
            }
            // Auto Shot is fired from AutoShot.fire, not an Imp-style hold with no swing.
            if (AutoShot.isAutoShot(spellId)) {
                continue;
            }
            SpellEngine.SpellInfo sp = world.spells.info(spellId);
            if (sp == null || !damageAtRange(world, sp) || sp.maxRange() < RANGED_SPELL_RANGE) {
                continue;
            }
            if (snap != null && (!SpellPowerCost.hasPower(snap, sp) || world.spells.rules.shieldStops(snap, sp)
                    || !CompanionForms.fits(world, snap, owner.companion.worldBody(), spellId))) {
                continue;
            }
            return sp;
        }
        return null;
    }

    /** Frostbolt slows first and hits second. An instant one, such as Frost Shock, does not keep its caster away. */
    private static boolean damageAtRange(World world, SpellEngine.SpellInfo sp) {
        List<SpellEngine.SpellInfo> extras = world.spells.extraEffectsOf(sp.id());
        return isCombatDamageEffect(sp.effect()) || CompanionChannel.hurts(world, sp) || sp.castTimeMs() > 0 && extras != null
                && extras.stream().anyMatch(e -> isCombatDamageEffect(e.effect()));
    }

    private static LinkedHashMap<Long, Player> combatViewers(World world, Player owner, Creature body, Creature prey) {
        LinkedHashMap<Long, Player> viewers = new LinkedHashMap<>();
        if (owner != null) {
            viewers.put(owner.guid, owner);
        }
        if (world == null || owner == null) {
            return viewers;
        }
        GameMap map = world.map(owner.mapId, owner.instanceId);
        if (body != null) {
            for (Player pl : map.nearbyPlayers(body, GameMap.VISIBILITY)) {
                viewers.putIfAbsent(pl.guid, pl);
            }
        }
        if (prey != null) {
            for (Player pl : map.nearbyPlayers(prey, GameMap.VISIBILITY)) {
                viewers.putIfAbsent(pl.guid, pl);
            }
        }
        return viewers;
    }

    /** CLEU / spell fan-out: nearby + companion owner (CMaNGOS SendMessageToSet). */
    private static void sendToCombatViewers(World world, Player owner, Creature body, Creature prey,
            int opcode, byte[] payload) {
        if (world == null || owner == null || payload == null) {
            return;
        }
        GameMap map = world.map(owner.mapId, owner.instanceId);
        Unit source = body != null ? body : owner;
        Broadcaster.messageToSet(map, source, prey, GameMap.VISIBILITY, opcode, payload, world::playerByGuid);
    }

    private static AutoCastChoice autoCastChoice(World world, Player owner, Creature prey) {
        return autoCastChoice(world, owner, prey, sp -> outsideMinimum(world, owner.companion.worldBody(), prey, sp));
    }

    private static AutoCastChoice autoCastChoice(World world, Player owner, Creature prey,
            Predicate<SpellEngine.SpellInfo> reach) {
        Predicate<SpellEngine.SpellInfo> usable = reach.and(sp -> sp.id() == owner.companion.requestedSpellId()
                || byItself(world, owner, prey, sp));
        if (isFriendlyCompanionTarget(owner, owner.companion.worldBody(), prey)) {
            owner.pet.victim = 0;
            owner.companion.clearRequestedSpell();
            return null;
        }
        Companion companion = owner.companion;
        var action = org.tbc.world.companion.role.CompanionActionSelector.decideDamage(
                world, owner, companion.worldBody(), prey, usable);
        boolean requested = action.isPresent() && companion.requestedSpellId() == action.get().spellId()
                && companion.requestedSpellTarget() == prey.guid;
        if (!requested && companion.requestedSpellId() != 0 && !CompanionOrders.friend(owner,
                resolveCastUnit(world, owner, companion.worldBody(), companion.requestedSpellTarget()))) {
            // Another enemy, or not ready after all: an old order does not come back later.
            companion.clearRequestedSpell();
        }
        return action.map(a -> new AutoCastChoice(a.spellId(), a.spell(), requested)).orElse(null);
    }

    /** An armed hunter shoots its spells between the automatic shots; true while one is under way. */
    private static boolean shootSpell(World world, Player owner, Creature body, Creature prey,
            Predicate<SpellEngine.SpellInfo> usable) {
        AutoCastChoice choice = autoCastChoice(world, owner, prey, usable);
        return choice != null && tryAutoCast(world, owner, body, prey, choice) && owner.companion.isCasting();
    }

    /**
     * What a companion does not use unless told to: a kick on an enemy that casts nothing, a blast around itself from
     * afar, an area spell that wakes others, a spell whose reagent it lacks (Shadowburn), or one that waits for a
     * moment (Overpower).
     */
    private static boolean byItself(World world, Player owner, Creature prey, SpellEngine.SpellInfo sp) {
        if (sp.powerType() != 0 && sp.effect() == SpellEngine.EFFECT_INTERRUPT_CAST && prey.castingSpell() == 0) {
            return false;
        }
        if (sp.maxRange() <= 0f && owner.companion.worldBody().distance2d(prey) > AROUND_ITSELF) {
            return false;
        }
        Player snap = owner.companion.snapshot();
        return CompanionAreas.wise(world, owner, prey, sp)
                && ShadowWordDeath.safe(owner.companion.worldBody(), sp)
                && world.spells.missingReagent(snap, sp.id()) == 0
                && world.spells.rules.stateError(world.spells, owner.companion.worldBody(), snap, prey, sp) == 0
                && (snap.clazz == Player.CLASS_WARRIOR || snap.comboPoints() >= ENOUGH_POINTS
                        || !world.spells.rules.finishes(world.spells, sp.id()));
    }

    /** SpellRange.dbc: a shot needs room, and so does Charge. */
    private static boolean outsideMinimum(World world, Creature body, Creature prey, SpellEngine.SpellInfo sp) {
        var row = world.spells.rules.npc.of(sp.id());
        boolean ranged = (row.rangeFlags() & NpcSpellRules.RANGE_RANGED) != 0;
        return body.distance2d(prey) >= row.minRange() + (ranged ? Combat.meleeRange(body, prey) : 0f);
    }

    /**
     * A same-floor wall still allows a cast that ignores line of sight. Another storey does not.
     */
    private static boolean sameFloorIgnoreLosCast(LineOfSight los, World world, Player owner,
            Creature body, Creature prey) {
        if (!los.sameFloor(body, prey)) {
            return false;
        }
        AutoCastChoice choice = autoCastChoice(world, owner, prey);
        return choice != null && SpellLosRules.ignoresLos(choice.spellId());
    }

    /** A floor or a same-storey wall is not a chase target. No vmap tree stays open. */
    static boolean mayChase(LineOfSight los, Creature body, Creature prey) {
        if (body == null || prey == null) {
            return false;
        }
        if (los == null) {
            return true;
        }
        return los.canEngage(body, prey);
    }

    private static boolean isFriendlyCompanionTarget(Player owner, Creature body, Creature prey) {
        if (owner == null || prey == null) {
            return true;
        }
        if (body != null && prey.guid == body.guid) {
            return true;
        }
        if (owner.pet != null && prey.guid == owner.pet.guid
                || owner.controlledPet() != null && prey.guid == owner.controlledPet().guid) {
            return true;
        }
        return prey.guid == owner.guid;
    }

    /** Primary effect plus spell_template effects 2 and 3. Damage is the sum of hit effects. */
    private static int applyCompanionSpell(World world, Player owner, Creature body, Creature prey, int spellId,
            SpellEngine.SpellInfo sp, long now) {
        if (Judgement.isJudgement(spellId) && owner.companion != null) {
            int judged = Judgement.apply(world.spells, owner.companion.snapshot(), prey, now);
            Judgement.spend(world.spells, body, (op, payload) -> sendToCombatViewers(world, owner, body, prey, op, payload));
            return Math.max(0, judged);
        }
        int dmg = 0;
        int got = world.spells.apply(body, prey, sp, now);
        if (isCombatDamageEffect(sp.effect()) && got > 0) {
            dmg += got;
        }
        List<SpellEngine.SpellInfo> extras = world.spells.extraEffectsOf(spellId);
        if (extras == null) {
            return dmg;
        }
        for (int i = 0; i < extras.size(); i++) {
            SpellEngine.SpellInfo extra = extras.get(i);
            Unit unit = world.spells.rules.auraTargets.unitFor(spellId, i + 1, body, prey, prey);
            int extraDmg = world.spells.apply(body, unit, extra, now);
            if (isCombatDamageEffect(extra.effect()) && extraDmg > 0) {
                dmg += extraDmg;
            }
        }
        return dmg;
    }

    /** Aura icon for the hit's debuff. The client only shows a slot that was sent. */
    private static void publishCompanionAuras(World world, Player owner, Creature body, Creature prey,
            int spellId, SpellEngine.SpellInfo sp) {
        java.util.function.BiConsumer<Integer, byte[]> send = (op, payload) ->
                sendToCombatViewers(world, owner, body, prey, op, payload);
        if (isAuraEffect(sp.effect())) {
            sendAuraIcon(world, body, prey, sp, send);
        }
        List<SpellEngine.SpellInfo> extras = world.spells.extraEffectsOf(spellId);
        if (extras == null) {
            return;
        }
        for (SpellEngine.SpellInfo extra : extras) {
            if (isAuraEffect(extra.effect())) {
                sendAuraIcon(world, body, prey, extra, send);
            }
        }
    }

    private static void sendAuraIcon(World world, Creature body, Creature prey, SpellEngine.SpellInfo sp,
            java.util.function.BiConsumer<Integer, byte[]> send) {
        int dur = sp.durationMs();
        if (dur <= 0) {
            SpellEngine.SpellInfo primary = world.spells.info(sp.id());
            if (primary != null && primary.durationMs() > 0) {
                dur = primary.durationMs();
            }
        }
        AuraSlots.sendApply(prey, body, sp.id(), dur, dur, send);
    }

    private static boolean isAuraEffect(int effect) {
        return effect == SpellEngine.EFFECT_APPLY_AURA;
    }

    private static boolean isCombatDamageEffect(int effect) {
        return effect == SpellEngine.EFFECT_SCHOOL_DAMAGE
                || effect == SpellEngine.EFFECT_WEAPON_DAMAGE
                || effect == SpellEngine.EFFECT_WEAPON_DAMAGE_NOSCHOOL
                || effect == SpellEngine.EFFECT_NORMALIZED_WEAPON_DMG;
    }

    private static boolean isHealEffect(int effect) {
        return effect == SpellEngine.EFFECT_HEAL;
    }

    /** Heal, HoT or beneficial buff. Hostile casts stay on the prey path. */
    private static boolean isFriendlyCast(SpellEngine.SpellInfo sp) {
        return sp != null && (isHealEffect(sp.effect()) || appliesFriendlyAura(sp));
    }

    /** Buff or HoT: the ally gets a visible aura slot after the cast. */
    private static boolean appliesFriendlyAura(SpellEngine.SpellInfo sp) {
        return org.tbc.world.companion.role.CompanionAbilityTags.isBuff(sp)
                || org.tbc.world.companion.role.CompanionAbilityTags.has(sp,
                        org.tbc.world.companion.role.AbilityTag.HOT);
    }

    /**
     * Cast one missing buff on self, the owner, another companion, or a same-subgroup player.
     * Heals already had their chance this tick.
     */
    private static boolean tryStartAllyBuff(World world, Player owner, Creature body) {
        Companion companion = owner.companion;
        if (companion.castCooldownMs > 0 || owner.session == null || companion.isCasting()) {
            return false;
        }
        var tool = org.tbc.world.companion.role.CompanionActionSelector.decideTool(world, owner, body);
        if (tool.isPresent()) {
            startAllyCast(world, owner, body, body, new AutoCastChoice(tool.get().id(), tool.get(), false));
            return true;
        }
        var choice = org.tbc.world.companion.role.CompanionActionSelector.decideBuff(world, owner, body);
        if (choice.isEmpty()) {
            return false;
        }
        var picked = choice.get();
        if (castBlockedByWall(world, body, picked.target(), picked.spell().id())) {
            return false;
        }
        startAllyCast(world, owner, body, picked.target(),
                new AutoCastChoice(picked.spell().id(), picked.spell(), false));
        return true;
    }

    /** The player ordered a spell for a friend. An order waits for the global cooldown, not for range or mana. */
    private static boolean tryStartOrderedAllyCast(World world, Player owner, Creature body) {
        Companion companion = owner.companion;
        int spellId = companion.requestedSpellId();
        if (spellId == 0 || companion.castCooldownMs > 0 || owner.session == null) {
            return false;
        }
        Unit ally = resolveCastUnit(world, owner, body, companion.requestedSpellTarget());
        if (ally == null || !CompanionOrders.friend(owner, ally)) {
            return false;
        }
        companion.clearRequestedSpell();
        if (CompanionOrders.refused(world, owner, spellId, ally)
                || castBlockedByWall(world, body, ally, spellId)) {
            return false;
        }
        startAllyCast(world, owner, body, ally, new AutoCastChoice(spellId, world.spells.info(spellId), true));
        return true;
    }

    /**
     * CMaNGOS PetAI positive autocast: heal injured self / owner / group when an EFFECT_HEAL
     * spell is enabled on the bar.
     */
    private static boolean tryStartAllyHeal(World world, Player owner, Creature body) {
        Companion companion = owner.companion;
        if (companion.castCooldownMs > 0 || owner.session == null || companion.isCasting()) {
            return false;
        }
        var action = org.tbc.world.companion.role.CompanionActionSelector.decideHeal(world, owner, body);
        if (action.isEmpty()) {
            return false;
        }
        var a = action.get();
        Unit ally = resolveCastUnit(world, owner, body, a.targetGuid());
        if (ally == null || !ally.alive() || castBlockedByWall(world, body, ally, a.spellId())) {
            return false;
        }
        startAllyCast(world, owner, body, ally, new AutoCastChoice(a.spellId(), a.spell(), false));
        return true;
    }

    /**
     * CMaNGOS Spell::CheckCast SPELL_FAILED_LINE_OF_SIGHT for a pet cast: the companion must see
     * its target through the vmaps unless the spell has AttributesEx2 IGNORE_LOS. Self is always seen.
     */
    private static boolean castBlockedByWall(World world, Creature body, Unit target, int spellId) {
        return target != body && !SpellLosRules.ignoresLos(spellId)
                && !world.surfaces().lineOfSight().clear(body, target);
    }

    /** Nearby hostiles pressuring companion/owner (for heal triage). */
    static int countHealHostiles(World world, Player owner, Creature body) {
        if (world == null || body == null) {
            return 0;
        }
        GameMap map = world.map(body.mapId, owner != null ? owner.instanceId : 0);
        return CompanionHealPolicy.countNearbyHostiles(body, owner,
                map.nearbyCreatures(body, CompanionHealPolicy.HOSTILE_SCAN_YARDS));
    }

    private static void startAllyCast(World world, Player owner, Creature body, Unit ally,
            AutoCastChoice choice) {
        CompanionChannel.stop(world, body);
        HealerPlace.halt(world, owner, body);
        Companion companion = owner.companion;
        Player snap = companion.snapshot();
        int spellId = choice.spellId();
        SpellEngine.SpellInfo sp = choice.spell();
        int spent = takePowerSpent(snap, sp);
        mirrorSpentPowerToBody(world, owner, body, snap, sp);
        if (ally != body) {
            float o = Combat.angleTo(body.x, body.y, ally.x, ally.y);
            body.relocate(body.x, body.y, body.z, o);
            broadcastMove(world, owner, body, MotionMaster.monsterMoveFacingAngle(body, o, FACING_SPLINE_ID));
        }

        SpellCastTargets targets = new SpellCastTargets();
        targets.mask = SpellCastTargets.UNIT;
        targets.unitGuid = ally.guid;
        int castMs = world.spells.rules.traits.castMs(body, sp);
        byte[] start = SpellCastPackets.encodeStart(owner.pet.guid, spellId, 0, castMs, targets);
        sendToAllyViewers(world, owner, body, ally, Opcodes.SMSG_SPELL_START, start);
        if (castMs <= 0) {
            finishHealCast(world, owner, body, ally, spellId, sp);
            companion.castCooldownMs = AUTO_CAST_GCD_MS;
            return;
        }
        companion.beginCast(spellId, ally.guid, castMs, spent);
    }

    private static void updatePendingAllyCast(World world, Player owner, Creature body, Unit ally,
            SpellEngine.SpellInfo pendingSp, int diff) {
        Companion companion = owner.companion;
        if (ally == null || !ally.alive() || ally.guid != companion.pendingTargetGuid()) {
            interruptPendingCast(world, owner, body, ally instanceof Creature c ? c : null);
            return;
        }
        float range = Math.max(5f, pendingSp.maxRange());
        float dx = ally.x - body.x;
        float dy = ally.y - body.y;
        if (dx * dx + dy * dy > range * range * 1.1f) {
            interruptPendingCast(world, owner, body, ally instanceof Creature c ? c : null);
            return;
        }
        companion.advanceCast(diff);
        if (companion.pendingRemainMs() > 0) {
            return;
        }
        int spellId = companion.pendingSpellId();
        SpellEngine.SpellInfo sp = world.spells.info(spellId);
        companion.clearPendingCast();
        if (sp == null) {
            return;
        }
        finishHealCast(world, owner, body, ally, spellId, sp);
        companion.castCooldownMs = AUTO_CAST_GCD_MS;
    }

    private static void finishHealCast(World world, Player owner, Creature body, Unit ally,
            int spellId, SpellEngine.SpellInfo sp) {
        var viewers = allyViewers(world, owner, body, ally);
        java.util.function.BiConsumer<Integer, byte[]> send = (op, payload) -> {
            for (Player pl : viewers.values()) {
                if (pl.session != null) {
                    pl.session.send(op, payload);
                }
            }
        };
        if (CompanionScripts.finish(world, owner, body, ally, sp, send)) {
            return;
        }
        if (world.spells.rules.area.covers(spellId)) {
            finishArea(world, owner, body, ally, sp, SpellCastTargets.unit(ally.guid));
            return;
        }
        SpellCastTargets targets = new SpellCastTargets();
        targets.mask = SpellCastTargets.UNIT;
        targets.unitGuid = ally.guid;
        byte[] go = SpellCastPackets.encodeGo(owner.pet.guid, ally.guid, spellId, world.nowMs(), targets);
        owner.companion.snapshot().cooldowns.add(world.spells.categories.forSpell(spellId, sp.recoveryMs()),
                world.nowMs());
        var healsBefore = ally.heals.mark();
        CompanionTools.apply(world, owner.companion.snapshot(), body, ally, sp);
        List<SpellEngine.SpellInfo> extras = Objects.requireNonNullElse(world.spells.extraEffectsOf(spellId), List.of());
        for (int i = 0; i < extras.size(); i++) {
            world.spells.apply(body, world.spells.rules.auraTargets.unitFor(spellId, i + 1, body, ally, null),
                    extras.get(i), world.nowMs());
        }
        int healed = ally.heals.since(healsBefore);
        byte[] healLog = healed > 0
                ? SpellCastPackets.encodeHealLog(ally.guid, owner.pet.guid, spellId, healed,
                        ally.heals.critSince(healsBefore)) : null;
        var hp = UpdateBuilder.maybeCompress(UpdateBuilder.values(ally, UpdateFields.UNIT_FIELD_HEALTH));
        send.accept(Opcodes.SMSG_SPELL_GO, go);
        if (healLog != null) {
            send.accept(Opcodes.SMSG_SPELLHEALLOG, healLog);
        }
        send.accept(hp.opcode(), hp.payload());
        // The first effect of Regrowth heals, the second one is the aura.
        if (appliesFriendlyAura(sp) || ally.hasAura(spellId)
                && (isAuraEffect(sp.effect()) || extras.stream().anyMatch(e -> isAuraEffect(e.effect())))) {
            int dur = sp.durationMs() > 0 ? sp.durationMs() : 0;
            AuraSlots.sendApply(ally, body, spellId, dur, dur, send);
            AuraStatPackets.send(ally, sp, send);
            extras.forEach(extra -> AuraStatPackets.send(ally, extra, send));
        }
        CompanionBlows.healed(world, world.mapOf(body), body, ally, sp, healed, ally.heals.gainedSince(healsBefore),
                ally.heals.critSince(healsBefore));
    }

    static Unit resolveCastUnit(World world, Player owner, Creature body, long guid) {
        if (guid == 0) {
            return null;
        }
        if (body != null && body.guid == guid) {
            return body;
        }
        if (owner != null && owner.guid == guid) {
            return owner;
        }
        Player pl = world.playerByGuid(guid);
        if (pl != null) {
            return pl;
        }
        return world.map(owner.mapId, owner.instanceId).creatures.get(guid);
    }

    private static LinkedHashMap<Long, Player> allyViewers(World world, Player owner, Creature body, Unit ally) {
        LinkedHashMap<Long, Player> viewers = combatViewers(world, owner, body, null);
        if (ally instanceof Player ap) {
            viewers.putIfAbsent(ap.guid, ap);
            GameMap map = world.map(owner.mapId, owner.instanceId);
            for (Player pl : map.nearbyPlayers(ap, GameMap.VISIBILITY)) {
                viewers.putIfAbsent(pl.guid, pl);
            }
        } else if (ally instanceof Creature c) {
            GameMap map = world.map(owner.mapId, owner.instanceId);
            for (Player pl : map.nearbyPlayers(c, GameMap.VISIBILITY)) {
                viewers.putIfAbsent(pl.guid, pl);
            }
        }
        return viewers;
    }

    private static void sendToAllyViewers(World world, Player owner, Creature body, Unit ally,
            int opcode, byte[] payload) {
        for (Player pl : allyViewers(world, owner, body, ally).values()) {
            Broadcaster.toPlayer(pl, opcode, payload);
        }
    }

    record AutoCastChoice(int spellId, SpellEngine.SpellInfo spell, boolean requested) {}

    static void followOwner(World world, Player owner, Creature body) {
        followOwner(world, owner, body, 50);
    }

    /**
     * CMaNGOS FollowMovementGenerator–shaped catch-up: repath only when the slot moves
     * beyond {@link #FOLLOW_REPATH_RANGE}, advance the body over time (no per-tick snap),
     * walk when the owner walks / near the slot, run when catching up.
     */
    static void followOwner(World world, Player owner, Creature body, int diff) {
        Companion c = owner.companion;
        if (c == null) {
            int bodySlot = CompanionService.slotOfBody(owner, body);
            c = bodySlot >= 0 ? CompanionService.companionAt(owner, bodySlot) : null;
        }
        if (c == null) {
            return;
        }
        int slot = CompanionService.slotOf(owner, c);
        if (slot < 0) {
            slot = 0;
        }
        float oldX = body.x;
        float oldY = body.y;
        body.walkSpeed(owner.walkSpeed());
        SurfaceQuery surfaces = world.surfaces();
        int steps = CompanionService.followSteps(owner, c.snapshot(), slot);
        float[] slotPos = steps == CompanionService.flankSteps(slot)
                ? CompanionService.separateFollowSlot(owner, slot, CompanionService.followPosition(owner, slot))
                : CompanionService.followPositionSteps(owner, steps);
        SurfaceResult slotGround =
                surfaces.query(owner.mapId, slotPos[0], slotPos[1], slotPos[2], body.inhabitType);
        slotPos[2] = SurfaceQuery.resolveOrHint(slotGround, slotPos[2]);
        float toSlotX = slotPos[0] - body.x;
        float toSlotY = slotPos[1] - body.y;
        float toSlotZ = slotPos[2] - body.z;
        float toSlot = (float) Math.sqrt(toSlotX * toSlotX + toSlotY * toSlotY + toSlotZ * toSlotZ);
        if (!c.hasBroadcastPos) {
            c.lastBroadcastX = slotPos[0];
            c.lastBroadcastY = slotPos[1];
            c.lastBroadcastZ = slotPos[2];
            c.hasBroadcastPos = true;
        }
        float slotFromDestX = slotPos[0] - c.lastBroadcastX;
        float slotFromDestY = slotPos[1] - c.lastBroadcastY;
        float slotFromDestZ = slotPos[2] - c.lastBroadcastZ;
        float slotFromDestSq = slotFromDestX * slotFromDestX
                + slotFromDestY * slotFromDestY
                + slotFromDestZ * slotFromDestZ;
        boolean needZ = Math.abs(slotPos[2] - c.lastBroadcastZ) > CreatureGrounding.SNAP_EPSILON;
        float repathRange = followRepathRange(owner);
        boolean needRepath = slotFromDestSq > repathRange * repathRange || needZ;
        if (!needRepath && toSlot <= FOLLOW_ARRIVAL_RANGE) {
            body.relocate(body.x, body.y, slotPos[2], owner.o);
            body.mapId = owner.mapId;
            return;
        }
        float destX;
        float destY;
        float destZ;
        if (!needRepath) {
            // Slot drifted inside the spline gate. Walk the chord; do not query the mesh.
            destX = slotPos[0];
            destY = slotPos[1];
            destZ = slotPos[2];
        } else {
            List<org.tbc.world.ai.Waypoint> points = followPath(world, body, slotPos, owner.z);
            if (points == null) {
                stopFollowAtGeometry(world, owner, body, c);
                return;
            }
            org.tbc.world.ai.Waypoint stepTo = points.get(0);
            if (needZ || toSlot > FOLLOW_ARRIVAL_RANGE) {
                float speed = followSpeed(owner, toSlot);
                c.followSplineSpeed = speed;
                c.followBlocked = false;
                byte[] spline = points.size() == 1
                        ? MotionMaster.monsterMove(body, stepTo.x(), stepTo.y(), stepTo.z(), speed)
                        : MotionMaster.monsterMove(body, points, speed);
                broadcastMove(world, owner, body, spline);
                c.lastBroadcastX = slotPos[0];
                c.lastBroadcastY = slotPos[1];
                // Track the slot, not the path end: an unreachable slot (beside a bridge) keeps
                // its own Z, and comparing it to the floored path end re-pathed every tick.
                c.lastBroadcastZ = slotPos[2];
            } else {
                c.lastBroadcastX = slotPos[0];
                c.lastBroadcastY = slotPos[1];
                c.lastBroadcastZ = slotPos[2];
            }
            if (toSlot <= FOLLOW_ARRIVAL_RANGE) {
                body.relocate(body.x, body.y, slotPos[2], owner.o);
                body.mapId = owner.mapId;
                return;
            }
            destX = stepTo.x();
            destY = stepTo.y();
            destZ = stepTo.z();
        }

        float dx = destX - body.x;
        float dy = destY - body.y;
        float dz = destZ - body.z;
        float dist = (float) Math.sqrt(dx * dx + dy * dy + dz * dz);
        if (dist < 1e-4f || toSlot <= FOLLOW_ARRIVAL_RANGE) {
            body.relocate(body.x, body.y, slotPos[2], owner.o);
            body.mapId = owner.mapId;
            return;
        }
        float speed = c.followSplineSpeed > 0f ? c.followSplineSpeed : followSpeed(owner, dist);
        float step = speed * (Math.max(0, diff) / 1000f);
        if (step > dist) {
            step = dist;
        }
        float nx = body.x + dx / dist * step;
        float ny = body.y + dy / dist * step;
        float nz = body.z + dz / dist * step;
        float o = (float) Math.atan2(dy, dx);
        if (o < 0) {
            o += (float) (Math.PI * 2);
        }
        // Wall test at the floor found from the owner's Z, not from a point already inside the slab.
        float fromZ = SurfaceQuery.allowedPositionZ(
                surfaces, body.mapId, body.x, body.y, body.z, owner.z, body.inhabitType);
        float z = SurfaceQuery.allowedPositionZ(
                surfaces, body.mapId, nx, ny, nz, owner.z, body.inhabitType);
        SurfaceResult ground = surfaces.query(body.mapId, nx, ny, z, body.inhabitType);
        if (ground.blocksGroundMove()
                || !surfaces.lineOfSight().clearMove(body.mapId, body.x, body.y, fromZ, nx, ny, z)) {
            stopFollowAtGeometry(world, owner, body, c);
            return;
        }
        body.relocate(nx, ny, z, o);
        body.mapId = owner.mapId;
        world.map(owner.mapId, owner.instanceId).reindex(body, oldX, oldY);
    }

    /**
     * First mesh waypoint toward the slot. Null when there is no path or the chord is blocked.
     */
    private static List<org.tbc.world.ai.Waypoint> followPath(World world, Creature body, float[] slotPos,
            float masterZ) {
        SurfaceQuery surfaces = world.surfaces();
        float fromZ = SurfaceQuery.allowedPositionZ(
                surfaces, body.mapId, body.x, body.y, body.z, masterZ, body.inhabitType);
        float dx = slotPos[0] - body.x;
        float dy = slotPos[1] - body.y;
        float dz = slotPos[2] - body.z;
        float dist = (float) Math.sqrt(dx * dx + dy * dy + dz * dz);
        if (dist <= FOLLOW_DIRECT_YARDS
                && surfaces.lineOfSight().clearMove(
                        body.mapId, body.x, body.y, fromZ, slotPos[0], slotPos[1], slotPos[2])) {
            float z = SurfaceQuery.allowedPositionZ(
                    surfaces, body.mapId, slotPos[0], slotPos[1], slotPos[2], masterZ, body.inhabitType);
            return List.of(new org.tbc.world.ai.Waypoint(slotPos[0], slotPos[1], z));
        }
        org.tbc.world.ai.PathFinder.Result path = world.pathFinder().calculate(
                body.mapId, body.x, body.y, body.z, slotPos[0], slotPos[1], slotPos[2], false, false);
        if (path.nopath() || !path.usable() || path.points().isEmpty()) {
            return null;
        }
        List<org.tbc.world.ai.Waypoint> points = floorPath(surfaces, body, path.points(), masterZ);
        org.tbc.world.ai.Waypoint first = points.get(0);
        SurfaceResult ground = surfaces.query(body.mapId, first.x(), first.y(), first.z(), body.inhabitType);
        boolean losBlocked = !surfaces.lineOfSight().clearMove(
                body.mapId, body.x, body.y, fromZ, first.x(), first.y(), first.z());
        if (losBlocked) {
            return null;
        }
        if ((path.type() & org.tbc.world.ai.PathType.SHORTCUT) != 0 && ground.blocksGroundMove()) {
            return null;
        }
        return points;
    }

    /** NormalizePath: each point is UpdateAllowedPositionZ from the master's client Z. */
    private static List<org.tbc.world.ai.Waypoint> floorPath(SurfaceQuery surfaces, Creature body,
            List<org.tbc.world.ai.Waypoint> points, float masterZ) {
        List<org.tbc.world.ai.Waypoint> floored = new ArrayList<>(points.size());
        for (org.tbc.world.ai.Waypoint p : points) {
            float z = SurfaceQuery.allowedPositionZ(
                    surfaces, body.mapId, p.x(), p.y(), p.z(), masterZ, body.inhabitType);
            floored.add(new org.tbc.world.ai.Waypoint(p.x(), p.y(), z));
        }
        return floored;
    }

    private static boolean blockedFollow(SurfaceQuery surfaces, Creature body, float[] dest,
            SurfaceResult ground) {
        return blockedFollow(surfaces, body, dest[0], dest[1], dest[2], ground);
    }

    private static boolean blockedFollow(SurfaceQuery surfaces, Creature body, float x, float y, float z,
            SurfaceResult ground) {
        return ground.blocksGroundMove()
                || !surfaces.lineOfSight().clearMove(body.mapId, body.x, body.y, body.z, x, y, z);
    }

    static void stopFollowAtGeometry(World world, Player owner, Creature body, Companion companion) {
        long now = world.nowMs();
        if (companion.followBlocked) {
            if (now - companion.followBlockedSinceMs >= FOLLOW_STUCK_MS) {
                unstickToOwner(world, owner, body, companion);
            }
            return;
        }
        companion.followBlocked = true;
        companion.followBlockedSinceMs = now;
        broadcastMove(world, owner, body, MotionMaster.monsterMoveStop(body, FACING_SPLINE_ID));
    }

    /**
     * Blocked for {@link #FOLLOW_STUCK_MS} while it does not fight itself, and not next to the owner or with a wall in
     * between: place the body on the owner's floor. The owner may be fighting: behind a wall a companion helps nobody
     * (D-86). The stop spline carries the new start position, so the client snaps there.
     */
    static boolean unstickToOwner(World world, Player owner, Creature body, Companion companion) {
        if (body.inCombat || body.mapId != owner.mapId) {
            return false;
        }
        float dx = owner.x - body.x;
        float dy = owner.y - body.y;
        float dz = owner.z - body.z;
        if (dx * dx + dy * dy + dz * dz <= FOLLOW_STUCK_MIN_YARDS * FOLLOW_STUCK_MIN_YARDS
                && world.surfaces().lineOfSight().clear(body, owner)) {
            return false;
        }
        float oldX = body.x;
        float oldY = body.y;
        body.relocate(owner.x, owner.y, owner.z, owner.o);
        world.map(owner.mapId, owner.instanceId).reindex(body, oldX, oldY);
        companion.followBlocked = false;
        companion.hasBroadcastPos = false;
        broadcastMove(world, owner, body, MotionMaster.monsterMoveStop(body, FACING_SPLINE_ID));
        return true;
    }

    /** At the pace of the owner, a little faster when behind; a short walk to its place when the owner stands. */
    static float followSpeed(Player owner, float distanceToGoal) {
        float pace = followPace(owner);
        if (!KeepingStep.moves(owner) && distanceToGoal <= FOLLOW_REPATH_RANGE) {
            return owner.walkSpeed();
        }
        return pace <= UpdateBuilder.WALK && !KeepingStep.walks(owner) ? pace
                : KeepingStep.speed(owner, pace, distanceToGoal);
    }

    private static float followPace(Player owner) {
        return CompanionRiding.rides(owner) && !KeepingStep.walks(owner) ? CompanionRiding.speed(owner) : KeepingStep.pace(owner);
    }

    /** How far its place moves before it gets a new way. */
    private static float followRepathRange(Player owner) {
        return KeepingStep.moves(owner)
                ? Math.min(FOLLOW_REPATH_RANGE, KeepingStep.newWayAfter(followPace(owner))) : FOLLOW_REPATH_RANGE;
    }

    static void broadcastMove(World world, Player owner, Creature body, byte[] spline) {
        if (spline == null) {
            return;
        }
        Broadcaster.toPlayer(owner, Opcodes.SMSG_MONSTER_MOVE, spline);
        for (Player pl : world.map(owner.mapId, owner.instanceId).nearbyPlayers(body, GameMap.VISIBILITY)) {
            if (pl == owner || pl.session == null) {
                continue;
            }
            pl.session.send(Opcodes.SMSG_MONSTER_MOVE, spline);
        }
    }

    /**
     * White ATTACKERSTATEUPDATE or next-swing yellow SPELLNONMELEEDAMAGELOG to CLEU viewers.
     */
    public static void emitAssistSwingCleU(World world, Player owner, Creature body, Creature prey,
                                           MeleeTable.Result r, GameMap hitMap, boolean offhand) {
        if (world == null || owner == null || body == null || prey == null || r == null) {
            return;
        }
        Player snap = owner.companion != null ? owner.companion.snapshot() : null;
        if (snap == null) {
            Companion c = CompanionService.companionAt(owner, CompanionService.slotOfBody(owner, body));
            snap = c != null ? c.snapshot() : null;
        }
        if (!offhand && snap != null && snap.hasNextMeleeSpellQueued()) {
            int spellId = snap.peekNextMeleeSpellId();
            snap.consumeNextMeleeSwing();
            SpellEngine.SpellInfo sp = world.spells.info(spellId);
            if (sp != null) {
                SpellPowerCost.takePower(snap, sp, null);
                mirrorSpentPowerToBody(world, owner, body, snap, sp);
                SpellCastTargets targets = new SpellCastTargets();
                targets.mask = SpellCastTargets.UNIT;
                targets.unitGuid = prey.guid;
                List<Runnable> others = new ArrayList<>();
                List<Unit> struck = CompanionBlows.cleave(world, hitMap, owner, body, prey, sp, (op, payload) ->
                        others.add(() -> Broadcaster.messageToSet(hitMap, body, prey, GameMap.VISIBILITY, op, payload,
                                world::playerByGuid)));
                Broadcaster.messageToSet(hitMap, body, prey, GameMap.VISIBILITY, Opcodes.SMSG_SPELL_GO,
                        SpellCastPackets.encodeGo(body.guid, struck, spellId, world.nowMs(), targets), world::playerByGuid);
                others.forEach(Runnable::run);
                if (r.damage() > 0) {
                    byte[] dmgLog = SpellCastPackets.encodeDamageLog(prey.guid, body.guid, sp, r.damage());
                    Broadcaster.messageToSet(hitMap, body, prey, GameMap.VISIBILITY,
                            Opcodes.SMSG_SPELLNONMELEEDAMAGELOG, dmgLog, world::playerByGuid);
                    if (prey.alive()) {
                        var hp = UpdateBuilder.maybeCompress(
                                UpdateBuilder.values(prey, UpdateFields.UNIT_FIELD_HEALTH));
                        Broadcaster.messageToSet(hitMap, body, prey, GameMap.VISIBILITY,
                                hp.opcode(), hp.payload(), world::playerByGuid);
                    }
                }
                return;
            }
        }
        byte[] log = world.combat.encodeAttack(body, prey, r, false, offhand);
        Broadcaster.messageToSet(hitMap, body, prey, GameMap.VISIBILITY,
                Opcodes.SMSG_ATTACKERSTATEUPDATE, log, world::playerByGuid);
        if (prey.alive()) {
            var hp = UpdateBuilder.maybeCompress(UpdateBuilder.values(prey, UpdateFields.UNIT_FIELD_HEALTH));
            Broadcaster.messageToSet(hitMap, body, prey, GameMap.VISIBILITY,
                    hp.opcode(), hp.payload(), world::playerByGuid);
        }
    }

    /**
     * Player::RewardRage for companion assist white swings — rage on the offline snap, mirrored to body.
     */
    public static void awardAssistMeleeRage(World world, Player owner, Creature body, int damage, boolean crit,
                                            boolean offhand) {
        if (world == null || owner == null || body == null || damage <= 0) {
            return;
        }
        int slot = CompanionService.slotOfBody(owner, body);
        Companion companion = slot >= 0 ? CompanionService.companionAt(owner, slot) : null;
        Player snap = companion != null ? companion.snapshot() : null;
        if (snap == null) {
            return;
        }
        snap.rewardRageFromHit(damage, crit, offhand);
        int maxRage = snap.getInt(UpdateFields.UNIT_FIELD_MAXPOWER2);
        if (maxRage <= 0) {
            return;
        }
        body.setInt(UpdateFields.UNIT_FIELD_MAXPOWER2, maxRage);
        body.setInt(UpdateFields.UNIT_FIELD_POWER2, snap.getInt(UpdateFields.UNIT_FIELD_POWER2));
        var rage = UpdateBuilder.maybeCompress(UpdateBuilder.values(body,
                UpdateFields.UNIT_FIELD_POWER2, UpdateFields.UNIT_FIELD_MAXPOWER2));
        LinkedHashMap<Long, Player> viewers = new LinkedHashMap<>();
        if (owner.session != null) {
            viewers.put(owner.guid, owner);
        }
        for (Player pl : world.map(owner.mapId, owner.instanceId).nearbyPlayers(body, GameMap.VISIBILITY)) {
            viewers.putIfAbsent(pl.guid, pl);
        }
        for (Player pl : viewers.values()) {
            if (pl.session != null) {
                pl.session.send(rage.opcode(), rage.payload());
            }
        }
        if (owner.session != null && owner.session.companionPartyAddonEnabled()) {
            CompanionPartyAddon.pushVitals(owner.session, world);
        }
    }

    /**
     * Player-like regen on the companion snapshot (CMaNGOS Player::RegenerateAll), mirrored to the
     * visible pet body so HP/mana/rage/energy stay aligned with a live player.
     */
    private static void regenerateCompanion(World world, Player owner, Companion companion, Creature body,
                                            int diff) {
        Player snap = companion.snapshot();
        if (snap == null || !body.alive()) {
            return;
        }
        int shown = snap.rage();
        // The buffs on the body raise what it regenerates to.
        int health = snap.maxHealth();
        int mana = snap.getInt(UpdateFields.UNIT_FIELD_MAXPOWER1);
        snap.setInt(UpdateFields.UNIT_FIELD_MAXHEALTH, Math.max(health, body.maxHealth()));
        snap.setInt(UpdateFields.UNIT_FIELD_MAXPOWER1, Math.max(mana, body.getInt(UpdateFields.UNIT_FIELD_MAXPOWER1)));
        syncBodyPowersToSnapshot(body, snap);
        // A blow made it angry since the last tick.
        boolean angrier = snap.rage() > shown;
        snap.inCombat = body.inCombat;
        int[] changed = snap.regenerateAll(diff);
        snap.setInt(UpdateFields.UNIT_FIELD_MAXHEALTH, health);
        snap.setInt(UpdateFields.UNIT_FIELD_MAXPOWER1, mana);
        if (changed.length == 0 && !angrier) {
            return;
        }
        List<Integer> bodyFields = new ArrayList<>();
        if (angrier) {
            bodyFields.add(UpdateFields.UNIT_FIELD_POWER2);
        }
        for (int field : changed) {
            if (field == UpdateFields.UNIT_FIELD_HEALTH) {
                body.setHealth(snap.health());
                bodyFields.add(UpdateFields.UNIT_FIELD_HEALTH);
            } else if (field == UpdateFields.UNIT_FIELD_POWER1) {
                mirrorPower(body, snap, UpdateFields.UNIT_FIELD_POWER1, UpdateFields.UNIT_FIELD_MAXPOWER1,
                        bodyFields, true);
            } else if (field == UpdateFields.UNIT_FIELD_POWER2) {
                mirrorPower(body, snap, UpdateFields.UNIT_FIELD_POWER2, UpdateFields.UNIT_FIELD_MAXPOWER2,
                        bodyFields, false);
            } else if (field == UpdateFields.UNIT_FIELD_POWER3) {
                mirrorPower(body, snap, UpdateFields.UNIT_FIELD_POWER3, UpdateFields.UNIT_FIELD_MAXPOWER3,
                        bodyFields, false);
            } else if (field == UpdateFields.UNIT_FIELD_POWER4) {
                mirrorPower(body, snap, UpdateFields.UNIT_FIELD_POWER4, UpdateFields.UNIT_FIELD_MAXPOWER4,
                        bodyFields, false);
            }
        }
        if (bodyFields.isEmpty()) {
            return;
        }
        int[] fields = bodyFields.stream().mapToInt(Integer::intValue).toArray();
        var vis = UpdateBuilder.maybeCompress(UpdateBuilder.values(body, fields));
        LinkedHashMap<Long, Player> viewers = new LinkedHashMap<>();
            if (owner.session != null) {
            viewers.put(owner.guid, owner);
        }
        for (Player pl : world.map(owner.mapId, owner.instanceId).nearbyPlayers(body, GameMap.VISIBILITY)) {
            viewers.putIfAbsent(pl.guid, pl);
        }
        for (Player pl : viewers.values()) {
            if (pl.session != null) {
                pl.session.send(vis.opcode(), vis.payload());
            }
        }
        if (owner.session != null && owner.session.companionPartyAddonEnabled()) {
            CompanionPartyAddon.pushVitals(owner.session, world);
        }
    }

    /** SpellPowerCost after spell mods. Returns the power actually removed, for a later refund. */
    private static int takePowerSpent(Player snap, SpellEngine.SpellInfo sp) {
        int field = UpdateFields.UNIT_FIELD_POWER1;
        if (sp != null && sp.powerType() == Player.POWER_RAGE) {
            field = UpdateFields.UNIT_FIELD_POWER2;
        } else if (sp != null && sp.powerType() == Player.POWER_ENERGY) {
            field = UpdateFields.UNIT_FIELD_POWER4;
        }
        int before = snap.getInt(field);
        SpellPowerCost.takePower(snap, sp, null);
        return Math.max(0, before - snap.getInt(field));
    }

    /** After SpellPowerCost.TakePower on the snap, mirror the spent pool onto the pet body + addon. */
    private static void mirrorSpentPowerToBody(World world, Player owner, Creature body, Player snap,
                                               SpellEngine.SpellInfo sp) {
        if (body == null || snap == null || sp == null || SpellPowerCost.powerCost(snap, sp) <= 0) {
            return;
        }
        int pt = sp.powerType();
        int powerField;
        int maxField;
        if (pt == Player.POWER_RAGE) {
            powerField = UpdateFields.UNIT_FIELD_POWER2;
            maxField = UpdateFields.UNIT_FIELD_MAXPOWER2;
        } else if (pt == Player.POWER_ENERGY) {
            powerField = UpdateFields.UNIT_FIELD_POWER4;
            maxField = UpdateFields.UNIT_FIELD_MAXPOWER4;
        } else {
            powerField = UpdateFields.UNIT_FIELD_POWER1;
            maxField = UpdateFields.UNIT_FIELD_MAXPOWER1;
        }
        int max = snap.getInt(maxField);
        if (max > 0) {
            if (pt == 0 && body.getInt(maxField) <= 0) {
                body.applyMana(max);
            } else {
                body.setInt(maxField, max);
            }
            body.setInt(powerField, snap.getInt(powerField));
            var vis = UpdateBuilder.maybeCompress(UpdateBuilder.values(body, powerField, maxField));
            LinkedHashMap<Long, Player> viewers = new LinkedHashMap<>();
            if (owner != null && owner.session != null) {
                viewers.put(owner.guid, owner);
            }
            if (world != null && owner != null) {
                for (Player pl : world.map(owner.mapId, owner.instanceId)
                        .nearbyPlayers(body, GameMap.VISIBILITY)) {
                    viewers.putIfAbsent(pl.guid, pl);
                }
            }
            for (Player pl : viewers.values()) {
                if (pl.session != null) {
                    pl.session.send(vis.opcode(), vis.payload());
                }
            }
        }
        if (owner != null && owner.session != null && owner.session.companionPartyAddonEnabled()) {
            CompanionPartyAddon.pushVitals(owner.session, world);
        }
    }

    /** Combat/damage hits the Creature body — pull HP and powers into the offline snap before regen. */
    static void syncBodyPowersToSnapshot(Creature body, Player snap) {
        if (body == null || snap == null) {
            return;
        }
        snap.setHealth(body.health());
        copyPowerIfPresent(body, snap, UpdateFields.UNIT_FIELD_POWER1, UpdateFields.UNIT_FIELD_MAXPOWER1);
        copyPowerIfPresent(body, snap, UpdateFields.UNIT_FIELD_POWER2, UpdateFields.UNIT_FIELD_MAXPOWER2);
        copyPowerIfPresent(body, snap, UpdateFields.UNIT_FIELD_POWER3, UpdateFields.UNIT_FIELD_MAXPOWER3);
        copyPowerIfPresent(body, snap, UpdateFields.UNIT_FIELD_POWER4, UpdateFields.UNIT_FIELD_MAXPOWER4);
    }

    private static void copyPowerIfPresent(Creature body, Player snap, int powerField, int maxField) {
        int max = body.getInt(maxField);
        if (max <= 0) {
            return;
        }
        if (snap.getInt(maxField) <= 0) {
            snap.setInt(maxField, max);
        }
        snap.setInt(powerField, body.getInt(powerField));
    }

    private static void mirrorPower(Creature body, Player snap, int powerField, int maxField,
                                    List<Integer> bodyFields, boolean manaApply) {
        int max = snap.getInt(maxField);
        if (max <= 0) {
            return;
        }
        if (manaApply && body.getInt(maxField) <= 0) {
            body.applyMana(max);
        }
        body.setInt(powerField, snap.getInt(powerField));
        bodyFields.add(powerField);
        bodyFields.add(maxField);
    }

    /** First enabled spell on the companion pet bar (slots 3–6). */
    public static int firstEnabledSpell(org.tbc.world.entity.Pet pet) {
        for (int i = PetHandlerBar.SPELL_SLOT_START; i < PetHandlerBar.SPELL_SLOT_END; i++) {
            int packed = pet.actionBar[i];
            int act = (packed >>> 24) & 0xFF;
            int id = packed & 0xFFFFFF;
            if (id != 0 && act == PetHandler.ACT_ENABLED) {
                return id;
            }
        }
        return 0;
    }
}
