package org.tbc;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.tbc.common.WowBuffer;
import org.tbc.world.content.Content;
import org.tbc.world.content.ItemTemplate;
import org.tbc.world.content.LootRow;
import org.tbc.world.entity.Creature;
import org.tbc.world.entity.Item;
import org.tbc.world.entity.Unit;
import org.tbc.world.net.wow8606.Opcodes;
import org.tbc.world.net.wow8606.UpdateBuilder;
import org.tbc.world.net.wow8606.UpdateFields;
import org.tbc.world.spell.AuraTargets;
import org.tbc.world.spell.Locks;
import org.tbc.world.spell.SpellCastTargets;
import org.tbc.world.spell.SpellEngine;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** TP-SL34-239 to 242: Pick Pocket, Disenchant, Prospecting and Skinning. */
class HarvestTest extends NpcScriptFixture {
    private static final int PICK_POCKET = 921;
    private static final int DISENCHANT = 13_262;
    private static final int PROSPECTING = 31_252;
    private static final int SKINNING = 8_613;
    private static final int SKINNING_MS = 1_500;
    private static final int ENCHANTING = 333;
    private static final int PROSPECTABLE = 0x40000;
    private static final int CANT_BE_DISENCHANTED = 0x0D;
    private static final int CANT_BE_PROSPECTED = 0x0F;
    private static final int NO_POCKETS = 0x76;
    private static final int UNSKINNABLE = 0x78;
    private static final int NEED_MORE_ITEMS = 0x89;
    private static final int ALREADY_PICKED = 15;
    private static final int ONLY_NOTICED_ON_A_MISS = 0x200000;
    private static final int AN_ENEMY = 6;
    private static final int NEVER = -1_000;

    private static final int CLOAK = 74_000;
    private static final int PLAIN = 74_001;
    private static final int ORE = 74_002;
    private static final int DUST = 74_003;
    private static final int TABLE = 74_100;
    private static final int SLOT = 23;
    private static final int LEVEL = 30;

    @BeforeEach
    void tables() {
        spell(PICK_POCKET, SpellEngine.EFFECT_PICKPOCKET, 0, 0);
        world.spells.rules.threats.putAttributes(PICK_POCKET, ONLY_NOTICED_ON_A_MISS, 0, 0);
        world.spells.rules.auraTargets.put(PICK_POCKET, new AuraTargets.Row(0, 0, 0,
                new int[] {SpellEngine.EFFECT_PICKPOCKET, 0, 0}, new int[] {AN_ENEMY, 0, 0}, new int[3]));
        spell(DISENCHANT, SpellEngine.EFFECT_DISENCHANT, 0, 0);
        spell(PROSPECTING, SpellEngine.EFFECT_PROSPECTING, 0, 5);
        spell(SKINNING, SpellEngine.EFFECT_SKINNING, 0, 0, SKINNING_MS);
        p.spells.addAll(List.of(PICK_POCKET, DISENCHANT, PROSPECTING, SKINNING));
        for (int id : new int[] {CLOAK, PLAIN, ORE, DUST}) {
            ItemTemplate t = new ItemTemplate();
            t.entry = id;
            t.name = "Item " + id;
            t.stackable = 20;
            world.objectMgr.items.put(id, t);
        }
        world.objectMgr.item(CLOAK).disenchantId = TABLE;
        world.objectMgr.item(CLOAK).requiredDisenchantSkill = 100;
        world.objectMgr.item(ORE).flags = PROSPECTABLE;
        world.objectMgr.item(ORE).requiredSkillRank = 50;
        List<LootRow> dust = List.of(new LootRow(DUST, 100f, 1, 1));
        world.objectMgr.loot.disenchanted.put(TABLE, dust);
        world.objectMgr.loot.prospected.put(ORE, dust);
        world.objectMgr.loot.pockets.put(TABLE, dust);
        world.objectMgr.skinning.rows.put(TABLE, dust);
        world.spells.rules.locks.roll((low, high) -> high);
    }

    private void cast(int spell, int mask, long target) {
        client.clear();
        WowBuffer b = new WowBuffer(32);
        b.putU32(spell);
        b.putU8(1);
        b.putU32(mask);
        b.putPackedGuid(target);
        client.handle(world, Opcodes.CMSG_CAST_SPELL, b.array());
    }

    private Item carry(int entry, int count) {
        Item it = new Item(world.nextItemGuid(), entry);
        it.slot = SLOT;
        it.count = count;
        p.items.put((int) it.guid, it);
        return it;
    }

    private int refusal() {
        byte[] b = client.payload(Opcodes.SMSG_CAST_RESULT);
        return b == null || b.length < 5 ? 0 : b[4] & 0xFF;
    }

    private int lootCount() {
        return client.payload(Opcodes.SMSG_LOOT_RESPONSE)[13];
    }

    private int dust() {
        return p.items.values().stream().filter(it -> it.entry == DUST).mapToInt(it -> it.count).sum();
    }

    private Creature victim() {
        Creature c = npc(MONSTER, 3);
        c.level = LEVEL;
        return c;
    }

    @Test
    void pocketsHoldSomethingOnceInTenMinutes() {
        Creature c = victim();
        cast(PICK_POCKET, SpellCastTargets.UNIT, c.guid);
        assertEquals(NO_POCKETS, refusal());

        world.objectMgr.loot.pocketsOf.put(c.entry, TABLE);
        cast(PICK_POCKET, SpellCastTargets.UNIT, c.guid);
        assertEquals(1, lootCount());
        assertFalse(c.inCombat || p.inCombat, "it noticed nothing");
        client.lootRelease(world, c.guid);
        cast(PICK_POCKET, SpellCastTargets.UNIT, c.guid);
        assertEquals(1, lootCount(), "what was left is still there");
        client.autostoreLootItem(world, 0);
        client.lootMoney(world);
        client.lootRelease(world, c.guid);
        assertEquals(1, dust());

        cast(PICK_POCKET, SpellCastTargets.UNIT, c.guid);
        byte[] again = client.payload(Opcodes.SMSG_LOOT_RESPONSE);
        assertEquals(10, again.length);
        assertEquals(ALREADY_PICKED, again[9]);
        world.advanceMs(600_000);
        cast(PICK_POCKET, SpellCastTargets.UNIT, c.guid);
        assertEquals(1, lootCount());
        assertTrue(c.alive() && c.lootItems.isEmpty(), "its corpse has loot of its own");
    }

    @Test
    void disenchantingTurnsTheItemIntoDustEvenWhenTheWindowIsClosed() {
        Item plain = carry(PLAIN, 1);
        cast(DISENCHANT, SpellCastTargets.ITEM, UpdateBuilder.itemGuid(plain));
        assertEquals(CANT_BE_DISENCHANTED, refusal());
        p.items.clear();
        Item cloak = carry(CLOAK, 1);
        long guid = UpdateBuilder.itemGuid(cloak);
        p.skills.learnSkill(ENCHANTING, 99, 300, 4);
        cast(DISENCHANT, SpellCastTargets.ITEM, guid);
        assertEquals(Locks.SPELL_FAILED_LOW_CASTLEVEL, refusal());

        p.skills.learnSkill(ENCHANTING, 100, 300, 4);
        cast(DISENCHANT, SpellCastTargets.ITEM, guid);
        assertEquals(1, lootCount());
        client.lootRelease(world, guid);
        assertNull(p.items.get((int) cloak.guid));
        assertEquals(1, dust());
        assertTrue(client.saw(Opcodes.SMSG_ITEM_PUSH_RESULT));
    }

    @Test
    void prospectingTakesFiveOresOfOneStack() {
        Item ore = carry(ORE, 4);
        long guid = UpdateBuilder.itemGuid(ore);
        p.skills.learnSkill(Content.SKILL_JEWELCRAFTING, 50, 75, 1);
        cast(PROSPECTING, SpellCastTargets.ITEM, guid);
        assertEquals(NEED_MORE_ITEMS, refusal());
        byte[] short1 = client.payload(Opcodes.SMSG_CAST_RESULT);
        assertEquals(ORE, new WowBuffer(java.util.Arrays.copyOfRange(short1, 6, 10)).getU32());
        assertEquals(1, short1[10], "one more ore");

        ore.count = 11;
        cast(PROSPECTING, SpellCastTargets.ITEM, guid);
        assertEquals(1, lootCount());
        assertEquals(51, p.skills.skillValue(Content.SKILL_JEWELCRAFTING));
        client.autostoreLootItem(world, 0);
        client.lootRelease(world, guid);
        assertEquals(6, ore.count);
        assertEquals(1, dust());
        cast(PROSPECTING, SpellCastTargets.ITEM, guid);
        assertEquals(1, lootCount(), "the next five are rolled anew");

        p.items.clear();
        cast(PROSPECTING, SpellCastTargets.ITEM, UpdateBuilder.itemGuid(carry(PLAIN, 5)));
        assertEquals(CANT_BE_PROSPECTED, refusal());
    }

    @Test
    void aHideAsksForSkillAndIsThereAgainAfterTheRespawn() {
        Creature c = victim();
        world.objectMgr.skinning.lootIdByEntry.put(c.entry, TABLE);
        cast(SKINNING, SpellCastTargets.UNIT, c.guid);
        assertEquals(UNSKINNABLE, refusal());
        c.setHealth(0);
        c.setInt(UpdateFields.UNIT_FIELD_FLAGS, Unit.UNIT_FLAG_SKINNABLE);
        p.skills.learnSkill(Content.SKILL_SKINNING, LEVEL * 5 - 1, 300, 4);
        cast(SKINNING, SpellCastTargets.UNIT, c.guid);
        assertEquals(Locks.SPELL_FAILED_LOW_CASTLEVEL, refusal());

        p.skills.learnSkill(Content.SKILL_SKINNING, LEVEL * 5, 300, 4);
        world.spells.rules.locks.roll((low, high) -> NEVER);
        cast(SKINNING, SpellCastTargets.UNIT, c.guid);
        run(SKINNING_MS + 100);
        assertEquals(Locks.SPELL_FAILED_TRY_AGAIN, refusal());
        assertFalse(client.saw(Opcodes.SMSG_LOOT_RESPONSE));
        world.spells.rules.locks.roll((low, high) -> high);
        cast(SKINNING, SpellCastTargets.UNIT, c.guid);
        run(SKINNING_MS + 100);
        assertEquals(1, lootCount());

        world.combat.respawn(c);
        assertFalse(c.skinned);
        assertEquals(0, c.getInt(UpdateFields.UNIT_FIELD_FLAGS) & Unit.UNIT_FLAG_SKINNABLE);
        assertNotEquals(0, c.health());
    }
}
