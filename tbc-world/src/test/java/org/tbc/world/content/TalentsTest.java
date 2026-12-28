package org.tbc.world.content;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.tbc.common.WowBuffer;
import org.tbc.world.entity.Creature;
import org.tbc.world.entity.Player;
import org.tbc.world.net.wow8606.Opcodes;
import org.tbc.world.net.wow8606.UpdateFields;
import org.tbc.world.world.World;

import java.util.ArrayList;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;

class TalentsTest {
    private static final int GOLD = 10_000;
    private static final long MONTH = 30L * 24 * 60 * 60;
    private final World world = World.inMemory();
    private final ObjectMgr mgr = world.objectMgr;
    private final Player p = new Player();

    @BeforeEach
    void warrior() {
        p.setHealth(100);
        p.clazz = Player.CLASS_WARRIOR;
        p.level = 12;
    }

    @Test
    void thePriceShouldClimbToFiftyGold() {
        int cost = 0;
        List<Integer> asked = new ArrayList<>();
        for (int i = 0; i < 12; i++) {
            cost = Talents.resetCost(cost, 1_000, 1_000);
            asked.add(cost / GOLD);
        }
        assertEquals(List.of(1, 5, 10, 15, 20, 25, 30, 35, 40, 45, 50, 50), asked);
    }

    @Test
    void thePriceShouldFallEveryMonthDownToTen() {
        assertEquals(40 * GOLD, Talents.resetCost(50 * GOLD, 0, 2 * MONTH));
        assertEquals(10 * GOLD, Talents.resetCost(50 * GOLD, 0, 40 * MONTH));
        assertEquals(10 * GOLD, Talents.resetCost(5 * GOLD, 0, 40 * MONTH));
    }

    @Test
    void moreTalentsThanPointsShouldLeaveNoneFree() {
        p.level = 11;
        p.spells.add(12664);

        Talents.refreshPoints(mgr, p);

        assertEquals(0, p.getInt(UpdateFields.PLAYER_CHARACTER_POINTS1));
    }

    @Test
    void aClassWithoutTalentsShouldKeepItsPoints() {
        p.clazz = 6;
        p.setInt(UpdateFields.PLAYER_CHARACTER_POINTS1, 7);

        Talents.refreshPoints(mgr, p);

        assertEquals(7, p.getInt(UpdateFields.PLAYER_CHARACTER_POINTS1));
    }

    @Test
    void choosingToUnlearnShouldCloseTheMenuAndAskThePrice() {
        Creature trainer = new Creature();
        trainer.guid = 0xF13000000000000AL;
        trainer.setHealth(1);
        trainer.entry = 60_001;
        trainer.npcFlags = 1 | 16;
        mgr.trainerClass.put(trainer.entry, p.clazz);
        mgr.trainerTypeByEntry.put(trainer.entry, 0);
        mgr.gossipMenuIds.put(trainer.entry, 4461);
        mgr.gossipOptions.put(4461, List.of(new GossipMenuItem(4461, 0, 0, "Yes. I do.",
                ObjectMgr.GOSSIP_OPTION_UNLEARNTALENTS, 16, 0, 0, "", 0)));
        var map = world.map(p.mapId, p.instanceId);
        map.add(trainer);
        List<Integer> opcodes = new ArrayList<>();
        List<byte[]> payloads = new ArrayList<>();
        WowBuffer hello = new WowBuffer(8);
        hello.putU64(trainer.guid);
        world.content.gossipHello(p, map, hello, (op, b) -> { });
        WowBuffer select = new WowBuffer(16);
        select.putU64(trainer.guid);
        select.putU32(4461);
        select.putU32(0);

        world.content.gossipSelect(p, map, select, (op, b) -> {
            opcodes.add(op);
            payloads.add(b);
        });

        assertEquals(List.of(Opcodes.SMSG_GOSSIP_COMPLETE, Opcodes.MSG_TALENT_WIPE_CONFIRM), opcodes);
        WowBuffer popup = new WowBuffer(payloads.get(1));
        assertEquals(trainer.guid, popup.getU64());
        assertEquals(GOLD, popup.getU32());
    }
}
