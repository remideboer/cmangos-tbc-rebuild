package org.tbc.world.loot;

import org.junit.jupiter.api.Test;
import org.tbc.world.combat.Combat;
import org.tbc.world.content.LootRow;
import org.tbc.world.entity.Creature;
import org.tbc.world.entity.Group;
import org.tbc.world.entity.Player;
import org.tbc.world.session.PacketSink;
import org.tbc.world.session.WorldSession;
import org.tbc.world.world.World;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;

class SharedLootTest {
    private static final int SWORD = 25;

    private static Player member(World world, Group group, int number) {
        Player p = new Player();
        p.guid = number;
        p.name = "P" + number;
        p.session = new WorldSession(new PacketSink() {
            @Override
            public void send(int opcode, byte[] payload) {
            }

            @Override
            public void close() {
            }
        }, 0);
        group.add(p);
        return p;
    }

    @Test
    void dynamicFlagsWhenAGroupSharesTheCorpseShouldShowLootToWhoseTurnItIs() {
        World world = World.inMemory();
        Group group = new Group();
        Player first = member(world, group, 1);
        Player second = member(world, group, 2);
        Creature corpse = new Creature();
        corpse.guid = 77;
        corpse.entry = 6;
        corpse.lootable = true;
        corpse.taggedBy = second.guid;
        world.objectMgr.creatureLoot.put(6, List.of(new LootRow(SWORD, 100f, 1, 1)));
        SharedLoot.fill(world, corpse, second);
        assertNotNull(corpse.shared);
        corpse.lootGold = 0;
        assertEquals(1, Combat.dynamicFlagsFor(corpse, first) & 1);
        assertEquals(0, Combat.dynamicFlagsFor(corpse, second) & 1, "the one who hit first has to wait");

        corpse.clearLoot();
        assertNull(corpse.shared);
        assertEquals(1, Combat.dynamicFlagsFor(corpse, second) & 1);
    }
}
