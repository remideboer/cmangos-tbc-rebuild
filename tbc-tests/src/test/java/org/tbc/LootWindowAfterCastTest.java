package org.tbc;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.tbc.common.WowBuffer;
import org.tbc.world.content.Content;
import org.tbc.world.content.GameObjectTemplate;
import org.tbc.world.content.ItemTemplate;
import org.tbc.world.content.LootRow;
import org.tbc.world.content.Spawn;
import org.tbc.world.entity.Creature;
import org.tbc.world.entity.GameObject;
import org.tbc.world.entity.Item;
import org.tbc.world.entity.Unit;
import org.tbc.world.net.wow8606.Opcodes;
import org.tbc.world.net.wow8606.UpdateBuilder;
import org.tbc.world.net.wow8606.UpdateFields;
import org.tbc.world.spell.GameObjectUse;
import org.tbc.world.spell.Locks;
import org.tbc.world.spell.SpellCastTargets;
import org.tbc.world.spell.SpellEngine;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;

/**
 * TP-SL34-1349 to 1351, D-117: the client closes its loot window when SMSG_SPELL_GO ends its own cast (Wow.exe
 * 0x617a30), so a window that comes before that packet is gone at once.
 */
class LootWindowAfterCastTest extends NpcScriptFixture {
    private static final int GATHER = 99_401;
    private static final int CAST_MS = 1_500;
    private static final int FIND = 74_301;
    private static final int SOURCE = 74_302;
    private static final int TABLE = 74_303;
    private static final int NODE = 74_304;
    private static final int PROSPECTABLE = 0x40000;
    private static final int ENCHANTING = 333;

    @BeforeEach
    void finds() {
        for (int id : new int[] {FIND, SOURCE}) {
            ItemTemplate t = new ItemTemplate();
            t.entry = id;
            t.name = "Item " + id;
            t.stackable = 20;
            world.objectMgr.items.put(id, t);
        }
        world.spells.rules.locks.roll((low, high) -> high);
        p.spells.add(GATHER);
    }

    private static List<LootRow> find() {
        return List.of(new LootRow(FIND, 100f, 1, 1));
    }

    /** TP-SL34-1349 */
    @Test
    void theHideCanBeTakenFromTheWindow() {
        world.objectMgr.skinning.rows.put(TABLE, find());
        spell(GATHER, SpellEngine.EFFECT_SKINNING, 0, 0, CAST_MS);
        Creature beast = npc(MONSTER, 3);
        world.objectMgr.skinning.lootIdByEntry.put(beast.entry, TABLE);
        beast.setHealth(0);
        beast.setInt(UpdateFields.UNIT_FIELD_FLAGS, Unit.UNIT_FLAG_SKINNABLE);

        cast(SpellCastTargets.UNIT, beast.guid);

        takeAll(beast.guid);
    }

    /** TP-SL34-1350 */
    @ParameterizedTest
    @ValueSource(ints = {Content.SKILL_HERBALISM, Content.SKILL_MINING})
    void anHerbAndAVeinStayOpen(int skill) {
        int lock = skill == Content.SKILL_MINING ? Locks.LOCKTYPE_MINING : Locks.LOCKTYPE_HERBALISM;
        world.spells.catalog.putTemplate(GATHER, SpellEngine.EFFECT_OPEN_LOCK, 0, 0, 0, 0, 0, 5f, CAST_MS, 0, 0, 0,
                0, 0, 0, 0, 0, 0, 0, 0, 0, 0, lock, 0, 0);
        p.skills.learnSkill(skill, 1, 75, 1);
        int[] data = new int[24];
        data[1] = TABLE;
        data[3] = 1;
        world.objectMgr.gameObjects.put(NODE,
                new GameObjectTemplate(NODE, GameObjectUse.TYPE_CHEST, 269, "Node", "", "", "", data, 1f));
        world.objectMgr.gameObjectLoot.put(TABLE, find());
        GameObject node = world.objectMgr.spawnGameObject(new Spawn(1, NODE, p.mapId, p.x + 2, p.y, p.z, 0f));
        map.add(node);

        cast(SpellCastTargets.GAMEOBJECT, node.guid);

        takeAll(node.guid);
    }

    /** TP-SL34-1351 */
    @ParameterizedTest
    @ValueSource(ints = {SpellEngine.EFFECT_DISENCHANT, SpellEngine.EFFECT_PROSPECTING})
    void whatIsMadeOfAnItemStaysOpen(int effect) {
        spell(GATHER, effect, 0, 0, CAST_MS);
        p.skills.learnSkill(ENCHANTING, 1, 75, 1);
        p.skills.learnSkill(Content.SKILL_JEWELCRAFTING, 1, 75, 1);
        ItemTemplate source = world.objectMgr.item(SOURCE);
        source.disenchantId = TABLE;
        source.flags = PROSPECTABLE;
        world.objectMgr.loot.disenchanted.put(TABLE, find());
        world.objectMgr.loot.prospected.put(SOURCE, find());
        Item it = new Item(world.nextItemGuid(), SOURCE);
        it.slot = p.firstFreeBagSlot();
        it.count = 5;
        p.items.put((int) it.guid, it);

        long guid = UpdateBuilder.itemGuid(it);
        cast(SpellCastTargets.ITEM, guid);

        takeAll(guid);
    }

    private void cast(int mask, long target) {
        client.clear();
        WowBuffer b = new WowBuffer(32);
        b.putU32(GATHER);
        b.putU8(1);
        b.putU32(mask);
        b.putPackedGuid(target);
        client.handle(world, Opcodes.CMSG_CAST_SPELL, b.array());
        run(CAST_MS + 200);
    }

    /** What the player sees: a click on the first row, if the window is still there. */
    private void takeAll(long guid) {
        assertEquals(guid, windowOnScreen(), "the window that is still open after the cast");
        client.autostoreLootItem(world, 0);
        assertEquals(1, p.items.values().stream().filter(it -> it.entry == FIND).mapToInt(it -> it.count).sum());
    }

    /** The rule of the client: SMSG_LOOT_RESPONSE opens, the end of the own cast closes. 0 = no window. */
    private long windowOnScreen() {
        long open = 0;
        for (int i = 0; i < client.opcodes.size(); i++) {
            WowBuffer b = new WowBuffer(client.payloads.get(i));
            if (client.opcodes.get(i) == Opcodes.SMSG_LOOT_RESPONSE) {
                open = b.getU64();
            } else if (client.opcodes.get(i) == Opcodes.SMSG_SPELL_GO && b.getPackedGuid() == p.guid
                    && b.getPackedGuid() == p.guid && b.getU32() == GATHER) {
                open = 0;
            }
        }
        return open;
    }
}
