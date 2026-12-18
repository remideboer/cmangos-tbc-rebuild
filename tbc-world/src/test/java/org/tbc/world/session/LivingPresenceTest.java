package org.tbc.world.session;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.ArrayList;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.tbc.world.entity.Player;
import org.tbc.world.living.Situation;
import org.tbc.world.net.wow8606.Opcodes;
import org.tbc.world.world.World;

/** Login and a zone change pick the situation for where the player is. */
class LivingPresenceTest {

    @Test
    void arriveWhenLoggingIntoAZoneShouldHailOnce() {
        World world = World.inMemory();
        Capture sink = new Capture();
        Player player = new Player();
        player.guid = 5L;
        player.zoneId = 12;
        player.session = new WorldSession(sink, 1);

        LivingPresence.arrive(world, player);
        int afterFirst = sink.chat.size();
        LivingPresence.arrive(world, player);

        assertEquals(1, afterFirst);
        assertEquals(1, sink.chat.size());
        assertTrue(sink.chat.get(0).contains(Situation.ARRIVAL));
    }

    @Test
    void arriveWhenChangingZoneShouldHailTheNewZone() {
        World world = World.inMemory();
        Capture sink = new Capture();
        Player player = new Player();
        player.guid = 5L;
        player.zoneId = 12;
        player.session = new WorldSession(sink, 1);
        LivingPresence.arrive(world, player);

        LivingPresence.arrive(world, player, 14);

        assertEquals(3, sink.chat.size());
        assertTrue(sink.chat.get(1).contains(Situation.BROKEN));
        assertTrue(sink.chat.get(2).contains(Situation.ARRIVAL));
        assertEquals(14, world.living.at(14).zoneId());
    }

    private static final class Capture implements PacketSink {
        private final List<String> chat = new ArrayList<>();

        @Override
        public void send(int opcode, byte[] payload) {
            if (opcode == Opcodes.SMSG_MESSAGECHAT && payload != null) {
                int start = 0;
                while (start < payload.length && payload[start] != 0) {
                    start++;
                }
                // Chat text is the first C string after the fixed header. Scan for the arrival words.
                String raw = new String(payload, java.nio.charset.StandardCharsets.UTF_8);
                chat.add(raw);
            }
        }

        @Override
        public void close() {}
    }
}
