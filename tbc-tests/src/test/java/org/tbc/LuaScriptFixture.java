package org.tbc;

import org.junit.jupiter.api.io.TempDir;
import org.tbc.common.Conf;
import org.tbc.common.WowBuffer;
import org.tbc.world.content.CreatureTemplate;
import org.tbc.world.entity.Creature;
import org.tbc.world.net.wow8606.Opcodes;

import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;

/** NPCs with a script from a file, and what the player sees and hears of them. */
abstract class LuaScriptFixture extends NpcScriptFixture {
    static final int ENTRY = 60_050;
    private static final int WAVE = 101;

    @TempDir
    Path dir;
    /** Scripts.BossDir; empty unless a test fills it. */
    @TempDir
    Path bosses;

    void script(String source) {
        write(source);
        start("Scripts.Enable = 1\nScripts.Dir = " + dir + "\nScripts.BossDir = " + bosses + "\n");
    }

    void start(String settings) {
        try {
            Path conf = dir.resolve("world.conf");
            Files.writeString(conf, settings);
            world.scripts.host.start(world, Conf.load(conf, null));
        } catch (java.io.IOException e) {
            throw new java.io.UncheckedIOException(e);
        }
    }

    String reload(String source) {
        write(source);
        return command(".reload scripts");
    }

    String command(String line) {
        client.clear();
        client.say(world, line);
        String answer = new String(client.payload(Opcodes.SMSG_MESSAGECHAT), StandardCharsets.UTF_8);
        client.clear();
        return answer;
    }

    void wave(Creature c) {
        WowBuffer b = new WowBuffer(16);
        b.putU32(WAVE);
        b.putU32(0);
        b.putU64(c.guid);
        client.handle(world, Opcodes.CMSG_TEXT_EMOTE, b.array());
    }

    void write(String source) {
        try {
            Files.writeString(dir.resolve("one.lua"), source);
        } catch (java.io.IOException e) {
            throw new java.io.UncheckedIOException(e);
        }
    }

    Creature scripted(float away) {
        return scripted(ENTRY, away);
    }

    Creature scripted(int entry, float away) {
        world.objectMgr.creatures.put(entry, new CreatureTemplate(entry, "Actor", 1, MONSTER, HEALTH, 1, 0,
                "EventAI", "", 0));
        Creature c = place(entry, away);
        c.extraFlags |= Creature.CREATURE_EXTRA_FLAG_NO_AGGRO_ON_SIGHT; // fights only when the test says so
        return c;
    }

    void spellKill(Creature c) {
        c.setHealth(0);
        world.onCreatureKilledBySpell(p, c);
    }

    boolean heard(Creature c, String line) {
        return chat(c).contains(line);
    }

    /** {@link #chat} and its text emotes. */
    List<String> said(Creature c) {
        return packets(Opcodes.SMSG_MESSAGECHAT).stream().filter(b -> b[0] == 0x0C || b[0] == 0x0E || b[0] == 0x10)
                .map(b -> text(b)).toList();
    }

    /** What this creature said and yelled, in order. */
    List<String> chat(Creature c) {
        return packets(Opcodes.SMSG_MESSAGECHAT).stream().filter(b -> b[0] == 0x0C || b[0] == 0x0E)
                .map(b -> text(b)).toList();
    }

    /** SMSG_MESSAGECHAT of a monster: type, language, sender, 4 zero bytes, name, target, text, tag. */
    static String text(byte[] packet) {
        WowBuffer b = new WowBuffer(packet);
        b.getU8();
        b.getU32();
        b.getU64();
        b.getU32();
        int name = b.getU32();
        for (int i = 0; i < name; i++) {
            b.getU8();
        }
        b.getU64();
        int length = b.getU32();
        byte[] line = new byte[length - 1];
        for (int i = 0; i < line.length; i++) {
            line[i] = (byte) b.getU8();
        }
        return new String(line, StandardCharsets.UTF_8);
    }

    /** What the script host wrote to the log as an error meanwhile. */
    static String logged(Runnable body) {
        return logged(org.tbc.world.scripting.ScriptHost.class, ch.qos.logback.classic.Level.ERROR, body);
    }

    static String logged(Class<?> from, ch.qos.logback.classic.Level level, Runnable body) {
        var logger = (ch.qos.logback.classic.Logger) org.slf4j.LoggerFactory.getLogger(from);
        var lines = new ch.qos.logback.core.read.ListAppender<ch.qos.logback.classic.spi.ILoggingEvent>();
        lines.start();
        logger.addAppender(lines);
        try {
            body.run();
        } finally {
            logger.detachAppender(lines);
        }
        return lines.list.stream().filter(e -> e.getLevel() == level)
                .map(ch.qos.logback.classic.spi.ILoggingEvent::getFormattedMessage)
                .collect(java.util.stream.Collectors.joining("\n"));
    }
}
