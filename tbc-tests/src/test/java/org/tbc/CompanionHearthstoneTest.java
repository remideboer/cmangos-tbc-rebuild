package org.tbc;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.tbc.bdd.WowClientDouble;
import org.tbc.common.WowBuffer;
import org.tbc.world.companion.Companion;
import org.tbc.world.companion.CompanionService;
import org.tbc.world.companion.role.CompanionRole;
import org.tbc.world.content.Content;
import org.tbc.world.content.CreatureTemplate;
import org.tbc.world.entity.Creature;
import org.tbc.world.entity.Item;
import org.tbc.world.entity.Pet;
import org.tbc.world.entity.Player;
import org.tbc.world.entity.Unit;
import org.tbc.world.map.GameMap;
import org.tbc.world.net.wow8606.Opcodes;
import org.tbc.world.net.wow8606.UpdateBuilder;
import org.tbc.world.net.wow8606.UpdateFields;
import org.tbc.world.session.PetHandler;
import org.tbc.world.spell.PetCare;
import org.tbc.world.spell.PetStats;
import org.tbc.world.spell.SpellEngine;
import org.tbc.world.world.Teleports;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** TP-SL34-950 to 959: companions travel with the Hearthstone of their owner. */
class CompanionHearthstoneTest extends NpcScriptFixture {
    private static final int CAST_MS = 10_000;
    private static final int KALIMDOR = 1;
    private static final float INN_X = -400f;
    private static final float INN_Y = -2_645f;
    private static final float INN_Z = 96f;
    private static final double BESIDE = 6;
    private static final int DEADMINES = 36;
    private static final int BOAR = 113;
    private static final int BOARS = 5;
    private static final int CALL_PET = 883;

    private Companion helper;
    private Companion second;

    @BeforeEach
    void setUp() {
        for (String name : List.of("Helper", "Second")) {
            world.characters.save(world.characters.create(client.session().account().id(), name, 1, 1, 0, 1, 1, 1, 1, 0,
                    world.objectMgr));
        }
        world.addSession(client.session());
        helper = companion("Helper");
        second = companion("Second");
    }

    private Companion companion(String name) {
        assertEquals("Companion summoned.", world.companions.summon(world, p, name));
        for (Companion c : p.companions) {
            if (c != null && name.equals(c.snapshot().name)) {
                return c;
            }
        }
        throw new AssertionError("no companion " + name);
    }

    private void innAt(int mapId, float x, float y, float z) {
        p.setHomebindToLocation(mapId, 12, x, y, z);
    }

    private void click() {
        Item stone = new Item(world.nextItemGuid(), Content.ITEM_HEARTHSTONE);
        stone.slot = p.firstFreeBagSlot();
        p.items.put((int) stone.guid, stone);
        client.clear();
        WowBuffer use = new WowBuffer(20);
        use.putU8(255);
        use.putU8(stone.slot);
        use.putU8(0);
        use.putU8(1);
        use.putU64(UpdateBuilder.itemGuid(stone));
        use.putU32(0);
        client.handle(world, Opcodes.CMSG_USE_ITEM, use.array());
        assertTrue(client.saw(Opcodes.SMSG_SPELL_START), "the cast bar runs");
    }

    private void hearth() {
        click();
        run(CAST_MS);
        assertTrue(client.saw(Opcodes.SMSG_SPELL_GO), "the cast is done");
    }

    private GameMap here() {
        return world.map(p.mapId, p.instanceId);
    }

    private void assertBeside(Companion c) {
        Creature body = c.worldBody();
        assertSame(body, here().creatures.get(body.guid), "on the map of its owner");
        assertEquals(p.mapId, body.mapId);
        assertTrue(body.distance2d(p) <= BESIDE, "beside its owner, not " + body.distance2d(p) + " yards away");
        assertEquals(p.z, body.z, BESIDE);
    }

    /** Position in the list of what the client got, of the last packet that says {@code guid} is gone. */
    private int destroyedAt(long guid) {
        int at = -1;
        for (int i = 0; i < client.opcodes.size(); i++) {
            if (client.opcodes.get(i) == Opcodes.SMSG_DESTROY_OBJECT && WowClientDouble.u64le(client.payloads.get(i), 0) == guid) {
                at = i;
            }
        }
        return at;
    }

    /** TP-SL34-950: on the same map, also one that was told to stay behind out of sight. */
    @Test
    void sameMap() {
        innAt(p.mapId, p.x + 1_500, p.y + 300, p.z);
        helper.pet().commandState = PetHandler.COMMAND_STAY;
        Creature far = helper.worldBody();
        float x = far.x;
        far.relocate(far.x - 400, far.y, far.z, far.o);
        map.reindex(far, x, far.y);

        hearth();

        assertBeside(helper);
        assertBeside(second);
        assertEquals(PetHandler.COMMAND_STAY, helper.pet().commandState, "its order stands");
        assertTrue(destroyedAt(far.guid) >= 0, "the client drops it at the old place");
        assertTrue(client.session().hasSeen(far.guid), "and gets it at the new one");
    }

    /** TP-SL34-951: to another continent; the client gets them, the pet bar and the link after the loading screen. */
    @Test
    void otherContinent() {
        innAt(KALIMDOR, INN_X, INN_Y, INN_Z);
        Creature body = helper.worldBody();
        world.companions.setRole(p, 0, CompanionRole.HEALER);
        body.setInt(UpdateFields.UNIT_FIELD_MAXHEALTH, HEALTH);

        click();
        run(CAST_MS - 500);
        body.setHealth(HEALTH / 2);
        run(500);

        assertTrue(client.saw(Opcodes.SMSG_NEW_WORLD));
        assertNull(map.creatures.get(body.guid), "gone from the old map");
        assertFalse(client.session().hasSeen(body.guid), "nothing about it during the loading screen");
        client.clear();
        run(3_000);
        assertTrue(packets(Opcodes.SMSG_MONSTER_MOVE).isEmpty(), "nobody walks during the loading screen");

        client.handle(world, Opcodes.MSG_MOVE_WORLDPORT_ACK, new byte[0]);

        assertBeside(helper);
        assertBeside(second);
        assertSame(helper, CompanionService.companionAt(p, 0), "the same companion, not a new one");
        assertEquals(CompanionRole.HEALER, helper.role());
        assertTrue(body.health() < HEALTH * 3 / 4, "no free healing");
        assertTrue(client.session().hasSeen(body.guid));
        assertTrue(client.session().hasSeen(second.worldBody().guid));
        List<byte[]> bars = packets(Opcodes.SMSG_PET_SPELLS);
        assertFalse(bars.isEmpty(), "the pet bar is back");
        assertEquals(p.pet.guid, WowClientDouble.u64le(bars.get(bars.size() - 1), 0));
    }

    /** TP-SL34-952: at the inn they follow again. */
    @Test
    void followsAtTheInn() {
        innAt(KALIMDOR, INN_X, INN_Y, INN_Z);
        hearth();
        client.handle(world, Opcodes.MSG_MOVE_WORLDPORT_ACK, new byte[0]);
        client.heartbeat(world, p.x + 25, p.y, p.z, p.o);
        assertTrue(helper.worldBody().distance2d(p) > BESIDE);

        run(8_000);

        assertBeside(helper);
        assertBeside(second);
    }

    /** TP-SL34-953: the fight ends for one that fights; its enemy forgets it and nobody runs back. */
    @Test
    void outOfTheFight() {
        innAt(p.mapId, p.x + 1_500, p.y, p.z);
        Creature foe = npc(MONSTER, 4);
        click();
        Creature body = helper.worldBody();
        helper.pet().victim = foe.guid;
        run(3_000);
        assertTrue(foe.threatManager.threatOf(body.guid) > 0f, "they fight");
        assertTrue(body.inCombat);

        run(CAST_MS);

        assertEquals(0f, foe.threatManager.threatOf(body.guid));
        assertFalse(foe.victim == body.guid);
        run(3_000);
        assertBeside(helper);
        assertFalse(body.inCombat);
        assertEquals(0, body.getInt(UpdateFields.UNIT_FIELD_FLAGS) & Unit.UNIT_FLAG_IN_COMBAT);
        assertEquals(0, helper.pet().victim);
    }

    /** TP-SL34-954: a dead one does not travel. On another map its place is free, as with every change of map. */
    @Test
    void deadStaysBehind() {
        innAt(KALIMDOR, INN_X, INN_Y, INN_Z);
        Creature dead = helper.worldBody();
        dead.setHealth(0);
        world.companions.onWorldBodyDied(world, dead);

        hearth();
        client.handle(world, Opcodes.MSG_MOVE_WORLDPORT_ACK, new byte[0]);

        assertNull(here().creatures.get(dead.guid));
        assertEquals(1, CompanionService.companionCount(p));
        assertBeside(second);
        assertEquals(second.pet().guid, p.pet.guid, "the bar is for the one that came");
    }

    /** TP-SL34-955: a broken cast moves nobody. */
    @Test
    void brokenCast() {
        innAt(p.mapId, p.x + 1_500, p.y, p.z);
        float x = p.x;
        click();
        run(2_000);
        client.heartbeat(world, p.x + 3, p.y, p.z, p.o);
        run(CAST_MS);
        assertEquals(x + 3, p.x, 0.1f);
        assertBeside(helper);
        assertEquals(-1, destroyedAt(helper.worldBody().guid));
    }

    /** TP-SL34-956: any other journey to another map still sends them home. */
    @Test
    void otherJourneys() {
        Teleports.teleport(world, p, KALIMDOR, INN_X, INN_Y, INN_Z, 0f);
        assertEquals(0, CompanionService.companionCount(p));
    }

    /** TP-SL34-957: who logs out during the loading screen finds the companions at the inn. */
    @Test
    void logoutDuringLoading() {
        innAt(KALIMDOR, INN_X, INN_Y, INN_Z);
        long guid = helper.sourceGuid();
        hearth();
        int account = p.accountId;
        client.session().logout(world, true);
        var saved = world.characters.load(account, guid, world.objectMgr);
        assertNotNull(saved);
        assertEquals(KALIMDOR, saved.mapId);
        assertEquals(INN_X, saved.x, BESIDE);
    }

    private void hunterWithBeast() {
        p.level = 20;
        p.clazz = Player.CLASS_HUNTER;
        world.objectMgr.creatures.put(BOAR, new CreatureTemplate(BOAR, "Boar", 1, MONSTER, 40, 1, 0, "", "", 0,
                "", "", 0, 0, 0, 1, 1, BOARS, 0, 0, 1f, 1f, 0));
        world.spells.rules.pets.put(1, p.level, new PetStats.Level(484, 1, 861, 0, 45, 39, 72, 27, 33));
        spell(CALL_PET, SpellEngine.EFFECT_SUMMON_PET, 0, 0);
        p.spells.add(CALL_PET);
        Pet pet = new Pet();
        pet.entry = BOAR;
        pet.name = "Truffle";
        pet.petType = Pet.HUNTER_PET;
        pet.level = p.level;
        pet.happiness = PetCare.MOOD * 2;
        p.setOwnPet(pet);
    }

    /** TP-SL34-958: the own beast comes along too and keeps the pet bar. */
    @Test
    void ownPetToo() {
        innAt(KALIMDOR, INN_X, INN_Y, INN_Z);
        hunterWithBeast();
        client.castSpell(world, CALL_PET, 1, p.guid);
        long beast = p.ownPet().guid;
        assertNotNull(map.creatures.get(beast), "it stands beside its owner");

        hearth();
        client.handle(world, Opcodes.MSG_MOVE_WORLDPORT_ACK, new byte[0]);
        run(1_000);

        assertBeside(helper);
        assertBeside(second);
        assertNotNull(here().creatures.get(beast), "the beast came");
        assertEquals(beast, p.pet.guid, "and has the bar");
        assertEquals(beast, p.getGuid(UpdateFields.UNIT_FIELD_SUMMON));
    }

    /** TP-SL34-958: a dismissed beast can still be called at the inn, so the client sees no summon (D-65). */
    @Test
    void dismissedBeastCanBeCalledAtTheInn() {
        innAt(KALIMDOR, INN_X, INN_Y, INN_Z);
        hunterWithBeast();
        CompanionService.relinkStockPet(p);

        hearth();
        client.handle(world, Opcodes.MSG_MOVE_WORLDPORT_ACK, new byte[0]);

        assertBeside(helper);
        assertEquals(0, p.getGuid(UpdateFields.UNIT_FIELD_SUMMON));
        client.castSpell(world, CALL_PET, 1, p.guid);
        assertNotNull(here().creatures.get(p.ownPet().guid), "it comes to the inn");
        assertBeside(helper);
    }

    /** TP-SL34-959: out of the copy of a dungeon, which keeps none of them. */
    @Test
    void outOfADungeon() {
        world.companions.dismiss(world, p);
        Teleports.teleport(world, p, DEADMINES, -16f, -383f, 62f, 0f);
        client.handle(world, Opcodes.MSG_MOVE_WORLDPORT_ACK, new byte[0]);
        GameMap copy = here();
        assertTrue(p.instanceId != 0);
        helper = companion("Helper");
        assertSame(helper.worldBody(), copy.creatures.get(helper.worldBody().guid));
        innAt(0, INN_X, INN_Y, INN_Z);

        hearth();
        client.handle(world, Opcodes.MSG_MOVE_WORLDPORT_ACK, new byte[0]);

        assertNull(copy.creatures.get(helper.worldBody().guid));
        assertBeside(helper);
    }
}
