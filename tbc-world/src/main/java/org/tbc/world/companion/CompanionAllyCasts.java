package org.tbc.world.companion;

import org.tbc.world.ai.MotionMaster;
import org.tbc.world.combat.MeleeReach;
import org.tbc.world.entity.Creature;
import org.tbc.world.entity.Player;
import org.tbc.world.entity.Unit;
import org.tbc.world.map.GameMap;
import org.tbc.world.net.wow8606.Opcodes;
import org.tbc.world.net.wow8606.UpdateBuilder;
import org.tbc.world.net.wow8606.UpdateFields;
import org.tbc.world.spell.AuraSlots;
import org.tbc.world.spell.AuraStatPackets;
import org.tbc.world.spell.SpellCastPackets;
import org.tbc.world.spell.SpellCastTargets;
import org.tbc.world.spell.SpellInfo;
import org.tbc.world.spell.SpellLosRules;
import org.tbc.world.world.CompanionBlows;
import org.tbc.world.world.World;

import java.util.List;
import java.util.Objects;

/**
 * Casts the heals and buffs of a companion on its friends, by itself or on the order of its owner.
 *
 * <p>Changes when: the course of a cast on a friend changes. Who needs a heal or a buff is decided in
 * {@link CompanionHealPolicy} and {@link CompanionBuffPolicy}.
 */
public final class CompanionAllyCasts {
    /** Heal, HoT or beneficial buff. Hostile casts stay on the prey path. */
    static boolean isFriendlyCast(SpellInfo sp) {
        return sp != null && (CompanionSpellAuras.isHealEffect(sp.effect()) || CompanionSpellAuras.appliesFriendlyAura(sp));
    }

    /**
     * Cast one missing buff on self, the owner, another companion, or a same-subgroup player.
     * Heals already had their chance this tick.
     */
    static boolean tryStartAllyBuff(World world, Player owner, Creature body) {
        Companion companion = owner.companion;
        if (companion.castCooldownMs > 0 || owner.session == null || companion.isCasting()) {
            return false;
        }
        var tool = org.tbc.world.companion.role.CompanionActionSelector.decideTool(world, owner, body);
        if (tool.isPresent()) {
            startAllyCast(world, owner, body, body, new CompanionSpellChoice.AutoCastChoice(tool.get().id(), tool.get(), false));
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
                new CompanionSpellChoice.AutoCastChoice(picked.spell().id(), picked.spell(), false));
        return true;
    }

    /** The player ordered a spell for a friend. An order waits for the global cooldown, not for range or mana. */
    static boolean tryStartOrderedAllyCast(World world, Player owner, Creature body) {
        Companion companion = owner.companion;
        int spellId = companion.requestedSpellId();
        if (spellId == 0 || companion.castCooldownMs > 0 || owner.session == null) {
            return false;
        }
        Unit ally = CompanionTargets.resolveCastUnit(world, owner, body, companion.requestedSpellTarget());
        if (ally == null || !CompanionOrders.friend(owner, ally)) {
            return false;
        }
        companion.clearRequestedSpell();
        if (CompanionOrders.refused(world, owner, spellId, ally)
                || castBlockedByWall(world, body, ally, spellId)) {
            return false;
        }
        startAllyCast(world, owner, body, ally, new CompanionSpellChoice.AutoCastChoice(spellId, world.spells.catalog.info(spellId), true));
        return true;
    }

    /**
     * CMaNGOS PetAI positive autocast: heal injured self / owner / group when an EFFECT_HEAL
     * spell is enabled on the bar.
     */
    static boolean tryStartAllyHeal(World world, Player owner, Creature body) {
        Companion companion = owner.companion;
        if (companion.castCooldownMs > 0 || owner.session == null || companion.isCasting()) {
            return false;
        }
        var action = org.tbc.world.companion.role.CompanionActionSelector.decideHeal(world, owner, body);
        if (action.isEmpty()) {
            return false;
        }
        var a = action.get();
        Unit ally = CompanionTargets.resolveCastUnit(world, owner, body, a.targetGuid());
        if (ally == null || !ally.alive() || castBlockedByWall(world, body, ally, a.spellId())) {
            return false;
        }
        startAllyCast(world, owner, body, ally, new CompanionSpellChoice.AutoCastChoice(a.spellId(), a.spell(), false));
        return true;
    }

    /**
     * CMaNGOS Spell::CheckCast SPELL_FAILED_LINE_OF_SIGHT for a pet cast: the companion must see
     * its target through the vmaps unless the spell has AttributesEx2 IGNORE_LOS. Self is always seen.
     */
    static boolean castBlockedByWall(World world, Creature body, Unit target, int spellId) {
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

    /** A spell that needs no choice of a friend: Fade. */
    static void startOnItself(World world, Player owner, Creature body, SpellInfo sp) {
        startOn(world, owner, body, body, sp);
    }

    static void startOn(World world, Player owner, Creature body, Unit friend, SpellInfo sp) {
        startAllyCast(world, owner, body, friend, new CompanionSpellChoice.AutoCastChoice(sp.id(), sp, false));
    }

    private static void startAllyCast(World world, Player owner, Creature body, Unit ally,
            CompanionSpellChoice.AutoCastChoice choice) {
        CompanionChannel.stop(world, body);
        HealerPlace.halt(world, owner, body);
        Companion companion = owner.companion;
        Player snap = companion.snapshot();
        int spellId = choice.spellId();
        SpellInfo sp = choice.spell();
        int spent = CompanionPower.takePowerSpent(snap, sp);
        CompanionPower.mirrorSpentPowerToBody(world, owner, body, snap, sp);
        if (ally != body) {
            float o = MeleeReach.angleTo(body.x, body.y, ally.x, ally.y);
            body.relocate(body.x, body.y, body.z, o);
            CompanionViewers.broadcastMove(world, owner, body, MotionMaster.monsterMoveFacingAngle(body, o, CompanionCasting.FACING_SPLINE_ID));
        }

        SpellCastTargets targets = new SpellCastTargets();
        targets.mask = SpellCastTargets.UNIT;
        targets.unitGuid = ally.guid;
        int castMs = world.spells.rules.traits.castMs(body, sp);
        byte[] start = SpellCastPackets.encodeStart(owner.pet.guid, spellId, 0, castMs, targets);
        CompanionViewers.sendToAllyViewers(world, owner, body, ally, Opcodes.SMSG_SPELL_START, start);
        if (castMs <= 0) {
            finishHealCast(world, owner, body, ally, spellId, sp);
            companion.castCooldownMs = CompanionCasting.AUTO_CAST_GCD_MS;
            return;
        }
        companion.beginCast(spellId, ally.guid, castMs, spent);
    }

    static void updatePendingAllyCast(World world, Player owner, Creature body, Unit ally,
            SpellInfo pendingSp, int diff) {
        Companion companion = owner.companion;
        if (ally == null || !ally.alive() || ally.guid != companion.pendingTargetGuid()) {
            CompanionCasting.interruptPendingCast(world, owner, body, ally instanceof Creature c ? c : null);
            return;
        }
        float range = Math.max(5f, pendingSp.maxRange());
        float dx = ally.x - body.x;
        float dy = ally.y - body.y;
        if (dx * dx + dy * dy > range * range * 1.1f) {
            CompanionCasting.interruptPendingCast(world, owner, body, ally instanceof Creature c ? c : null);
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
        finishHealCast(world, owner, body, ally, spellId, sp);
        companion.castCooldownMs = CompanionCasting.AUTO_CAST_GCD_MS;
    }

    private static void finishHealCast(World world, Player owner, Creature body, Unit ally,
            int spellId, SpellInfo sp) {
        var viewers = CompanionViewers.allyViewers(world, owner, body, ally);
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
            CompanionCasting.finishArea(world, owner, body, ally, sp, SpellCastTargets.unit(ally.guid));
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
        List<SpellInfo> extras = Objects.requireNonNullElse(world.spells.catalog.extraEffectsOf(spellId), List.of());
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
        if (CompanionSpellAuras.appliesFriendlyAura(sp) || ally.hasAura(spellId)
                && (CompanionSpellAuras.isAuraEffect(sp.effect()) || extras.stream().anyMatch(e -> CompanionSpellAuras.isAuraEffect(e.effect())))) {
            int dur = sp.durationMs() > 0 ? sp.durationMs() : 0;
            AuraSlots.sendApply(ally, body, spellId, dur, dur, send);
            AuraStatPackets.send(ally, sp, send);
            extras.forEach(extra -> AuraStatPackets.send(ally, extra, send));
        }
        CompanionBlows.healed(world, world.mapOf(body), body, ally, sp, healed, ally.heals.gainedSince(healsBefore),
                ally.heals.critSince(healsBefore));
    }

    private CompanionAllyCasts() {
    }
}
