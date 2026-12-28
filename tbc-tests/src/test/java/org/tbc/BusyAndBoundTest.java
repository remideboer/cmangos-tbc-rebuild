package org.tbc;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;
import org.tbc.common.WowBuffer;
import org.tbc.world.content.ItemTemplate;
import org.tbc.world.entity.Item;
import org.tbc.world.net.wow8606.Opcodes;
import org.tbc.world.net.wow8606.UpdateBuilder;
import org.tbc.world.net.wow8606.UpdateFields;
import org.tbc.world.spell.SpellEngine;

/** TP-SL34-1056 to 1057 (D-77, D-79): an item that binds when used, and a player behind a cast bar. */
class BusyAndBoundTest extends NpcScriptFixture {
    private static final int CARRIER = 8485;
    private static final int WHEN_USED = 3;
    private static final int WHEN_EQUIPPED = 2;
    private static final int SPELL = 10673;

    private Item carrier(int bonding) {
        spell(SPELL, SpellEngine.EFFECT_DUMMY, 0, 0);
        ItemTemplate t = new ItemTemplate();
        t.entry = CARRIER;
        t.bonding = bonding;
        t.spellId[0] = SPELL;
        world.objectMgr.items.put(CARRIER, t);
        Item it = new Item(world.nextItemGuid(), CARRIER);
        it.slot = 23;
        p.items.put((int) it.guid, it);
        return it;
    }

    private void use(Item it) {
        WowBuffer b = new WowBuffer(32);
        b.putU8(255);
        b.putU8(it.slot);
        b.putU8(0);
        b.putU8(1);
        b.putU64(UpdateBuilder.itemGuid(it));
        b.putU32(0);
        client.clear();
        client.handle(world, Opcodes.CMSG_USE_ITEM, b.array());
    }

    /** TP-SL34-1057 */
    @Test
    void aCatCarrierIsBoundAfterItsFirstUse() {
        Item it = carrier(WHEN_USED);
        assertFalse(it.soulbound);
        use(it);
        assertTrue(it.soulbound);
        assertEquals(1, client.valuesField(UpdateBuilder.itemGuid(it), UpdateFields.ITEM_FIELD_FLAGS) & 1);
        it = carrier(WHEN_EQUIPPED);
        use(it);
        assertFalse(it.soulbound, "a trinket for sale binds when worn");
    }

    /** TP-SL34-1056 */
    @Test
    void aPlayerIsBusyAsLongAsTheCastBarRuns() {
        spell(SPELL, SpellEngine.EFFECT_DUMMY, 0, 0, 1_500);
        p.spells.add(SPELL);
        client.castSpell(world, SPELL, 1, p.guid);
        assertTrue(p.busyCasting());
        run(2_000);
        assertFalse(p.busyCasting());
        client.castSpell(world, SPELL, 2, p.guid);
        assertTrue(p.busyCasting());
        world.spells.cancelCast(p, 0);
        assertFalse(p.busyCasting());
        client.castSpell(world, SPELL, 3, p.guid);
        p.x += 3;
        run(200);
        assertFalse(p.busyCasting(), "a step ends the cast");
    }
}
