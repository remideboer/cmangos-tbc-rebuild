package org.tbc.world.dbscript;

import org.tbc.common.WowBuffer;
import org.tbc.world.ai.DbScriptStore.Step;
import org.tbc.world.entity.Creature;
import org.tbc.world.entity.Entity;
import org.tbc.world.entity.Player;
import org.tbc.world.map.GameMap;
import org.tbc.world.net.wow8606.Opcodes;
import org.tbc.world.spell.effects.ItemEffects;
import org.tbc.world.world.Broadcaster;
import org.tbc.world.world.Teleports;
import org.tbc.world.world.World;

import java.util.Collection;
import java.util.List;
import java.util.function.BiConsumer;

/**
 * Steps for the player in the script: quest credit, items, sounds and teleports.
 *
 * <p>Changes when: a script has to do something new for a player.
 * <p>Works with: {@link DbScripts} and {@link EventAiCommands} (call it for a step), {@link ScriptTargets} (which
 * player), {@link ScriptSpace} (who else is near), {@link SpellScripts} (gives quest credit with it).
 */
final class PlayerCommands {
    private static final int SOUND_TO_PLAYER = 1;
    private static final int SOUND_FROM_SOURCE = 2;
    private static final int SOUND_MAP = 4;
    private static final int SOUND_ZONE = 8;
    private static final int SOUND_AREA = 16;
    /** Group::RewardGroupAtKill range. */
    private static final double GROUP_CREDIT_RANGE = 74;

    private PlayerCommands() {}

    static boolean run(World world, GameMap map, Step step, Entity source, Entity target) {
        Player p = target instanceof Player t ? t : source instanceof Player s ? s : null;
        Entity other = source instanceof Player ? target : source;
        switch (step.command()) {
            case ScriptCommand.PLAY_SOUND -> {
                if (source != null) {
                    sound(map, step, source, p);
                }
            }
            case ScriptCommand.TELEPORT_TO -> {
                if (p != null) {
                    Teleports.teleport(world, p, step.datalong2(), step.x(), step.y(), step.z(), step.o());
                }
            }
            case ScriptCommand.QUEST_EXPLORED -> {
                if (p != null) {
                    questEvent(world, map, step, p, other instanceof Player ? null : other);
                }
            }
            case ScriptCommand.KILL_CREDIT -> {
                if (p != null) {
                    killCredit(world, map, step, p, source instanceof Creature ? source : target);
                }
            }
            case ScriptCommand.CREATE_ITEM -> {
                if (p != null) {
                    item(world, map, step, p);
                }
            }
            default -> {
                return false;
            }
        }
        return true;
    }

    private static void sound(GameMap map, Step step, Entity source, Player p) {
        int flags = step.datalong2();
        int opcode = Opcodes.SMSG_PLAY_SOUND;
        byte[] packet = NpcChat.u32(step.datalong());
        if (ScriptTargets.has(step, ScriptTargets.COMMAND_ADDITIONAL)) {
            opcode = Opcodes.SMSG_PLAY_MUSIC;
        } else if ((flags & SOUND_FROM_SOURCE) != 0) {
            opcode = Opcodes.SMSG_PLAY_OBJECT_SOUND;
            WowBuffer b = new WowBuffer(12);
            b.putU32(step.datalong());
            b.putU64(source.guid);
            packet = b.array();
        }
        if ((flags & SOUND_TO_PLAYER) != 0) {
            if (p != null) {
                Broadcaster.toPlayer(p, opcode, packet);
            }
            return;
        }
        for (Player pl : hearers(map, step, source, p)) {
            Broadcaster.toPlayer(pl, opcode, packet);
        }
    }

    private static Collection<Player> hearers(GameMap map, Step step, Entity source, Player p) {
        int place = step.datalong3();
        return switch (step.datalong2() & (SOUND_MAP | SOUND_ZONE | SOUND_AREA)) {
            case SOUND_MAP -> map.players.values();
            case SOUND_ZONE, SOUND_AREA -> place == 0 ? ScriptSpace.zone(map, source, p)
                    : map.players.values().stream().filter(pl -> pl.zoneId == place || pl.areaId == place).toList();
            default -> ScriptSpace.audience(map, source, GameMap.VISIBILITY);
        };
    }

    /** The quest event happened, unless the creature died or the player is too far away: then the quest fails. */
    private static void questEvent(World world, GameMap map, Step step, Player p, Entity other) {
        int range = step.datalong2();
        if (range != 0 && other == null) {
            return;
        }
        boolean ok = !(other instanceof Creature c && !c.alive())
                && (range == 0 || ScriptSpace.distance(p, other) <= range);
        world.content.scriptedQuests.decide(p, map, step.datalong(), ok, Broadcaster.sink(p));
    }

    private static void killCredit(World world, GameMap map, Step step, Player p, Entity from) {
        Creature giver = from instanceof Creature c ? c : null;
        int entry = step.datalong() != 0 ? step.datalong() : giver == null ? 0 : giver.entry;
        if (entry != 0) {
            killCredit(world, map, p, entry, giver, step.datalong2() != 0);
        }
    }

    static void killCredit(World world, GameMap map, Player p, int entry, Creature giver, boolean group) {
        Creature credit = new Creature();
        credit.entry = entry;
        credit.guid = giver == null ? 0 : giver.guid;
        for (Player member : credited(map, p, giver == null ? p : giver, group)) {
            world.content.killedMonsterCredit(member, map, credit, Broadcaster.sink(member));
        }
    }

    /** The player, and with {@code group} everyone of the group who is near enough to {@code from}. */
    static List<Player> credited(GameMap map, Player p, Entity from, boolean group) {
        return !group || p.group == null ? List.of(p) : p.group.members.stream().filter(member -> member == p
                || map.players.containsKey(member.guid)
                && ScriptSpace.distance(member, from) <= GROUP_CREDIT_RANGE).toList();
    }

    private static void item(World world, GameMap map, Step step, Player p) {
        BiConsumer<Integer, byte[]> send = Broadcaster.sink(p);
        if (ScriptTargets.has(step, ScriptTargets.COMMAND_ADDITIONAL)) {
            world.content.destroyItemCount(p, step.datalong(), step.datalong2(), send);
            return;
        }
        if (ItemEffects.createItem(world.spells, p, step.datalong(), step.datalong2(), world.nextItemGuid(), send) != null) {
            world.content.itemAddedQuestCheck(p, map, step.datalong(), step.datalong2(), send);
        }
    }
}
