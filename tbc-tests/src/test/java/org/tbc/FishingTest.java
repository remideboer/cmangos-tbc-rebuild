package org.tbc;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.tbc.bdd.WowClientDouble;
import org.tbc.common.WowBuffer;
import org.tbc.world.content.Content;
import org.tbc.world.content.GameObjectTemplate;
import org.tbc.world.content.ItemTemplate;
import org.tbc.world.content.LootRow;
import org.tbc.world.content.Spawn;
import org.tbc.world.entity.GameObject;
import org.tbc.world.entity.Item;
import org.tbc.world.entity.Player;
import org.tbc.world.net.wow8606.Opcodes;
import org.tbc.world.net.wow8606.UpdateFields;
import org.tbc.world.spell.AuraEngine;
import org.tbc.world.spell.Fishing;
import org.tbc.world.spell.Passives;
import org.tbc.world.spell.SpellEngine;
import org.tbc.world.world.Account;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** TP-SL34-244 to 247: the bobber, the bite, the catch and schools of fish. */
class FishingTest extends NpcScriptFixture {
    private static final int FISHING = 7_620;
    private static final int SKILL_UP = 990_940;
    private static final int CHANNELED = 0x4;
    private static final int MOVES_END_IT = 0x8;
    private static final int LASTS_MS = 22_000;
    private static final int BOBBER = 35_591;
    private static final int SCHOOL = 75_200;
    private static final int POLE = 75_000;
    private static final int COMMON = 75_001;
    private static final int LOCAL = 75_002;
    private static final int SCHOOLED = 75_003;
    private static final int ZONE = 40;
    private static final int LAKE = 108;
    private static final int NOT_FISHABLE = 0x36;
    private static final int BEHIND_A_WALL = 0x2C;
    private static final int NO_POLE = 0x1B;
    private static final int MAIN_HAND = 15;
    private static final int CLIENT_FISHING = 3;

    private float surface = 12.5f;
    private boolean clear = true;
    private int[] areas = {LAKE, ZONE};
    /** 0 rolls the lowest number, 100 the highest. */
    private int luck;

    @BeforeEach
    void lake() {
        world.spells.catalog.putTemplate(FISHING, SpellEngine.EFFECT_TRANS_DOOR, 0, 1, 0, 0, 0, 0f, 0, 0, 0, LASTS_MS,
                0, 0, 0, 0, 0, 0, 0, 0, 0, 0, BOBBER, 0, 0);
        world.spells.rules.noteChannel(FISHING, CHANNELED);
        world.spells.rules.channels.put(FISHING, MOVES_END_IT, 39);
        p.spells.add(FISHING);
        object(BOBBER, 17, new int[24]);
        int[] school = new int[24];
        school[1] = SCHOOL;
        school[2] = 2;
        school[3] = 2;
        object(SCHOOL, 25, school);
        for (int id : new int[] {POLE, COMMON, LOCAL, SCHOOLED}) {
            ItemTemplate t = new ItemTemplate();
            t.entry = id;
            t.name = "Item " + id;
            t.stackable = 20;
            world.objectMgr.items.put(id, t);
        }
        world.objectMgr.loot.fish.put(ZONE, List.of(new LootRow(COMMON, 100f, 1, 1)));
        world.objectMgr.gameObjectLoot.put(SCHOOL, List.of(new LootRow(SCHOOLED, 100f, 1, 1)));
        world.objectMgr.loot.fishingSkill.put(ZONE, 50);
        world.spells.rules.fishing.roll((low, high) -> low + (high - low) * luck / 100);
        world.spells.rules.fishing.waters = new Fishing.Waters() {
            @Override
            public float surface(int mapId, float x, float y) {
                return surface;
            }

            @Override
            public boolean clear(Player from, float x, float y, float z) {
                return clear;
            }

            @Override
            public int[] areas(Player who, float x, float y) {
                return areas;
            }
        };
        p.skills.learnSkill(Content.SKILL_FISHING, 60, 75, 1);
        Item pole = new Item(world.nextItemGuid(), POLE);
        pole.slot = MAIN_HAND;
        pole.itemClass = 2;
        pole.subClass = 20;
        p.items.put((int) pole.guid, pole);
        client.clear();
    }

    private void object(int entry, int type, int[] data) {
        world.objectMgr.gameObjects.put(entry, new GameObjectTemplate(entry, type, 1, "Object", "", "", "", data, 1f));
    }

    private void cast() {
        client.clear();
        client.castSpell(world, FISHING, 1, 0L);
    }

    private GameObject bobber() {
        return map.gameObjects.values().stream().filter(go -> go.type == 17).findFirst().orElse(null);
    }

    private GameObject school(float away) {
        GameObject go = world.objectMgr.spawnGameObject(new Spawn(1, SCHOOL, p.mapId, p.x + away, p.y, p.z, 0f));
        map.add(go);
        return go;
    }

    private void click(GameObject go) {
        client.clear();
        WowBuffer b = new WowBuffer(8);
        b.putU64(go.guid);
        client.handle(world, Opcodes.CMSG_GAMEOBJ_USE, b.array());
    }

    /** With the lowest rolls the fish bites three seconds before the end. */
    private GameObject bite() {
        cast();
        GameObject bobber = bobber();
        run(LASTS_MS - 3_000 + 100);
        return bobber;
    }

    private int refused() {
        byte[] result = client.payload(Opcodes.SMSG_CAST_RESULT);
        return result.length < 5 ? 0 : result[4] & 0xFF;
    }

    /** guid, kind, gold, count, then slot, item. */
    private int fishOnTheHook() {
        WowBuffer loot = new WowBuffer(client.payload(Opcodes.SMSG_LOOT_RESPONSE));
        loot.getU64();
        assertEquals(CLIENT_FISHING, loot.getU8(), "the client shows the window of a catch");
        assertEquals(0, loot.getU32());
        assertEquals(1, loot.getU8());
        loot.getU8();
        return loot.getU32();
    }

    private long carried(int item) {
        return p.items.values().stream().filter(it -> it.entry == item).mapToInt(it -> it.count).sum();
    }

    @Test
    void theBobberLiesOnTheWaterAndTheChannelHoldsIt() {
        cast();

        GameObject bobber = bobber();
        double yards = p.distance2d(bobber);
        assertTrue(yards >= 10 && yards < 11, "10 to 20 yards ahead: " + yards);
        assertEquals(surface, bobber.z);
        assertEquals(p.guid, bobber.getGuid(UpdateFields.OBJECT_FIELD_CREATED_BY));
        assertEquals(bobber.guid, p.getGuid(UpdateFields.UNIT_FIELD_CHANNEL_OBJECT));
        assertTrue(client.saw(Opcodes.MSG_CHANNEL_START));
    }

    @Test
    void itNeedsAPoleAndOpenWater() {
        surface = Float.NaN;
        cast();
        assertEquals(NOT_FISHABLE, refused());
        surface = 1f;
        clear = false;
        cast();
        assertEquals(BEHIND_A_WALL, refused());
        clear = true;
        p.items.values().stream().filter(it -> it.entry == POLE).forEach(it -> it.subClass = 7);
        cast();
        assertEquals(NO_POLE, refused());
        WowBuffer b = new WowBuffer(client.payload(Opcodes.SMSG_CAST_RESULT));
        b.skip(6);
        assertEquals(2, b.getU32());
        assertEquals(1 << 20, b.getU32(), "the client names the pole");
        p.items.clear();
        cast();
        assertEquals(NO_POLE, refused());
        assertNull(bobber());
    }

    @Test
    void theFishBitesAndGoesIntoTheBags() {
        GameObject bobber = bite();

        WowBuffer splash = new WowBuffer(client.payload(Opcodes.SMSG_GAMEOBJECT_CUSTOM_ANIM));
        assertEquals(bobber.guid, splash.getU64());
        click(bobber);

        assertEquals(COMMON, fishOnTheHook());
        assertTrue(client.saw(Opcodes.MSG_CHANNEL_UPDATE), "the channel is over");
        assertFalse(p.channeling);
        assertEquals(bobber, bobber(), "it stays while the window is open");
        client.autostoreLootItem(world, 0);
        client.lootRelease(world, bobber.guid);
        assertEquals(1, carried(COMMON));
        assertNull(bobber());
        assertEquals(61, p.skills.skillValue(Content.SKILL_FISHING));
        world.addSession(client.session());
        run(100);
        assertEquals(75 << 16 | 61, client.valuesField(p.guid, p.skills.skillFields(Content.SKILL_FISHING).get(1)),
                "the client shows the new skill");
    }

    @Test
    void aClickBeforeTheBiteCatchesNothing() {
        cast();
        run(1_000);
        click(bobber());

        assertTrue(client.saw(Opcodes.SMSG_FISH_NOT_HOOKED));
        assertFalse(client.saw(Opcodes.SMSG_LOOT_RESPONSE));
        assertNull(bobber());
        assertEquals(60, p.skills.skillValue(Content.SKILL_FISHING));
    }

    @Test
    void theFishLetsGoAfterFiveSeconds() {
        luck = 100;
        cast();
        run(LASTS_MS - 17_000 + 100);
        assertTrue(client.saw(Opcodes.SMSG_GAMEOBJECT_CUSTOM_ANIM));
        run(4_800);
        assertFalse(client.saw(Opcodes.SMSG_FISH_NOT_HOOKED));
        run(300);
        assertTrue(client.saw(Opcodes.SMSG_FISH_NOT_HOOKED));
        assertNull(bobber());
        assertFalse(p.channeling);
    }

    @Test
    void walkingAwayPullsTheBobberOut() {
        cast();
        client.heartbeat(world, p.x + 3, p.y, p.z, p.o);
        run(200);

        assertNull(bobber());
        assertEquals(0L, p.getGuid(UpdateFields.UNIT_FIELD_CHANNEL_OBJECT));
    }

    @Test
    void aPlainSkillDecidesWhetherTheFishEscapes() {
        luck = 16;
        GameObject bobber = bite();
        run(1_500);
        // 60 against 50 leaves 15 percent, and this roll is 16.
        click(bobber);
        assertTrue(client.saw(Opcodes.SMSG_FISH_ESCAPED));
        assertFalse(client.saw(Opcodes.SMSG_LOOT_RESPONSE));
        assertEquals(61, p.skills.skillValue(Content.SKILL_FISHING), "that teaches as much");

        luck = 0;
        world.objectMgr.loot.fishingSkill.put(LAKE, 62);
        click(bite());
        assertTrue(client.saw(Opcodes.SMSG_FISH_ESCAPED), "the lake asks for more than its zone");
        click(bite());
        assertTrue(client.saw(Opcodes.SMSG_LOOT_RESPONSE), "62 is enough");
    }

    @Test
    void aBetterPoleCountsForTheCatch() {
        world.objectMgr.loot.fishingSkill.put(ZONE, 70);
        world.spells.catalog.putTemplate(SKILL_UP, SpellEngine.EFFECT_APPLY_AURA, AuraEngine.SPELL_AURA_MOD_SKILL, 1, 0, 20, 20,
                0f, 0, 0, 0, 60_000, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, Content.SKILL_FISHING, 0, 0);
        world.spells.rules.passives.put(SKILL_UP, new Passives.Row("Fishing:0", 0, -1, 0, 0));
        ItemTemplate pole = world.objectMgr.item(POLE);
        pole.itemClass = 2;
        pole.subClass = 20;
        pole.spellId[0] = SKILL_UP;
        pole.spellTrigger[0] = 1;
        p.gearStale = true;
        run(200);

        assertEquals(60, p.skills.skillValue(Content.SKILL_FISHING));
        assertEquals(80, p.skills.skillTotal(Content.SKILL_FISHING));
        click(bite());
        assertTrue(client.saw(Opcodes.SMSG_LOOT_RESPONSE));
    }

    @Test
    void aSchoolGivesItsOwnFishAndIsGoneAfterAFewCatches() {
        world.objectMgr.loot.fishingSkill.put(ZONE, 300);
        school(40);
        GameObject school = school(12);
        school.guid++;
        map.add(school);
        for (int i = 1; i <= 2; i++) {
            assertTrue(school.spawned);
            click(bite());
            assertEquals(SCHOOLED, fishOnTheHook(), "whatever the skill");
            assertNull(bobber());
            client.clear();
            client.autostoreLootItem(world, 0);
            client.lootRelease(world, school.guid);
            assertEquals(i, carried(SCHOOLED));
        }
        assertFalse(school.spawned);
        assertTrue(client.saw(Opcodes.SMSG_DESTROY_OBJECT));
        world.objectMgr.loot.fishingSkill.clear();
        click(bite());
        assertEquals(COMMON, fishOnTheHook());
    }

    @Test
    void aZoneWithoutFishGivesAnEmptyWindow() {
        areas = new int[] {1, 2};
        click(bite());
        byte[] loot = client.payload(Opcodes.SMSG_LOOT_RESPONSE);
        assertEquals(0, loot[loot.length - 1]);
    }

    @Test
    void theBobberOfSomebodyElseDoesNothing() {
        WowClientDouble other = enter(new Account(2, "OTHER", new byte[40], 3, 1, "Win", "x86"), "Other", 1);
        GameObject bobber = bite();
        assertTrue(other.saw(Opcodes.SMSG_GAMEOBJECT_CUSTOM_ANIM), "they see the splash");
        other.clear();
        WowBuffer b = new WowBuffer(8);
        b.putU64(bobber.guid);
        other.handle(world, Opcodes.CMSG_GAMEOBJ_USE, b.array());
        assertTrue(other.opcodes.isEmpty());
        assertEquals(bobber, bobber());
    }

    @Test
    void aSecondCastAndALogoutTakeTheOldBobberAway() {
        GameObject first = bite();
        click(first);
        cast();
        assertFalse(map.gameObjects.containsValue(first));
        run(LASTS_MS - 3_000 + 100);
        click(bobber());
        map.players.remove(p.guid);
        world.spells.rules.update(world.spells, world.nowMs());
        assertNull(bobber());
        assertArrayEquals(new int[] {LAKE, ZONE}, areas);
    }
}
