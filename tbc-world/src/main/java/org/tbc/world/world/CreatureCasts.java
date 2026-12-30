package org.tbc.world.world;

import org.tbc.common.WowBuffer;
import org.tbc.world.ai.DbScriptStore;
import org.tbc.world.ai.EventAi;
import org.tbc.world.combat.CombatPackets;
import org.tbc.world.combat.MeleeReach;
import org.tbc.world.content.ItemTemplate;
import org.tbc.world.dbscript.BroadcastText;
import org.tbc.world.dbscript.DbScriptData;
import org.tbc.world.dbscript.DbScripts;
import org.tbc.world.dbscript.EventAiCommands;
import org.tbc.world.dbscript.MoveCommands;
import org.tbc.world.dbscript.NpcChat;
import org.tbc.world.dbscript.SpawnCommands;
import org.tbc.world.entity.Creature;
import org.tbc.world.entity.Player;
import org.tbc.world.entity.Unit;
import org.tbc.world.map.GameMap;
import org.tbc.world.net.wow8606.Opcodes;
import org.tbc.world.net.wow8606.UpdateBuilder;
import org.tbc.world.net.wow8606.UpdateFields;
import org.tbc.world.spell.AreaTargets;
import org.tbc.world.spell.AuraSlots;
import org.tbc.world.spell.MeleeAbility;
import org.tbc.world.spell.NpcCast;
import org.tbc.world.spell.SpellCastPackets;
import org.tbc.world.spell.SpellCastTargets;
import org.tbc.world.spell.SpellDestinations;
import org.tbc.world.spell.Procs;
import org.tbc.world.spell.SpellEngine;
import org.tbc.world.spell.SpellInfo;
import org.tbc.world.spell.Totems;
import org.tbc.world.spell.TriggeredSpells;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.concurrent.ThreadLocalRandom;
import java.util.function.BiConsumer;
import java.util.stream.Stream;

/**
 * What the AI of a creature does to the world around it: it casts, speaks, picks a target, calls for others, or
 * leaves. The AI decides, this class carries it out.
 *
 * <p>Changes when: a creature learns a new action, or a cast of a creature has other conditions.
 * <p>Works with: {@link EventAi} and {@code ScriptedStance} (decide what to do), {@link NpcCastCheck} (whether the
 * cast is possible), {@link SpellEngine} (does the spell), {@link AreaTargets} (whom an area spell hits),
 * {@link CreatureSenses} (who is near and in need).
 */
public final class CreatureCasts implements EventAi.SpellCast {
    /** SharedDefines.h: school damage and the weapon damage effects. */
    private static final Set<Integer> DAMAGE_EFFECTS = Set.of(2, 17, 31, 58, 121);
    /**
     * SpellAuraDefines.h auras that go to an enemy: periodic damage, confuse, charm, fear, taunt, stun, root,
     * silence, slow, pacify, disarm, leech.
     */
    private static final Set<Integer> ENEMY_AURAS = Set.of(3, 5, 6, 7, 11, 12, 25, 26, 27, 33, 53, 60, 64, 67, 89);

    private static final int POWER_MANA = 0;

    private final World world;
    private final GameMap map;

    public CreatureCasts(World world, GameMap map) {
        this.world = world;
        this.map = map;
    }

    @Override
    public void cast(Creature c, Unit target, int spell) {
        world.sendEventAiCast(map, c, target, spell);
    }

    @Override
    public EventAi.CastResult tryCast(Creature c, Unit target, int spell) {
        EventAi.CastResult result = NpcCastCheck.check(world, c, target == null ? c : target, spell);
        if (result == EventAi.CastResult.OK) {
            SpellInfo sp = world.spells.catalog.info(spell);
            if (sp != null && sp.castTimeMs() > 0) {
                NpcCastBar.start(world, map, c, target, spell, world.spells.rules.traits.castMs(c, sp));
            } else {
                NpcCastCheck.pay(world, map, c, spell);
                cast(c, target, spell);
            }
        }
        return result;
    }

    @Override
    public boolean prevented(Creature c, int spell) {
        return NpcCastCheck.prevented(world, c, spell);
    }

    @Override
    public int manaCost(Creature c, int spell) {
        return NpcCastCheck.cost(world, c, world.spells.catalog.info(spell));
    }

    @Override
    public float minRange(int spell) {
        return world.spells.rules.npc.of(spell).minRange();
    }

    /** UnitAI::DoSelectLowestHpFriendly: creatures only, in a fight, that miss more than {@code missing}. */
    @Override
    public Unit woundedFriend(Creature c, double radius, int missing, boolean percent, boolean butNotSelf) {
        Unit worst = null;
        float most = missing;
        for (Creature friend : map.nearbyCreatures(c, radius + CreatureSenses.REACH_SEARCH)) {
            float lost = friend.maxHealth() - friend.health();
            if (percent) {
                lost = lost * 100f / friend.maxHealth();
            }
            if (lost > most && friend.inCombat && !(friend == c && butNotSelf) && CreatureSenses.assists(world, c, friend)
                    && c.distance2d(friend) <= radius + c.getFloat(UpdateFields.UNIT_FIELD_COMBATREACH)
                    + friend.getFloat(UpdateFields.UNIT_FIELD_COMBATREACH)) {
                worst = friend;
                most = lost;
            }
        }
        return worst;
    }

    @Override
    public void melee(Creature c, Unit victim, boolean on) {
        Broadcaster.nearby(map, c, GameMap.VISIBILITY, on ? Opcodes.SMSG_ATTACKSTART : Opcodes.SMSG_ATTACKSTOP,
                on ? CombatPackets.encodeAttackStart(c.guid, victim.guid)
                        : CombatPackets.encodeAttackStop(c.guid, victim.guid, false));
    }

    @Override
    public boolean excludesCaster(int spell) {
        return world.spells.rules.npc.of(spell).excludesCaster();
    }

    @Override
    public boolean act(Creature c, Unit target, EventAi.Action a) {
        return switch (a.type()) {
            case EventAi.ACTION_ATTACK_START -> Reinforcements.attack(world, c, target);
            case EventAi.ACTION_CALL_FOR_HELP -> Reinforcements.callForHelp(world, map, c, a.param1());
            case EventAi.ACTION_ZONE_COMBAT_PULSE -> Reinforcements.zonePulse(world, map, c);
            case EventAi.ACTION_SPAWN, EventAi.ACTION_SUMMON_ID -> ScriptedSummons.call(world, map, c, target, a);
            case EventAi.ACTION_DESPAWN_GUARDIANS -> SpawnCommands.dismissSummons(world, map, c, a.param1());
            default -> EventAiCommands.run(world, map, c, target, a);
        };
    }

    @Override
    public boolean casting(Unit u) {
        return CreatureSenses.casting(world, u);
    }

    @Override
    public Unit heldFriend(Creature c, double radius) {
        return CreatureSenses.heldFriend(world, map, c, radius);
    }

    @Override
    public Unit friendWithout(Creature c, int spellId, boolean inCombat) {
        return CreatureSenses.friendWithout(world, map, c, spellId, inCombat);
    }

    @Override
    public Unit hatedWithin(Creature c, int min, int max) {
        return CreatureSenses.hatedWithin(world, map, c, min, max);
    }

    @Override
    public Unit related(Creature c, Unit invoker, int targetType) {
        return CreatureSenses.related(world, map, c, invoker, targetType);
    }

    @Override
    public boolean conditionMet(int id, Unit target, Creature c) {
        return DbScripts.met(world, map, id, CreatureSenses.related(world, map, c, target, EventAi.TARGET_INVOKER_OWNER), c);
    }

    @Override
    public boolean hostile(Creature c, Unit who) {
        return world.factions.isHostile(c, who);
    }

    @Override
    public void say(Creature c, Unit target, int textId) {
        BroadcastText text = world.objectMgr.dbScriptData.text(textId);
        if (text != null) {
            say(c, target, text);
        }
    }

    public void say(Creature c, Unit target, BroadcastText text) {
        NpcChat.speak(world, map, c, target, text);
    }

    @Override
    public void sayTemplate(Creature c, Unit target, int templateId) {
        say(c, target, world.objectMgr.dbScriptData.pickTemplate(DbScriptData.TEMPLATE_TEXT, templateId));
    }

    /** A negative id is a group of relays, one of which runs. */
    @Override
    public void relay(Creature c, Unit source, int relayId) {
        int id = relayId >= 0 ? relayId
                : world.objectMgr.dbScriptData.pickTemplate(DbScriptData.TEMPLATE_RELAY, -relayId);
        DbScripts.start(world, map, DbScriptStore.RELAY, id, source, c);
    }

    @Override
    public void throwAiEvent(Creature c, int type, int radius, Unit invoker) {
        AiEvents.around(world, map, c, type, radius, invoker);
    }

    @Override
    public boolean flee(Creature c) {
        return Fleeing.panic(world, c);
    }

    @Override
    public void despawn(Creature c, int delayMs) {
        SpawnCommands.forcedDespawn(world, map, c, delayMs);
    }

    /** Creature::SelectAttackingTarget on the threat list. */
    @Override
    public Unit pick(Creature c, Unit victim, int targetType) {
        List<Unit> hated = new ArrayList<>(CreatureSenses.hated(world, map, c));
        if (targetType == EventAi.TARGET_HOSTILE_RANDOM_MANA) {
            hated.removeIf(u -> u.getInt(UpdateFields.UNIT_FIELD_BYTES_0) >>> 24 != POWER_MANA || u.maxPower() <= 0);
            return hated.isEmpty() ? null : hated.get(ThreadLocalRandom.current().nextInt(hated.size()));
        }
        if (targetType == EventAi.TARGET_HOSTILE_FARTHEST) {
            return hated.stream().filter(u -> !MeleeReach.canReachWithMeleeAttack(c, u))
                    .max(Comparator.comparingDouble(c::distance2d)).orElse(null);
        }
        if (targetType == EventAi.TARGET_HOSTILE_LAST_AGGRO) {
            return hated.isEmpty() ? victim : hated.getLast();
        }
        if (targetType == EventAi.TARGET_HOSTILE_RANDOM_PLAYER || targetType == EventAi.TARGET_HOSTILE_RANDOM_NOT_TOP_PLAYER) {
            hated.removeIf(u -> !(u instanceof Player));
        }
        if (targetType == EventAi.TARGET_HOSTILE_RANDOM || targetType == EventAi.TARGET_HOSTILE_RANDOM_PLAYER) {
            return hated.isEmpty() ? victim : hated.get(ThreadLocalRandom.current().nextInt(hated.size()));
        }
        hated.remove(victim);
        if (hated.isEmpty()) {
            return null;
        }
        return targetType == EventAi.TARGET_HOSTILE_SECOND_AGGRO ? hated.getFirst()
                : hated.get(ThreadLocalRandom.current().nextInt(hated.size()));
    }

    /** A cast that hits every player and companion around the creature. */
    public void castAround(Creature c, double range, int spell) {
        if (world.spells.rules.area.covers(spell)) {
            cast(c, c, spell);
            return;
        }
        for (Player p : map.nearbyPlayers(c, range)) {
            if (p.alive() && !p.ghost) {
                cast(c, p, spell);
            }
        }
        for (Creature pet : map.controlledPets()) {
            if (pet.alive() && pet.playerControlledPet && pet.distance2d(c) <= range) {
                cast(c, pet, spell);
            }
        }
    }

    /** {@link #castAround} of its own accord: not silenced, and paid with its mana. */
    public boolean tryCastAround(Creature c, double range, int spell) {
        if (NpcCastCheck.check(world, c, c, spell) != EventAi.CastResult.OK) {
            return false;
        }
        NpcCastCheck.pay(world, map, c, spell);
        castAround(c, range, spell);
        return true;
    }

    /** InterruptNonMeleeSpells. */
    public void stopCasting(Creature c) {
        NpcCastBar.stop(world, map, c);
    }

    public void removeAura(Creature c, int spell) {
        org.tbc.world.dbscript.UnitCommands.removeAura(world, map, c, spell);
    }

    /** ScriptedAI::SetEquipmentSlots: item ids for main hand and off hand; 0 leaves the hand empty. */
    public void equip(Creature c, int mainHand, int offHand) {
        int[] hands = {mainHand, offHand};
        for (int i = 0; i < hands.length; i++) {
            ItemTemplate item = world.objectMgr.item(hands[i]);
            if (item == null) {
                c.clearVirtualItem(i);
            } else {
                c.setVirtualItem(i, item.displayId, item.itemClass, item.subClass, item.unk, item.material,
                        item.inventoryType, item.sheath);
            }
        }
        show(c, UpdateFields.UNIT_VIRTUAL_ITEM_SLOT_DISPLAY, UpdateFields.UNIT_VIRTUAL_ITEM_SLOT_DISPLAY + 1,
                UpdateFields.UNIT_VIRTUAL_ITEM_INFO, UpdateFields.UNIT_VIRTUAL_ITEM_INFO + 1,
                UpdateFields.UNIT_VIRTUAL_ITEM_INFO + 2, UpdateFields.UNIT_VIRTUAL_ITEM_INFO + 3);
    }

    /** The weapons of the creature's template again. */
    public void equipDefault(Creature c) {
        int[] set = world.objectMgr.equipmentItems.get(world.objectMgr.equipmentByEntry.getOrDefault(c.entry, 0));
        equip(c, set == null ? 0 : set[0], set == null ? 0 : set[1]);
    }

    public void show(Creature c, int... fields) {
        var pkt = UpdateBuilder.maybeCompress(UpdateBuilder.values(c, fields));
        Broadcaster.nearby(map, c, GameMap.VISIBILITY, pkt.opcode(), pkt.payload());
    }

    /** SMSG_EMOTE: a one-shot emote. */
    public void emote(Creature c, int emote) {
        WowBuffer b = new WowBuffer(12);
        b.putU32(emote);
        b.putU64(c.guid);
        Broadcaster.nearby(map, c, GameMap.VISIBILITY, Opcodes.SMSG_EMOTE, b.array());
    }

    /** Unit::SetFacingToObject. */
    public void face(Creature c, Unit at) {
        MoveCommands.face(map, c, (float) Math.atan2(at.y - c.y, at.x - c.x));
    }

    public void attack(Creature c, Unit target) {
        Reinforcements.attack(world, c, target);
    }

    /** SetInCombatWithZone and AttackClosestEnemy. */
    public void joinZoneCombat(Creature c) {
        Reinforcements.zonePulse(world, map, c);
    }

    /** After a scene: to its victim again. */
    public void chaseVictim(Creature c) {
        Unit victim = world.maps.unitByGuid(map, c.victim);
        if (c.chases() && victim != null) {
            c.motion.moveChase(victim);
        }
    }

    /** It walks no more to its victim and does not hit it, but keeps it: UnitAI::SetCombatMovement and SetMeleeEnabled. */
    public void standAside(Creature c) {
        Unit victim = world.maps.unitByGuid(map, c.victim);
        if (victim != null && c.strikes()) {
            melee(c, victim, false);
        }
        c.combatMovement = false;
        c.meleeEnabled = false;
        MoveCommands.halt(world, map, c);
    }

    public void takePartAgain(Creature c, boolean moves, boolean strikes) {
        c.combatMovement = moves;
        c.meleeEnabled = strikes;
        Unit victim = world.maps.unitByGuid(map, c.victim);
        if (c.inCombat && victim != null && c.strikes()) {
            melee(c, victim, true);
        }
        chaseVictim(c);
    }

    public void walkTo(Creature c, float x, float y, float z) {
        c.motion.movePoint(x, y, z, Float.NaN, UpdateBuilder.RUN);
        c.nextUpdateMs = 0;
    }

    /** What it does with its body: Unit.UNIT_STAND_STATE_*. */
    public void pose(Creature c, int standState) {
        c.posture.applyStandState(standState);
        show(c, UpdateFields.UNIT_FIELD_BYTES_1);
    }

    public void playDead(Creature c, int sound) {
        PlayDead.lieDown(world, map, c, sound);
    }

    public void stopPlayingDead(Creature c) {
        PlayDead.fightOn(world, map, c);
    }

    public GameMap map() {
        return map;
    }

    static void send(World world, GameMap m, Unit cr, Unit t, int spell) {
        send(world, m, cr, t, spell, world.spells.catalog.info(spell), true);
    }

    /** The end of a cast bar: SMSG_SPELL_START went out at its beginning. */
    static void finish(World world, GameMap m, Unit cr, Unit t, int spell) {
        send(world, m, cr, t, spell, world.spells.catalog.info(spell), false);
    }

    /** An area spell at the spot that {@code at} names. */
    static void aimed(World world, GameMap m, Unit cr, Unit t, int spell, SpellCastTargets at) {
        send(world, m, cr, t, spell, world.spells.catalog.info(spell), true, at);
    }

    /** What an aura of {@code cr} casts when it strikes or is struck, such as Thrash. */
    public static void answer(World world, GameMap m, Creature cr, Unit t, int spell) {
        send(world, m, cr, t, spell, world.spells.catalog.info(spell), false);
    }

    /** A spell of a companion that reaches more than one unit, or that of a trap that it laid down. */
    public static void area(World world, GameMap m, Creature owner, Unit prey, SpellInfo spell, SpellCastTargets at) {
        send(world, m, owner, prey, spell.id(), spell, false, at);
    }

    /** {@code spell} with an amount of its own, without a cast bar. */
    static void triggered(World world, GameMap m, Unit cr, Unit t, SpellInfo spell) {
        send(world, m, cr, t, spell.id(), spell, false);
    }

    private static void send(World world, GameMap m, Unit cr, Unit t, int spell, SpellInfo info,
                             boolean showStart) {
        send(world, m, cr, t, spell, info, showStart, new SpellCastTargets());
    }

    private static void send(World world, GameMap m, Unit cr, Unit t, int spell, SpellInfo info,
                             boolean showStart, SpellCastTargets at) {
        SpellEngine spells = world.spells;
        if (cr instanceof Creature caster) {
            spells.rules.endings.castBy(spells, caster, spell,
                    Broadcaster.nearbyAndSelfSink(m, cr, GameMap.VISIBILITY));
        }
        Unit target = t == null ? implicitTarget(world, m, cr, info) : t;
        target = spells.rules.scriptTargets.aim(m, cr, info, target);
        if (target == null) {
            return;
        }
        boolean area = info != null && spells.rules.area.covers(spell);
        Unit meant = target;
        target = area ? target : Totems.magnet(spells, cr, target, info);
        Unit foe = target != cr ? target : cr instanceof Creature c ? world.maps.unitByGuid(m, c.victim) : null;
        List<AreaTargets.Hit> hits = !area ? List.of() : spells.rules.area.of(spells, m, cr,
                target == cr && foe != null && spells.rules.auraTargets.harmful(spell) ? foe : target, info, at);
        Unit hit = !area ? spells.rules.auraTargets.unitFor(spell, 0, cr, target, foe)
                : hits.stream().filter(h -> !h.silent()).map(AreaTargets.Hit::unit).findFirst().orElse(cr);
        // SpellCastTargets::setUnitTarget. The client launches a missile only at what the target block names.
        SpellCastTargets aim = at.mask != 0 ? at : SpellCastTargets.unit(!area && hit != cr ? hit.guid : target.guid);
        SpellCastTargets shown = area ? spells.rules.area.shown(spell, cr, target, aim) : aim;
        List<TriggeredSpells.Later> more = spells.rules.triggered.collect(
                () -> land(world, m, cr, hit, foe, spell, info, showStart, hits, shown));
        if (target != meant) {
            Totems.spent(target);
        }
        List<Unit> units = area ? reached(hits) : List.of(hit);
        units.forEach(unit -> SpellHits.landed(world, m, cr, unit, spell));
        SpellHits.sent(world, m, cr, hit, spell);
        for (TriggeredSpells.Later next : more) {
            if (next.from().alive() && next.target().alive()) {
                send(world, m, next.from(), next.target(), next.spell().id(), next.spell(), false);
            }
            // A player whom the creature made cast, such as the Lightning Prod of the Coilskar Wranglers.
            if (next.from() instanceof Player p && cr instanceof Creature killer && !p.alive()) {
                MeleeHitService.playerDied(world, m, killer, p);
            }
        }
    }

    private static List<Unit> reached(List<AreaTargets.Hit> hits) {
        return hits.stream().filter(h -> !h.silent()).map(AreaTargets.Hit::unit).toList();
    }

    /** {@code hits} holds everyone an area spell reaches, and is empty for a spell with one target. */
    private static void land(World world, GameMap m, Unit cr, Unit target, Unit foe, int spell,
                             SpellInfo info, boolean showStart, List<AreaTargets.Hit> hits,
                             SpellCastTargets tgt) {
        SpellEngine spells = world.spells;
        boolean area = info != null && spells.rules.area.covers(spell);
        List<Unit> units = area ? reached(hits) : List.of(target);
        byte[] start = SpellCastPackets.encodeStart(cr.guid, spell, 1, tgt);
        var healsBefore = units.stream().map(u -> u.heals.mark()).toList();
        List<Unit> living = Stream.concat(units.stream(), Stream.of(target, cr, foe)).filter(Objects::nonNull)
               .distinct().filter(Unit::alive).toList();
        List<SheetDiff> sheets = Stream.concat(Stream.of(target), living.stream()).distinct().map(SheetDiff::of).toList();
        Map<Unit, NpcCast.Landed> reached = info == null ? Map.of()
                : NpcCast.apply(spells, m, cr, target, foe, info, hits, world.nowMs());
        if (cr instanceof Creature npc && !npc.playerControlledPet && spells.rules.channeled(spell)) {
            NpcChannel.start(world, m, npc, target, info);
        }
        teleport(world, m, target, info);
        byte[] go = NpcCast.encodeGo(cr.guid, units, reached, spell, world.nowMs(), tgt);
        BiConsumer<Integer, byte[]> toSet = (op, payload) -> Broadcaster.messageToSet(
                m, cr, target, GameMap.VISIBILITY, op, payload, world.maps::playerByGuid);
        if (showStart) {
            toSet.accept(Opcodes.SMSG_SPELL_START, start);
        }
        toSet.accept(Opcodes.SMSG_SPELL_GO, go);
        for (int i = 0; i < units.size(); i++) {
            int healed = units.get(i).heals.since(healsBefore.get(i));
            if (healed > 0) {
                toSet.accept(Opcodes.SMSG_SPELLHEALLOG,
                        SpellCastPackets.encodeHealLog(units.get(i).guid, cr.guid, spell, healed,
                                units.get(i).heals.critSince(healsBefore.get(i))));
                if (units.get(i) instanceof Player p && p.alive()) {
                    spells.rules.procs.fire(spells, m, Procs.help(spells, cr, p, info, healed,
                            p.heals.gainedSince(healsBefore.get(i)), false, false), world.nowMs());
                }
            }
        }
        reached.forEach((unit, landed) -> {
            if (landed.blow() != null && landed.blow().reflected()) {
                return;
            }
            if (landed.blow() != null) {
                MeleeAbility.publish(cr.guid, unit, info, landed.blow(), toSet);
                if (unit instanceof Player defender) {
                    MeleeAbility.defended(defender, landed.blow(), world.nowMs());
                }
            } else if (landed.damage() > 0 || landed.absorbed() > 0) {
                toSet.accept(Opcodes.SMSG_SPELLNONMELEEDAMAGELOG,
                        MeleeAbility.encodeDamageLog(unit.guid, cr.guid, info, landed.damage(), landed.absorbed(),
                                landed.resisted(), landed.crit()));
            }
        });
        reached.forEach((unit, landed) -> answers(world, m, cr, unit, info, landed));
        Player shaman = cr instanceof Creature own && (own.totemOf != null
                || own.playerControlledPet && (own.guardian || own.representedCharacter != null))
                ? KillRewardService.responsiblePlayer(world, cr) : null;
        if (shaman != null) {
            TotemCombat.hated(world, (Creature) cr, info, reached);
            CompanionBlows.reached(world, m, (Creature) cr, info, reached);
        }
        // The slot is new, so the icon goes out before the duration that names the slot.
        for (Unit unit : reached.keySet()) {
            unit.auras.stream().filter(a -> a.spellId() == spell).findFirst().ifPresent(a ->
                    AuraSlots.sendApply(unit, cr, spell, a.durationMs(), a.durationMs(), toSet));
        }
        sheets.forEach(s -> s.send(m));
        // Its own spell killed it, sent back or meant for itself: a death like any other, with a corpse and a return.
        if (cr instanceof Creature own && !own.alive() && living.contains(own)) {
            SpellHits.diedByScript(world, m, own, target);
        }
        for (Unit unit : living) {
            if (!unit.alive() && cr instanceof Creature killer && unit != cr) {
                if (unit instanceof Creature dead && shaman != null) {
                    world.onCreatureKilledBySpell(shaman, dead);
                } else {
                    felled(world, m, killer, unit);
                }
            }
        }
    }

    /** {@code killer} took the last health of {@code unit}. */
    public static void felled(World world, GameMap m, Creature killer, Unit unit) {
        if (unit instanceof Player p) {
            MeleeHitService.playerDied(world, m, killer, p);
        } else if (unit instanceof Creature dead) {
            world.onCreatureKilledByNpc(killer, dead, m);
        }
    }

    /** Trinkets, talents and shields of a player whom a creature's spell hit. */
    private static void answers(World world, GameMap m, Unit cr, Unit unit, SpellInfo info,
            NpcCast.Landed landed) {
        if (CompanionBlows.ownerOf(world, unit) != null && cr instanceof Creature by && by != unit
                && by.representedCharacter == null && !(landed.blow() != null && landed.blow().reflected())
                && (landed.blow() != null || world.spells.rules.auraTargets.harmful(info.id()))) {
            CompanionBlows.answers(world, m, (Creature) unit, by, blow(world, by, unit, info, landed));
            return;
        }
        if (!(unit instanceof Player p) || p.session == null || !p.alive() || !(cr instanceof Creature c) || !c.alive()
                || landed.blow() != null && landed.blow().reflected() || landed.blow() == null && !world.spells.rules.auraTargets.harmful(info.id())) {
            return;
        }
        Procs.Blow blow = blow(world, c, p, info, landed);
        MeleeHitService.bySpell(world, m, p, c,
                () -> world.spells.rules.procs.fire(world.spells, m, blow, world.nowMs()));
        if (!c.alive()) {
            world.onCreatureKilled(p, c);
        }
    }

    private static Procs.Blow blow(World world, Creature c, Unit unit, SpellInfo info, NpcCast.Landed landed) {
        return landed.blow() != null || landed.missed()
                ? Procs.strike(world.spells, c, unit, info, landed.missed() ? MeleeAbility.Hit.RESIST : landed.blow(), false)
                : Procs.harm(world.spells, c, unit, info, landed.damage(), landed.absorbed(), false, false);
    }

    /** Effect 5 of a creature that moves itself, such as a boss that changes place. */
    private static void teleport(World world, GameMap m, Unit unit, SpellInfo info) {
        SpellDestinations.Place to = info == null || info.effect() != SpellEngine.EFFECT_TELEPORT_UNITS ? null
                : world.spells.rules.destinations.of(info.id());
        if (to != null && to.map() == m.mapId && unit instanceof Creature c && !c.playerControlledPet) {
            MoveCommands.teleport(world, m, c, to.x(), to.y(), to.z(), to.o());
        }
    }

    /** No explicit target: what harms goes to the caster's victim, the rest to the caster (Spell::FillTargetMap). */
    private static Unit implicitTarget(World world, GameMap m, Unit cr, SpellInfo info) {
        boolean harms = info != null && (DAMAGE_EFFECTS.contains(info.effect())
                || info.effect() == SpellEngine.EFFECT_APPLY_AURA && ENEMY_AURAS.contains(info.aura()));
        Unit victim = harms && cr instanceof Creature c ? world.maps.unitByGuid(m, c.victim) : null;
        return victim == null ? cr : victim;
    }
}
