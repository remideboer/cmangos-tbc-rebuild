package org.tbc.world.companion;

import org.tbc.world.ai.MotionMaster;
import org.tbc.world.combat.AutoShot;
import org.tbc.world.combat.CombatPackets;
import org.tbc.world.combat.MeleeReach;
import org.tbc.world.loot.AreaLoot;
import org.tbc.world.companion.role.CompanionRole;
import org.tbc.world.entity.Creature;
import org.tbc.world.entity.Player;
import org.tbc.world.entity.Unit;
import org.tbc.world.map.LineOfSight;
import org.tbc.world.net.wow8606.Opcodes;
import org.tbc.world.net.wow8606.UpdateBuilder;
import org.tbc.world.net.wow8606.UpdateFields;
import org.tbc.world.spell.SpellInfo;
import org.tbc.world.world.CrowdControl;
import org.tbc.world.world.World;

import java.util.Comparator;
import java.util.List;
import java.util.Objects;
import java.util.stream.Stream;

/**
 * Decides what a companion does at every step: follow its owner in peace, and in a fight go to the enemy, strike, shoot,
 * cast or run, after the example of CMaNGOS PetAI. How it does each of these is in a class of its own.
 *
 * <p>Changes when: the order in which a companion weighs what to do changes. On whose order it acts is in
 * {@link CompanionOrders}.
 * <p>Works with: {@link CompanionTargets} (whom to fight), {@link CompanionCasting} and {@link CompanionAllyCasts}
 * (spells at enemies and friends), {@link CompanionFollow} (walks along), {@link HealerUnderAttack} (an
 * enemy goes for the healer).
 */
public final class CompanionBehavior {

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
        CompanionPower.regenerateCompanion(world, owner, companion, body, diff);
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
            CompanionCasting.interruptPendingCast(world, owner, body, null);
        }
        if (CrowdControl.holdsPet(world, world.mapOf(body), body, diff)) {
            CompanionChannel.stop(world, body);
            if (companion.isCasting()) {
                CompanionCasting.interruptPendingCast(world, owner, body, null);
            }
            return;
        }
        if (org.tbc.world.spell.CreatureCharm.charmed(body)) {
            if (body.inCombat || companion.isCasting()) {
                CompanionRetreat.leaveCombat(world, owner, body, owner.pet.victim != 0 ? owner.pet.victim : body.victim);
            }
            return;
        }
        if (owner.pet.retreating) {
            long preyGuid = owner.pet.victim != 0 ? owner.pet.victim : body.victim;
            CompanionRetreat.leaveCombat(world, owner, body, preyGuid);
            CompanionFollow.followOwner(world, owner, body, diff);
            owner.pet.retreating = false;
            return;
        }
        if (!owner.inCombat) {
            companion.outOfReach.clear();
        }
        CompanionConsumables.inNeed(world, owner, companion);
        HealerUnderAttack.look(world, owner, companion, body);
        if (CompanionRetreat.shouldFlee(body) && !HealerUnderAttack.staysNearTank(world, owner, companion, body)) {
            SpellInfo ordered = world.spells.catalog.info(companion.requestedSpellId());
            if (ordered != null && world.spells.rules.traits.castMs(body, ordered) <= 0) {
                // Last Stand or Lay on Hands on the run.
                CompanionAllyCasts.tryStartOrderedAllyCast(world, owner, body);
            }
            if (!companion.fleeing) {
                CompanionRetreat.fleeFromCombat(world, owner, body);
                companion.fleeing = true;
            }
            return;
        }
        companion.fleeing = false;

        if (world.spells.rules.rituals.holds(body)) {
            if (CompanionTargets.assistTarget(world, owner) == 0) {
                return;
            }
            world.spells.rules.rituals.letGo(body);
        }
        boolean free = !body.inCombat && !companion.isCasting() && companion.requestedSpellId() == 0
                && body.channelUntilMs == 0 && owner.pet.commandState == PetHandlerBar.COMMAND_FOLLOW
                && (!CompanionRiding.rides(owner) || CompanionTargets.assistTarget(world, owner) == 0);
        if (CompanionRiding.update(world, owner, companion, body, free)) {
            CompanionFollow.followOwner(world, owner, body, diff);
            return;
        }
        if (HealerUnderAttack.answers(world, owner, companion, body, diff) || TankRescue.defends(world, owner, companion, body)) {
            return;
        }
        // Positive EFFECT_HEAL autocast (self → owner → party and other companions) before hostile victim work.
        if (companion.isCasting()) {
            SpellInfo pendingSp = world.spells.catalog.info(companion.pendingSpellId());
            Unit ally = CompanionTargets.resolveCastUnit(world, owner, body, companion.pendingTargetGuid());
            if (pendingSp != null && (CompanionAllyCasts.isFriendlyCast(pendingSp)
                    || ally != null && CompanionOrders.friend(owner, ally))) {
                CompanionAllyCasts.updatePendingAllyCast(world, owner, body, ally, pendingSp, diff);
                return;
            }
        } else if (CompanionAllyCasts.tryStartOrderedAllyCast(world, owner, body) || CompanionAllyCasts.tryStartAllyHeal(world, owner, body)) {
            return;
        } else if (body.channelUntilMs == 0 && CompanionAllyCasts.tryStartAllyBuff(world, owner, body)) {
            return;
        }

        if (HealerUnderAttack.waits(companion)) {
            return;
        }
        long target = TankRescue.foe(world, owner, companion, body, CompanionTargets.assistTarget(world, owner));
        CompanionRegroup.whenHeldUp(world, owner, companion, body, target);
        boolean detour = false;
        Unit hidden = target == 0 ? null : HealerPlace.wounded(world, owner, body, target);
        boolean back = target != 0 && HealerPlace.staysBack(world, owner, target);
        // Who does not go for the enemy does not have to see it.
        if (target != 0 && hidden == null && (!back || companion.requestedSpellId() != 0)) {
            Creature sight = world.map(owner.mapId, owner.instanceId).creatures.get(target);
            LineOfSight los = world.surfaces() == null ? null : world.surfaces().lineOfSight();
            if (sight != null && sight.alive() && !sight.evading && !CompanionTargets.mayChase(los, body, sight)
                    && !CompanionSpellChoice.sameFloorIgnoreLosCast(los, world, owner, body, sight)) {
                detour = CompanionApproach.walksTo(world, companion, body, sight, los);
                if (!detour) {
                    companion.outOfReach.tried(target, world.nowMs());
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
                CompanionRetreat.leaveCombat(world, owner, body, body.victim != 0 ? body.victim : companion.pendingTargetGuid());
            }
            if (CompanionChannel.onItself(body)) {
                return;
            }
            CompanionUpgrades.settle(world, owner, companion);
            CompanionConsumables.outOfCombat(world, owner, companion);
            CompanionEatDrink.outOfCombat(world, owner, companion, body);
            if (CompanionEatDrink.resting(world, body)) {
                return;
            }
            if (owner.pet.commandState == PetHandlerBar.COMMAND_FOLLOW) {
                CompanionFollow.followOwner(world, owner, body, diff);
            }
            return;
        }
        Creature prey = world.map(owner.mapId, owner.instanceId).creatures.get(target);
        if (prey == null || !prey.alive() || prey.evading || prey.playsDead) {
            CompanionRetreat.leaveCombat(world, owner, body, target);
            if (owner.pet.commandState == PetHandlerBar.COMMAND_FOLLOW) {
                CompanionFollow.followOwner(world, owner, body, diff);
            }
            return;
        }
        if (CompanionTargets.isFriendlyCompanionTarget(owner, body, prey)) {
            owner.pet.victim = 0;
            companion.clearRequestedSpell();
            CompanionRetreat.leaveCombat(world, owner, body, prey.guid);
            if (owner.pet.commandState == PetHandlerBar.COMMAND_FOLLOW) {
                CompanionFollow.followOwner(world, owner, body, diff);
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
            CompanionCasting.updatePendingCast(world, owner, body, prey, diff);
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
            ensureChasing(body, prey, Math.max(0.5f, MeleeReach.meleeRange(body, prey) * 0.85f));
            advanceChase(world, owner, body, diff);
            return;
        }
        // Armed hunter: Auto Shot from 5–35 yd. Raptor Strike must not close to melee first.
        Player snap = companion.snapshot();
        if (AutoShot.canShoot(world, snap)) {
            if (MeleeReach.canReachWithMeleeAttack(body, prey)) {
                float meleeStop = Math.max(0.5f, MeleeReach.meleeRange(body, prey) * 0.85f);
                ensureChasing(body, prey, meleeStop);
                advanceChase(world, owner, body, diff);
                if (!MeleeReach.hasMeleeFacing(body, prey)) {
                    float o = MeleeReach.angleTo(body.x, body.y, prey.x, prey.y);
                    body.relocate(body.x, body.y, body.z, o);
                    byte[] face = MotionMaster.monsterMoveFacingAngle(body, o, CompanionCasting.FACING_SPLINE_ID);
                    CompanionViewers.broadcastMove(world, owner, body, face);
                }
                AutoShot.setSheath(world, body, AutoShot.SHEATH_MELEE, CompanionViewers.ownerSink(world, owner, body));
                if (body.rangedAutoShot) {
                    // AutoShot.switchRange for players: melee close → ATTACKSTART + melee sheath.
                    body.rangedAutoShot = false;
                    AutoShot.setReadyStance(world, body, 0, CompanionViewers.ownerSink(world, owner, body));
                    CompanionViewers.sendToViewers(world, owner, body, Opcodes.SMSG_ATTACKSTART,
                            CombatPackets.encodeAttackStart(body.guid, prey.guid));
                }
                CompanionSpellChoice.shootSpell(world, owner, body, prey, sp -> CompanionSpellChoice.outsideMinimum(world, body, prey, sp));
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
                CompanionViewers.sendToViewers(world, owner, body, Opcodes.SMSG_ATTACKSTOP,
                        CombatPackets.encodeAttackStop(body.guid, prey.guid, false));
            }
            AutoShot.setReadyStance(world, body, AutoShot.readyStanceEmote(world, snap),
                    CompanionViewers.ownerSink(world, owner, body));
            boolean busy = CompanionSpellChoice.shootSpell(world, owner, body, prey, sp -> sp.maxRange() > MeleeReach.meleeRange(body, prey)
                    && dist <= sp.maxRange() && !world.spells.rules.nextSwing(sp.id())
                    && CompanionSpellChoice.outsideMinimum(world, body, prey, sp));
            if (!busy && AutoShot.inBand(body, prey)) {
                AutoShot.fire(world, snap, body, prey, owner, CompanionViewers.ownerSink(world, owner, body));
            }
            return;
        }

        boolean dryHunter = CompanionSpellChoice.hunterWithoutShot(world, companion.snapshot());
        CompanionSpellChoice.AutoCastChoice autoCast = CompanionSpellChoice.autoCastChoice(world, owner, prey);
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
            if (CompanionCasting.tryAutoCast(world, owner, body, prey, autoCast)) {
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
        if (CompanionSpellChoice.isRangedCaster(world, owner) && !dryHunter) {
            float hold = CompanionSpellChoice.rangedHoldDistance(world, owner);
            if (body.distance2d(prey) > hold) {
                ensureChasing(body, prey, hold * 0.85f);
                advanceChase(world, owner, body, diff);
            } else if (body.motion.type() == MotionMaster.CHASE) {
                body.motion.moveIdle();
            }
            return;
        }

        // Hunter-pet style melee: stop inside the swing envelope (not on the meleeRange boundary).
        float meleeStop = Math.max(0.5f, MeleeReach.meleeRange(body, prey) * 0.85f);
        ensureChasing(body, prey, meleeStop);
        advanceChase(world, owner, body, diff);
        if (!MeleeReach.hasMeleeFacing(body, prey) && MeleeReach.canReachWithMeleeAttack(body, prey)) {
            float o = MeleeReach.angleTo(body.x, body.y, prey.x, prey.y);
            body.relocate(body.x, body.y, body.z, o);
            byte[] face = MotionMaster.monsterMoveFacingAngle(body, o, CompanionCasting.FACING_SPLINE_ID);
            CompanionViewers.broadcastMove(world, owner, body, face);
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
                && !MeleeReach.canReachWithMeleeAttack(body, prey);
        if (!body.rangedAutoShot) {
            CompanionViewers.sendToViewers(world, owner, body, Opcodes.SMSG_ATTACKSTART,
                    CombatPackets.encodeAttackStart(body.guid, prey.guid));
        } else {
            AutoShot.setReadyStance(world, body, AutoShot.readyStanceEmote(world, snap),
                    CompanionViewers.ownerSink(world, owner, body));
        }
        var vis = UpdateBuilder.maybeCompress(UpdateBuilder.values(body,
                UpdateFields.UNIT_FIELD_TARGET, UpdateFields.UNIT_FIELD_TARGET + 1,
                UpdateFields.UNIT_FIELD_FLAGS));
        CompanionViewers.sendToViewers(world, owner, body, vis.opcode(), vis.payload());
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
        OutOfReach.look(world, owner, body);
        if (spline != null) {
            CompanionViewers.broadcastMove(world, owner, body, spline);
        }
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

    /** Bagged arrows or bullets become the ammo slot when the hunter has not selected any. */
    private static void equipHunterAmmo(World world, Companion companion) {
        Player snap = companion == null ? null : companion.snapshot();
        if (snap != null && snap.clazz == Player.CLASS_HUNTER) {
            AutoShot.equipCarriedAmmo(world, snap);
        }
    }
}
