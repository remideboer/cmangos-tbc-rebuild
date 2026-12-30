package org.tbc.world.spell;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.function.BiConsumer;

import org.tbc.common.WowBuffer;
import org.tbc.world.combat.Reactives;
import org.tbc.world.entity.Creature;
import org.tbc.world.entity.GameObject;
import org.tbc.world.entity.Item;
import org.tbc.world.entity.Player;
import org.tbc.world.entity.Unit;
import org.tbc.world.map.GameMap;
import org.tbc.world.net.wow8606.Opcodes;
import org.tbc.world.net.wow8606.UpdateBuilder;
import org.tbc.world.net.wow8606.UpdateFields;
import org.tbc.world.spell.SpellEngine.SpellInfo;

/**
 * The moment a spell goes off: takes the power and the reagents, finds out who is hit, lets the effects work, and
 * tells the clients (CMaNGOS Spell::cast).
 *
 * <p>Changes when: something else has to happen at that moment, or in another order.
 * <p>Works with: {@link SpellEngine} (hands over the cast, and does the effects), {@link AreaTargets} (who is hit),
 * {@link MeleeAbility} (spells that are a blow), {@link Procs} (auras that answer), {@link CastWire} (packets in the
 * right order).
 */
final class SpellCastFinish {
    private static final int VICTORY_RUSH = 34428;

    private SpellCastFinish() {
    }

    static void finish(SpellEngine engine, Player caster, GameMap map, Unit target, SpellInfo sp, int castCount,
            SpellCastTargets targets, long nowMs, BiConsumer<Integer, byte[]> send) {
        cooldown(engine, caster, sp, nowMs);
        List<SpellMods.Used> used = engine.rules.mods.used(caster, sp.id());
        engine.satFromStandingCancel = false;
        SpellPowerCost.takePower(caster, sp, send);
        engine.rules.shots.spend(engine, caster, sp, send);
        engine.rules.endings.castDone(engine, caster, sp, send);
        Enslaving.makeRoom(engine, caster, map, sp);
        engine.rules.landsOn(target);
        land(engine, caster, map, target, sp, targets, nowMs, send, SpellCleu.sink(map, caster, target, send));
        engine.rules.mods.spend(caster, used, nowMs);
        for (GameObject struck : engine.rules.scriptTargets.objects(map, caster, sp, targets.gameObjectGuid)) {
            engine.rules.scripts.questCast(caster, map, struck, sp.id());
        }
        activate(engine, caster, map, sp, targets.gameObjectGuid);
    }

    /** SPELL_EFFECT_ACTIVATE_OBJECT, for each effect with the object it is for. */
    private static void activate(SpellEngine engine, Player caster, GameMap map, SpellInfo sp, long clicked) {
        List<SpellInfo> effects = new ArrayList<>(List.of(sp));
        List<SpellInfo> extras = engine.extraEffectsOf(sp.id());
        if (extras != null) {
            effects.addAll(extras);
        }
        for (int i = 0; i < effects.size(); i++) {
            if (effects.get(i).effect() != SpellEngine.EFFECT_ACTIVATE_OBJECT) {
                continue;
            }
            GameObject go = engine.rules.scriptTargets.object(engine, map, caster, sp, i, clicked);
            // An "Opening" effect already used the object that was clicked.
            if (go != null && !(go.guid == clicked && Locks.opens(sp))) {
                engine.rules.scripts.activate(map, caster, go, effects.get(i).misc());
            }
        }
    }

    /** Player::AddCooldown: RecoveryTime + Category/CategoryRecoveryTime. */
    static void cooldown(SpellEngine engine, Player caster, SpellInfo sp, long nowMs) {
        SpellCategories.Cooldown wait = engine.categories.forSpell(sp.id(), sp.recoveryMs());
        caster.cooldowns.add(new SpellCategories.Cooldown(sp.id(), waitMs(caster, sp, wait.recoveryMs())
                + engine.rules.traits.weaponWaitMs(caster, sp), wait.category(),
                waitMs(caster, sp, wait.categoryRecoveryMs()), wait.itemId()), nowMs);
    }

    /**
     * Stealth, Presence of Mind and the like wait from the moment they end. The client keeps their button dark until
     * SMSG_COOLDOWN_EVENT: spell id, raw player guid.
     */
    static void startWaiting(SpellEngine engine, Player caster, long nowMs) {
        for (int spell : caster.endedNow) {
            cooldown(engine, caster, engine.info(spell), nowMs);
            WowBuffer b = new WowBuffer(12);
            b.putU32(spell);
            b.putU64(caster.guid);
            caster.session.send(Opcodes.SMSG_COOLDOWN_EVENT, b.array());
        }
        caster.endedNow.clear();
    }

    private static int waitMs(Player caster, SpellInfo sp, int ms) {
        return ms <= 0 ? ms : Math.max(0, SpellMods.apply(caster, sp.id(), SpellModifiers.SPELLMOD_COOLDOWN, ms));
    }

    /** Who sees SMSG_SPELL_GO, and with which units on it. */
    @FunctionalInterface
    private interface Go {
        void shows(Unit target, int missInfo);
    }

    /** The effects and their packets. {@code toSet} reaches everyone in range, {@code send} only the caster. */
    private static void land(SpellEngine engine, Player caster, GameMap map, Unit target, SpellInfo sp,
            SpellCastTargets targets, long nowMs, BiConsumer<Integer, byte[]> send,
            BiConsumer<Integer, byte[]> toSet) {
        boolean landed = true;
        if (engine.rules.area.covers(sp.id())) {
            landOnAll(engine, caster, map, target, sp, targets, nowMs, send, toSet);
        } else {
            landed = landOne(engine, caster, map, new AreaTargets.Shot(target, AreaTargets.ALL, false), sp, targets,
                    nowMs, send, toSet, (who, miss) -> toSet.accept(Opcodes.SMSG_SPELL_GO,
                            SpellCastPackets.encodeGo(caster.guid,
                                    targets.gameObjectGuid != 0 && who == caster ? targets.gameObjectGuid : who.guid,
                                    sp.id(), nowMs, targets, miss)));
        }
        // Ritual of Summoning has the attribute of a channel, but its second spell is the channel.
        if (landed && sp.effect() != SpellEngine.EFFECT_TRIGGER_SPELL_2 && (SpellEngine.isChanneled(sp) || engine.rules.channeled(sp.id()))) {
            engine.rules.channels.start(engine, map, caster, target, sp, nowMs);
            WowBuffer bar = new WowBuffer(16);
            bar.putPackedGuid(caster.guid);
            bar.putU32(sp.id());
            bar.putU32(engine.combo.durationMs(engine, sp, caster));
            toSet.accept(Opcodes.MSG_CHANNEL_START, bar.array());
        }
    }

    /** A second spell of a channel: free, and without a cast of the client before it. */
    static void triggered(SpellEngine engine, Player caster, GameMap map, Unit target, SpellInfo sp,
            SpellCastTargets targets, long nowMs) {
        BiConsumer<Integer, byte[]> send = caster.session == null ? (op, payload) -> { } : caster.session::send;
        land(engine, caster, map, target, sp, targets, nowMs, send, SpellCleu.sink(map, caster, target, send));
    }

    /** Every unit in reach. One SMSG_SPELL_GO lists them all; the packets of each follow it. */
    private static void landOnAll(SpellEngine engine, Player caster, GameMap map, Unit target, SpellInfo sp,
            SpellCastTargets targets, long nowMs, BiConsumer<Integer, byte[]> send,
            BiConsumer<Integer, byte[]> toSet) {
        AreaTargets area = engine.rules.area;
        SpellCastTargets shown = area.shown(sp.id(), caster, target, targets);
        CastWire results = new CastWire();
        List<Long> hits = new ArrayList<>();
        Map<Long, Integer> misses = new LinkedHashMap<>();
        for (AreaTargets.Hit hit : area.of(engine, map, caster, target, sp, shown)) {
            Unit unit = hit.unit();
            int before = unit.health();
            area.land(hit, () -> landOne(engine, caster, map, new AreaTargets.Shot(unit, hit.mask(), true), sp, shown,
                    nowMs, results::own, results::toSet, (who, miss) -> {
                        if (!hit.silent() && miss == 0) {
                            hits.add(who.guid);
                        } else if (!hit.silent()) {
                            misses.put(who.guid, miss);
                        }
                    }));
            // The caller of the cast looks after the unit it was aimed at.
            if (unit instanceof Creature struck && unit.guid != targets.unitGuid) {
                engine.rules.scripts.struck(caster, struck, before, sp.id());
            }
        }
        toSet.accept(Opcodes.SMSG_SPELL_GO,
                SpellCastPackets.encodeGo(caster.guid, hits, misses, sp.id(), nowMs, shown));
        results.flush(send, toSet);
        engine.rules.triggered.partner(engine, sp.id()).ifPresent(second ->
                land(engine, caster, map, caster, second, new SpellCastTargets(), nowMs, send, toSet));
    }

    /** False when nothing of it reached the target: immune, or resisted. */
    private static boolean landOne(SpellEngine engine, Player caster, GameMap map, AreaTargets.Shot shot, SpellInfo sp,
            SpellCastTargets targets, long nowMs, BiConsumer<Integer, byte[]> send,
            BiConsumer<Integer, byte[]> toSet, Go go) {
        Unit target = shot.target();
        if (!shot.area() && engine.rules.reflection.reflects(engine, caster, target, sp, nowMs)) {
            MeleeAbility.Hit back = Reflection.shown(engine, caster, target, sp);
            go.shows(target, back.missInfo());
            if (back == MeleeAbility.Hit.REFLECT) {
                landOne(engine, caster, map, new AreaTargets.Shot(caster, AreaTargets.ALL, false), sp, targets, nowMs,
                        send, toSet, (who, miss) -> { });
            }
            return false;
        }
        MeleeAbility.Hit stopped = MeleeAbility.stopped(engine, caster, target, sp);
        boolean immune = stopped == MeleeAbility.Hit.IMMUNE;
        SpellInfo debuff = immune ? null : engine.info(engine.rules.exhaustion.broughtBy(sp.id()));
        if (debuff != null) {
            triggered(engine, caster, map, target, debuff, SpellCastTargets.unit(target.guid), nowMs);
        }
        engine.lastAbsorb = 0;
        engine.rules.resists.last(0);
        engine.rules.traits.takeCrit();
        var healsBefore = target.heals.mark();
        Unit energizeUnit = shot.unit(engine, sp.id(), 0, caster);
        PowerBars bars = PowerBars.of(energizeUnit);
        int dmg = 0;
        MeleeAbility.Hit melee = null;
        BiConsumer<Integer, byte[]> prevSend = engine.effectSend;
        GameMap prevMap = engine.effectMap;
        CastWire prevWire = engine.scriptWire;
        CastWire scripted = DummySpells.isScripted(sp.id()) ? new CastWire() : null;
        engine.scriptWire = scripted;
        engine.effectSend = scripted != null ? scripted::own : send;
        engine.effectMap = map;
        AreaTargets.Point prevAim = engine.rules.ground.aim((targets.mask & SpellCastTargets.DEST_LOCATION) == 0 ? null
                : new AreaTargets.Point(targets.destX, targets.destY, targets.destZ));
        // The client gets the packets of a triggered spell after those of the spell that triggered it.
        CastWire followUp = new CastWire();
        TriggeredSpells.Caster prevCaster = engine.rules.triggered.castBy((from, who, spell) -> {
            int absorbed = engine.lastAbsorb;
            int partly = engine.rules.resists.last();
            boolean crit = engine.rules.traits.takeCrit();
            if (from instanceof Player forced && from != caster) {
                triggered(engine, forced, map, who, spell, engine.rules.area.covers(spell.id())
                        ? new SpellCastTargets() : SpellCastTargets.unit(who.guid), nowMs);
            } else if (from != caster) {
                TriggeredSpells.land(engine, from, who, spell, nowMs);
            } else {
                land(engine, caster, map, who, spell, targets.passedOn(who.guid), nowMs,
                        followUp::own, followUp::toSet);
            }
            engine.lastAbsorb = absorbed;
            engine.rules.resists.last(partly);
            engine.rules.traits.keepCrit(crit);
            return 0;
        });
        Item enchanted = WeaponEnchants.target(caster, sp, targets);
        if (enchanted != null) {
            caster.setSpellItemTarget(enchanted);
        }
        try {
            if (stopped != null) {
                melee = stopped;
            } else if (MeleeAbility.covers(engine, sp) && MeleeAbility.hurts(engine, sp, shot)) {
                melee = MeleeAbility.strike(engine, caster, shot, sp, nowMs);
                if (sp.id() == VICTORY_RUSH) {
                    caster.reactives.spend(Reactives.VICTORY);
                }
            } else if (shot.has(0)) {
                dmg = engine.apply(caster, shot.unit(engine, sp.id(), 0, caster), sp, nowMs);
            }
            List<SpellInfo> extra = engine.extraEffectsOf(sp.id());
            if (extra != null && melee == null) {
                for (int i = 0; i < extra.size(); i++) {
                    if (!shot.has(i + 1)) {
                        continue;
                    }
                    int done = engine.apply(caster, shot.unit(engine, sp.id(), i + 1, caster), extra.get(i), nowMs);
                    // Shadowburn and the stun of Intercept do their damage in effect 2.
                    if (sp.effect() != SpellEngine.EFFECT_SCHOOL_DAMAGE
                            && extra.get(i).effect() == SpellEngine.EFFECT_SCHOOL_DAMAGE) {
                        dmg += done;
                    }
                }
            }
        } finally {
            if (enchanted != null) {
                caster.setSpellItemTarget(null);
            }
            engine.rules.triggered.castBy(prevCaster);
            engine.rules.ground.aim(prevAim);
            engine.effectSend = prevSend;
            engine.effectMap = prevMap;
            engine.scriptWire = prevWire;
        }
        boolean crit = false;
        boolean schoolMiss = shot.has(0) && sp.effect() == SpellEngine.EFFECT_SCHOOL_DAMAGE && dmg == 0 && engine.lastAbsorb == 0
                && melee == null;
        if (melee != null && !melee.landed()) {
            go.shows(target, melee.missInfo());
            MeleeAbility.publish(caster.guid, target, sp, melee, toSet);
            if (!immune && !shot.area()) {
                MeleeAbility.refund(engine, caster, sp, send);
            }
        } else if (schoolMiss) {
            go.shows(target, SpellEngine.SPELL_MISS_RESIST);
        } else {
            go.shows(target, 0);
            if (scripted != null) {
                scripted.flush(send, toSet);
            }
            if (melee != null) {
                MeleeAbility.publish(caster.guid, target, sp, melee, toSet);
                MeleeAbility.weaponProcs(engine, caster, map, target, sp, nowMs, send);
            } else if (dmg > 0 || engine.lastAbsorb > 0) {
                crit = engine.rules.traits.takeCrit();
                toSet.accept(Opcodes.SMSG_SPELLNONMELEEDAMAGELOG, SpellCastPackets.encodeDamageLog(target.guid,
                        caster.guid, sp, dmg, engine.lastAbsorb, engine.rules.resists.last(), 0, crit));
                if (crit && engine.rules.traits.ranged(sp.id())) {
                    caster.reactives.landedCrit(nowMs);
                }
                var hp = UpdateBuilder.maybeCompress(UpdateBuilder.values(target, UpdateFields.UNIT_FIELD_HEALTH));
                toSet.accept(hp.opcode(), hp.payload());
            }
            ShadowWordDeath.landed(engine, caster, target, sp.id(), dmg + engine.lastAbsorb, nowMs);
            Judgement.landed(engine, caster, sp.id(), melee != null ? melee.damage() : dmg, nowMs);
            int healed = target.heals.since(healsBefore);
            boolean critical = target.heals.critSince(healsBefore);
            engine.rules.watchers.landed(engine, caster, map, target, sp, nowMs, send);
            Aftermath.landed(engine, caster, map, target, sp, nowMs, send);
            engine.rules.damageThreat.landed(caster, target, sp);
            if (scripted == null && healed > 0) {
                toSet.accept(Opcodes.SMSG_SPELLHEALLOG,
                        SpellCastPackets.encodeHealLog(target.guid, caster.guid, sp.id(), healed, critical));
                var hp = UpdateBuilder.maybeCompress(UpdateBuilder.values(target, UpdateFields.UNIT_FIELD_HEALTH));
                toSet.accept(hp.opcode(), hp.payload());
            }
            if (sp.effect() == SpellEngine.EFFECT_ENERGIZE || sp.effect() == SpellEngine.EFFECT_ENERGIZE_PCT) {
                int gained = bars.gained(sp.misc());
                if (gained > 0) {
                    toSet.accept(Opcodes.SMSG_SPELLENERGIZELOG,
                            SpellCastPackets.encodeEnergizeLog(energizeUnit.guid, caster.guid, sp.id(), sp.misc(), gained));
                }
            }
            bars.send(toSet);
            if (shot.has(0) && (sp.effect() == SpellEngine.EFFECT_APPLY_AURA
                    || AuraLanding.APPLY_AREA_AURA_EFFECTS.contains(sp.effect()))) {
                Unit auraUnit = shot.unit(engine, sp.id(), 0, caster);
                int dur = engine.rules.permanent(caster, auraUnit, sp) ? 0 : engine.combo.durationMs(engine, sp, caster);
                AuraSlots.sendApply(auraUnit, caster, sp.id(), dur, dur, send);
                AuraStatPackets.send(auraUnit, sp, send);
                List<SpellInfo> extras = engine.extraEffectsOf(sp.id());
                if (extras != null) {
                    for (int i = 0; i < extras.size(); i++) {
                        AuraStatPackets.send(
                                shot.unit(engine, sp.id(), i + 1, caster), extras.get(i), send);
                    }
                }
                if (engine.satFromStandingCancel) {
                    var sit = UpdateBuilder.maybeCompress(
                            UpdateBuilder.values(target, UpdateFields.UNIT_FIELD_BYTES_1));
                    send.accept(sit.opcode(), sit.payload());
                }
            } else {
                sendExtraAura(engine, caster, shot, sp, send);
            }
        }
        followUp.flush(send, toSet);
        if (Judgement.isSeal(sp.id()) || Judgement.isJudgement(sp.id())) {
            var state = UpdateBuilder.maybeCompress(
                    UpdateBuilder.values(caster, UpdateFields.UNIT_FIELD_AURASTATE));
            send.accept(state.opcode(), state.payload());
        }
        engine.combo.consume(caster, sp, schoolMiss || melee != null && !melee.landed());
        if (melee != null) {
            MeleeAbility.react(caster, target, melee, nowMs);
        }
        Procs.Blow blow = blow(engine, caster, target, sp, melee, schoolMiss, new Done(dmg, engine.lastAbsorb,
                target.heals.since(healsBefore), target.heals.gainedSince(healsBefore), crit, target.heals.critSince(healsBefore)),
                prevCaster != null);
        if (blow != null) {
            engine.rules.procs.fire(engine, map, blow, nowMs);
        }
        engine.rules.scripts.questCast(caster, map, target, sp.id());
        return stopped == null;
    }

    private record Done(int damage, int absorbed, int healed, int gained, boolean crit, boolean healCrit) {
    }

    /** What talents and trinkets may answer. A potion or another item without a class family sets off nothing. */
    private static Procs.Blow blow(SpellEngine engine, Player caster, Unit target, SpellInfo sp,
            MeleeAbility.Hit melee, boolean missed, Done done, boolean second) {
        if (target == caster && engine.rules.auraTargets.harmful(sp.id())) {
            return null;
        }
        if (engine.rules.of(sp.id()).family() == 0 && !caster.spells.contains(sp.id())) {
            return null;
        }
        if (melee != null || missed) {
            return Procs.strike(engine, caster, target, sp, melee != null ? melee
                    : MeleeAbility.Hit.RESIST, second);
        }
        if (done.healed() > 0) {
            return Procs.help(engine, caster, target, sp, done.healed(), done.gained(), done.healCrit(), second);
        }
        return target == caster || engine.rules.friendly(caster, target)
                ? Procs.help(engine, caster, target, sp, 0, 0, false, second)
                : Procs.harm(engine, caster, target, sp, done.damage(), done.absorbed(), done.crit(), second);
    }

    /** spell_template Slice and Dice: the haste aura is effect 2, aimed at the caster. */
    private static void sendExtraAura(SpellEngine engine, Player caster, AreaTargets.Shot shot, SpellInfo sp,
            BiConsumer<Integer, byte[]> send) {
        List<SpellInfo> extras = engine.extraEffectsOf(sp.id());
        if (extras == null) {
            return;
        }
        for (int i = 0; i < extras.size(); i++) {
            SpellInfo extra = extras.get(i);
            if (!shot.has(i + 1) || extra.effect() != SpellEngine.EFFECT_APPLY_AURA
                    && !AuraLanding.APPLY_AREA_AURA_EFFECTS.contains(extra.effect())) {
                continue;
            }
            Unit who = shot.unit(engine, sp.id(), i + 1, caster);
            int dur = engine.rules.permanent(caster, who, extra) ? 0 : engine.combo.durationMs(engine, extra, caster);
            AuraSlots.sendApply(who, caster, extra.id(), dur, dur, send);
            AuraStatPackets.send(who, extra, send);
        }
    }
}
