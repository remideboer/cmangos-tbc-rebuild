package org.tbc.world.dbscript;

import org.tbc.common.WowBuffer;
import org.tbc.world.content.GameObjectTemplate;
import org.tbc.world.entity.Creature;
import org.tbc.world.entity.Entity;
import org.tbc.world.entity.GameObject;
import org.tbc.world.entity.Player;
import org.tbc.world.entity.Unit;
import org.tbc.world.map.GameMap;
import org.tbc.world.net.wow8606.Opcodes;
import org.tbc.world.net.wow8606.UpdateFields;
import org.tbc.world.world.Broadcaster;
import org.tbc.world.world.World;

import java.nio.charset.StandardCharsets;

/**
 * CMaNGOS DoDisplayText / WorldObject::Monster* — NPC speech, its sound and its emote.
 *
 * <p>Changes when: a line of an NPC has to reach others, or the client has to get it in another way.
 * <p>Works with: {@code CreatureCasts} (what an AI says), {@link BroadcastText} (the line, its sound and emote),
 * {@link ScriptSpace} (who is near enough), {@link UnitCommands} (does the emote).
 */
public final class NpcChat {
    /** Chat.h ChatMsg. */
    public static final int MONSTER_SAY = 0x0C;
    public static final int MONSTER_YELL = 0x0E;
    public static final int MONSTER_WHISPER = 0x0F;
    public static final int MONSTER_EMOTE = 0x10;
    public static final int RAID_BOSS_EMOTE = 0x29;
    public static final int RAID_BOSS_WHISPER = 0x2A;
    /** broadcast_text.ChatTypeID. */
    static final int TYPE_SAY = 0;
    static final int TYPE_YELL = 1;
    static final int TYPE_TEXT_EMOTE = 2;
    static final int TYPE_BOSS_EMOTE = 3;
    static final int TYPE_WHISPER = 4;
    static final int TYPE_BOSS_WHISPER = 5;
    static final int TYPE_ZONE_YELL = 6;
    static final int TYPE_ZONE_EMOTE = 7;
    /** ListenRange.Say / TextEmote and ListenRange.Yell. */
    static final double RANGE_SAY = 25;
    static final double RANGE_YELL = 300;

    private NpcChat() {}

    public static void speak(World world, GameMap map, Entity source, Entity target, BroadcastText text) {
        if (text.sound() != 0) {
            byte[] sound = u32(text.sound());
            if (text.chatType() == TYPE_ZONE_YELL) {
                ScriptSpace.zone(map, source, target)
                        .forEach(p -> Broadcaster.toPlayer(p, Opcodes.SMSG_PLAY_SOUND, sound));
            } else {
                ScriptSpace.send(map, source, GameMap.VISIBILITY, Opcodes.SMSG_PLAY_SOUND, sound);
            }
        }
        if (text.emote() != 0 && source instanceof Unit u) {
            UnitCommands.emote(world, map, u, text.emote());
        }
        boolean female = !(source instanceof Unit u) || ScriptSpace.gender(u) != 0;
        String line = text.text(female);
        int type = switch (text.chatType()) {
            case TYPE_YELL, TYPE_ZONE_YELL -> MONSTER_YELL;
            case TYPE_TEXT_EMOTE, TYPE_ZONE_EMOTE -> MONSTER_EMOTE;
            case TYPE_BOSS_EMOTE -> RAID_BOSS_EMOTE;
            case TYPE_WHISPER -> MONSTER_WHISPER;
            case TYPE_BOSS_WHISPER -> RAID_BOSS_WHISPER;
            default -> MONSTER_SAY;
        };
        boolean spoken = type == MONSTER_SAY || type == MONSTER_YELL;
        byte[] packet = encode(type, spoken ? text.language() : 0, source.guid, name(world, source), target,
                target == null ? "" : name(world, target), line);
        switch (text.chatType()) {
            case TYPE_WHISPER, TYPE_BOSS_WHISPER -> {
                if (target instanceof Player p) {
                    Broadcaster.toPlayer(p, Opcodes.SMSG_MESSAGECHAT, packet);
                }
            }
            case TYPE_ZONE_YELL, TYPE_ZONE_EMOTE -> ScriptSpace.zone(map, source, target)
                    .forEach(p -> Broadcaster.toPlayer(p, Opcodes.SMSG_MESSAGECHAT, packet));
            case TYPE_YELL, TYPE_BOSS_EMOTE ->
                    ScriptSpace.send(map, source, RANGE_YELL, Opcodes.SMSG_MESSAGECHAT, packet);
            default -> ScriptSpace.send(map, source, RANGE_SAY, Opcodes.SMSG_MESSAGECHAT, packet);
        }
    }

    /** ChatHandler::BuildChatPacket, monster layout: names carry a length that counts the closing zero. */
    static byte[] encode(int type, int language, long sender, String senderName, Entity target, String targetName,
                         String line) {
        WowBuffer b = new WowBuffer(64 + line.length());
        b.putU8(type);
        b.putU32(language);
        b.putU64(sender);
        b.putU32(0);
        putSized(b, senderName);
        b.putU64(target == null ? 0 : target.guid);
        boolean named = target instanceof GameObject || target instanceof Creature c && !c.playerControlledPet;
        if (named) {
            putSized(b, targetName);
        }
        putSized(b, line);
        b.putU8(0);
        return b.array();
    }

    private static void putSized(WowBuffer b, String s) {
        b.putU32(s.getBytes(StandardCharsets.UTF_8).length + 1);
        b.putCString(s);
    }

    private static String name(World world, Entity e) {
        if (e instanceof GameObject go) {
            GameObjectTemplate t = world.objectMgr.gameObject(go.entry);
            return go.name.isEmpty() && t != null ? t.name : go.name;
        }
        return e instanceof Unit u ? u.name : "";
    }

    static byte[] u32(int v) {
        WowBuffer b = new WowBuffer(4);
        b.putU32(v);
        return b.array();
    }
}
