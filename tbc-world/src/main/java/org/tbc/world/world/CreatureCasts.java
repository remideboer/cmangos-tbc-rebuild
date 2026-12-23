package org.tbc.world.world;

import org.tbc.common.WowBuffer;
import org.tbc.world.ai.DbScriptStore;
import org.tbc.world.ai.EventAi;
import org.tbc.world.content.ItemTemplate;
import org.tbc.world.dbscript.BroadcastText;
import org.tbc.world.dbscript.DbScriptData;
import org.tbc.world.dbscript.DbScripts;
import org.tbc.world.dbscript.NpcChat;
import org.tbc.world.dbscript.SpawnCommands;
import org.tbc.world.entity.Creature;
import org.tbc.world.entity.Player;
import org.tbc.world.entity.Unit;
import org.tbc.world.map.GameMap;
import org.tbc.world.net.wow8606.Opcodes;
import org.tbc.world.net.wow8606.UpdateBuilder;
import org.tbc.world.net.wow8606.UpdateFields;
import org.tbc.world.spell.AuraSlots;
import org.tbc.world.spell.NpcCast;
import org.tbc.world.spell.SpellCastTargets;
import org.tbc.world.spell.SpellEngine;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.concurrent.ThreadLocalRandom;
import java.util.function.BiConsumer;
import java.util.stream.Stream;

/** What a creature's AI does to the world around it: casts, speech and the choice of a target. */
public final class CreatureCasts implements EventAi.SpellCast {
    /** SharedDefines.h: school damage and the weapon damage effects. */
    private static final Set<Integer> DAMAGE_EFFECTS = Set.of(2, 17, 31, 58, 121);
    /**
     * SpellAuraDefines.h auras that go to an enemy: periodic damage, confuse, charm, fear, taunt, stun, root,
     * silence, slow, pacify, disarm, leech.
     */
    private static final Set<Integer> ENEMY_AURAS = Set.of(3, 5, 6, 7, 11, 12, 25, 26, 27, 33, 53, 60, 64, 67, 89);

    /** Two combat reaches, generously. */
    private static final double REACH_SEARCH = 20;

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
            SpellEngine.SpellInfo sp = world.spells.info(spell);
            if (sp != null && sp.castTimeMs() > 0) {
                NpcCastBar.start(world, map, c, target, spell, sp.castTimeMs());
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
        return NpcCastCheck.cost(world, c, world.spells.info(spell));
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
        for (Creature friend : map.nearbyCreatures(c, radius + REACH_SEARCH)) {
            float lost = friend.maxHealth() - friend.health();
            if (percent) {
                lost = lost * 100f / friend.maxHealth();
            }
            if (lost > most && friend.inCombat && !(friend == c && butNotSelf) && assists(c, friend)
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
                on ? world.combat.encodeAttackStart(c.guid, victim.guid)
                        : world.combat.encodeAttackStop(c.guid, victim.guid, false));
    }

    @Override
    public boolean excludesCaster(int spell) {
        return world.spells.rules.npc.of(spell).excludesCaster();
    }

    private boolean assists(Creature c, Creature friend) {
        return friend == c || (friend.getInt(UpdateFields.UNIT_FIELD_FLAGS)
                & (Unit.UNIT_FLAG_UNINTERACTIBLE | Unit.UNIT_FLAG_IMMUNE_TO_NPC)) == 0
                && world.factions.isFriend(c, friend);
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
        List<Unit> hated = new ArrayList<>();
        for (long guid : c.threatManager.guids()) {
            Unit u = world.unitByGuid(map, guid);
            if (u != null && u.alive()) {
                hated.add(u);
            }
        }
        hated.sort(Comparator.comparingDouble((Unit u) -> -c.threatManager.threatOf(u)));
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

    public GameMap map() {
        return map;
    }

    static void send(World world, GameMap m, Unit cr, Unit t, int spell) {
        send(world, m, cr, t, spell, true);
    }

    /** The end of a cast bar: SMSG_SPELL_START went out at its beginning. */
    static void finish(World world, GameMap m, Unit cr, Unit t, int spell) {
        send(world, m, cr, t, spell, false);
    }

    private static void send(World world, GameMap m, Unit cr, Unit t, int spell, boolean showStart) {
        SpellEngine spells = world.spells;
        SpellEngine.SpellInfo info = spells.info(spell);
        Unit target = t == null ? implicitTarget(world, m, cr, info) : t;
        target = spells.rules.scriptTargets.aim(m, cr, info, target);
        if (target == null) {
            return;
        }
        Unit foe = target != cr ? target : cr instanceof Creature c ? world.unitByGuid(m, c.victim) : null;
        target = spells.rules.auraTargets.unitFor(spell, 0, cr, target, foe);
        land(world, m, cr, target, foe, spell, info, showStart);
        SpellHits.landed(world, m, cr, target, spell);
    }

    private static void land(World world, GameMap m, Unit cr, Unit target, Unit foe, int spell,
                             SpellEngine.SpellInfo info, boolean showStart) {
        SpellEngine spells = world.spells;
        SpellCastTargets tgt = new SpellCastTargets();
        long hit = target.guid;
        byte[] start = spells.encodeStart(cr.guid, spell, 1, tgt);
        int hpBefore = target.health();
        List<Unit> living = Stream.of(target, cr, foe).filter(Objects::nonNull).distinct().filter(Unit::alive).toList();
        List<SheetDiff> sheets = Stream.concat(Stream.of(target), living.stream()).distinct().map(SheetDiff::of).toList();
        Map<Unit, Integer> reached = info == null ? Map.of()
                : NpcCast.apply(spells, m, cr, target, foe, info, world.nowMs());
        if (cr instanceof Creature npc && !npc.playerControlledPet && spells.rules.channeled(spell)) {
            NpcChannel.start(world, m, npc, target, info);
        }
        byte[] go = spells.encodeGo(cr.guid, hit, spell, world.nowMs(), tgt);
        BiConsumer<Integer, byte[]> toSet = (op, payload) -> Broadcaster.messageToSet(
                m, cr, target, GameMap.VISIBILITY, op, payload, world::playerByGuid);
        if (showStart) {
            toSet.accept(Opcodes.SMSG_SPELL_START, start);
        }
        toSet.accept(Opcodes.SMSG_SPELL_GO, go);
        if (info != null && info.effect() == SpellEngine.EFFECT_HEAL) {
            toSet.accept(Opcodes.SMSG_SPELLHEALLOG,
                    spells.encodeHealLog(hit, cr.guid, spell, target.health() - hpBefore, false));
        }
        reached.forEach((unit, damage) -> {
            if (damage > 0) {
                toSet.accept(Opcodes.SMSG_SPELLNONMELEEDAMAGELOG,
                        spells.encodeDamageLog(unit.guid, cr.guid, info, damage));
            }
        });
        // The slot is new, so the icon goes out before the duration that names the slot.
        for (Unit unit : reached.keySet()) {
            unit.auras.stream().filter(a -> a.spellId() == spell).findFirst().ifPresent(a ->
                    AuraSlots.sendApply(unit, cr, spell, a.durationMs(), a.durationMs(), toSet));
        }
        sheets.forEach(s -> s.send(m));
        for (Unit unit : living) {
            if (!unit.alive() && cr instanceof Creature killer && unit != cr) {
                if (unit instanceof Player p) {
                    MeleeHitService.playerDied(world, m, killer, p);
                } else if (unit instanceof Creature dead) {
                    world.onCreatureKilledByNpc(killer, dead, m);
                }
            }
        }
    }

    /** No explicit target: what harms goes to the caster's victim, the rest to the caster (Spell::FillTargetMap). */
    private static Unit implicitTarget(World world, GameMap m, Unit cr, SpellEngine.SpellInfo info) {
        boolean harms = info != null && (DAMAGE_EFFECTS.contains(info.effect())
                || info.effect() == SpellEngine.EFFECT_APPLY_AURA && ENEMY_AURAS.contains(info.aura()));
        Unit victim = harms && cr instanceof Creature c ? world.unitByGuid(m, c.victim) : null;
        return victim == null ? cr : victim;
    }
}
