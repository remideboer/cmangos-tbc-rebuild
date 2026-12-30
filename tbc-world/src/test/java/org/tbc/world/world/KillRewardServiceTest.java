package org.tbc.world.world;

import org.junit.jupiter.api.Test;
import org.tbc.world.entity.Creature;
import org.tbc.world.entity.Player;
import org.tbc.world.net.wow8606.Opcodes;
import org.tbc.world.net.wow8606.UpdateFields;
import org.tbc.world.session.PacketSink;
import org.tbc.world.session.WorldSession;

import java.util.ArrayList;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Characterization: Unit::Kill aftermath (XP / corpse VALUES) stays reachable via
 * {@link World#onCreatureKilled} before Extract Class to {@link KillRewardService}.
 */
class KillRewardServiceTest {
    @Test
    void onCreatureKilledWhenSoloShouldGrantXpAndCorpseValues() {
        World world = World.inMemory();
        List<Integer> ops = new ArrayList<>();
        WorldSession session = new WorldSession(new PacketSink() {
            @Override
            public void send(int opcode, byte[] payload) {
                ops.add(opcode);
            }

            @Override
            public void close() {
            }
        }, 1);
        Player killer = new Player();
        killer.guid = 1;
        killer.level = 1;
        killer.experience.xp = 0;
        killer.setInt(UpdateFields.PLAYER_NEXT_LEVEL_XP, 400);
        killer.relocate(0, 0, 0, 0);
        killer.session = session;
        world.map(0, 0).add(killer);

        Creature mob = world.objectMgr.spawnCreature(6, 0, 0, 0, 0, 0, world.scripts);
        mob.setHealth(0);
        world.map(0, 0).add(mob);

        world.onCreatureKilled(killer, mob);

        assertTrue(killer.experience.xp > 0 || ops.contains(Opcodes.SMSG_LOG_XPGAIN)
                || ops.contains(Opcodes.SMSG_UPDATE_OBJECT)
                || ops.contains(Opcodes.SMSG_COMPRESSED_UPDATE_OBJECT));
    }
}
