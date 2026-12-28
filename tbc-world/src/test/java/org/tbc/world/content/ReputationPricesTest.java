package org.tbc.world.content;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.tbc.common.WowBuffer;
import org.tbc.world.combat.Factions;
import org.tbc.world.entity.Creature;
import org.tbc.world.entity.Item;
import org.tbc.world.entity.Player;
import org.tbc.world.map.GameMap;
import org.tbc.world.net.wow8606.Opcodes;
import org.tbc.world.session.TrainerHandler;

/** What a standing with Stormwind is worth at its vendors and trainers. */
class ReputationPricesTest {
    private static final int STORMWIND = 72;
    private static final int STORMWIND_TEMPLATE = 12;
    private static final int TABARD = 45_574;
    private static final int PRICE = 1_000;
    private static final int FRIENDLY = 3_000;
    private static final int EXALTED = 42_000;
    private static final int EXALTED_RANK = 7;
    private static final int CHEST = 4;

    private final ObjectMgr mgr = new ObjectMgr();
    private final GameMap map = new GameMap(0, 0);
    private final Player p = new Player();
    private final Creature npc = new Creature();
    private final Map<Integer, byte[]> sent = new HashMap<>();

    @BeforeEach
    void shop() {
        p.setHealth(100);
        npc.setHealth(100);
        mgr.load(null, null);
        mgr.factions = Factions.seeded();
        ItemTemplate tabard = new ItemTemplate();
        tabard.entry = TABARD;
        tabard.buyPrice = PRICE;
        tabard.buyCount = 1;
        tabard.stackable = 1;
        tabard.inventoryType = 5;
        tabard.allowableClass = -1;
        tabard.allowableRace = -1;
        mgr.items.put(TABARD, tabard);
        npc.guid = 9;
        npc.entry = Content.NPC_LLANE_BESHERE;
        npc.faction = STORMWIND_TEMPLATE;
        npc.npcFlags = Content.UNIT_NPC_FLAG_VENDOR | Content.UNIT_NPC_FLAG_TRAINER;
        mgr.vendorItems.put(npc.entry, new ArrayList<>(List.of(TABARD)));
        p.guid = 1;
        p.race = 1;
        p.clazz = 1;
        p.level = 1;
        p.setMoney(5_000);
        map.add(p);
        map.add(npc);
    }

    private int listed() {
        WowBuffer in = new WowBuffer(new Vendor(mgr, (who, where, entry, count, send) -> { }).encodeVendorList(p, npc));
        in.getU64();
        in.getU8();
        for (int i = 0; i < 4; i++) {
            in.getU32();
        }
        return in.getU32();
    }

    private void buy() {
        WowBuffer in = new WowBuffer(13);
        in.putU64(npc.guid);
        in.putU32(TABARD);
        in.putU8(1);
        new Vendor(mgr, (who, where, entry, count, send) -> { }).buy(p, map, in, false, () -> 50L, sent::put);
    }

    /** TP-SL34-703 */
    @Test
    void aVendorTakesATwentiethLessForEveryRankAboveNeutral() {
        assertEquals(PRICE, listed());
        p.modifyReputation(STORMWIND, FRIENDLY);
        assertEquals(950, listed());
        p.modifyReputation(STORMWIND, EXALTED);
        assertEquals(800, listed());
        buy();
        assertEquals(4_200, p.money);
        p.modifyReputation(STORMWIND, -2 * EXALTED);
        assertEquals(PRICE, listed(), "nobody asks more");
        npc.faction = 0;
        assertEquals(PRICE, listed(), "belongs to nobody");
        mgr.factions = null;
        assertEquals(PRICE, listed());
    }

    /** TP-SL34-704 */
    @Test
    void aTrainerTakesLessToo() {
        assertEquals(Content.TRAINER_SPELL_BATTLE_SHOUT_COST, firstLesson());
        p.modifyReputation(STORMWIND, EXALTED);
        assertEquals(Content.TRAINER_SPELL_BATTLE_SHOUT_COST * 4 / 5, firstLesson());
    }

    private int firstLesson() {
        TrainerHandler.sendList(p, npc, mgr, sent::put);
        WowBuffer in = new WowBuffer(sent.get(Opcodes.SMSG_TRAINER_LIST));
        in.getU64();
        in.getU32();
        in.getU32();
        in.getU32();
        in.getU8();
        return in.getU32();
    }

    /** TP-SL34-705 */
    @Test
    void anItemThatAsksForARankIsNotForStrangers() {
        ItemTemplate tabard = mgr.item(TABARD);
        tabard.requiredReputationFaction = STORMWIND;
        tabard.requiredReputationRank = EXALTED_RANK;
        buy();
        WowBuffer refusal = new WowBuffer(sent.get(Opcodes.SMSG_BUY_FAILED));
        assertEquals(npc.guid, refusal.getU64());
        assertEquals(TABARD, refusal.getU32());
        assertEquals(Vendor.BUY_ERR_REPUTATION_REQUIRE, refusal.getU8());
        assertEquals(5_000, p.money);
        assertTrue(p.items.isEmpty());

        Item owned = new Item(60, TABARD);
        assertEquals(EquipRules.REPUTATION, EquipRules.wear(p, owned, CHEST, mgr::item));
        p.reputations.raise(STORMWIND, EXALTED_RANK);
        assertEquals(EXALTED, p.reputationStanding(STORMWIND));
        assertEquals(EquipRules.OK, EquipRules.wear(p, owned, CHEST, mgr::item));
        buy();
        assertFalse(p.items.isEmpty());
    }
}
