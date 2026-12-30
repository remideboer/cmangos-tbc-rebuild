package org.tbc;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.tbc.common.WowBuffer;
import org.tbc.world.content.Content;
import org.tbc.world.content.GameObjectTemplate;
import org.tbc.world.content.ItemTemplate;
import org.tbc.world.content.LootRow;
import org.tbc.world.content.Spawn;
import org.tbc.world.entity.GameObject;
import org.tbc.world.entity.Item;
import org.tbc.world.net.wow8606.Opcodes;
import org.tbc.world.net.wow8606.UpdateBuilder;
import org.tbc.world.net.wow8606.UpdateFields;
import org.tbc.world.session.InventoryHandler;
import org.tbc.world.spell.GameObjectUse;
import org.tbc.world.spell.Locks;
import org.tbc.world.spell.SpellCastTargets;
import org.tbc.world.spell.SpellEngine;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** TP-SL34-234 to 238: what a vein, a door, a chest and a lockbox ask before they open. */
class LockTest extends NpcScriptFixture {
    private static final int MINING = 2_575;
    private static final int PICK_LOCK = 1_804;
    private static final int OPENING = 3_365;
    private static final int USE_KEY = 3_366;
    private static final int MINING_CAST_MS = 3_200;
    private static final int LOCKTYPE_OPEN = 5;

    private static final int VEIN_LOCK = 400;
    private static final int VEIN_SKILL = 245;
    private static final int DOOR_LOCK = 299;
    private static final int DOOR_SKILL = 175;
    private static final int BOX_LOCK = 24;
    private static final int BOX_SKILL = 70;

    private static final int KEY = 73_000;
    private static final int OTHER_KEY = 73_001;
    private static final int BOX = 73_002;
    private static final int CLAM = 73_003;
    private static final int ORE = 73_004;
    private static final int LOOT = 73_100;
    private static final int COPPER = 150;
    private static final int KEY_SLOT = 23;
    private static final int BOX_SLOT = 24;
    private static final int NEVER = -1_000;
    private static final int ALWAYS = 1_000;

    private int nextObject = 73_200;

    @BeforeEach
    void locks() {
        Locks locks = world.spells.rules.locks;
        locks.put(VEIN_LOCK, new Locks.Way(Locks.KEY_SKILL, Locks.LOCKTYPE_MINING, VEIN_SKILL));
        locks.put(DOOR_LOCK, new Locks.Way(Locks.KEY_ITEM, KEY, 0),
                new Locks.Way(Locks.KEY_SKILL, Locks.LOCKTYPE_PICKLOCK, DOOR_SKILL),
                new Locks.Way(Locks.KEY_SKILL, LOCKTYPE_OPEN, 0));
        locks.put(BOX_LOCK, new Locks.Way(Locks.KEY_SKILL, Locks.LOCKTYPE_PICKLOCK, BOX_SKILL),
                new Locks.Way(Locks.KEY_SKILL, LOCKTYPE_OPEN, 0));
        locks.roll((low, high) -> high);
        opener(MINING, SpellEngine.EFFECT_OPEN_LOCK, Locks.LOCKTYPE_MINING, MINING_CAST_MS);
        opener(PICK_LOCK, SpellEngine.EFFECT_OPEN_LOCK, Locks.LOCKTYPE_PICKLOCK, 0);
        opener(OPENING, SpellEngine.EFFECT_OPEN_LOCK, LOCKTYPE_OPEN, 0);
        opener(USE_KEY, SpellEngine.EFFECT_OPEN_LOCK_ITEM, 0, 0);
        p.spells.addAll(List.of(MINING, PICK_LOCK, OPENING));
        for (int id : new int[] {KEY, OTHER_KEY, BOX, CLAM, ORE}) {
            ItemTemplate t = new ItemTemplate();
            t.entry = id;
            t.name = "Item " + id;
            t.stackable = 1;
            world.objectMgr.items.put(id, t);
        }
        world.objectMgr.item(KEY).spellId[0] = USE_KEY;
        world.objectMgr.item(OTHER_KEY).spellId[0] = USE_KEY;
        world.objectMgr.item(BOX).lockId = BOX_LOCK;
        world.objectMgr.item(BOX).minMoney = COPPER;
        world.objectMgr.item(BOX).maxMoney = COPPER;
        List<LootRow> ore = List.of(new LootRow(ORE, 100f, 1, 1));
        world.objectMgr.gameObjectLoot.put(LOOT, ore);
        world.objectMgr.loot.containers.put(BOX, ore);
        world.objectMgr.loot.containers.put(CLAM, List.of(new LootRow(ORE, 100f, 1, 1), new LootRow(KEY, 100f, 1, 1)));
    }

    /** A spell that opens locks of one type. */
    private void opener(int id, int effect, int lockType, int castMs) {
        world.spells.catalog.putTemplate(id, effect, 0, 0, 0, 0, 0, 5f, castMs, 0, 0, 0,
                0, 0, 0, 0, 0, 0, 0, 0, 0, 0, lockType, 0, 0);
    }

    private GameObject object(int type, int lock, int flags) {
        int entry = nextObject++;
        int[] data = new int[24];
        data[type == GameObjectUse.TYPE_CHEST ? 0 : 1] = lock;
        if (type == GameObjectUse.TYPE_CHEST) {
            data[1] = LOOT;
            data[3] = 1;
        }
        world.objectMgr.gameObjects.put(entry, new GameObjectTemplate(entry, type, 1, "Object", "", "", "", data, 1f));
        GameObject go = world.objectMgr.spawnGameObject(new Spawn(entry, entry, p.mapId, p.x + 2, p.y, p.z, 0f));
        go.flags = flags;
        map.add(go);
        client.clear();
        return go;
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

    private void castAt(int spell, GameObject go) {
        cast(spell, SpellCastTargets.GAMEOBJECT, go.guid);
    }

    private Item carry(int entry, int slot) {
        Item it = new Item(world.nextItemGuid(), entry);
        it.slot = slot;
        p.items.put((int) it.guid, it);
        return it;
    }

    private void turnKey(Item key, GameObject go) {
        client.clear();
        WowBuffer b = new WowBuffer(48);
        b.putU8(255);
        b.putU8(key.slot);
        b.putU8(0);
        b.putU8(1);
        b.putU64(UpdateBuilder.itemGuid(key));
        b.putU32(SpellCastTargets.GAMEOBJECT);
        b.putPackedGuid(go.guid);
        client.handle(world, Opcodes.CMSG_USE_ITEM, b.array());
    }

    private void click(GameObject go) {
        client.clear();
        WowBuffer b = new WowBuffer(8);
        b.putU64(go.guid);
        client.handle(world, Opcodes.CMSG_GAMEOBJ_USE, b.array());
    }

    private void openItem(Item it) {
        client.clear();
        client.handle(world, Opcodes.CMSG_OPEN_ITEM, new byte[] {(byte) 255, (byte) it.slot});
    }

    /** The reason on the red line of the client: spell id, reason, cast count. */
    private int refusal() {
        byte[] b = client.payload(Opcodes.SMSG_CAST_RESULT);
        return b == null || b.length < 5 ? 0 : b[4] & 0xFF;
    }

    private int lootCount() {
        return client.payload(Opcodes.SMSG_LOOT_RESPONSE)[13];
    }

    @Test
    void oreAsksForItsSkillAndTheWholeCastBar() {
        GameObject vein = object(GameObjectUse.TYPE_CHEST, VEIN_LOCK, 0);
        p.skills.learnSkill(Content.SKILL_MINING, VEIN_SKILL - 1, 300, 4);
        castAt(MINING, vein);
        assertEquals(Locks.SPELL_FAILED_LOW_CASTLEVEL, refusal());
        assertFalse(client.saw(Opcodes.SMSG_SPELL_START));

        p.skills.learnSkill(Content.SKILL_MINING, VEIN_SKILL, 300, 4);
        castAt(MINING, vein);
        assertTrue(client.saw(Opcodes.SMSG_SPELL_START));
        run(3_000);
        assertFalse(client.saw(Opcodes.SMSG_LOOT_RESPONSE), "the pick is still swinging");
        run(400);
        assertEquals(1, lootCount());
    }

    @Test
    void walkingAwayFromAVeinLeavesItClosed() {
        GameObject vein = object(GameObjectUse.TYPE_CHEST, VEIN_LOCK, 0);
        p.skills.learnSkill(Content.SKILL_MINING, 300, 300, 4);
        castAt(MINING, vein);
        run(1_000);
        client.heartbeat(world, p.x + 1, p.y, p.z, p.o);
        run(3_000);
        assertFalse(client.saw(Opcodes.SMSG_LOOT_RESPONSE));
        assertTrue(client.saw(Opcodes.SMSG_SPELL_FAILURE));
    }

    @Test
    void aVeinThatIsJustWithinReachMayResist() {
        GameObject vein = object(GameObjectUse.TYPE_CHEST, VEIN_LOCK, 0);
        p.skills.learnSkill(Content.SKILL_MINING, VEIN_SKILL, 300, 4);
        world.spells.rules.locks.roll((low, high) -> NEVER);
        castAt(MINING, vein);
        assertEquals(0, refusal(), "the attempt itself starts");
        run(3_400);
        assertEquals(Locks.SPELL_FAILED_TRY_AGAIN, refusal());
        assertFalse(client.saw(Opcodes.SMSG_LOOT_RESPONSE));

        p.skills.learnSkill(Content.SKILL_MINING, 375, 375, 5);
        castAt(MINING, vein);
        run(3_400);
        assertEquals(1, lootCount(), "a master never fails");
    }

    @Test
    void aLockedDoorOpensForItsKeyOnly() {
        GameObject door = object(GameObjectUse.TYPE_DOOR, DOOR_LOCK, GameObjectUse.GO_FLAG_LOCKED);
        click(door);
        castAt(OPENING, door);
        assertEquals(SpellEngine.SPELL_FAILED_BAD_TARGETS, refusal());
        turnKey(carry(OTHER_KEY, KEY_SLOT + 5), door);
        assertEquals(SpellEngine.SPELL_FAILED_BAD_TARGETS, refusal());
        assertEquals(GameObjectUse.STATE_READY, door.state);

        turnKey(carry(KEY, KEY_SLOT), door);
        assertEquals(GameObjectUse.STATE_ACTIVE, door.state);
        assertEquals(GameObjectUse.STATE_ACTIVE, client.valuesField(door.guid, UpdateFields.GAMEOBJECT_STATE));
    }

    @Test
    void aRogueCanPickTheSameDoor() {
        GameObject door = object(GameObjectUse.TYPE_DOOR, DOOR_LOCK, GameObjectUse.GO_FLAG_LOCKED);
        p.skills.learnSkill(Content.SKILL_LOCKPICKING, DOOR_SKILL - 1, 350, 1);
        castAt(PICK_LOCK, door);
        assertEquals(Locks.SPELL_FAILED_LOW_CASTLEVEL, refusal());
        p.skills.learnSkill(Content.SKILL_LOCKPICKING, DOOR_SKILL, 350, 1);
        castAt(PICK_LOCK, door);
        assertEquals(GameObjectUse.STATE_ACTIVE, door.state);
        assertEquals(DOOR_SKILL + 1, p.skills.skillValue(Content.SKILL_LOCKPICKING), "a hard lock always teaches");
    }

    @Test
    void aLockedChestDoesNotOpenByHand() {
        GameObject chest = object(GameObjectUse.TYPE_CHEST, BOX_LOCK, GameObjectUse.GO_FLAG_LOCKED);
        click(chest);
        assertFalse(client.saw(Opcodes.SMSG_LOOT_RESPONSE));
        castAt(OPENING, chest);
        assertEquals(SpellEngine.SPELL_FAILED_BAD_TARGETS, refusal());
        p.skills.learnSkill(Content.SKILL_LOCKPICKING, 350, 350, 1);
        castAt(PICK_LOCK, chest);
        assertEquals(1, lootCount());
        assertEquals(350, p.skills.skillValue(Content.SKILL_LOCKPICKING), "an easy lock teaches nothing");

        GameObject open = object(GameObjectUse.TYPE_CHEST, BOX_LOCK, 0);
        castAt(OPENING, open);
        assertEquals(1, lootCount());
    }

    @Test
    void aLockboxStaysShutUntilItIsPickedAndGoesWhenItIsEmpty() {
        Item box = carry(BOX, BOX_SLOT);
        long guid = UpdateBuilder.itemGuid(box);
        openItem(box);
        assertEquals(InventoryHandler.EQUIP_ERR_ITEM_LOCKED,
                client.payload(Opcodes.SMSG_INVENTORY_CHANGE_FAILURE)[0]);
        assertEquals(guid, new WowBuffer(java.util.Arrays.copyOfRange(
                client.payload(Opcodes.SMSG_INVENTORY_CHANGE_FAILURE), 1, 9)).getU64(),
                "without it the client keeps the box locked for Pick Lock (TP-SL34-384)");
        assertFalse(client.saw(Opcodes.SMSG_LOOT_RESPONSE));

        p.skills.learnSkill(Content.SKILL_LOCKPICKING, BOX_SKILL, 350, 1);
        world.spells.rules.locks.roll((low, high) -> ALWAYS);
        cast(PICK_LOCK, SpellCastTargets.ITEM, guid);
        byte[] window = client.payload(Opcodes.SMSG_LOOT_RESPONSE);
        assertEquals(COPPER, new WowBuffer(java.util.Arrays.copyOfRange(window, 9, 13)).getU32());
        assertEquals(1, lootCount());
        assertEquals(Content.ITEM_DYNFLAG_UNLOCKED, client.valuesField(guid, UpdateFields.ITEM_FIELD_FLAGS));
        assertEquals(BOX_SKILL + 1, p.skills.skillValue(Content.SKILL_LOCKPICKING));
        cast(PICK_LOCK, SpellCastTargets.ITEM, guid);
        assertTrue(refusal() != 0, "it is open already");

        int before = p.money;
        client.lootMoney(world);
        assertEquals(before + COPPER, p.money);
        client.lootRelease(world, guid);
        assertEquals(box, p.itemAt(0, BOX_SLOT), "the ore is still in it");
        openItem(box);
        client.autostoreLootItem(world, 0);
        assertTrue(p.items.values().stream().anyMatch(it -> it.entry == ORE));
        client.lootRelease(world, guid);
        assertNull(p.itemAt(0, BOX_SLOT));
    }

    @Test
    void aClamKeepsWhatWasLeftInIt() {
        Item clam = carry(CLAM, BOX_SLOT);
        openItem(clam);
        assertEquals(2, lootCount());
        client.autostoreLootItem(world, 0);
        client.lootRelease(world, UpdateBuilder.itemGuid(clam));
        openItem(clam);
        assertEquals(1, lootCount());
        client.autostoreLootItem(world, 1);
        client.lootRelease(world, UpdateBuilder.itemGuid(clam));
        assertNull(p.itemAt(0, BOX_SLOT));
    }
}
