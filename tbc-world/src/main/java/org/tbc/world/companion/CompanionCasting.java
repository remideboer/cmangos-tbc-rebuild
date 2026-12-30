package org.tbc.world.companion;

import org.tbc.common.WowBuffer;
import org.tbc.world.ai.MotionMaster;
import org.tbc.world.combat.MeleeReach;
import org.tbc.world.entity.Creature;
import org.tbc.world.entity.Player;
import org.tbc.world.entity.Unit;
import org.tbc.world.net.wow8606.Opcodes;
import org.tbc.world.net.wow8606.UpdateBuilder;
import org.tbc.world.net.wow8606.UpdateFields;
import org.tbc.world.spell.Aftermath;
import org.tbc.world.spell.Judgement;
import org.tbc.world.spell.MeleeAbility;
import org.tbc.world.spell.Procs;
import org.tbc.world.spell.ShadowWordDeath;
import org.tbc.world.spell.SpellCastPackets;
import org.tbc.world.spell.SpellCastTargets;
import org.tbc.world.spell.SpellEngine;
import org.tbc.world.spell.SpellInfo;
import org.tbc.world.spell.TriggeredSpells;
import org.tbc.world.world.CompanionBlows;
import org.tbc.world.world.CreatureCasts;
import org.tbc.world.world.World;

/**
 * Casts the spells of a companion at an enemy: from the cast bar to the hit, or to the moment that something breaks it
 * off.
 *
 * <p>Changes when: the course of such a cast changes. Which spell it is comes from {@link CompanionSpellChoice}, a spell
 * for a friend goes through {@link CompanionAllyCasts}.
 */
public final class CompanionCasting {
    static final int AUTO_CAST_GCD_MS = 1500;
    static final int FACING_SPLINE_ID = 1;

    /**
     * Try one enabled bar spell (slots 3–6) when mana and range allow.
     * Non-instant spells send SPELL_START and finish on later ticks (real cast time).
     * @return true if a cast was started or is in progress (skip melee this tick)
     */
    static boolean tryAutoCast(World world, Player owner, Creature body, Creature prey, CompanionSpellChoice.AutoCastChoice choice) {
        Companion companion = owner.companion;
        if (companion.castCooldownMs > 0 || owner.session == null || companion.isCasting()
                || CompanionAllyCasts.castBlockedByWall(world, body, prey, choice.spellId())) {
            return false;
        }
        if (CompanionTargets.isFriendlyCompanionTarget(owner, body, prey)) {
            owner.pet.victim = 0;
            companion.clearRequestedSpell();
            return false;
        }
        Player snap = companion.snapshot();
        int spellId = choice.spellId();
        SpellInfo sp = choice.spell();
        if (world.spells.rules.nextSwing(spellId)) {
            // Queue CURRENT_MELEE_SPELL on the offline snap; power spent on the assist swing.
            snap.nextSwing.queueNextMeleeSpell(spellId, 0, 0);
            if (choice.requested()) {
                companion.clearRequestedSpell();
            }
            return false;
        }
        int spent = CompanionPower.takePowerSpent(snap, sp);
        world.spells.reagents.take(snap, spellId, null);
        CompanionPower.mirrorSpentPowerToBody(world, owner, body, snap, sp);
        float o = MeleeReach.angleTo(body.x, body.y, prey.x, prey.y);
        body.relocate(body.x, body.y, body.z, o);
        byte[] face = MotionMaster.monsterMoveFacingAngle(body, o, FACING_SPLINE_ID);
        CompanionViewers.broadcastMove(world, owner, body, face);

        SpellCastTargets targets = new SpellCastTargets();
        targets.mask = SpellCastTargets.UNIT;
        targets.unitGuid = prey.guid;
        int castMs = world.spells.rules.traits.castMs(body, sp);
        // CMaNGOS PetAI Cast → SpellStart with normal cast time (TRIGGERED_PET_CAST ≠ instant).
        byte[] start = SpellCastPackets.encodeStart(owner.pet.guid, spellId, 0, castMs, targets);
        CompanionViewers.sendToCombatViewers(world, owner, body, prey, Opcodes.SMSG_SPELL_START, start);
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

    static void updatePendingCast(World world, Player owner, Creature body, Creature prey, int diff) {
        Companion companion = owner.companion;
        if (prey == null || !prey.alive() || prey.guid != companion.pendingTargetGuid()
                || CompanionTargets.isFriendlyCompanionTarget(owner, body, prey)) {
            interruptPendingCast(world, owner, body, prey);
            return;
        }
        companion.advanceCast(diff);
        if (companion.pendingRemainMs() > 0) {
            return;
        }
        int spellId = companion.pendingSpellId();
        SpellInfo sp = world.spells.catalog.info(spellId);
        companion.clearPendingCast();
        if (sp == null) {
            return;
        }
        finishCast(world, owner, body, prey, spellId, sp);
        companion.castCooldownMs = AUTO_CAST_GCD_MS;
    }

    /** The spell, then the ones it triggers, such as the stun of Intercept. */
    static void finishCast(World world, Player owner, Creature body, Creature prey,
            int spellId, SpellInfo sp) {
        finishCast(world, owner, body, prey, spellId, sp, null);
    }

    /** {@code spot}: where an area spell falls, or null for at {@code prey}. */
    static void finishCast(World world, Player owner, Creature body, Creature prey,
            int spellId, SpellInfo sp, SpellCastTargets spot) {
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
    static void finishArea(World world, Player owner, Creature body, Unit target, SpellInfo sp,
            SpellCastTargets at) {
        Player snap = owner.companion.snapshot();
        snap.cooldowns.add(world.spells.categories.forSpell(sp.id(), sp.recoveryMs()), world.nowMs());
        CreatureCasts.area(world, world.mapOf(body), body, target, sp, at);
        world.spells.rules.finished(world.spells, snap, sp, false);
        if (target instanceof Creature prey && !prey.playerControlledPet) {
            CompanionChannel.start(world, body, prey, sp);
            if (!prey.alive()) {
                CompanionRetreat.leaveCombat(world, owner, body, prey.guid);
            }
        }
    }

    private static void finishOne(World world, Player owner, Creature body, Creature prey,
            int spellId, SpellInfo sp) {
        if (CompanionScripts.finish(world, owner, body, prey, sp,
                (op, payload) -> CompanionViewers.sendToCombatViewers(world, owner, body, prey, op, payload))) {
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
            CompanionViewers.sendToCombatViewers(world, owner, body, prey, Opcodes.SMSG_SPELL_GO, MeleeAbility.encodeGo(
                    owner.pet.guid, prey.guid, spellId, now, targets, stopped));
            MeleeAbility.publish(owner.pet.guid, prey, sp, stopped,
                    (op, payload) -> CompanionViewers.sendToCombatViewers(world, owner, body, prey, op, payload));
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
            SpellInfo named = Judgement.named(world.spells, snap, sp);
            dmg = ShadowWordDeath.paid(world.spells, body, prey, spellId, now,
                    () -> CompanionSpellAuras.applyCompanionSpell(world, owner, body, prey, spellId, sp, now));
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
        CompanionViewers.sendToCombatViewers(world, owner, body, prey, Opcodes.SMSG_SPELL_GO, go);
        CompanionSpellAuras.publishCompanionAuras(world, owner, body, prey, spellId, sp);
        aftermath(world, owner, body, prey, sp);
        if (damageLog != null) {
            CompanionViewers.sendToCombatViewers(world, owner, body, prey, Opcodes.SMSG_SPELLNONMELEEDAMAGELOG, damageLog);
            if (prey.alive() && hpPayload != null) {
                CompanionViewers.sendToCombatViewers(world, owner, body, prey, hpOpcode, hpPayload);
            }
        }
        CompanionChannel.start(world, body, prey, sp);
        if (dmg > 0 && !prey.alive()) {
            CompanionRetreat.leaveCombat(world, owner, body, prey.guid);
            world.onCreatureKilled(owner, prey);
        } else if (body != null) {
            CompanionBlows.cast(world, world.mapOf(body), body, prey, sp, dmg, crit, false);
        }
    }

    private static void aftermath(World world, Player owner, Creature body, Creature prey, SpellInfo sp) {
        Aftermath.landed(world.spells, body, world.mapOf(body), prey, sp, world.nowMs(),
                (op, payload) -> CompanionViewers.sendToCombatViewers(world, owner, body, prey, op, payload));
    }

    /** A weapon ability of the body: SPELL_GO with a possible miss, then the hit, threat and the kill. */
    private static void finishStrike(World world, Player owner, Creature body, Creature prey,
            SpellInfo sp, SpellCastTargets targets) {
        MeleeAbility.Hit hit = MeleeAbility.strike(world.spells, body, prey, sp, world.nowMs());
        Player snap = owner.companion.snapshot();
        MeleeAbility.react(snap, prey, hit, world.nowMs());
        world.spells.rules.finished(world.spells, snap, sp, !hit.landed());
        CompanionViewers.sendToCombatViewers(world, owner, body, prey, Opcodes.SMSG_SPELL_GO,
                MeleeAbility.encodeGo(owner.pet.guid, prey.guid, sp.id(), world.nowMs(), targets, hit));
        if (hit.landed()) {
            CompanionSpellAuras.publishCompanionAuras(world, owner, body, prey, sp.id(), sp);
            aftermath(world, owner, body, prey, sp);
            float threat = world.combat.threat.ability(body, hit, sp);
            prey.threatManager.add(body, threat, owner);
            prey.threat += threat;
        }
        MeleeAbility.publish(owner.pet.guid, prey, sp, hit,
                (op, payload) -> CompanionViewers.sendToCombatViewers(world, owner, body, prey, op, payload));
        world.pullOrRetarget(body, prey, owner);
        if (!prey.alive()) {
            CompanionRetreat.leaveCombat(world, owner, body, prey.guid);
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
    static void interruptPendingCast(World world, Player owner, Creature body, Creature prey) {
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
            for (Player pl : CompanionViewers.combatViewers(world, owner, body, prey).values()) {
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
            SpellInfo sp = world != null ? world.spells.catalog.info(spellId) : null;
            int pt = sp != null ? sp.powerType() : 0;
            if (pt == Player.POWER_RAGE) {
                snap.rageGains.setRage(snap.rageGains.rage() + refund);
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

    private CompanionCasting() {
    }
}
