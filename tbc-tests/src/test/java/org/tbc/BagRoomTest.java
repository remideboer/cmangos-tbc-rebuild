package org.tbc;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.tbc.world.content.ItemTemplate;
import org.tbc.world.entity.Creature;
import org.tbc.world.entity.Item;
import org.tbc.world.entity.Player;
import org.tbc.world.net.wow8606.Opcodes;
import org.tbc.world.net.wow8606.UpdateFields;
import org.tbc.world.spell.AuraEngine;
import org.tbc.world.spell.AuraTargets;
import org.tbc.world.spell.SpellEngine;
import org.tbc.world.spell.SpellRules;

/** D-62: what is made or won and has no room in the bags says so. Bytes as in client-re/notes/p5-inventory.md. */
class BagRoomTest extends NpcScriptFixture {
    private static final int INVENTORY_FULL = 50;
    private static final int CANT_CARRY_MORE = 17;
    private static final int DONT_REPORT = 0x19;
    private static final int SHARD = 6265;
    private static final int DRAIN_SOUL = 1120;
    private static final int CONJURE = 74_400;
    private static final int WATER = 74_401;
    private static final int THREAD = 74_402;
    private static final int STONE = 74_403;
    private static final int CREATE_HEALTHSTONE = 6201;
    private static final int HEALTHSTONE = 5512;
    private static final int COST = 60;
    private static final int MANA = 1_000;

    @BeforeEach
    void items() {
        p.level = 40;
        p.setInt(UpdateFields.UNIT_FIELD_MAXPOWER1, MANA);
        p.setInt(UpdateFields.UNIT_FIELD_POWER1, MANA);
        item(SHARD, 1, 0);
        item(WATER, 20, 0);
        item(THREAD, 20, 0);
        item(STONE, 1, 1);
        item(HEALTHSTONE, 1, 1);
        makes(WATER, 2);
    }

    /** TP-SL34-842: no Soul Shard without room, and the client hears why. */
    @Test
    void aSoulWithoutRoomSaysThatTheBagsAreFull() {
        int aura = SpellEngine.EFFECT_APPLY_AURA;
        world.spells.catalog.putTemplate(DRAIN_SOUL, aura, SpellEngine.SPELL_AURA_PERIODIC_DAMAGE, 32, 0, 20, 20, 100f, 0, 0, 0,
                10_000, aura, AuraEngine.SPELL_AURA_CHANNEL_DEATH_ITEM, 1, 1, 0, 0, 0, 0, 0, 0, 0, SHARD, 0, 1_000, 0, 0, 0);
        world.spells.rules.auraTargets.put(DRAIN_SOUL, new AuraTargets.Row(0, 0, 0, new int[] {aura, aura, 0},
                new int[] {6, 6, 0}, new int[3]));
        world.spells.rules.put(DRAIN_SOUL, new SpellRules.Row(5, 0x4000L, 0, 1f, 0f, 0, 0));
        fill();
        Creature foe = npc(MONSTER, 25);
        foe.level = p.level;
        foe.setHealth(10);
        cast(DRAIN_SOUL, foe.guid);
        run(4_000);
        assertFalse(foe.alive());
        assertEquals(0, held(SHARD));
        assertRefusal(INVENTORY_FULL);
    }

    /** TP-SL34-843: a spell that conjures does not start, costs nothing and says why, also without reagents. */
    @Test
    void conjuringWithoutRoomDoesNotStart() {
        fill();
        cast(CONJURE, 0);
        assertRefusal(INVENTORY_FULL);
        assertEquals(DONT_REPORT, client.payload(Opcodes.SMSG_CAST_RESULT)[4] & 0xFF, "one message is enough");
        assertFalse(client.saw(Opcodes.SMSG_SPELL_GO));
        assertEquals(MANA, p.getInt(UpdateFields.UNIT_FIELD_POWER1));
        assertEquals(0, held(WATER));
    }

    /** TP-SL34-843: a recipe keeps its materials. */
    @Test
    void aRecipeWithoutRoomKeepsItsMaterials() {
        world.spells.reagents.put(CONJURE, THREAD, 1);
        fill();
        first().entry = THREAD;
        first().count = 2;
        cast(CONJURE, 0);
        assertRefusal(INVENTORY_FULL);
        assertEquals(2, held(THREAD));
    }

    /** TP-SL34-843: everything must fit, and a stack that is not full counts as room. */
    @Test
    void aStackThatIsNotFullHasRoom() {
        fill();
        first().entry = WATER;
        first().count = 19;
        cast(CONJURE, 0);
        assertRefusal(INVENTORY_FULL);
        assertEquals(19, held(WATER));

        first().count = 18;
        client.clear();
        cast(CONJURE, 0);
        assertFalse(client.saw(Opcodes.SMSG_INVENTORY_CHANGE_FAILURE));
        assertEquals(20, held(WATER));
    }

    /** TP-SL34-843: a second one of what you can have only once. */
    @Test
    void aSecondUniqueItemIsRefused() {
        makes(STONE, 1);
        cast(CONJURE, 0);
        assertEquals(1, held(STONE));
        assertFalse(client.saw(Opcodes.SMSG_INVENTORY_CHANGE_FAILURE));
        run(2_000);
        client.clear();
        cast(CONJURE, 0);
        assertRefusal(CANT_CARRY_MORE);
        assertEquals(1, held(STONE));
    }

    /** TP-SL34-843: a healthstone comes from a script, which says it as well. */
    @Test
    void aHealthstoneWithoutRoomSaysSo() {
        spell(CREATE_HEALTHSTONE, SpellEngine.EFFECT_DUMMY, 0, 0);
        fill();
        cast(CREATE_HEALTHSTONE, 0);
        run(500);
        assertEquals(0, held(HEALTHSTONE));
        assertRefusal(INVENTORY_FULL);
    }

    private void assertRefusal(int message) {
        assertEquals(1, packets(Opcodes.SMSG_INVENTORY_CHANGE_FAILURE).size());
        byte[] refusal = client.payload(Opcodes.SMSG_INVENTORY_CHANGE_FAILURE);
        assertEquals(18, refusal.length);
        assertEquals(message, refusal[0]);
    }

    private void makes(int item, int count) {
        world.spells.catalog.putTemplate(CONJURE, SpellEngine.EFFECT_CREATE_ITEM, 0, 1, COST, count, count, 0f, 0, 0, 0, 0,
                0, 0, 0, 0, 0, 0, 0, 0, 0, 0, item, 0, 0);
    }

    private void cast(int spell, long at) {
        p.spells.add(spell);
        client.castSpell(world, spell, 1, at);
    }

    /** Every place in the backpack holds a sword; there are no other bags. */
    private void fill() {
        for (int slot = Player.INVENTORY_SLOT_ITEM_START; slot < Player.INVENTORY_SLOT_ITEM_END; slot++) {
            if (p.itemAt(0, slot) == null) {
                Item it = new Item(900_000 + slot, 25);
                it.slot = slot;
                it.count = 1;
                p.items.put((int) it.guid, it);
            }
        }
        client.clear();
    }

    private Item first() {
        return p.itemAt(0, Player.INVENTORY_SLOT_ITEM_START);
    }

    private int held(int item) {
        return p.items.values().stream().filter(i -> i.entry == item).mapToInt(i -> i.count).sum();
    }

    private void item(int entry, int stack, int most) {
        ItemTemplate t = new ItemTemplate();
        t.entry = entry;
        t.name = "Item";
        t.stackable = stack;
        t.maxCount = most;
        world.objectMgr.items.put(entry, t);
    }
}
