package org.tbc;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.tbc.bdd.WowClientDouble;
import org.tbc.world.content.LootRow;
import org.tbc.world.entity.Creature;
import org.tbc.world.entity.Player;
import org.tbc.world.entity.Unit;
import org.tbc.world.loot.AreaLoot;
import org.tbc.world.loot.LootSlot;
import org.tbc.world.net.wow8606.UpdateFields;
import org.tbc.world.spell.SpellEngine;
import org.tbc.world.world.Account;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotEquals;

/** TP-SL34-1344 and 1345, D-115: once a beast is looted, anyone may skin it, whoever looted it and whoever killed it. */
class SkinAfterLootTest extends NpcScriptFixture {
    private static final Account OTHER = new Account(2, "OTHER", new byte[40], 0, 1, "Win", "x86");
    private static final int SKINNING = 99_301;
    private static final int MEAT = 74_201;
    private static final int HIDE = 74_202;
    private static final int TABLE = 77;

    private Player alt;

    @BeforeEach
    void companion() {
        spell(SKINNING, SpellEngine.EFFECT_SKINNING, 0, 0);
        world.objectMgr.skinning.rows.put(TABLE, List.of(new LootRow(HIDE, 100f, 1, 1)));
        world.characters.save(world.characters.create(ACC.id(), "Alt", 1, 1, 0, 1, 1, 1, 1, 0, world.objectMgr));
        world.companions.summon(world, p, "Alt");
        alt = p.companion.snapshot();
        client.clear();
    }

    /** TP-SL34-1344: also what went to the bags of the companion, because those of the player are full. */
    @Test
    void thePlayerSkinsWhatACompanionLooted() {
        fillBags();
        Creature beast = beast();
        long lies = world.nowMs() + 60_000;
        beast.corpseExpireAtMs = lies;
        AreaLoot.tick(world, p, AreaLoot.INTERVAL_MS);
        assertEquals(1, has(alt, MEAT));
        assertEquals(lies, beast.corpseExpireAtMs, "time enough to skin it");
        assertNotEquals(0, client.valuesField(beast.guid, UpdateFields.UNIT_FIELD_FLAGS) & Unit.UNIT_FLAG_SKINNABLE);

        p.items.clear();
        p.setGuid(UpdateFields.PLAYER_FIELD_INV_SLOT_HEAD + Player.INVENTORY_SLOT_ITEM_START * 2, 0);
        skin(client, beast);
        assertEquals(1, has(p, HIDE));

        AreaLoot.tick(world, p, AreaLoot.INTERVAL_MS);
        skin(client, beast);
        assertEquals(1, has(p, HIDE), "only once");
    }

    /** TP-SL34-1345: no group, no companion, no hand in the kill. */
    @Test
    void aStrangerSkinsItToo() {
        WowClientDouble stranger = enter(OTHER, "Stranger", 1);
        stranger.heartbeat(world, p.x + 1, p.y, p.z, 0f);
        Creature beast = beast();
        stranger.clear();
        AreaLoot.tick(world, p, AreaLoot.INTERVAL_MS);
        assertEquals(1, has(p, MEAT));
        assertNotEquals(0, stranger.valuesField(beast.guid, UpdateFields.UNIT_FIELD_FLAGS) & Unit.UNIT_FLAG_SKINNABLE);

        skin(stranger, beast);
        assertEquals(1, has(stranger.session().player(), HIDE));
    }

    private void skin(WowClientDouble who, Creature beast) {
        who.session().player().spells.add(SKINNING);
        who.castSpell(world, SKINNING, 1, beast.guid);
        who.autostoreLootItem(world, 0);
    }

    private Creature beast() {
        Creature c = npc(MONSTER, 2);
        world.objectMgr.skinning.lootIdByEntry.put(c.entry, TABLE);
        c.setHealth(0);
        c.lootable = true;
        c.taggedBy = p.guid;
        c.lootItems.add(new LootSlot(0, MEAT, 1, 0));
        return c;
    }

    private void fillBags() {
        for (int slot = p.firstFreeBagSlot(); slot >= 0; slot = p.firstFreeBagSlot()) {
            world.objectMgr.storeNewItem(p, 70_000 + slot, 1, world::nextItemGuid, 0);
        }
    }

    private static int has(Player who, int entry) {
        return who.items.values().stream().filter(it -> it.entry == entry).mapToInt(it -> it.count).sum();
    }
}
