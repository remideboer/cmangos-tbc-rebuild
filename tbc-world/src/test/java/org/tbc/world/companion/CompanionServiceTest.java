package org.tbc.world.companion;

import org.tbc.common.DbPool;
import org.tbc.common.WowBuffer;
import org.tbc.world.combat.MeleeReach;
import org.tbc.world.companion.role.CompanionRole;
import org.tbc.world.content.ItemTemplate;
import org.tbc.world.entity.Creature;
import org.tbc.world.entity.Guid;
import org.tbc.world.entity.Item;
import org.tbc.world.entity.Player;
import org.tbc.world.entity.Recovery;
import org.tbc.world.entity.Unit;
import org.tbc.world.loot.CorpseLoot;
import org.tbc.world.net.wow8606.Opcodes;
import org.tbc.world.net.wow8606.UpdateBuilder;
import org.tbc.world.net.wow8606.UpdateFields;
import org.tbc.world.persist.CompanionPartyPersist;
import org.tbc.world.persist.CompanionPartyPersist.PartySeat;
import org.tbc.world.session.PacketSink;
import org.tbc.world.session.PetHandler;
import org.tbc.world.session.WorldSession;
import org.tbc.world.spell.SpellEngine;
import org.tbc.world.ai.MotionMaster;
import org.tbc.world.ai.NavQuery;
import org.tbc.world.ai.PathFinder;
import org.tbc.world.ai.Waypoint;
import org.tbc.world.spell.SpellInfo;
import org.tbc.world.world.Account;
import org.tbc.world.world.World;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * TP-COMP-001..009 — offline-character companion (gated CompanionConfig).
 */
class CompanionServiceTest {
    private static final Account ACC =
            new Account(1, "PLAYER", new byte[40], 3, 1, "Win", "x86");

    @BeforeEach
    void resetConfig() {
        CompanionConfig.reset();
    }

    @AfterEach
    void reset() {
        CompanionConfig.reset();
    }

    @Test
    void defaultsWhenBuiltShouldBeEnabled() {
        assertTrue(CompanionConfig.defaults().enabled());
        assertTrue(CompanionConfig.get().enabled());
    }

    @Test
    void followWhenOwnerMovesShouldReuseSplineId() {
        World world = World.inMemory();
        Sink sink = login(world, "Owner");
        Player owner = sink.session.player();
        Player alt = world.characters.create(ACC.id(), "Alt", 1, 1, 0, 1, 1, 1, 1, 0, world.objectMgr);
        world.characters.save(alt);
        world.companions.summon(world, owner, "Alt");
        CompanionBehavior.tick(world, owner, 50);
        owner.relocate(owner.x + 3f, owner.y, owner.z, owner.o);
        sink.ops.clear();
        CompanionBehavior.tick(world, owner, 50);
        assertEquals(1, count(sink, Opcodes.SMSG_MONSTER_MOVE));
        byte[] first = sink.last.get(Opcodes.SMSG_MONSTER_MOVE);
        owner.relocate(owner.x + 3f, owner.y, owner.z, owner.o);
        sink.ops.clear();
        CompanionBehavior.tick(world, owner, 50);
        assertEquals(1, count(sink, Opcodes.SMSG_MONSTER_MOVE));
        byte[] second = sink.last.get(Opcodes.SMSG_MONSTER_MOVE);
        assertEquals(splineId(first), splineId(second));
    }

    @Test
    void followWhenOwnerRunsAYardShouldKeepTheSameSpline() {
        World world = World.inMemory();
        Sink sink = login(world, "Owner");
        Player owner = sink.session.player();
        Player alt = world.characters.create(ACC.id(), "Alt", 1, 1, 0, 1, 1, 1, 1, 0, world.objectMgr);
        world.characters.save(alt);
        world.companions.summon(world, owner, "Alt");
        CompanionBehavior.tick(world, owner, 50);
        owner.relocate(owner.x + 1.2f, owner.y, owner.z, owner.o);
        sink.ops.clear();
        CompanionBehavior.tick(world, owner, 50);
        assertEquals(0, count(sink, Opcodes.SMSG_MONSTER_MOVE));
    }

    @Test
    void summonWhenSameAccountOfflineShouldSendPetSpellsBar() {
        World world = World.inMemory();
        Sink sink = login(world, "Owner");
        Player owner = sink.session.player();
        Player alt = world.characters.create(ACC.id(), "Alt", 1, 1, 0, 1, 1, 1, 1, 0, world.objectMgr);
        alt.spells.add(SpellEngine.SPELL_STEALTH);
        alt.actionButtons[0] = SpellEngine.SPELL_STEALTH;
        world.characters.save(alt);

        String msg = world.companions.summon(world, owner, "Alt");
        assertEquals(CompanionService.OK_SUMMON, msg);
        assertNotNull(owner.companion);
        assertNotNull(owner.pet);
        assertEquals("Alt", owner.pet.name);
        // Pet::Create: ObjectGuid(HIGHGUID_PET, pet_number, counter) - pet number in bits 24-47.
        assertEquals(Guid.pet(Guid.low(alt.guid), Guid.low(alt.guid)), owner.pet.guid);
        assertEquals(Guid.low(alt.guid),
                owner.companion.worldBody().getInt(UpdateFields.UNIT_FIELD_PETNUMBER));
        assertTrue(sink.last.containsKey(Opcodes.SMSG_PET_SPELLS));
        byte[] bar = sink.last.get(Opcodes.SMSG_PET_SPELLS);
        assertEquals(owner.pet.guid, u64le(bar, 0));
        assertEquals(PetHandlerBar.REACT_DEFENSIVE, bar[12] & 0xFF);
        assertEquals(PetHandlerBar.COMMAND_FOLLOW, bar[13] & 0xFF);
        boolean spellOnBar = false;
        for (int i = 0; i < 10; i++) {
            int packed = u32le(bar, 16 + i * 4);
            if ((packed & 0xFFFFFF) == SpellEngine.SPELL_STEALTH) {
                spellOnBar = true;
            }
        }
        assertTrue(spellOnBar);
    }

    @Test
    void summonWhenOkShouldSpawnCreatureNearOwnerAndReveal() {
        World world = World.inMemory();
        Sink sink = login(world, "Owner");
        Player owner = sink.session.player();
        owner.x = 100f;
        owner.y = 200f;
        owner.z = 50f;
        owner.o = 0f;
        world.characters.create(ACC.id(), "Alt", 1, 1, 0, 1, 1, 1, 1, 0, world.objectMgr);

        assertEquals(CompanionService.OK_SUMMON, world.companions.summon(world, owner, "Alt"));
        Creature body = owner.companion.worldBody();
        assertNotNull(body);
        assertEquals(owner.pet.guid, body.guid);
        assertEquals(owner.mapId, body.mapId);
        assertTrue(body.getInt(UpdateFields.UNIT_FIELD_DISPLAYID) > 0);
        float dx = body.x - owner.x;
        float dy = body.y - owner.y;
        float dist = (float) Math.sqrt(dx * dx + dy * dy);
        assertEquals(CompanionService.FOLLOW_DIST, dist, 0.05f);
        assertEquals(1.0f, CompanionService.FOLLOW_DIST, 0.001f);
        // o=0 → slot 0 on the left-rear ray of the 45° V (hypotenuse FOLLOW_DIST)
        assertTrue(dy > 0f, "left companion on +Y");
        assertTrue(dx < 0f, "left companion trails behind facing +X");
        assertEquals(-dx, dy, 0.05f, "45 degree V: back equals side");
        assertEquals(body, world.map(owner.mapId, owner.instanceId).creatures.get(body.guid));
        assertTrue(sink.last.containsKey(Opcodes.SMSG_UPDATE_OBJECT)
                || sink.last.containsKey(Opcodes.SMSG_COMPRESSED_UPDATE_OBJECT));
        assertEquals(body.guid, owner.getGuid(UpdateFields.UNIT_FIELD_SUMMON));

        assertEquals(CompanionService.OK_DISMISS, world.companions.dismiss(world, owner));
        assertNull(world.map(owner.mapId, owner.instanceId).creatures.get(body.guid));
        assertEquals(0L, owner.getGuid(UpdateFields.UNIT_FIELD_SUMMON));
    }

    @Test
    void summonedCharacterNameShouldResolveForOwnerAndNearbyObserver() {
        World world = World.inMemory();
        Sink ownerSink = login(world, "Owner");
        Player owner = ownerSink.session.player();
        Player alt = world.characters.create(ACC.id(), "Acantha", 1, 1, 0, 1, 1, 1, 1, 0, world.objectMgr);
        world.characters.save(alt);
        assertEquals(CompanionService.OK_SUMMON, world.companions.summon(world, owner, "Acantha"));
        Creature body = owner.companion.worldBody();
        int petNumber = body.getInt(UpdateFields.UNIT_FIELD_PETNUMBER);
        int timestamp = body.getInt(UpdateFields.UNIT_FIELD_PET_NAME_TIMESTAMP);
        assertTrue(timestamp > 0);

        ownerSink.last.clear();
        petNameQuery(ownerSink, world, petNumber, body.guid);
        byte[] ownerReply = ownerSink.last.get(Opcodes.SMSG_PET_NAME_QUERY_RESPONSE);
        assertNotNull(ownerReply);
        assertEquals("Acantha", cString(ownerReply, 4));
        assertEquals(timestamp, u32le(ownerReply, 4 + "Acantha".length() + 1));
        assertEquals(timestamp, owner.pet.nameTimestamp);

        Sink observer = login(world, new Account(2, "OBSERVER", new byte[40], 0, 1, "Win", "x86"),
                "Observer");
        observer.last.clear();
        petNameQuery(observer, world, petNumber, body.guid);
        byte[] observerReply = observer.last.get(Opcodes.SMSG_PET_NAME_QUERY_RESPONSE);
        assertNotNull(observerReply);
        assertEquals("Acantha", cString(observerReply, 4));

        WowBuffer creatureQuery = new WowBuffer(12);
        creatureQuery.putU32(body.entry);
        creatureQuery.putU64(body.guid);
        observer.session.handle(world, Opcodes.CMSG_CREATURE_QUERY, creatureQuery.array());
        byte[] creatureReply = observer.last.get(Opcodes.SMSG_CREATURE_QUERY_RESPONSE);
        assertNotNull(creatureReply);
        assertEquals("Acantha", cString(creatureReply, 4));
        int subOff = 4 + "Acantha".length() + 1 + 3;
        assertEquals("Companion", cString(creatureReply, subOff));
    }

    @Test
    void summonWhenOkShouldSetCreatedBySpellForCompanionNameplateTitle() {
        World world = World.inMemory();
        Sink sink = login(world, "Owner");
        Player owner = sink.session.player();
        world.characters.create(ACC.id(), "Alt", 1, 1, 0, 1, 1, 1, 1, 0, world.objectMgr);
        assertEquals(CompanionService.OK_SUMMON, world.companions.summon(world, owner, "Alt"));
        Creature body = owner.companion.worldBody();
        assertEquals(CompanionService.COMPANION_TITLE_SPELL,
                body.getInt(UpdateFields.UNIT_CREATED_BY_SPELL),
                "8606 nameplate uses SummonProperties Title of UNIT_CREATED_BY_SPELL ('s Companion, not 's Minion)");
    }

    @Test
    void creatureQueryWhenMapNpcLacksTemplateShouldNotAnswerAsCompanion() {
        World world = World.inMemory();
        Sink sink = login(world, "Owner");
        Player owner = sink.session.player();
        int entry = 9_876_543;
        assertNull(world.objectMgr.creatures.get(entry));
        Creature npc = new Creature();
        npc.guid = 0xF13000000000BEEFL;
        npc.entry = entry;
        npc.name = "Wild Beast";
        npc.mapId = owner.mapId;
        npc.x = owner.x;
        npc.y = owner.y;
        npc.z = owner.z;
        world.map(owner.mapId, owner.instanceId).creatures.put(npc.guid, npc);
        sink.last.clear();

        WowBuffer q = new WowBuffer(12);
        q.putU32(entry);
        q.putU64(npc.guid);
        sink.session.handle(world, Opcodes.CMSG_CREATURE_QUERY, q.array());

        byte[] reply = sink.last.get(Opcodes.SMSG_CREATURE_QUERY_RESPONSE);
        assertNotNull(reply);
        assertEquals(4, reply.length, "unknown real NPC must fail, not synthetic Companion/Humanoid");
        assertEquals(entry | 0x80000000, u32le(reply, 0));
    }

    @Test
    void summonWhenOkShouldApplyMirrorAppearanceAndGear() {
        World world = World.inMemory();
        Sink sink = login(world, "Owner");
        Player owner = sink.session.player();
        Player alt = world.characters.create(ACC.id(), "Alt", 1, 1, 0, 1, 1, 1, 1, 0, world.objectMgr);
        alt.skin = 2;
        alt.face = 3;
        alt.hairStyle = 4;
        alt.hairColor = 5;
        alt.facialHair = 6;
        Item sword = new Item(world.nextItemGuid(), 25);
        sword.bag = 0;
        sword.slot = Player.EQUIPMENT_SLOT_MAINHAND;
        sword.displayId = 1542;
        sword.itemClass = Player.ITEM_CLASS_WEAPON;
        alt.items.put((int) sword.guid, sword);
        alt.outfit.applyEquippedVisuals();
        world.characters.save(alt);

        assertEquals(CompanionService.OK_SUMMON, world.companions.summon(world, owner, "Alt"));
        Creature body = owner.companion.worldBody();
        assertNotNull(body);
        int bytes0 = body.getInt(UpdateFields.UNIT_FIELD_BYTES_0);
        assertEquals(alt.race & 0xFF, bytes0 & 0xFF);
        assertEquals(alt.gender & 0xFF, (bytes0 >> 16) & 0xFF);
        assertTrue(body.hasAura(WorldSession.SPELL_MIRROR_IMAGE));
        assertEquals(CompanionAppearance.UNIT_FLAG2_CLONED,
                body.getInt(UpdateFields.UNIT_FIELD_FLAGS_2) & CompanionAppearance.UNIT_FLAG2_CLONED);
        assertEquals(1542, body.getInt(UpdateFields.UNIT_VIRTUAL_ITEM_SLOT_DISPLAY));
        assertFalse(owner.isControllingPet(), "with it the client refuses Tame Beast itself (D-64)");

        sink.last.clear();
        WowBuffer req = new WowBuffer(8);
        req.putU64(body.guid);
        sink.session.handle(world, Opcodes.CMSG_GET_MIRRORIMAGE_DATA, req.array());
        assertTrue(sink.last.containsKey(Opcodes.SMSG_MIRRORIMAGE_DATA));
        byte[] data = sink.last.get(Opcodes.SMSG_MIRRORIMAGE_DATA);
        assertEquals(body.guid, u64le(data, 0));
        assertEquals(2, data[14] & 0xFF);
        assertEquals(3, data[15] & 0xFF);
        // Head display (first of 11 gear u32s) starts at offset 23 after guild u32 at 19.
        assertEquals(0, u32le(data, 23)); // no helm
        // Mainhand is not in the 11 armor slots; chest slot index 3 → offset 23+12=35 if empty.
        // Shoulders (index 1) etc. — verify at least one non-zero if we had chest; we set mainhand virtual only.
        int[] displays = CompanionAppearance.mirrorEquipmentDisplays(owner.companion.snapshot(), world.objectMgr);
        assertEquals(0, displays[0]);

        world.companions.dismiss(world, owner);
        assertFalse(owner.isControllingPet());
    }

    /**
     * A saved alt is reloaded from the memory snapshot, which drops derived weapon fields.
     * The companion body must still swing for weapon + AP damage and draw the weapon.
     */
    @Test
    void summonWhenSavedAltHasMainhandShouldSwingWeaponDamageWithMeleeSheath() {
        World world = World.inMemory();
        Sink sink = login(world, "Owner");
        Player owner = sink.session.player();
        Player alt = world.characters.create(ACC.id(), "Armed", 1, Player.CLASS_WARRIOR, 0, 1, 1, 1, 1, 0,
                world.objectMgr);
        alt.spells.clear();
        java.util.Arrays.fill(alt.actionButtons, 0);

        int entry = 900_441;
        ItemTemplate weapon = new ItemTemplate();
        weapon.entry = entry;
        weapon.itemClass = Player.ITEM_CLASS_WEAPON;
        weapon.inventoryType = SpellEngine.INVTYPE_2HWEAPON;
        weapon.delay = 2800;
        weapon.dmgMin[0] = 80f;
        weapon.dmgMax[0] = 120f;
        world.objectMgr.items.put(entry, weapon);

        Item mainhand = new Item(world.nextItemGuid(), entry);
        mainhand.bag = 0;
        mainhand.slot = Player.EQUIPMENT_SLOT_MAINHAND;
        alt.items.put((int) mainhand.guid, mainhand);
        world.objectMgr.applyEquippedMelee(alt);
        float expectMin = alt.getFloat(UpdateFields.UNIT_FIELD_MINDAMAGE);
        float expectMax = alt.getFloat(UpdateFields.UNIT_FIELD_MAXDAMAGE);
        int expectSpeed = alt.getInt(UpdateFields.UNIT_FIELD_BASEATTACKTIME);
        assertTrue(expectMin >= 80f, "fixture weapon must beat fist damage");
        world.characters.save(alt);

        assertEquals(CompanionService.OK_SUMMON, world.companions.summon(world, owner, "Armed"));
        Creature body = owner.companion.worldBody();
        assertEquals(expectMin, body.getFloat(UpdateFields.UNIT_FIELD_MINDAMAGE),
                "body must copy weapon + AP damage, not fist 1-3");
        assertEquals(expectMax, body.getFloat(UpdateFields.UNIT_FIELD_MAXDAMAGE));
        assertEquals(expectSpeed, body.getInt(UpdateFields.UNIT_FIELD_BASEATTACKTIME));
        assertEquals(1, body.getInt(UpdateFields.UNIT_FIELD_BYTES_2) & 0xFF, "SHEATH_STATE_MELEE");

        Creature mob = spawnPrey(world, owner, body, 50_000);
        owner.victim = mob.guid;
        int hpBefore = mob.health();
        CompanionBehavior.tick(world, owner, 50);
        assertTrue(hpBefore - mob.health() >= Math.round(expectMin),
                "white swing must land for at least the weapon minimum");
    }

    @Test
    void followWhenAlreadyAtSlotShouldNotQueryTheMesh() {
        World world = World.inMemory();
        CountingNav nav = new CountingNav();
        world.pathFinder(PathFinder.requiring(nav));
        Sink sink = login(world, "Owner");
        Player owner = sink.session.player();
        world.characters.create(ACC.id(), "Alt", 1, 1, 0, 1, 1, 1, 1, 0, world.objectMgr);
        world.companions.summon(world, owner, "Alt");
        CompanionBehavior.tick(world, owner, 50);
        nav.finds = 0;
        CompanionBehavior.tick(world, owner, 50);
        CompanionBehavior.tick(world, owner, 50);
        assertEquals(0, nav.finds, "a companion already on its slot must not pathfind");
    }

    @Test
    void followWhenOwnerLeapsShouldQueryTheMeshOnceUntilTheSlotDriftsAgain() {
        World world = World.inMemory();
        CountingNav nav = new CountingNav();
        world.pathFinder(PathFinder.requiring(nav));
        Sink sink = login(world, "Owner");
        Player owner = sink.session.player();
        owner.x = 0f;
        owner.y = 0f;
        owner.z = 0f;
        owner.o = 0f;
        world.characters.create(ACC.id(), "Alt", 1, 1, 0, 1, 1, 1, 1, 0, world.objectMgr);
        world.companions.summon(world, owner, "Alt");
        CompanionBehavior.tick(world, owner, 50);
        nav.finds = 0;
        owner.x = 20f;
        CompanionBehavior.tick(world, owner, 50);
        assertEquals(1, nav.finds, "a long follow asks the mesh once");
        nav.finds = 0;
        CompanionBehavior.tick(world, owner, 50);
        assertEquals(0, nav.finds, "the next tick keeps walking that path");
    }

    @Test
    void followWhenOwnerMovesShouldSendMonsterMove() {
        World world = World.inMemory();
        Sink sink = login(world, "Owner");
        Player owner = sink.session.player();
        owner.x = 0f;
        owner.y = 0f;
        owner.z = 0f;
        owner.o = 0f;
        world.characters.create(ACC.id(), "Alt", 1, 1, 0, 1, 1, 1, 1, 0, world.objectMgr);
        world.companions.summon(world, owner, "Alt");
        CompanionBehavior.tick(world, owner, 50);
        sink.last.clear();
        owner.x = 20f;
        owner.y = 0f;
        CompanionBehavior.tick(world, owner, 50);
        assertTrue(sink.last.containsKey(Opcodes.SMSG_MONSTER_MOVE),
                "follow must broadcast SMSG_MONSTER_MOVE");
    }

    @Test
    void followWhenOwnerMovesSlightlyShouldNotRepath() {
        World world = World.inMemory();
        Sink sink = login(world, "Owner");
        Player owner = sink.session.player();
        owner.x = 0f;
        owner.y = 0f;
        owner.z = 0f;
        owner.o = 0f;
        world.characters.create(ACC.id(), "Alt", 1, 1, 0, 1, 1, 1, 1, 0, world.objectMgr);
        world.companions.summon(world, owner, "Alt");
        CompanionBehavior.tick(world, owner, 50);
        sink.last.clear();
        owner.x = 0.4f;
        CompanionBehavior.tick(world, owner, 50);
        assertFalse(sink.last.containsKey(Opcodes.SMSG_MONSTER_MOVE),
                "sub-repath owner move must not reissue MONSTER_MOVE");
    }

    @Test
    void followWhenSlotRisesLessThanRepathRangeShouldSendTheFloor() {
        World world = World.inMemory();
        Sink sink = login(world, "Owner");
        Player owner = sink.session.player();
        owner.x = 0f;
        owner.y = 0f;
        owner.z = 0f;
        owner.o = 0f;
        world.characters.create(ACC.id(), "Alt", 1, 1, 0, 1, 1, 1, 1, 0, world.objectMgr);
        world.companions.summon(world, owner, "Alt");
        CompanionBehavior.tick(world, owner, 50);
        sink.last.clear();
        owner.z = 1.2f;
        CompanionBehavior.tick(world, owner, 50);
        byte[] spline = sink.last.get(Opcodes.SMSG_MONSTER_MOVE);
        assertNotNull(spline, "a floor change inside the repath range must still correct the spline");
        assertEquals(1.2f, monsterMoveDestZ(spline), 0.05f);
    }

    @Test
    void followWhenArrivedBelowSlotShouldStandOnSlot() {
        World world = World.inMemory();
        Sink sink = login(world, "Owner");
        Player owner = sink.session.player();
        owner.x = 0f;
        owner.y = 0f;
        owner.z = 10f;
        owner.o = 0f;
        world.characters.create(ACC.id(), "Alt", 1, 1, 0, 1, 1, 1, 1, 0, world.objectMgr);
        world.companions.summon(world, owner, "Alt");
        Creature body = owner.companion.worldBody();
        CompanionBehavior.tick(world, owner, 50);
        float[] slot = CompanionService.followPosition(owner, 0);
        body.relocate(slot[0], slot[1], slot[2] - 0.6f, owner.o);
        CompanionBehavior.tick(world, owner, 50);
        assertEquals(slot[2], body.z, 0.05f, "arrived companion stands on the slot, not in the floor");
    }

    @Test
    void followWhenAdvancingShouldNotSnapToSlotInOneTick() {
        World world = World.inMemory();
        Sink sink = login(world, "Owner");
        Player owner = sink.session.player();
        owner.x = 0f;
        owner.y = 0f;
        owner.z = 0f;
        owner.o = 0f;
        world.characters.create(ACC.id(), "Alt", 1, 1, 0, 1, 1, 1, 1, 0, world.objectMgr);
        world.companions.summon(world, owner, "Alt");
        Creature body = owner.companion.worldBody();
        CompanionBehavior.tick(world, owner, 50);
        owner.x = 30f;
        CompanionBehavior.tick(world, owner, 50);
        float[] slot = CompanionService.followPosition(owner, 0);
        float toSlot = (float) Math.hypot(body.x - slot[0], body.y - slot[1]);
        assertTrue(toSlot > 1f, "one 50 ms step must leave companion short of the new slot, dist=" + toSlot);
    }

    @Test
    void followWhenFartherThanFortyYardsShouldStepAtRunSpeedNotSnap() {
        World world = World.inMemory();
        Sink sink = login(world, "Owner");
        Player owner = sink.session.player();
        owner.x = 0f;
        owner.y = 0f;
        owner.z = 0f;
        owner.o = 0f;
        world.characters.create(ACC.id(), "Alt", 1, 1, 0, 1, 1, 1, 1, 0, world.objectMgr);
        world.companions.summon(world, owner, "Alt");
        Creature body = owner.companion.worldBody();
        CompanionBehavior.tick(world, owner, 50);
        owner.x = 50f;
        float beforeX = body.x;
        float beforeY = body.y;
        CompanionBehavior.tick(world, owner, 50);
        float[] slot = CompanionService.followPosition(owner, 0);
        float toSlot = (float) Math.hypot(body.x - slot[0], body.y - slot[1]);
        float moved = (float) Math.hypot(body.x - beforeX, body.y - beforeY);
        assertTrue(toSlot > 1f, "must not snap onto the slot, dist=" + toSlot);
        float step = UpdateBuilder.RUN * 0.05f;
        assertTrue(moved < step + 0.2f, "one tick stays near run speed, moved=" + moved);
        assertTrue(moved > 0.05f, "must still take a step, moved=" + moved);
    }

    @Test
    void summonWhenOkShouldSeedCmangosPetActionBar() {
        World world = World.inMemory();
        Sink sink = login(world, "Owner");
        Player owner = sink.session.player();
        world.characters.create(ACC.id(), "Alt", 1, 1, 0, 1, 1, 1, 1, 0, world.objectMgr);
        world.companions.summon(world, owner, "Alt");
        int[] bar = owner.pet.actionBar;
        assertEquals(PetHandlerBar.COMMAND_ATTACK | (PetHandler.ACT_COMMAND << 24), bar[0]);
        assertEquals(PetHandlerBar.COMMAND_FOLLOW | (PetHandler.ACT_COMMAND << 24), bar[1]);
        assertEquals(PetHandlerBar.COMMAND_STAY | (PetHandler.ACT_COMMAND << 24), bar[2]);
        for (int i = PetHandlerBar.SPELL_SLOT_START; i < PetHandlerBar.SPELL_SLOT_END; i++) {
            int act = (bar[i] >>> 24) & 0xFF;
            assertTrue(act == PetHandler.ACT_DISABLED || act == PetHandler.ACT_ENABLED,
                    "spell slot " + i + " act=" + act);
            if (act == PetHandler.ACT_DISABLED) {
                assertEquals(0, bar[i] & 0xFFFFFF);
            }
        }
        assertEquals(PetHandlerBar.REACT_AGGRESSIVE | (PetHandler.ACT_REACTION << 24), bar[7]);
        assertEquals(PetHandlerBar.REACT_DEFENSIVE | (PetHandler.ACT_REACTION << 24), bar[8]);
        assertEquals(PetHandlerBar.REACT_PASSIVE | (PetHandler.ACT_REACTION << 24), bar[9]);
        assertEquals(Player.PLAYER_CONTROLLED_DEBUFF_LIMIT,
                (owner.companion.worldBody().getInt(UpdateFields.UNIT_FIELD_BYTES_2) >> 8) & 0xFF);
    }

    @Test
    void summonWhenAltHasSpellsShouldEncodeSpellCountOnPetBar() {
        World world = World.inMemory();
        Sink sink = login(world, "Owner");
        Player owner = sink.session.player();
        Player alt = world.characters.create(ACC.id(), "Alt", 1, 1, 0, 1, 1, 1, 1, 0, world.objectMgr);
        alt.spells.add(SpellEngine.SPELL_STEALTH);
        alt.actionButtons[0] = SpellEngine.SPELL_STEALTH;
        world.characters.save(alt);
        sink.last.clear();
        world.companions.summon(world, owner, "Alt");
        byte[] bar = sink.last.get(Opcodes.SMSG_PET_SPELLS);
        assertNotNull(bar);
        int spellCount = bar[16 + 10 * 4] & 0xFF;
        assertTrue(spellCount >= 1, "spellCount=" + spellCount);
    }

    @Test
    void summonWhenAltKnowsMeleeAttackShouldKeepItOffCompanionSpellsAndBar() {
        World world = World.inMemory();
        Sink sink = login(world, "Owner");
        Player owner = sink.session.player();
        Player alt = world.characters.create(ACC.id(), "Alt", 1, Player.CLASS_MAGE, 0, 1, 1, 1, 1, 0,
                world.objectMgr);
        alt.spells.add(CompanionService.MELEE_ATTACK_SPELL);
        alt.spells.add(SpellEngine.FIREBALL);
        alt.actionButtons[0] = CompanionService.MELEE_ATTACK_SPELL;
        alt.actionButtons[1] = SpellEngine.FIREBALL;
        world.characters.save(alt);

        world.companions.summon(world, owner, "Alt");

        assertFalse(owner.pet.spells.contains(CompanionService.MELEE_ATTACK_SPELL),
                "Attack command already drives melee");
        assertTrue(owner.pet.spells.contains(SpellEngine.FIREBALL));
        assertEquals(SpellEngine.FIREBALL | (PetHandler.ACT_ENABLED << 24),
                owner.pet.actionBar[PetHandlerBar.SPELL_SLOT_START]);
    }

    @Test
    void summonWhenKnownSpellRequiresHigherLevelShouldKeepItOffPetBar() {
        World world = World.inMemory();
        Sink sink = login(world, "Owner");
        Player owner = sink.session.player();
        Player alt = world.characters.create(ACC.id(), "Alt", 1, Player.CLASS_MAGE, 0, 1, 1, 1, 1, 0,
                world.objectMgr);
        int fireballRank1 = 133;
        int fireballRank2 = 143;
        alt.level = 5;
        alt.spells.add(fireballRank1);
        alt.spells.add(fireballRank2);
        alt.actionButtons[0] = fireballRank2;
        alt.actionButtons[1] = fireballRank1;
        world.objectMgr.spellBaseLevel.put(fireballRank1, 1);
        world.objectMgr.spellBaseLevel.put(fireballRank2, 6);
        world.characters.save(alt);

        assertEquals(CompanionService.OK_SUMMON, world.companions.summon(world, owner, "Alt"));
        assertTrue(owner.pet.spells.contains(fireballRank1));
        assertFalse(owner.pet.spells.contains(fireballRank2));
        for (int packed : owner.pet.actionBar) {
            assertFalse((packed & 0xFFFFFF) == fireballRank2);
        }
    }

    @Test
    void summonWhenSpellRankPredecessorIsMissingShouldKeepOrphanRankOffPetBar() {
        World world = World.inMemory();
        Sink sink = login(world, "Owner");
        Player owner = sink.session.player();
        Player alt = world.characters.create(ACC.id(), "Alt", 1, Player.CLASS_MAGE, 0, 1, 1, 1, 1, 0,
                world.objectMgr);
        int knownRank = 133;
        int orphanRank = 143;
        int missingPreviousRank = 999_001;
        alt.level = 10;
        alt.spells.add(knownRank);
        alt.spells.add(orphanRank);
        alt.actionButtons[0] = orphanRank;
        alt.actionButtons[1] = knownRank;
        world.objectMgr.spellBaseLevel.put(knownRank, 1);
        world.objectMgr.spellBaseLevel.put(orphanRank, 6);
        world.objectMgr.spellChain.put(orphanRank,
                new org.tbc.world.content.SpellChainNode(orphanRank, missingPreviousRank,
                        missingPreviousRank, 2, 0));
        world.characters.save(alt);

        assertEquals(CompanionService.OK_SUMMON, world.companions.summon(world, owner, "Alt"));
        assertTrue(owner.pet.spells.contains(knownRank));
        assertFalse(owner.pet.spells.contains(orphanRank));
        for (int packed : owner.pet.actionBar) {
            assertFalse((packed & 0xFFFFFF) == orphanRank);
        }
    }

    @Test
    void summonWhenDisabledShouldRefuse() {
        CompanionConfig.set(CompanionConfig.defaults().withEnabled(false));
        World world = World.inMemory();
        Sink sink = login(world, "Owner");
        world.characters.create(ACC.id(), "Alt", 1, 1, 0, 1, 1, 1, 1, 0, world.objectMgr);
        assertEquals(CompanionService.ERR_DISABLED, world.companions.summon(world, sink.session.player(), "Alt"));
    }

    @Test
    void summonWhenSelfOrMissingOrAlreadyShouldRefuse() {
        World world = World.inMemory();
        Sink sink = login(world, "Owner");
        Player owner = sink.session.player();
        assertEquals(CompanionService.ERR_SELF, world.companions.summon(world, owner, "Owner"));
        assertEquals(CompanionService.ERR_NOT_FOUND, world.companions.summon(world, owner, "Nobody"));
        world.characters.create(ACC.id(), "Alt", 1, 1, 0, 1, 1, 1, 1, 0, world.objectMgr);
        assertEquals(CompanionService.OK_SUMMON, world.companions.summon(world, owner, "Alt"));
        assertEquals(CompanionService.ERR_DUPLICATE, world.companions.summon(world, owner, "Alt"));
    }

    @Test
    void followPositionWhenSlot1ShouldOffsetRightOfFacing() {
        Player owner = new Player();
        owner.x = 100f;
        owner.y = 200f;
        owner.z = 50f;
        owner.o = 0f;
        float[] left = CompanionService.followPosition(owner, 0);
        float[] right = CompanionService.followPosition(owner, 1);
        assertEquals(CompanionService.FOLLOW_DIST,
                (float) Math.hypot(left[0] - owner.x, left[1] - owner.y), 0.05f);
        assertEquals(CompanionService.FOLLOW_DIST,
                (float) Math.hypot(right[0] - owner.x, right[1] - owner.y), 0.05f);
        assertTrue(left[0] < owner.x, "slot 0 trails behind facing +X");
        assertTrue(right[0] < owner.x, "slot 1 trails behind facing +X");
        assertTrue(left[1] > owner.y, "slot 0 stays on left when facing +X");
        assertTrue(right[1] < owner.y, "slot 1 stays on right when facing +X");
        assertEquals(owner.x - left[0], left[1] - owner.y, 0.05f, "slot 0 back equals side");
        assertEquals(owner.x - right[0], owner.y - right[1], 0.05f, "slot 1 back equals side");
        float sep = (float) Math.hypot(left[0] - right[0], left[1] - right[1]);
        float innerChord = 2f * CompanionService.FOLLOW_DIST * (float) Math.cos(Math.PI / 4.0);
        assertEquals(innerChord, sep, 0.05f, "45 degree V brings the inner pair closer than a 2 yard flank");
        float[] farLeft = CompanionService.followPosition(owner, 2);
        float[] farRight = CompanionService.followPosition(owner, 3);
        assertEquals(3f * CompanionService.FOLLOW_DIST,
                (float) Math.hypot(farLeft[0] - owner.x, farLeft[1] - owner.y), 0.05f);
        assertEquals(3f * CompanionService.FOLLOW_DIST,
                (float) Math.hypot(farRight[0] - owner.x, farRight[1] - owner.y), 0.05f);
        assertTrue(farLeft[0] < owner.x, "slot 2 trails behind facing +X");
        assertTrue(farRight[0] < owner.x, "slot 3 trails behind facing +X");
        assertTrue(farLeft[1] > left[1], "slot 2 stands further left than slot 0");
        assertTrue(farRight[1] < right[1], "slot 3 stands further right than slot 1");
        assertEquals(0f,
                (left[0] - owner.x) * (farLeft[1] - owner.y) - (left[1] - owner.y) * (farLeft[0] - owner.x),
                0.05f, "outer left lies on the inner left ray");
        assertEquals(0f,
                (right[0] - owner.x) * (farRight[1] - owner.y) - (right[1] - owner.y) * (farRight[0] - owner.x),
                0.05f, "outer right lies on the inner right ray");
        assertEquals(2f, (float) Math.hypot(farLeft[0] - left[0], farLeft[1] - left[1]), 0.05f,
                "outer companion stays 2 yards from the inner one along the arm");
        assertEquals(2f, (float) Math.hypot(farRight[0] - right[0], farRight[1] - right[1]), 0.05f,
                "outer companion stays 2 yards from the inner one along the arm");
        assertTrue(Math.abs(farLeft[1] - left[1]) < 2f, "sideways gap is shorter than the old flank line");
    }

    @Test
    void playWhenTwoCompanionsAreOutShouldMoveTheOneNotPlayed() {
        World world = World.inMemory();
        Sink sink = login(world, "Owner");
        Player owner = sink.session.player();
        world.characters.create(ACC.id(), "Left", 1, 1, 0, 1, 1, 1, 1, 0, world.objectMgr);
        world.characters.create(ACC.id(), "Right", 1, 1, 0, 1, 1, 1, 1, 0, world.objectMgr);
        assertEquals(CompanionService.OK_SUMMON, world.companions.summon(world, owner, "Left", 0));
        assertEquals(CompanionService.OK_SUMMON, world.companions.summon(world, owner, "Right", 1));
        assertEquals(CompanionIdentityTransfer.OK,
                CompanionIdentityTransfer.begin(world, sink.session, 0));
        Player now = sink.session.player();
        assertEquals("Left", now.name);
        assertNotNull(now.companions[0]);
        assertEquals("Right", now.companions[0].snapshot().name);
    }

    @Test
    void summonWhenOneActiveShouldFillRightSlot() {
        World world = World.inMemory();
        Sink sink = login(world, "Owner");
        Player owner = sink.session.player();
        owner.x = 10f;
        owner.y = 20f;
        owner.z = 5f;
        owner.o = 0f;
        world.characters.create(ACC.id(), "LeftAlt", 1, 1, 0, 1, 1, 1, 1, 0, world.objectMgr);
        world.characters.create(ACC.id(), "RightAlt", 1, 1, 0, 1, 1, 1, 1, 0, world.objectMgr);

        assertEquals(CompanionService.OK_SUMMON, world.companions.summon(world, owner, "LeftAlt"));
        assertEquals(CompanionService.OK_SUMMON, world.companions.summon(world, owner, "RightAlt"));
        assertNotNull(owner.companions[0]);
        assertNotNull(owner.companions[1]);
        assertEquals("LeftAlt", owner.companions[0].pet().name);
        assertEquals("RightAlt", owner.companions[1].pet().name);
        assertEquals(owner.companions[0].pet().guid, owner.pet.guid);
        Creature leftBody = owner.companions[0].worldBody();
        Creature rightBody = owner.companions[1].worldBody();
        float sep = (float) Math.hypot(leftBody.x - rightBody.x, leftBody.y - rightBody.y);
        assertTrue(sep >= CompanionService.FOLLOW_MIN_SEPARATION,
                "summoned pair must not share space, sep=" + sep);
        assertTrue(rightBody.y < owner.y, "right slot stays on right when facing +X");
    }

    @Test
    void summonWhenFourActiveShouldReject() {
        World world = World.inMemory();
        Sink sink = login(world, "Owner");
        Player owner = sink.session.player();
        world.characters.create(ACC.id(), "A", 1, 1, 0, 1, 1, 1, 1, 0, world.objectMgr);
        world.characters.create(ACC.id(), "B", 1, 1, 0, 1, 1, 1, 1, 0, world.objectMgr);
        world.characters.create(ACC.id(), "C", 1, 1, 0, 1, 1, 1, 1, 0, world.objectMgr);
        world.characters.create(ACC.id(), "D", 1, 1, 0, 1, 1, 1, 1, 0, world.objectMgr);
        world.characters.create(ACC.id(), "E", 1, 1, 0, 1, 1, 1, 1, 0, world.objectMgr);
        assertEquals(CompanionService.OK_SUMMON, world.companions.summon(world, owner, "A"));
        assertEquals(CompanionService.OK_SUMMON, world.companions.summon(world, owner, "B"));
        assertEquals(CompanionService.OK_SUMMON, world.companions.summon(world, owner, "C"));
        assertEquals(CompanionService.OK_SUMMON, world.companions.summon(world, owner, "D"));
        assertEquals(CompanionService.ERR_ALREADY, world.companions.summon(world, owner, "E"));
    }

    @Test
    void dismissWhenSlot1ShouldLeaveLeftCompanion() {
        World world = World.inMemory();
        Sink sink = login(world, "Owner");
        Player owner = sink.session.player();
        world.characters.create(ACC.id(), "A", 1, 1, 0, 1, 1, 1, 1, 0, world.objectMgr);
        world.characters.create(ACC.id(), "B", 1, 1, 0, 1, 1, 1, 1, 0, world.objectMgr);
        world.companions.summon(world, owner, "A");
        world.companions.summon(world, owner, "B");
        assertEquals(CompanionService.OK_DISMISS, world.companions.dismiss(world, owner, 1));
        assertNotNull(owner.companions[0]);
        assertNull(owner.companions[1]);
        assertEquals("A", owner.pet.name);
    }

    @Test
    void summonWhenAltIsOnlineShouldRefuse() {
        World world = World.inMemory();
        Sink ownerSink = login(world, "Owner");
        Player owner = ownerSink.session.player();
        Player alt = world.characters.create(ACC.id(), "Alt", 1, 1, 0, 1, 1, 1, 1, 0, world.objectMgr);
        world.characters.save(alt);
        Sink altSink = new Sink();
        WorldSession altSession = new WorldSession(altSink, ACC.id());
        altSession.injectAccount(ACC);
        WowBuffer loginGuid = new WowBuffer(8);
        loginGuid.putU64(alt.guid);
        altSession.handle(world, Opcodes.CMSG_PLAYER_LOGIN, loginGuid.array());
        assertEquals(CompanionService.ERR_ONLINE, world.companions.summon(world, owner, "Alt"));
        assertNull(owner.companion);
    }

    @Test
    void dismissWhenNoCompanionShouldRefuse() {
        World world = World.inMemory();
        Sink sink = login(world, "Owner");
        assertEquals(CompanionService.ERR_NONE, world.companions.dismiss(world, sink.session.player()));
    }

    /** TP-COMP-007 — companion is never a Group.members loot roller. */
    @Test
    void killWhenCompanionActiveShouldNotAddCompanionToGroupLoot() {
        World world = World.inMemory();
        Sink sink = login(world, "Owner");
        Player owner = sink.session.player();
        world.characters.create(ACC.id(), "Alt", 1, 1, 0, 1, 1, 1, 1, 0, world.objectMgr);
        assertEquals(CompanionService.OK_SUMMON, world.companions.summon(world, owner, "Alt"));
        assertNull(owner.group);
        org.tbc.world.entity.Group group = new org.tbc.world.entity.Group();
        group.members.add(owner);
        owner.group = group;
        Creature mob = new Creature();
        mob.guid = 0xF130000000000077L;
        mob.level = 1;
        mob.entry = 6;
        mob.setHealth(0);
        mob.lootable = true;
        mob.mapId = owner.mapId;
        world.onCreatureKilled(owner, mob);
        assertEquals(1, group.members.size());
        assertTrue(group.members.contains(owner));
        assertFalse(group.members.contains(owner.companion.snapshot()));
        assertNull(owner.companion.snapshot().group);
    }

    @Test
    void summonWhenBarWasCustomizedShouldRestoreSpellSlots() {
        World world = World.inMemory();
        Sink sink = login(world, "Owner");
        Player owner = sink.session.player();
        Player alt = world.characters.create(ACC.id(), "Alt", 1, 1, 0, 1, 1, 1, 1, 0, world.objectMgr);
        alt.spells.add(SpellEngine.SPELL_STEALTH);
        world.characters.save(alt);
        assertEquals(CompanionService.OK_SUMMON, world.companions.summon(world, owner, "Alt"));
        int packed = SpellEngine.SPELL_STEALTH | (PetHandler.ACT_ENABLED << 24);
        owner.pet.actionBar[PetHandlerBar.SPELL_SLOT_START] = packed;
        world.companions.onPetBarChanged(owner);
        assertEquals(CompanionService.OK_DISMISS, world.companions.dismiss(world, owner));
        assertEquals(CompanionService.OK_SUMMON, world.companions.summon(world, owner, "Alt"));
        assertEquals(packed, owner.pet.actionBar[PetHandlerBar.SPELL_SLOT_START]);
    }

    /** TP-SL34-651 */
    @Test
    void summonWhenTheCharacterChangedItsActionBarShouldShowTheNewSpells() {
        World world = World.inMemory();
        Sink sink = login(world, "Owner");
        Player owner = sink.session.player();
        Player alt = world.characters.create(ACC.id(), "Alt", 1, 1, 0, 1, 1, 1, 1, 0, world.objectMgr);
        alt.spells.addAll(List.of(75_301, 75_302));
        java.util.Arrays.fill(alt.actionButtons, 0);
        alt.actionButtons[0] = 75_301;
        world.characters.save(alt);
        int first = PetHandlerBar.SPELL_SLOT_START;
        world.companions.summon(world, owner, "Alt");
        assertEquals(75_301 | PetHandler.ACT_ENABLED << 24, owner.pet.actionBar[first]);
        owner.pet.actionBar[first] = 75_301 | PetHandler.ACT_DISABLED << 24;
        world.companions.dismiss(world, owner);
        Player played = world.characters.load(ACC.id(), alt.guid, world.objectMgr);
        played.actionButtons[0] = 75_302;
        played.actionButtons[1] = 75_301;
        world.characters.save(played);
        world.companions.summon(world, owner, "Alt");
        assertEquals(75_302 | PetHandler.ACT_ENABLED << 24, owner.pet.actionBar[first]);
        assertEquals(75_301 | PetHandler.ACT_DISABLED << 24, owner.pet.actionBar[first + 1], "autocast stays off");
    }

    @Test
    void tickWhenVictimIsCompanionBodyShouldAbortFriendlyTarget() {
        World world = World.inMemory();
        Sink sink = login(world, "Owner");
        Player owner = sink.session.player();
        world.characters.create(ACC.id(), "Alt", 1, 1, 0, 1, 1, 1, 1, 0, world.objectMgr);
        assertEquals(CompanionService.OK_SUMMON, world.companions.summon(world, owner, "Alt"));
        Creature body = owner.companion.worldBody();
        owner.pet.victim = body.guid;
        CompanionBehavior.tick(world, owner, 50);
        assertEquals(0, owner.pet.victim);
    }

    @Test
    void summonWhenAltIsGhostShouldRefuse() {
        World world = World.inMemory();
        Sink sink = login(world, "Owner");
        Player owner = sink.session.player();
        Player alt = world.characters.create(ACC.id(), "Alt", 1, 1, 0, 1, 1, 1, 1, 0, world.objectMgr);
        alt.setGhost(true);
        alt.setHealth(1);
        world.characters.save(alt);
        assertEquals(CompanionService.ERR_DEAD, world.companions.summon(world, owner, "Alt"));
        assertNull(owner.companion);
    }

    @Test
    void summonWhenAltHasNoHealthShouldRefuse() {
        World world = World.inMemory();
        Sink sink = login(world, "Owner");
        Player owner = sink.session.player();
        Player alt = world.characters.create(ACC.id(), "Alt", 1, 1, 0, 1, 1, 1, 1, 0, world.objectMgr);
        alt.setHealth(0);
        world.characters.save(alt);
        assertEquals(CompanionService.ERR_DEAD, world.companions.summon(world, owner, "Alt"));
        assertNull(owner.companion);
    }

    @Test
    void dismissWhenSummonedShouldHideBarAndClear() {
        World world = World.inMemory();
        Sink sink = login(world, "Owner");
        Player owner = sink.session.player();
        world.characters.create(ACC.id(), "Alt", 1, 1, 0, 1, 1, 1, 1, 0, world.objectMgr);
        world.companions.summon(world, owner, "Alt");
        sink.last.clear();
        assertEquals(CompanionService.OK_DISMISS, world.companions.dismiss(world, owner));
        assertNull(owner.companion);
        assertNull(owner.pet);
        assertTrue(sink.last.containsKey(Opcodes.SMSG_PET_SPELLS));
        assertEquals(0L, u64le(sink.last.get(Opcodes.SMSG_PET_SPELLS), 0));
    }

    @Test
    void logoutWhenCompanionActiveShouldDesummon() {
        World world = World.inMemory();
        Sink sink = login(world, "Owner");
        Player owner = sink.session.player();
        world.characters.create(ACC.id(), "Alt", 1, 1, 0, 1, 1, 1, 1, 0, world.objectMgr);
        world.companions.summon(world, owner, "Alt");
        sink.session.logout(world, true);
        assertNull(owner.companion);
        assertNull(owner.pet);
    }

    @Test
    void logoutWhenCompanionMovedShouldPersistPositionAndHealthOnAlt() {
        World world = World.inMemory();
        Sink sink = login(world, "Owner");
        Player owner = sink.session.player();
        Player alt = world.characters.create(ACC.id(), "Alt", 1, 1, 0, 1, 1, 1, 1, 0, world.objectMgr);
        long altGuid = alt.guid;
        world.companions.summon(world, owner, "Alt");
        Creature body = owner.companion.worldBody();
        body.mapId = owner.mapId;
        body.relocate(10381.6f, -6399.23f, 38.5306f, 1.2f);
        body.setHealth(Math.max(1, body.maxHealth() / 2));
        int savedHp = body.health();
        sink.session.logout(world, true);

        Player loaded = world.characters.load(ACC.id(), altGuid, world.objectMgr);
        assertEquals(10381.6f, loaded.x, 0.01f);
        assertEquals(-6399.23f, loaded.y, 0.01f);
        assertEquals(38.5306f, loaded.z, 0.01f);
        assertEquals(1.2f, loaded.o, 0.01f);
        assertEquals(owner.mapId, loaded.mapId);
        assertEquals(savedHp, loaded.health());
        assertFalse(loaded.ghost);
        assertTrue(loaded.alive());
    }

    @Test
    void logoutWhenCompanionDiedShouldPersistDeadAlt() {
        World world = World.inMemory();
        Sink sink = login(world, "Owner");
        Player owner = sink.session.player();
        Player alt = world.characters.create(ACC.id(), "Alt", 1, 1, 0, 1, 1, 1, 1, 0, world.objectMgr);
        long altGuid = alt.guid;
        world.companions.summon(world, owner, "Alt");
        Creature body = owner.companion.worldBody();
        body.relocate(100f, 200f, 10f, 0f);
        body.setHealth(0);
        sink.session.logout(world, true);

        Player loaded = world.characters.load(ACC.id(), altGuid, world.objectMgr);
        assertEquals(100f, loaded.x, 0.01f);
        assertEquals(200f, loaded.y, 0.01f);
        assertEquals(0, loaded.health());
        assertFalse(loaded.alive());
        assertEquals(CompanionService.ERR_DEAD, world.companions.summon(world, owner, "Alt"));
    }

    @Test
    void petCastWhenCompanionShouldSpendSnapshotMana() {
        World world = World.inMemory();
        Sink sink = login(world, "Owner");
        Player owner = sink.session.player();
        Player alt = world.characters.create(ACC.id(), "Alt", 1, Player.CLASS_MAGE, 0, 1, 1, 1, 1, 0,
                world.objectMgr);
        alt.spells.add(133);
        alt.actionButtons[0] = 133;
        alt.setInt(UpdateFields.UNIT_FIELD_POWER1, 200);
        world.characters.save(alt);
        world.companions.summon(world, owner, "Alt");
        WowBuffer cast = new WowBuffer(24);
        cast.putU64(owner.pet.guid);
        cast.putU32(133);
        cast.putU32(0);
        Creature mob = new Creature();
        mob.guid = 0xF1300000000000F1L;
        mob.setHealth(40);
        mob.mapId = owner.mapId;
        mob.x = owner.x + 5f;
        mob.y = owner.y;
        mob.z = owner.z;
        world.map(owner.mapId, owner.instanceId).creatures.put(mob.guid, mob);
        owner.victim = mob.guid;
        PetHandler.castSpell(sink.session, world, cast);
        CompanionBehavior.tick(world, owner, 50);
        assertTrue(sink.last.containsKey(Opcodes.SMSG_SPELL_START));
        assertTrue(owner.companion.snapshot().getInt(UpdateFields.UNIT_FIELD_POWER1) < 200
                || world.spells.catalog.info(133) == null
                || world.spells.catalog.info(133).mana() == 0);
    }

    /** TP-COMP-009 — companion corpse is never lootable (CMaNGOS pet Kill early-return). */
    @Test
    void onCreatureKilledWhenCompanionDiesShouldNotOfferLoot() {
        World world = World.inMemory();
        Sink sink = login(world, "Owner");
        Player owner = sink.session.player();
        world.characters.create(ACC.id(), "Alt", 1, 1, 0, 1, 1, 1, 1, 0, world.objectMgr);
        assertEquals(CompanionService.OK_SUMMON, world.companions.summon(world, owner, "Alt"));
        Creature body = owner.companion.worldBody();
        body.setHealth(0);
        world.combat.creatureDied(body, owner, world.nowMs(), null);
        world.onCreatureKilled(owner, body);

        assertFalse(body.lootable);
        assertTrue(body.lootItems.isEmpty());
        assertEquals(0, body.lootGold);
        assertFalse(owner.pet.alive);
        assertEquals(0, owner.companion.snapshot().health());
        assertNull(CorpseLoot.lootResponse(owner, body));
        assertEquals(0, CorpseLoot.dynamicFlagsFor(body, owner) & CorpseLoot.UNIT_DYNFLAG_LOOTABLE);
    }

    /** TP-COMP-008 — companion OOC regen mirrors Player::RegenerateAll onto the pet body. */
    @Test
    void tickWhenCompanionDamagedAndManaSpentOutOfCombatShouldRegenHealthAndMana() {
        World world = World.inMemory();
        Sink sink = login(world, "Owner");
        Player owner = sink.session.player();
        Player alt = world.characters.create(ACC.id(), "Alt", 1, Player.CLASS_MAGE, 0, 1, 1, 1, 1, 0,
                world.objectMgr);
        alt.setHealth(Math.max(1, alt.maxHealth() / 2));
        alt.setInt(UpdateFields.UNIT_FIELD_POWER1, Math.max(1, alt.getInt(UpdateFields.UNIT_FIELD_MAXPOWER1) / 2));
        world.characters.save(alt);

        assertEquals(CompanionService.OK_SUMMON, world.companions.summon(world, owner, "Alt"));
        Creature body = owner.companion.worldBody();
        Player snap = owner.companion.snapshot();
        assertTrue(body.getInt(UpdateFields.UNIT_FIELD_MAXPOWER1) > 0);
        assertEquals(snap.getInt(UpdateFields.UNIT_FIELD_POWER1), body.getInt(UpdateFields.UNIT_FIELD_POWER1));

        int hpBefore = body.health();
        int manaBefore = snap.getInt(UpdateFields.UNIT_FIELD_POWER1);
        assertTrue(hpBefore < body.maxHealth());
        assertTrue(manaBefore < snap.getInt(UpdateFields.UNIT_FIELD_MAXPOWER1));
        body.inCombat = false;
        snap.inCombat = false;

        CompanionBehavior.tick(world, owner, Recovery.REGEN_TIME_FULL);

        assertTrue(body.health() > hpBefore);
        assertTrue(snap.health() > hpBefore);
        assertTrue(snap.getInt(UpdateFields.UNIT_FIELD_POWER1) > manaBefore);
        assertEquals(snap.getInt(UpdateFields.UNIT_FIELD_POWER1), body.getInt(UpdateFields.UNIT_FIELD_POWER1));
        assertEquals(snap.health(), body.health());
    }

    /** TP-COMP-008 — body damage must sync into snapshot before OOC regen, or HP never rises. */
    @Test
    void tickWhenCompanionBodyDamagedAfterSummonShouldRegenFromBodyHp() {
        World world = World.inMemory();
        Sink sink = login(world, "Owner");
        Player owner = sink.session.player();
        world.characters.create(ACC.id(), "Alt", 1, Player.CLASS_MAGE, 0, 1, 1, 1, 1, 0, world.objectMgr);
        assertEquals(CompanionService.OK_SUMMON, world.companions.summon(world, owner, "Alt"));
        Creature body = owner.companion.worldBody();
        Player snap = owner.companion.snapshot();
        int full = body.maxHealth();
        assertTrue(full > 2);
        body.setHealth(full / 2);
        assertEquals(full, snap.health(), "snapshot still full until regen syncs body→snap");
        body.inCombat = false;
        snap.inCombat = false;
        int hpBefore = body.health();

        CompanionBehavior.tick(world, owner, Recovery.REGEN_TIME_FULL);

        assertTrue(body.health() > hpBefore, "OOC regen must heal body after combat damage");
        assertEquals(body.health(), snap.health());
    }

    /** TP-COMP-008 — OOC rage decay on snapshot must mirror to the pet body POWER2. */
    @Test
    void tickWhenWarriorCompanionHasRageOutOfCombatShouldDecayBodyRage() {
        World world = World.inMemory();
        Sink sink = login(world, "Owner");
        Player owner = sink.session.player();
        world.characters.create(ACC.id(), "WarAlt", 1, Player.CLASS_WARRIOR, 0, 1, 1, 1, 1, 0,
                world.objectMgr);
        assertEquals(CompanionService.OK_SUMMON, world.companions.summon(world, owner, "WarAlt"));
        Creature body = owner.companion.worldBody();
        Player snap = owner.companion.snapshot();
        assertTrue(body.getInt(UpdateFields.UNIT_FIELD_MAXPOWER2) > 0, "spawn must init rage pool on body");
        snap.rageGains.setRage(500);
        body.setInt(UpdateFields.UNIT_FIELD_MAXPOWER2, Player.POWER_RAGE_MAX);
        body.setInt(UpdateFields.UNIT_FIELD_POWER2, 500);
        body.inCombat = false;
        snap.inCombat = false;

        CompanionBehavior.tick(world, owner, Recovery.REGEN_TIME_FULL);

        assertTrue(snap.getInt(UpdateFields.UNIT_FIELD_POWER2) < 500, "OOC rage must decay on snap");
        assertEquals(snap.getInt(UpdateFields.UNIT_FIELD_POWER2), body.getInt(UpdateFields.UNIT_FIELD_POWER2));
    }

    /** Warrior companion assist melee must award RewardRage onto snap + body like a player swing. */
    @Test
    void companionAssistMeleeWhenWarriorHitsShouldRaiseRageOnSnapAndBody() {
        World world = World.inMemory();
        Sink sink = login(world, "Owner");
        Player owner = sink.session.player();
        world.characters.create(ACC.id(), "WarAlt", 1, Player.CLASS_WARRIOR, 0, 1, 1, 1, 1, 0, world.objectMgr);
        assertEquals(CompanionService.OK_SUMMON, world.companions.summon(world, owner, "WarAlt"));
        Creature body = owner.companion.worldBody();
        Player snap = owner.companion.snapshot();
        assertEquals(Player.POWER_RAGE, snap.powerType);
        assertEquals(0, snap.getInt(UpdateFields.UNIT_FIELD_POWER2));
        Creature mob = spawnPrey(world, owner, body, 50_000);
        owner.victim = mob.guid;

        CompanionBehavior.tick(world, owner, 50);

        assertTrue(mob.health() < 50_000, "assist swing must land");
        assertTrue(snap.getInt(UpdateFields.UNIT_FIELD_POWER2) > 0, "snap rage must rise from hit");
        assertEquals(snap.getInt(UpdateFields.UNIT_FIELD_POWER2), body.getInt(UpdateFields.UNIT_FIELD_POWER2));
        assertTrue(body.getInt(UpdateFields.UNIT_FIELD_MAXPOWER2) > 0);
    }

    @Test
    void behaviorWhenOwnerHasVictimShouldAssistWithSwingNotTickDamage() {
        World world = World.inMemory();
        Sink sink = login(world, "Owner");
        Player owner = sink.session.player();
        world.characters.create(ACC.id(), "Alt", 1, 1, 0, 1, 1, 1, 1, 0, world.objectMgr);
        world.companions.summon(world, owner, "Alt");
        Creature body = owner.companion.worldBody();
        body.x = owner.x;
        body.y = owner.y;
        body.z = owner.z;
        Creature mob = new Creature();
        mob.guid = 0xF130000000000099L;
        mob.setHealth(500);
        mob.mapId = owner.mapId;
        mob.x = owner.x;
        mob.y = owner.y;
        mob.z = owner.z;
        world.map(owner.mapId, owner.instanceId).creatures.put(mob.guid, mob);
        owner.victim = mob.guid;
        int hpBefore = mob.health();
        CompanionBehavior.tick(world, owner, 50);
        assertEquals(mob.guid, owner.pet.victim);
        int afterFirst = mob.health();
        assertTrue(afterFirst < hpBefore, "one swing should land");
        assertTrue(mob.inCombat, "mob must enter combat");
        assertTrue(mob.threatManager.threatOf(body) > 0f, "companion swing threat is on the pet body");
        assertTrue(mob.threatManager.contains(owner.guid),
                "CMaNGOS pet pull creates 0-threat owner entry");
        assertEquals(0f, mob.threatManager.threatOf(owner), "owner did not swing — no owner threat");
        assertEquals(body.guid, mob.victim);
        CompanionBehavior.tick(world, owner, 50);
        assertEquals(afterFirst, mob.health(), "second tick within swing CD must not strip HP");
        assertTrue(sink.last.containsKey(Opcodes.SMSG_ATTACKERSTATEUPDATE),
                "owner must receive SMSG_ATTACKERSTATEUPDATE for companion melee");
        WowBuffer swingLog = new WowBuffer(sink.last.get(Opcodes.SMSG_ATTACKERSTATEUPDATE));
        swingLog.getU32();
        assertEquals(owner.pet.guid, swingLog.getPackedGuid(), "attacker is the companion pet");
        swingLog.getPackedGuid();
        assertTrue(swingLog.getU32() > 0, "totalDamage must be positive");
    }

    @Test
    void behaviorWhenOwnerSwitchesVictimShouldMoveCompanionsOntoTheNewTarget() {
        World world = World.inMemory();
        Sink sink = login(world, "Owner");
        Player owner = sink.session.player();
        world.characters.create(ACC.id(), "Beryl", 1, 1, 0, 1, 1, 1, 1, 0, world.objectMgr);
        world.characters.create(ACC.id(), "Cade", 1, 1, 0, 1, 1, 1, 1, 0, world.objectMgr);
        assertEquals(CompanionService.OK_SUMMON, world.companions.summon(world, owner, "Beryl", 0));
        assertEquals(CompanionService.OK_SUMMON, world.companions.summon(world, owner, "Cade", 1));
        Creature firstBody = owner.companions[0].worldBody();
        Creature first = spawnPrey(world, owner, firstBody, 50_000);
        Creature second = preyBeside(world, owner, firstBody, 0xF1300000000000A2L, 50_000);
        owner.victim = first.guid;
        CompanionBehavior.tick(world, owner, 50);
        assertEquals(first.guid, owner.companions[0].pet().victim);
        assertEquals(first.guid, owner.companions[1].pet().victim);

        owner.victim = second.guid;
        CompanionBehavior.tick(world, owner, 50);

        assertEquals(second.guid, owner.companions[0].pet().victim);
        assertEquals(second.guid, owner.companions[1].pet().victim);
        assertEquals(second.guid, owner.companions[0].worldBody().victim);
        assertEquals(second.guid, owner.companions[1].worldBody().victim);
    }

    @Test
    void behaviorWhenOrderedOntoAnotherMobShouldIgnoreTheOwnersNewTarget() {
        World world = World.inMemory();
        Sink sink = login(world, "Owner");
        Player owner = sink.session.player();
        world.characters.create(ACC.id(), "Alt", 1, 1, 0, 1, 1, 1, 1, 0, world.objectMgr);
        world.companions.summon(world, owner, "Alt");
        Creature body = owner.companion.worldBody();
        Creature assisted = spawnPrey(world, owner, body, 50_000);
        Creature ordered = preyBeside(world, owner, body, 0xF1300000000000A2L, 50_000);
        owner.victim = assisted.guid;
        CompanionBehavior.tick(world, owner, 50);
        owner.pet.victim = ordered.guid;
        owner.victim = 0xF1300000000000A9L;
        CompanionBehavior.tick(world, owner, 50);
        assertEquals(ordered.guid, owner.pet.victim);
        assertEquals(ordered.guid, body.victim);
    }

    @Test
    void companionAssistMeleeWhenCompanionHitsAndOwnerDoesNotShouldMakeMobAttackCompanion() {
        World world = World.inMemory();
        Sink sink = login(world, "Owner");
        Player owner = sink.session.player();
        world.characters.create(ACC.id(), "Alt", 1, 1, 0, 1, 1, 1, 1, 0, world.objectMgr);
        world.companions.summon(world, owner, "Alt");
        Creature body = owner.companion.worldBody();
        Creature mob = spawnPrey(world, owner, body, 500);
        owner.victim = mob.guid;
        CompanionBehavior.tick(world, owner, 50);
        assertEquals(body.guid, mob.victim);
        assertTrue(mob.threatManager.contains(owner.guid));
        assertTrue(mob.threatManager.threatOf(body) > mob.threatManager.threatOf(owner));
        int hp = body.health();
        world.creatureMeleeHit(mob, body);
        assertTrue(body.health() < hp, "mob must fight the companion, not ignore it");
        assertTrue(owner.alive());
    }

    @Test
    void companionAssistWhenOwnerAlsoHitsShouldRaiseOwnerThreatAboveZero() {
        World world = World.inMemory();
        Sink sink = login(world, "Owner");
        Player owner = sink.session.player();
        world.characters.create(ACC.id(), "Alt", 1, 1, 0, 1, 1, 1, 1, 0, world.objectMgr);
        world.companions.summon(world, owner, "Alt");
        Creature body = owner.companion.worldBody();
        Creature mob = spawnPrey(world, owner, body, 50_000);
        owner.victim = mob.guid;
        CompanionBehavior.tick(world, owner, 50);
        assertTrue(mob.threatManager.contains(owner.guid));
        assertEquals(0f, mob.threatManager.threatOf(owner));
        float bodyThreat = mob.threatManager.threatOf(body);
        mob.threatManager.add(owner, Math.max(0.5f, bodyThreat * 0.25f));
        assertTrue(mob.threatManager.threatOf(owner) > 0f, "owner damage raises owner threat");
        assertEquals(bodyThreat, mob.threatManager.threatOf(body));
        assertTrue(mob.threatManager.threatOf(body) > mob.threatManager.threatOf(owner),
                "companion still tops threat while owner threat is lower");
        assertEquals(body.guid, mob.threatManager.highestGuid());
    }

    /**
     * Owner stays IN_COMBAT while a living mob fights only the companion (owner threat 0).
     * CombatManager must not HandleExitCombat until the prey dies or the owner disengages.
     */
    @Test
    void worldTickWhenCompanionTanksShouldKeepOwnerInCombat() {
        World world = World.inMemory();
        Sink sink = login(world, "Owner");
        Player owner = sink.session.player();
        world.characters.create(ACC.id(), "Alt", 1, 1, 0, 1, 1, 1, 1, 0, world.objectMgr);
        world.companions.summon(world, owner, "Alt");
        Creature body = owner.companion.worldBody();
        Creature mob = spawnPrey(world, owner, body, 500);
        owner.victim = mob.guid;
        CompanionBehavior.tick(world, owner, 50);
        assertTrue(owner.inCombat, "assist pulls owner into combat");
        assertEquals(body.guid, mob.victim);
        assertTrue(mob.threatManager.contains(owner.guid), "owner on threat list at 0");
        assertEquals(0f, mob.threatManager.threatOf(owner), "owner never swung");
        world.tick(50);
        assertTrue(owner.inCombat, "owner must stay in combat while companion tanks");
        assertEquals(Unit.UNIT_FLAG_IN_COMBAT,
                owner.getInt(UpdateFields.UNIT_FIELD_FLAGS) & Unit.UNIT_FLAG_IN_COMBAT);
    }

    @Test
    void companionMeleeAcrossSwingCooldownShouldStayInCombatWithoutAttackStop() {
        World world = World.inMemory();
        Sink sink = login(world, "Owner");
        Player owner = sink.session.player();
        world.characters.create(ACC.id(), "Alt", 1, 1, 0, 1, 1, 1, 1, 0, world.objectMgr);
        world.companions.summon(world, owner, "Alt");
        Creature body = owner.companion.worldBody();
        body.setInt(UpdateFields.UNIT_FIELD_BASEATTACKTIME, 2000);
        Creature mob = spawnPrey(world, owner, body, 50_000);
        owner.victim = mob.guid;

        CompanionBehavior.tick(world, owner, 50);
        assertTrue(body.inCombat);
        assertEquals(Unit.UNIT_FLAG_IN_COMBAT,
                body.getInt(UpdateFields.UNIT_FIELD_FLAGS) & Unit.UNIT_FLAG_IN_COMBAT);
        assertEquals(mob.guid, owner.pet.victim);
        assertTrue(owner.inCombat);
        long victimLatch = owner.pet.victim;
        sink.ops.clear();
        sink.last.clear();

        for (int i = 0; i < 90; i++) {
            world.tick(50);
            assertTrue(body.inCombat, "companion must stay in combat at tick " + i);
            assertEquals(Unit.UNIT_FLAG_IN_COMBAT,
                    body.getInt(UpdateFields.UNIT_FIELD_FLAGS) & Unit.UNIT_FLAG_IN_COMBAT,
                    "UNIT_FLAG_IN_COMBAT must stick at tick " + i);
            assertEquals(victimLatch, owner.pet.victim, "pet.victim must stick at tick " + i);
            assertTrue(owner.inCombat, "owner must stay in combat at tick " + i);
            assertFalse(sink.ops.contains(Opcodes.SMSG_ATTACKSTOP),
                    "no companion ATTACKSTOP mid-fight at tick " + i);
        }
        assertTrue(mob.alive());
        assertTrue(mob.health() < 50_000, "at least two swings should land across the window");
    }

    @Test
    void companionBehaviorWhenPreyEvadingShouldLeaveCombat() {
        World world = World.inMemory();
        Sink sink = login(world, "Owner");
        Player owner = sink.session.player();
        world.characters.create(ACC.id(), "Alt", 1, 1, 0, 1, 1, 1, 1, 0, world.objectMgr);
        world.companions.summon(world, owner, "Alt");
        Creature body = owner.companion.worldBody();
        Creature mob = spawnPrey(world, owner, body, 500);
        owner.victim = mob.guid;
        CompanionBehavior.tick(world, owner, 50);
        assertTrue(body.inCombat);
        assertEquals(mob.guid, owner.pet.victim);

        mob.evading = true;
        sink.last.clear();
        CompanionBehavior.tick(world, owner, 50);

        assertEquals(0L, owner.pet.victim);
        assertFalse(body.inCombat);
        assertEquals(0, body.getInt(UpdateFields.UNIT_FIELD_FLAGS) & Unit.UNIT_FLAG_IN_COMBAT);
        assertTrue(sink.last.containsKey(Opcodes.SMSG_ATTACKSTOP));
    }

    @Test
    void companionBehaviorWhenRetreatingShouldClearVictimAndLeaveCombat() {
        World world = World.inMemory();
        Sink sink = login(world, "Owner");
        Player owner = sink.session.player();
        world.characters.create(ACC.id(), "Alt", 1, 1, 0, 1, 1, 1, 1, 0, world.objectMgr);
        world.companions.summon(world, owner, "Alt");
        Creature body = owner.companion.worldBody();
        Creature mob = spawnPrey(world, owner, body, 500);
        owner.victim = mob.guid;
        CompanionBehavior.tick(world, owner, 50);
        assertTrue(body.inCombat);

        owner.pet.retreating = true;
        sink.last.clear();
        CompanionBehavior.tick(world, owner, 50);

        assertFalse(owner.pet.retreating);
        assertEquals(0L, owner.pet.victim);
        assertFalse(body.inCombat);
        assertEquals(0, body.getInt(UpdateFields.UNIT_FIELD_FLAGS) & Unit.UNIT_FLAG_IN_COMBAT);
    }

    @Test
    void creatureMeleeHitWhenOwnerDiesWithCompanionThreatShouldKeepFightingCompanion() {
        World world = World.inMemory();
        Sink sink = login(world, "Owner");
        Player owner = sink.session.player();
        world.characters.create(ACC.id(), "Alt", 1, 1, 0, 1, 1, 1, 1, 0, world.objectMgr);
        world.companions.summon(world, owner, "Alt");
        Creature body = owner.companion.worldBody();
        Creature mob = spawnPrey(world, owner, body, 500);
        mob.ai = new org.tbc.world.ai.PetAI();
        owner.victim = mob.guid;
        CompanionBehavior.tick(world, owner, 50);
        assertEquals(body.guid, mob.victim);
        owner.setHealth(1);
        mob.applyCombatStats(50f, 50f, 2000, 1.5f);
        world.creatureMeleeHit(mob, owner);
        assertFalse(owner.alive());
        assertFalse(mob.evading, "companion still on the threat list — do not evade");
        assertTrue(mob.inCombat);
        assertEquals(body.guid, mob.victim);
        int hp = body.health();
        world.creatureMeleeHit(mob, body);
        assertTrue(body.health() < hp, "after owner death the mob must still hit the companion");
    }

    @Test
    void companionAssistMeleeWhenPreyDiesShouldSendAttackStopAndClearCompanionCombat() {
        World world = World.inMemory();
        Sink sink = login(world, "Owner");
        Player owner = sink.session.player();
        world.characters.create(ACC.id(), "Alt", 1, 1, 0, 1, 1, 1, 1, 0, world.objectMgr);
        world.companions.summon(world, owner, "Alt");
        Creature body = owner.companion.worldBody();
        Creature mob = spawnPrey(world, owner, body, 1);
        owner.engagedGuid = mob.guid; // in the fight without swinging, so the only stop is the companion's
        sink.last.clear();
        CompanionBehavior.tick(world, owner, 50);
        assertFalse(mob.alive());
        assertFalse(body.inCombat);
        assertEquals(0L, body.getGuid(UpdateFields.UNIT_FIELD_TARGET));
        assertEquals(0, body.getInt(UpdateFields.UNIT_FIELD_FLAGS) & Unit.UNIT_FLAG_IN_COMBAT);
        assertTrue(sink.last.containsKey(Opcodes.SMSG_ATTACKSTOP),
                "client needs SMSG_ATTACKSTOP or combat anim sticks");
        WowBuffer stop = new WowBuffer(sink.last.get(Opcodes.SMSG_ATTACKSTOP));
        assertEquals(owner.pet.guid, stop.getPackedGuid());
        assertEquals(mob.guid, stop.getPackedGuid());
        assertTrue(sink.last.containsKey(Opcodes.SMSG_UPDATE_OBJECT)
                        || sink.last.containsKey(Opcodes.SMSG_COMPRESSED_UPDATE_OBJECT),
                "companion UNIT_FIELD_TARGET / IN_COMBAT must go to the client");
    }

    /**
     * TP-COMP-012 — companion leave combat must broadcast OOC anim (ATTACKSTOP + flags) to nearby.
     */
    @Test
    void leaveCombatWhenNearbyObserverShouldReceiveAttackStopAndClearedCombatFlag() {
        World world = World.inMemory();
        Sink ownerSink = login(world, "Owner");
        Player owner = ownerSink.session.player();
        world.characters.create(ACC.id(), "Alt", 1, 1, 0, 1, 1, 1, 1, 0, world.objectMgr);
        world.companions.summon(world, owner, "Alt");
        Creature body = owner.companion.worldBody();
        Sink observer = login(world, new Account(2, "OBSERVER", new byte[40], 0, 1, "Win", "x86"),
                "Observer");
        Player obs = observer.session.player();
        float ox = obs.x;
        float oy = obs.y;
        obs.relocate(body.x, body.y, body.z, 0f);
        world.map(owner.mapId, owner.instanceId).reindex(obs, ox, oy);

        Creature mob = spawnPrey(world, owner, body, 50_000);
        owner.victim = mob.guid;
        CompanionBehavior.tick(world, owner, 50);
        assertTrue(body.inCombat);
        assertEquals(Unit.UNIT_FLAG_IN_COMBAT,
                body.getInt(UpdateFields.UNIT_FIELD_FLAGS) & Unit.UNIT_FLAG_IN_COMBAT);

        observer.last.clear();
        observer.ops.clear();
        owner.victim = 0;
        owner.pet.victim = 0;
        CompanionBehavior.tick(world, owner, 50);

        assertFalse(body.inCombat);
        assertEquals(0, body.getInt(UpdateFields.UNIT_FIELD_FLAGS) & Unit.UNIT_FLAG_IN_COMBAT);
        assertTrue(observer.last.containsKey(Opcodes.SMSG_ATTACKSTOP),
                "nearby clients need SMSG_ATTACKSTOP or companion combat anim sticks");
        WowBuffer stop = new WowBuffer(observer.last.get(Opcodes.SMSG_ATTACKSTOP));
        assertEquals(owner.pet.guid, stop.getPackedGuid());
        assertEquals(mob.guid, stop.getPackedGuid());
        assertTrue(observer.last.containsKey(Opcodes.SMSG_UPDATE_OBJECT)
                        || observer.last.containsKey(Opcodes.SMSG_COMPRESSED_UPDATE_OBJECT),
                "nearby must get companion TARGET/IN_COMBAT clear");
    }

    /**
     * TP-COMP-013 — mid-cast leave must SendInterrupted so casting anim clears for nearby.
     */
    @Test
    void leaveCombatWhenMidCastShouldSendSpellInterruptedToNearby() {
        World world = World.inMemory();
        Sink ownerSink = login(world, "Owner");
        Player owner = ownerSink.session.player();
        Player alt = world.characters.create(ACC.id(), "Alt", 1, Player.CLASS_MAGE, 0, 1, 1, 1, 1, 0,
                world.objectMgr);
        alt.spells.add(SpellEngine.FIREBALL);
        alt.actionButtons[0] = SpellEngine.FIREBALL;
        alt.setInt(UpdateFields.UNIT_FIELD_POWER1, 2000);
        alt.setInt(UpdateFields.UNIT_FIELD_MAXPOWER1, 2000);
        world.characters.save(alt);
        world.companions.summon(world, owner, "Alt");
        Creature body = owner.companion.worldBody();
        body.x = owner.x;
        body.y = owner.y;
        body.z = owner.z;

        Sink observer = login(world, new Account(2, "OBSERVER", new byte[40], 0, 1, "Win", "x86"),
                "Observer");
        Player obs = observer.session.player();
        float ox = obs.x;
        float oy = obs.y;
        obs.relocate(body.x, body.y, body.z, 0f);
        world.map(owner.mapId, owner.instanceId).reindex(obs, ox, oy);

        Creature mob = spawnPrey(world, owner, body, 50_000);
        mob.x = body.x + 8f;
        mob.y = body.y;
        owner.victim = mob.guid;
        CompanionBehavior.tick(world, owner, 50);
        assertTrue(owner.companion.isCasting(), "pending Fireball cast");
        assertTrue(ownerSink.last.containsKey(Opcodes.SMSG_SPELL_START));

        observer.last.clear();
        ownerSink.last.clear();
        owner.victim = 0;
        owner.pet.victim = 0;
        CompanionBehavior.tick(world, owner, 50);

        assertFalse(owner.companion.isCasting());
        assertSpellInterrupted(observer, owner.pet.guid, SpellEngine.FIREBALL);
        assertSpellInterrupted(ownerSink, owner.pet.guid, SpellEngine.FIREBALL);
    }

    /**
     * Mid-cast Follow must SendInterrupted immediately (same action), not wait for next tick —
     * otherwise the 8606 client keeps the casting pose while already OOC.
     */
    @Test
    void followWhenMidCastShouldSendSpellInterruptedImmediately() {
        World world = World.inMemory();
        Sink ownerSink = login(world, "Owner");
        Player owner = ownerSink.session.player();
        Player alt = world.characters.create(ACC.id(), "Alt", 1, Player.CLASS_MAGE, 0, 1, 1, 1, 1, 0,
                world.objectMgr);
        alt.spells.add(SpellEngine.FIREBALL);
        alt.actionButtons[0] = SpellEngine.FIREBALL;
        alt.setInt(UpdateFields.UNIT_FIELD_POWER1, 2000);
        alt.setInt(UpdateFields.UNIT_FIELD_MAXPOWER1, 2000);
        world.characters.save(alt);
        world.companions.summon(world, owner, "Alt");
        Creature body = owner.companion.worldBody();
        body.x = owner.x;
        body.y = owner.y;
        body.z = owner.z;

        Creature mob = spawnPrey(world, owner, body, 50_000);
        mob.x = body.x + 8f;
        mob.y = body.y;
        owner.victim = mob.guid;
        CompanionBehavior.tick(world, owner, 50);
        assertTrue(owner.companion.isCasting(), "pending Fireball cast");

        ownerSink.last.clear();
        petAction(ownerSink, world, owner.pet.guid, PetHandlerBar.COMMAND_FOLLOW, PetHandler.ACT_COMMAND, 0);

        assertFalse(owner.companion.isCasting(), "Follow must clear pending cast immediately");
        assertSpellInterrupted(ownerSink, body.guid, SpellEngine.FIREBALL);
        assertEquals(0, body.getInt(UpdateFields.UNIT_FIELD_FLAGS) & Unit.UNIT_FLAG_IN_COMBAT);
    }

    /**
     * leaveCombat interrupt packets must use the casting body GUID even when owner.pet
     * still points at another companion (kill / leaveIfStillFighting outside tickOne).
     */
    @Test
    void leaveCombatWhenMidCastAndOwnerPetMismatchShouldInterruptBodyGuid() {
        World world = World.inMemory();
        Sink ownerSink = login(world, "Owner");
        Player owner = ownerSink.session.player();
        world.characters.create(ACC.id(), "LeftAlt", 1, 1, 0, 1, 1, 1, 1, 0, world.objectMgr);
        Player mage = world.characters.create(ACC.id(), "MageAlt", 1, Player.CLASS_MAGE, 0, 1, 1, 1, 1, 0,
                world.objectMgr);
        mage.spells.add(SpellEngine.FIREBALL);
        world.characters.save(mage);
        assertEquals(CompanionService.OK_SUMMON, world.companions.summon(world, owner, "LeftAlt"));
        assertEquals(CompanionService.OK_SUMMON, world.companions.summon(world, owner, "MageAlt"));
        Companion mageComp = owner.companions[1];
        Creature mageBody = mageComp.worldBody();
        Creature mob = spawnPrey(world, owner, mageBody, 50_000);
        mageComp.beginCast(SpellEngine.FIREBALL, mob.guid, 1500, 30);
        mageBody.inCombat = true;
        mageBody.setInt(UpdateFields.UNIT_FIELD_FLAGS,
                mageBody.getInt(UpdateFields.UNIT_FIELD_FLAGS) | Unit.UNIT_FLAG_IN_COMBAT);
        // owner.pet stays on left companion (slot 0) — same as leaveCompanionCombatIfFighting.
        assertNotEquals(mageBody.guid, owner.pet.guid, "owner.pet is left companion");

        ownerSink.last.clear();
        CompanionRetreat.leaveCombat(world, owner, mageBody, mob.guid);

        assertFalse(mageComp.isCasting());
        assertSpellInterrupted(ownerSink, mageBody.guid, SpellEngine.FIREBALL);
    }

    @Test
    void tickWhenCastingButCombatFlagsClearedShouldStillInterrupt() {
        World world = World.inMemory();
        Sink ownerSink = login(world, "Owner");
        Player owner = ownerSink.session.player();
        Player alt = world.characters.create(ACC.id(), "Alt", 1, Player.CLASS_MAGE, 0, 1, 1, 1, 1, 0,
                world.objectMgr);
        alt.spells.add(SpellEngine.FIREBALL);
        alt.actionButtons[0] = SpellEngine.FIREBALL;
        alt.setInt(UpdateFields.UNIT_FIELD_POWER1, 2000);
        alt.setInt(UpdateFields.UNIT_FIELD_MAXPOWER1, 2000);
        world.characters.save(alt);
        world.companions.summon(world, owner, "Alt");
        Creature body = owner.companion.worldBody();
        body.x = owner.x;
        body.y = owner.y;
        body.z = owner.z;

        Creature mob = spawnPrey(world, owner, body, 50_000);
        mob.x = body.x + 8f;
        mob.y = body.y;
        owner.victim = mob.guid;
        CompanionBehavior.tick(world, owner, 50);
        assertTrue(owner.companion.isCasting());

        // Simulate stopCompanionAttack clearing flags without interrupt.
        owner.pet.victim = 0;
        owner.victim = 0;
        body.victim = 0;
        body.inCombat = false;
        body.setInt(UpdateFields.UNIT_FIELD_FLAGS,
                body.getInt(UpdateFields.UNIT_FIELD_FLAGS) & ~Unit.UNIT_FLAG_IN_COMBAT);
        body.setGuid(UpdateFields.UNIT_FIELD_TARGET, 0);

        ownerSink.last.clear();
        CompanionBehavior.tick(world, owner, 50);

        assertFalse(owner.companion.isCasting());
        assertSpellInterrupted(ownerSink, body.guid, SpellEngine.FIREBALL);
    }

    @Test
    void updatePendingCastWhenPreyDiesMidCastShouldSendSpellInterruptedToNearby() {
        World world = World.inMemory();
        Sink ownerSink = login(world, "Owner");
        Player owner = ownerSink.session.player();
        Player alt = world.characters.create(ACC.id(), "Alt", 1, Player.CLASS_MAGE, 0, 1, 1, 1, 1, 0,
                world.objectMgr);
        alt.spells.add(SpellEngine.FIREBALL);
        alt.actionButtons[0] = SpellEngine.FIREBALL;
        alt.setInt(UpdateFields.UNIT_FIELD_POWER1, 2000);
        alt.setInt(UpdateFields.UNIT_FIELD_MAXPOWER1, 2000);
        world.characters.save(alt);
        world.companions.summon(world, owner, "Alt");
        Creature body = owner.companion.worldBody();
        body.x = owner.x;
        body.y = owner.y;
        body.z = owner.z;

        Sink observer = login(world, new Account(2, "OBSERVER", new byte[40], 0, 1, "Win", "x86"),
                "Observer");
        Player obs = observer.session.player();
        float ox = obs.x;
        float oy = obs.y;
        obs.relocate(body.x, body.y, body.z, 0f);
        world.map(owner.mapId, owner.instanceId).reindex(obs, ox, oy);

        Creature mob = spawnPrey(world, owner, body, 50_000);
        mob.x = body.x + 8f;
        mob.y = body.y;
        owner.victim = mob.guid;
        CompanionBehavior.tick(world, owner, 50);
        assertTrue(owner.companion.isCasting());

        observer.last.clear();
        mob.setHealth(0);
        CompanionBehavior.tick(world, owner, 50);

        assertFalse(owner.companion.isCasting());
        assertSpellInterrupted(observer, owner.pet.guid, SpellEngine.FIREBALL);
    }

    private static void assertSpellInterrupted(Sink sink, long casterGuid, int spellId) {
        assertTrue(sink.last.containsKey(Opcodes.SMSG_SPELL_FAILURE),
                "casting anim needs SMSG_SPELL_FAILURE (SendInterrupted)");
        assertTrue(sink.last.containsKey(Opcodes.SMSG_SPELL_FAILED_OTHER),
                "casting anim needs SMSG_SPELL_FAILED_OTHER (SendInterrupted)");
        WowBuffer fail = new WowBuffer(sink.last.get(Opcodes.SMSG_SPELL_FAILURE));
        assertEquals(casterGuid, fail.getPackedGuid());
        assertEquals(spellId, fail.getU32());
        assertEquals(SpellEngine.SPELL_FAILED_INTERRUPTED, fail.getU8() & 0xFF);
        WowBuffer other = new WowBuffer(sink.last.get(Opcodes.SMSG_SPELL_FAILED_OTHER));
        assertEquals(casterGuid, other.getPackedGuid());
        assertEquals(spellId, other.getU32());
    }

    @Test
    void summonPartyWhenPlayingSavedCompanionShouldSummonTheOthers() {
        World world = World.inMemory();
        Sink sink = login(world, "Alder");
        Player alder = sink.session.player();
        world.characters.create(ACC.id(), "Left", 1, 1, 0, 1, 1, 1, 1, 0, world.objectMgr);
        world.characters.create(ACC.id(), "Right", 1, 1, 0, 1, 1, 1, 1, 0, world.objectMgr);
        assertEquals(CompanionService.OK_SUMMON, world.companions.summon(world, alder, "Left", 0));
        assertEquals(CompanionService.OK_SUMMON, world.companions.summon(world, alder, "Right", 1));
        assertEquals("Party saved.", world.companions.saveParty(world, alder));
        assertEquals(CompanionService.OK_DISMISS, world.companions.dismiss(world, alder));
        world.map(alder.mapId, alder.instanceId).remove(alder);
        world.characters.setOnline(alder, false);
        Player left = accountCharacter(world, alder.accountId, "Left");

        String summoned = world.companions.summonParty(world, left);

        assertTrue(summoned.contains("Alder"), summoned);
        assertTrue(summoned.contains("Right"), summoned);
        assertFalse(summoned.contains("Left"), summoned);
        assertNotNull(companionNamed(left, "Alder"));
        assertNotNull(companionNamed(left, "Right"));
        assertNull(companionNamed(left, "Left"));
    }

    @Test
    void summonPartyWhenRolesWereSavedShouldRestoreTankHealerAndDps() {
        World world = World.inMemory();
        Sink sink = login(world, "Alder");
        Player alder = sink.session.player();
        world.characters.create(ACC.id(), "Left", 1, 1, 0, 1, 1, 1, 1, 0, world.objectMgr);
        world.characters.create(ACC.id(), "Right", 1, 1, 0, 1, 1, 1, 1, 0, world.objectMgr);
        assertEquals(CompanionService.OK_SUMMON, world.companions.summon(world, alder, "Left", 0));
        assertEquals(CompanionService.OK_SUMMON, world.companions.summon(world, alder, "Right", 1));
        assertEquals(CompanionService.OK_ROLE, world.companions.setRole(alder, 0, CompanionRole.TANK));
        assertEquals(CompanionService.OK_ROLE, world.companions.setRole(alder, 1, CompanionRole.HEALER));
        assertEquals("Party saved.", world.companions.saveParty(world, alder));
        assertEquals(CompanionService.OK_ROLE, world.companions.setRole(alder, 0, CompanionRole.DPS));
        assertEquals(CompanionService.OK_ROLE, world.companions.setRole(alder, 1, CompanionRole.DPS));
        assertEquals(CompanionService.OK_DISMISS, world.companions.dismiss(world, alder));

        String summoned = world.companions.summonParty(world, alder);

        assertTrue(summoned.contains("Left"), summoned);
        assertTrue(summoned.contains("Right"), summoned);
        assertEquals(CompanionRole.TANK, companionNamed(alder, "Left").role());
        assertEquals(CompanionRole.HEALER, companionNamed(alder, "Right").role());
    }

    @Test
    void summonPartyWhenMemberAlreadyOutShouldNotSummonThemTwice() {
        World world = World.inMemory();
        Sink sink = login(world, "Alder");
        Player alder = sink.session.player();
        world.characters.create(ACC.id(), "Left", 1, 1, 0, 1, 1, 1, 1, 0, world.objectMgr);
        world.characters.create(ACC.id(), "Right", 1, 1, 0, 1, 1, 1, 1, 0, world.objectMgr);
        assertEquals(CompanionService.OK_SUMMON, world.companions.summon(world, alder, "Left", 0));
        assertEquals(CompanionService.OK_SUMMON, world.companions.summon(world, alder, "Right", 1));
        world.companions.saveParty(world, alder);
        assertEquals(CompanionService.OK_DISMISS, world.companions.dismiss(world, alder, 0));

        String summoned = world.companions.summonParty(world, alder);

        assertTrue(summoned.contains("Left"), summoned);
        assertFalse(summoned.contains("Right"), summoned);
        assertEquals(1, CompanionService.slotOfSource(alder, companionNamed(alder, "Right").sourceGuid()));
        assertEquals(0, CompanionService.slotOfSource(alder, companionNamed(alder, "Left").sourceGuid()));
    }

    @Test
    void summonPartyWhenMemoryMissesShouldLoadTheSavedParty() throws Exception {
        String url = "jdbc:h2:mem:party_svc_" + UUID.randomUUID().toString().replace("-", "")
                + ";MODE=MySQL;DB_CLOSE_DELAY=-1";
        try (DbPool chars = new DbPool(url, "sa", "", "party-svc")) {
            org.tbc.world.persist.OwnTables.CHARACTERS.update(chars);
            CompanionPartyPersist.write(chars, ACC.id(), List.of(
                    new PartySeat(-1, "Alder"),
                    new PartySeat(0, "Left"),
                    new PartySeat(1, "Right")));
            World fresh = new World(null, null, null, chars);
            Player playing = new Player();
            playing.accountId = ACC.id();
            playing.name = "Alder";

            assertEquals(CompanionService.ERR_PARTY_OUT, fresh.companions.summonParty(fresh, playing));
        }
    }

    @Test
    void summonPartyWhenNothingSavedShouldLeaveTheGroupEmpty() {
        World world = World.inMemory();
        Sink sink = login(world, "Alder");
        Player alder = sink.session.player();

        assertEquals("No saved party.", world.companions.summonParty(world, alder));
        assertNull(alder.companion);
    }

    @Test
    void recenterWhenSwappedLineupShouldPutCompanionsOnBothFlanks() {
        World world = World.inMemory();
        Sink sink = login(world, "Owner");
        Player owner = sink.session.player();
        world.characters.create(ACC.id(), "Left", 1, 1, 0, 1, 1, 1, 1, 0, world.objectMgr);
        world.characters.create(ACC.id(), "Right", 1, 1, 0, 1, 1, 1, 1, 0, world.objectMgr);
        assertEquals(CompanionService.OK_SUMMON, world.companions.summon(world, owner, "Left", 0));
        assertEquals(CompanionService.OK_SUMMON, world.companions.summon(world, owner, "Right", 1));
        owner.lineupIndex = -1;
        owner.lineupSet = true;
        owner.companions[0].snapshot().lineupIndex = 0;
        owner.companions[0].snapshot().lineupSet = true;
        owner.companions[1].snapshot().lineupIndex = 1;
        owner.companions[1].snapshot().lineupSet = true;
        assertNotEquals(CompanionService.flankSteps(0),
                CompanionService.followSteps(owner, owner.companions[0].snapshot(), 0));

        CompanionService.recenter(owner);

        assertEquals(0, owner.lineupIndex);
        assertTrue(owner.lineupSet);
        assertEquals(CompanionService.flankSteps(0),
                CompanionService.followSteps(owner, owner.companions[0].snapshot(), 0));
        assertEquals(CompanionService.flankSteps(1),
                CompanionService.followSteps(owner, owner.companions[1].snapshot(), 1));
    }

    @Test
    void stopAttackingWhenOwnerKeepsVictimShouldNotReassistUntilTargetChanges() {
        World world = World.inMemory();
        Sink sink = login(world, "Owner");
        Player owner = sink.session.player();
        world.characters.create(ACC.id(), "Left", 1, 1, 0, 1, 1, 1, 1, 0, world.objectMgr);
        world.characters.create(ACC.id(), "Right", 1, 1, 0, 1, 1, 1, 1, 0, world.objectMgr);
        assertEquals(CompanionService.OK_SUMMON, world.companions.summon(world, owner, "Left", 0));
        assertEquals(CompanionService.OK_SUMMON, world.companions.summon(world, owner, "Right", 1));
        Creature left = owner.companions[0].worldBody();
        Creature right = owner.companions[1].worldBody();
        Creature mob = spawnPrey(world, owner, left, 50_000);
        owner.victim = mob.guid;
        CompanionBehavior.tick(world, owner, 50);
        assertTrue(left.inCombat);
        assertTrue(right.inCombat);

        CompanionService.stopAttacking(world, owner);
        assertFalse(left.inCombat);
        assertFalse(right.inCombat);
        assertEquals(0L, owner.companions[0].pet().victim);
        assertEquals(0L, owner.companions[1].pet().victim);
        assertEquals(PetHandler.COMMAND_FOLLOW, owner.companions[0].pet().commandState);
        assertEquals(PetHandler.COMMAND_FOLLOW, owner.companions[1].pet().commandState);

        CompanionBehavior.tick(world, owner, 50);
        assertFalse(left.inCombat, "same owner victim must not pull them back in");
        assertEquals(0L, owner.companions[0].pet().victim);
        assertEquals(0L, owner.companions[1].pet().victim);

        Creature next = spawnPrey(world, owner, left, 50_000);
        next.guid = mob.guid + 1;
        world.map(owner.mapId, owner.instanceId).creatures.put(next.guid, next);
        owner.victim = next.guid;
        CompanionBehavior.tick(world, owner, 50);
        assertEquals(next.guid, owner.companions[0].pet().victim);
        assertEquals(next.guid, owner.companions[1].pet().victim);
    }

    @Test
    void petStopAttackWhenCompanionShouldLeaveCombatAndNotifyNearby() {
        World world = World.inMemory();
        Sink ownerSink = login(world, "Owner");
        Player owner = ownerSink.session.player();
        world.characters.create(ACC.id(), "Alt", 1, 1, 0, 1, 1, 1, 1, 0, world.objectMgr);
        world.companions.summon(world, owner, "Alt");
        Creature body = owner.companion.worldBody();
        Sink observer = login(world, new Account(2, "OBSERVER", new byte[40], 0, 1, "Win", "x86"),
                "Observer");
        Player obs = observer.session.player();
        float ox = obs.x;
        float oy = obs.y;
        obs.relocate(body.x, body.y, body.z, 0f);
        world.map(owner.mapId, owner.instanceId).reindex(obs, ox, oy);

        Creature mob = spawnPrey(world, owner, body, 50_000);
        owner.victim = mob.guid;
        CompanionBehavior.tick(world, owner, 50);
        assertTrue(body.inCombat);
        long preyGuid = owner.pet.victim;
        assertEquals(mob.guid, preyGuid);

        observer.last.clear();
        WowBuffer stopPkt = new WowBuffer(8);
        stopPkt.putU64(owner.pet.guid);
        PetHandler.stopAttack(ownerSink.session, world, stopPkt);

        assertEquals(0L, owner.pet.victim);
        assertFalse(body.inCombat);
        assertEquals(0, body.getInt(UpdateFields.UNIT_FIELD_FLAGS) & Unit.UNIT_FLAG_IN_COMBAT);
        assertTrue(observer.last.containsKey(Opcodes.SMSG_ATTACKSTOP),
                "PetHandler.stopAttack must not be owner-only");
        WowBuffer stop = new WowBuffer(observer.last.get(Opcodes.SMSG_ATTACKSTOP));
        assertEquals(owner.pet.guid, stop.getPackedGuid());
        assertEquals(mob.guid, stop.getPackedGuid());
    }

    @Test
    void onCreatureKilledWhenCompanionFightingShouldLeaveCombatForNearbyImmediately() {
        World world = World.inMemory();
        Sink ownerSink = login(world, "Owner");
        Player owner = ownerSink.session.player();
        world.characters.create(ACC.id(), "Alt", 1, 1, 0, 1, 1, 1, 1, 0, world.objectMgr);
        world.companions.summon(world, owner, "Alt");
        Creature body = owner.companion.worldBody();
        Sink observer = login(world, new Account(2, "OBSERVER", new byte[40], 0, 1, "Win", "x86"),
                "Observer");
        Player obs = observer.session.player();
        float ox = obs.x;
        float oy = obs.y;
        obs.relocate(body.x, body.y, body.z, 0f);
        world.map(owner.mapId, owner.instanceId).reindex(obs, ox, oy);

        Creature mob = spawnPrey(world, owner, body, 50_000);
        owner.victim = mob.guid;
        CompanionBehavior.tick(world, owner, 50);
        assertTrue(body.inCombat);
        assertEquals(mob.guid, owner.pet.victim);

        observer.last.clear();
        mob.setHealth(0);
        world.combat.creatureDied(mob, owner, world.nowMs(), null);
        world.onCreatureKilled(owner, mob);

        assertFalse(body.inCombat, "kill path must leave companion without waiting for next PetAI tick");
        assertEquals(0L, owner.pet.victim);
        assertEquals(0, body.getInt(UpdateFields.UNIT_FIELD_FLAGS) & Unit.UNIT_FLAG_IN_COMBAT);
        assertTrue(observer.last.containsKey(Opcodes.SMSG_ATTACKSTOP),
                "nearby must get companion ATTACKSTOP on kill");
    }

    @Test
    void tickWhenCombatFlagStuckWithoutInCombatShouldBroadcastLeaveToNearby() {
        World world = World.inMemory();
        Sink ownerSink = login(world, "Owner");
        Player owner = ownerSink.session.player();
        world.characters.create(ACC.id(), "Alt", 1, 1, 0, 1, 1, 1, 1, 0, world.objectMgr);
        world.companions.summon(world, owner, "Alt");
        Creature body = owner.companion.worldBody();
        Sink observer = login(world, new Account(2, "OBSERVER", new byte[40], 0, 1, "Win", "x86"),
                "Observer");
        Player obs = observer.session.player();
        float ox = obs.x;
        float oy = obs.y;
        obs.relocate(body.x, body.y, body.z, 0f);
        world.map(owner.mapId, owner.instanceId).reindex(obs, ox, oy);

        Creature mob = spawnPrey(world, owner, body, 50_000);
        owner.victim = mob.guid;
        CompanionBehavior.tick(world, owner, 50);
        long preyGuid = mob.guid;

        // Desync: flag still combat on the wire, body.inCombat already false (silent clear path).
        body.inCombat = false;
        body.victim = preyGuid;
        body.setInt(UpdateFields.UNIT_FIELD_FLAGS,
                body.getInt(UpdateFields.UNIT_FIELD_FLAGS) | Unit.UNIT_FLAG_IN_COMBAT);
        owner.victim = 0;
        owner.pet.victim = 0;

        observer.last.clear();
        CompanionBehavior.tick(world, owner, 50);

        assertEquals(0, body.getInt(UpdateFields.UNIT_FIELD_FLAGS) & Unit.UNIT_FLAG_IN_COMBAT);
        assertTrue(observer.last.containsKey(Opcodes.SMSG_ATTACKSTOP)
                        || observer.last.containsKey(Opcodes.SMSG_UPDATE_OBJECT)
                        || observer.last.containsKey(Opcodes.SMSG_COMPRESSED_UPDATE_OBJECT),
                "stuck IN_COMBAT must not clear silently — nearby needs OOC update");
    }

    @Test
    void dropPlayerCombatWhenOwnerLeavesShouldBroadcastCompanionLeaveToNearby() {
        World world = World.inMemory();
        Sink ownerSink = login(world, "Owner");
        Player owner = ownerSink.session.player();
        world.characters.create(ACC.id(), "Alt", 1, 1, 0, 1, 1, 1, 1, 0, world.objectMgr);
        world.companions.summon(world, owner, "Alt");
        Creature body = owner.companion.worldBody();
        Sink observer = login(world, new Account(2, "OBSERVER", new byte[40], 0, 1, "Win", "x86"),
                "Observer");
        Player obs = observer.session.player();
        float ox = obs.x;
        float oy = obs.y;
        obs.relocate(body.x, body.y, body.z, 0f);
        world.map(owner.mapId, owner.instanceId).reindex(obs, ox, oy);

        Creature mob = spawnPrey(world, owner, body, 50_000);
        owner.victim = mob.guid;
        CompanionBehavior.tick(world, owner, 50);
        assertTrue(owner.inCombat);
        assertTrue(body.inCombat);

        // Owner should leave (no hostiles in nearby cells); companion still flagged from the fight.
        owner.victim = 0;
        owner.pet.victim = 0;
        body.inCombat = false;
        body.victim = 0;
        body.setInt(UpdateFields.UNIT_FIELD_FLAGS,
                body.getInt(UpdateFields.UNIT_FIELD_FLAGS) | Unit.UNIT_FLAG_IN_COMBAT);
        mob.victim = 0;
        mob.threatManager.reset();

        observer.last.clear();
        world.tick(50);

        assertFalse(owner.inCombat, "owner HandleExitCombat");
        assertEquals(0, body.getInt(UpdateFields.UNIT_FIELD_FLAGS) & Unit.UNIT_FLAG_IN_COMBAT);
        assertTrue(observer.last.containsKey(Opcodes.SMSG_ATTACKSTOP)
                        || observer.last.containsKey(Opcodes.SMSG_UPDATE_OBJECT)
                        || observer.last.containsKey(Opcodes.SMSG_COMPRESSED_UPDATE_OBJECT),
                "dropCombat must leave companion OOC for nearby, not only the owner");
    }

    @Test
    void behaviorWhenCompanionNearDeathShouldFleeInsteadOfMelee() {
        World world = World.inMemory();
        Sink sink = login(world, "Owner");
        Player owner = sink.session.player();
        world.characters.create(ACC.id(), "Alt", 1, 1, 0, 1, 1, 1, 1, 0, world.objectMgr);
        world.companions.summon(world, owner, "Alt");
        Creature body = owner.companion.worldBody();
        Creature mob = spawnPrey(world, owner, body, 500);
        body.setInt(UpdateFields.UNIT_FIELD_MAXHEALTH, 100);
        body.setHealth(15);
        owner.victim = mob.guid;
        int preyHp = mob.health();
        CompanionBehavior.tick(world, owner, 50);
        assertEquals(preyHp, mob.health(), "near-death companion must not keep swinging");
        assertFalse(body.inCombat);
        assertEquals(0L, owner.pet.victim);
        assertEquals(Unit.UNIT_FLAG_FLEEING, body.getInt(UpdateFields.UNIT_FIELD_FLAGS) & Unit.UNIT_FLAG_FLEEING);
        assertTrue(body.distance2d(mob) > 1f, "companion must move away from the prey");
    }

    @Test
    void companionAssistMeleeWhenOwnerFarFromPreyShouldStillSendAttackerStateToOwner() {
        World world = World.inMemory();
        Sink sink = login(world, "Owner");
        Player owner = sink.session.player();
        world.characters.create(ACC.id(), "Alt", 1, 1, 0, 1, 1, 1, 1, 0, world.objectMgr);
        world.companions.summon(world, owner, "Alt");
        Creature body = owner.companion.worldBody();
        Creature mob = new Creature();
        mob.guid = 0xF130000000000091L;
        mob.setHealth(500);
        mob.mapId = owner.mapId;
        mob.x = body.x;
        mob.y = body.y;
        mob.z = body.z;
        world.map(owner.mapId, owner.instanceId).creatures.put(mob.guid, mob);
        float oldX = owner.x;
        float oldY = owner.y;
        owner.x = body.x + 200f;
        owner.y = body.y;
        world.map(owner.mapId, owner.instanceId).reindex(owner, oldX, oldY);
        sink.last.clear();

        world.companionAssistMelee(owner, body, mob);

        assertTrue(sink.last.containsKey(Opcodes.SMSG_ATTACKERSTATEUPDATE),
                "owner must get combat log even outside prey visibility");
        WowBuffer swingLog = new WowBuffer(sink.last.get(Opcodes.SMSG_ATTACKERSTATEUPDATE));
        swingLog.getU32();
        assertEquals(owner.pet.guid, swingLog.getPackedGuid());
        swingLog.getPackedGuid();
        assertTrue(swingLog.getU32() > 0);
    }

    /** Owner must see mob→companion swings in the combat log even when standing far away. */
    @Test
    void creatureMeleeHitWhenMobHitsCompanionFarFromOwnerShouldSendAttackerStateToOwner() {
        World world = World.inMemory();
        Sink sink = login(world, "Owner");
        Player owner = sink.session.player();
        world.characters.create(ACC.id(), "Alt", 1, 1, 0, 1, 1, 1, 1, 0, world.objectMgr);
        world.companions.summon(world, owner, "Alt");
        Creature body = owner.companion.worldBody();
        Creature mob = spawnPrey(world, owner, body, 500);
        mob.applyCombatStats(20f, 20f, 2000, 1.5f);
        float oldX = owner.x;
        float oldY = owner.y;
        owner.x = body.x + 200f;
        owner.y = body.y;
        world.map(owner.mapId, owner.instanceId).reindex(owner, oldX, oldY);
        sink.last.clear();

        world.creatureMeleeHit(mob, body);

        assertTrue(body.health() < body.getInt(UpdateFields.UNIT_FIELD_MAXHEALTH)
                        || body.health() < 500,
                "companion must take the hit");
        assertTrue(sink.last.containsKey(Opcodes.SMSG_ATTACKERSTATEUPDATE),
                "owner must receive combat log for hits on their companion");
        WowBuffer swingLog = new WowBuffer(sink.last.get(Opcodes.SMSG_ATTACKERSTATEUPDATE));
        swingLog.getU32();
        assertEquals(mob.guid, swingLog.getPackedGuid(), "attacker is the mob");
        assertEquals(owner.pet.guid, swingLog.getPackedGuid(), "victim is the companion");
        assertTrue(swingLog.getU32() > 0, "totalDamage must be positive");
    }

    @Test
    void petCommandsWhenCompanionActiveShouldStayFollowAttackAndGoPassive() {
        World world = World.inMemory();
        Sink sink = login(world, "Owner");
        Player owner = sink.session.player();
        world.characters.create(ACC.id(), "Alt", 1, 1, 0, 1, 1, 1, 1, 0, world.objectMgr);
        world.companions.summon(world, owner, "Alt");
        Creature body = owner.companion.worldBody();

        petAction(sink, world, owner.pet.guid, PetHandlerBar.COMMAND_STAY, PetHandler.ACT_COMMAND, 0);
        assertEquals(PetHandlerBar.COMMAND_STAY, owner.pet.commandState);
        float stayX = body.x;
        float stayY = body.y;
        owner.x += 20f;
        CompanionBehavior.tick(world, owner, 200);
        assertEquals(stayX, body.x, 0.01f);
        assertEquals(stayY, body.y, 0.01f);

        petAction(sink, world, owner.pet.guid, PetHandlerBar.COMMAND_FOLLOW, PetHandler.ACT_COMMAND, 0);
        assertEquals(PetHandlerBar.COMMAND_FOLLOW, owner.pet.commandState);
        CompanionBehavior.tick(world, owner, 200);
        assertTrue(Math.hypot(body.x - stayX, body.y - stayY) > 1f);

        Creature mob = new Creature();
        mob.guid = 0xF1300000000000CCL;
        mob.setHealth(500);
        mob.mapId = owner.mapId;
        mob.x = owner.x + 10f;
        mob.y = owner.y;
        world.map(owner.mapId, owner.instanceId).creatures.put(mob.guid, mob);
        petAction(sink, world, owner.pet.guid, PetHandlerBar.COMMAND_ATTACK, PetHandler.ACT_COMMAND, mob.guid);
        assertEquals(mob.guid, owner.pet.victim);

        petAction(sink, world, owner.pet.guid, PetHandlerBar.REACT_PASSIVE, PetHandler.ACT_REACTION, 0);
        assertEquals(PetHandlerBar.REACT_PASSIVE, owner.pet.reactState);
        assertEquals(0L, owner.pet.victim);
        assertEquals(0L, body.victim);
        byte[] bar = sink.last.get(Opcodes.SMSG_PET_SPELLS);
        assertEquals(PetHandlerBar.REACT_PASSIVE, bar[12] & 0xFF);
        assertEquals(PetHandlerBar.COMMAND_FOLLOW, bar[13] & 0xFF);
    }

    @Test
    void behaviorWhenVictimFarShouldChaseTowardPrey() {
        World world = World.inMemory();
        Sink sink = login(world, "Owner");
        Player owner = sink.session.player();
        owner.x = 0f;
        owner.y = 0f;
        owner.o = 0f;
        world.characters.create(ACC.id(), "Alt", 1, 1, 0, 1, 1, 1, 1, 0, world.objectMgr);
        world.companions.summon(world, owner, "Alt");
        Creature body = owner.companion.worldBody();
        float startX = body.x;
        float startY = body.y;
        Creature mob = new Creature();
        mob.guid = 0xF1300000000000AAL;
        mob.setHealth(500);
        mob.mapId = owner.mapId;
        mob.x = 40f;
        mob.y = 0f;
        mob.z = 0f;
        world.map(owner.mapId, owner.instanceId).creatures.put(mob.guid, mob);
        owner.victim = mob.guid;
        sink.last.clear();
        for (int i = 0; i < 20; i++) {
            CompanionBehavior.tick(world, owner, 200);
        }
        double before = Math.hypot(startX - mob.x, startY - mob.y);
        double after = Math.hypot(body.x - mob.x, body.y - mob.y);
        assertTrue(after < before - 1f, "companion must chase closer to prey, before=" + before + " after=" + after);
        assertTrue(sink.last.containsKey(Opcodes.SMSG_MONSTER_MOVE));
    }

    @Test
    void worldTickWhenCompanionChasesShouldAdvanceItOnlyOnce() {
        World world = World.inMemory();
        Sink sink = login(world, "Owner");
        Player owner = sink.session.player();
        owner.x = 0f;
        owner.y = 0f;
        world.characters.create(ACC.id(), "Alt", 1, 1, 0, 1, 1, 1, 1, 0, world.objectMgr);
        world.companions.summon(world, owner, "Alt");
        Creature body = owner.companion.worldBody();
        Creature mob = new Creature();
        mob.guid = 0xF1300000000000DDL;
        mob.setHealth(500);
        mob.mapId = owner.mapId;
        mob.x = 40f;
        mob.y = 0f;
        world.map(owner.mapId, owner.instanceId).creatures.put(mob.guid, mob);
        owner.victim = mob.guid;
        float startX = body.x;
        float startY = body.y;
        CompanionBehavior.tick(world, owner, 200);
        double afterCompanionTick = Math.hypot(body.x - startX, body.y - startY);
        assertTrue(afterCompanionTick > 1f && afterCompanionTick < 2f,
                "one 200 ms run step expected, moved=" + afterCompanionTick);

        world.tick(200);

        double afterWorldCreatureLoop = Math.hypot(body.x - startX, body.y - startY);
        assertEquals(afterCompanionTick, afterWorldCreatureLoop, 0.01,
                "generic creature loop must not advance a player-controlled companion again");
    }

    @Test
    void behaviorWhenManaAndInRangeShouldAutoCastBarSpell() {
        World world = World.inMemory();
        Sink sink = login(world, "Owner");
        Player owner = sink.session.player();
        Player alt = world.characters.create(ACC.id(), "Alt", 1, 8, 0, 1, 1, 1, 1, 0, world.objectMgr);
        alt.spells.add(SpellEngine.FIREBALL);
        alt.actionButtons[0] = SpellEngine.FIREBALL;
        alt.setInt(UpdateFields.UNIT_FIELD_POWER1, 200);
        alt.setInt(UpdateFields.UNIT_FIELD_MAXPOWER1, 200);
        world.characters.save(alt);
        world.companions.summon(world, owner, "Alt");
        Creature body = owner.companion.worldBody();
        body.x = owner.x;
        body.y = owner.y;
        body.z = owner.z;
        Creature mob = new Creature();
        mob.guid = 0xF1300000000000BBL;
        mob.setHealth(500);
        mob.mapId = owner.mapId;
        mob.x = owner.x + 5f;
        mob.y = owner.y;
        mob.z = owner.z;
        world.map(owner.mapId, owner.instanceId).creatures.put(mob.guid, mob);
        owner.victim = mob.guid;
        sink.last.clear();
        int manaBefore = owner.companion.snapshot().getInt(UpdateFields.UNIT_FIELD_POWER1);
        int hpBefore = mob.health();
        CompanionBehavior.tick(world, owner, 50);
        assertTrue(sink.last.containsKey(Opcodes.SMSG_SPELL_START), "cast bar must start");
        assertFalse(sink.last.containsKey(Opcodes.SMSG_SPELL_GO),
                "cast time must elapse before SPELL_GO");
        assertEquals(hpBefore, mob.health(), "no damage until cast finishes");
        assertTrue(owner.companion.isCasting(), "companion pending cast active");

        sink.last.clear();
        CompanionBehavior.tick(world, owner, world.spells.catalog.info(SpellEngine.FIREBALL).castTimeMs());
        assertTrue(sink.last.containsKey(Opcodes.SMSG_SPELL_GO), "cast finishes with SPELL_GO");
        assertTrue(sink.last.containsKey(Opcodes.SMSG_SPELLNONMELEEDAMAGELOG),
                "spell damage must appear in the combat log");
        WowBuffer log = new WowBuffer(sink.last.get(Opcodes.SMSG_SPELLNONMELEEDAMAGELOG));
        assertEquals(mob.guid, log.getPackedGuid());
        assertEquals(owner.pet.guid, log.getPackedGuid());
        assertEquals(SpellEngine.FIREBALL, log.getU32());
        assertTrue(log.getU32() > 0, "spell damage > 0");
        assertTrue(mob.health() < hpBefore, "prey HP reduced");
        assertTrue(owner.companion.snapshot().getInt(UpdateFields.UNIT_FIELD_POWER1) < manaBefore);
        assertFalse(owner.companion.isCasting());
    }

    @Test
    void companionWhiteSwingWhenWarriorHasNoNextSwingShouldSendAttackerStateUpdate() {
        World world = World.inMemory();
        Sink sink = login(world, "Owner");
        Player owner = sink.session.player();
        world.characters.create(ACC.id(), "WarWhite", 1, Player.CLASS_WARRIOR, 0, 1, 1, 1, 1, 0,
                world.objectMgr);
        assertEquals(CompanionService.OK_SUMMON, world.companions.summon(world, owner, "WarWhite"));
        Creature body = owner.companion.worldBody();
        body.x = owner.x;
        body.y = owner.y;
        body.z = owner.z;
        Creature mob = spawnPrey(world, owner, body, 50_000);
        owner.victim = mob.guid;
        sink.last.clear();

        CompanionBehavior.tick(world, owner, 50);

        assertTrue(sink.last.containsKey(Opcodes.SMSG_ATTACKERSTATEUPDATE),
                "owner combat log must get white companion melee");
        WowBuffer swingLog = new WowBuffer(sink.last.get(Opcodes.SMSG_ATTACKERSTATEUPDATE));
        swingLog.getU32();
        assertEquals(body.guid, swingLog.getPackedGuid(), "attacker is companion body");
        swingLog.getPackedGuid();
        assertTrue(swingLog.getU32() > 0, "totalDamage > 0");
    }

    @Test
    void tryAutoCastWhenWarriorHasRageShouldCastHeroicStrikeAndSpendPower2() {
        World world = World.inMemory();
        Sink sink = login(world, "Owner");
        Player owner = sink.session.player();
        Player alt = world.characters.create(ACC.id(), "WarAlt", 1, Player.CLASS_WARRIOR, 0, 1, 1, 1, 1, 0,
                world.objectMgr);
        alt.spells.add(SpellEngine.HEROIC_STRIKE);
        alt.actionButtons[0] = SpellEngine.HEROIC_STRIKE;
        world.characters.save(alt);
        assertEquals(CompanionService.OK_SUMMON, world.companions.summon(world, owner, "WarAlt"));
        Creature body = owner.companion.worldBody();
        body.x = owner.x;
        body.y = owner.y;
        body.z = owner.z;
        Player snap = owner.companion.snapshot();
        snap.rageGains.setRage(500);
        body.setInt(UpdateFields.UNIT_FIELD_MAXPOWER2, Player.POWER_RAGE_MAX);
        body.setInt(UpdateFields.UNIT_FIELD_POWER2, 500);
        Creature mob = spawnPrey(world, owner, body, 50_000);
        owner.victim = mob.guid;
        sink.last.clear();
        int rageBefore = snap.getInt(UpdateFields.UNIT_FIELD_POWER2);

        CompanionBehavior.tick(world, owner, 50);

        assertTrue(sink.last.containsKey(Opcodes.SMSG_SPELLNONMELEEDAMAGELOG),
                "next-swing Heroic Strike must emit yellow CLEU on the assist swing");
        WowBuffer dmgLog = new WowBuffer(sink.last.get(Opcodes.SMSG_SPELLNONMELEEDAMAGELOG));
        assertEquals(mob.guid, dmgLog.getPackedGuid());
        assertEquals(body.guid, dmgLog.getPackedGuid(), "CLEU attacker is companion pet GUID");
        assertEquals(SpellEngine.HEROIC_STRIKE, dmgLog.getU32());
        assertTrue(dmgLog.getU32() > 0, "yellow damage > 0");
        int rageAfter = snap.getInt(UpdateFields.UNIT_FIELD_POWER2);
        assertTrue(rageAfter <= rageBefore - 150 + 200,
                "Heroic Strike costs 150 tenths of rage (swing may also award rage)");
        assertTrue(rageAfter < rageBefore, "rage must decrease after next-swing HS");
        assertEquals(rageAfter, body.getInt(UpdateFields.UNIT_FIELD_POWER2));
        assertFalse(sink.last.containsKey(Opcodes.SMSG_ATTACKERSTATEUPDATE),
                "next-swing yellow path must not also send white ATTACKERSTATEUPDATE");
    }

    @Test
    void pulsePeriodicWhenCompanionDotAndOwnerFarShouldSendPeriodicAuraLog() {
        World world = World.inMemory();
        Sink sink = login(world, "Owner");
        Player owner = sink.session.player();
        world.characters.create(ACC.id(), "DotAlt", 1, Player.CLASS_WARRIOR, 0, 1, 1, 1, 1, 0,
                world.objectMgr);
        assertEquals(CompanionService.OK_SUMMON, world.companions.summon(world, owner, "DotAlt"));
        Creature body = owner.companion.worldBody();
        body.x = owner.x;
        body.y = owner.y;
        body.z = owner.z;
        Creature mob = spawnPrey(world, owner, body, 50_000);
        mob.x = body.x + 5f;
        owner.victim = mob.guid;
        CompanionBehavior.tick(world, owner, 50);
        SpellInfo ua = world.spells.catalog.info(30108).withDuration(SpellEngine.UA_AMPLITUDE_MS * 4);
        world.spells.apply(body, mob, ua, world.nowMs());
        assertFalse(mob.auras.isEmpty(), "UA must be on prey");
        owner.relocate(owner.x + 500f, owner.y + 500f, owner.z, owner.o);
        sink.last.clear();
        world.advanceMs(SpellEngine.UA_AMPLITUDE_MS);
        world.tick(50);

        assertTrue(sink.last.containsKey(Opcodes.SMSG_PERIODICAURALOG),
                "far owner must receive companion DoT CLEU");
    }

    @Test
    void tryAutoCastWhenWarriorHasNoRageShouldNotCastHeroicStrike() {
        World world = World.inMemory();
        Sink sink = login(world, "Owner");
        Player owner = sink.session.player();
        Player alt = world.characters.create(ACC.id(), "WarAlt2", 1, Player.CLASS_WARRIOR, 0, 1, 1, 1, 1, 0,
                world.objectMgr);
        alt.spells.add(SpellEngine.HEROIC_STRIKE);
        alt.actionButtons[0] = SpellEngine.HEROIC_STRIKE;
        world.characters.save(alt);
        assertEquals(CompanionService.OK_SUMMON, world.companions.summon(world, owner, "WarAlt2"));
        Creature body = owner.companion.worldBody();
        body.x = owner.x;
        body.y = owner.y;
        body.z = owner.z;
        Player snap = owner.companion.snapshot();
        snap.rageGains.setRage(0);
        body.setInt(UpdateFields.UNIT_FIELD_POWER2, 0);
        Creature mob = spawnPrey(world, owner, body, 50_000);
        owner.victim = mob.guid;
        sink.last.clear();

        CompanionBehavior.tick(world, owner, 50);

        assertFalse(sink.last.containsKey(Opcodes.SMSG_SPELL_START),
                "Heroic Strike must not cast with 0 rage");
        assertFalse(sink.last.containsKey(Opcodes.SMSG_SPELL_GO),
                "Heroic Strike must not finish with 0 rage");
    }

    @Test
    void behaviorWhenCasterCompanionInRangeShouldNotMelee() {
        World world = World.inMemory();
        Sink sink = login(world, "Owner");
        Player owner = sink.session.player();
        Player alt = world.characters.create(ACC.id(), "Alt", 1, Player.CLASS_MAGE, 0, 1, 1, 1, 1, 0,
                world.objectMgr);
        alt.spells.add(SpellEngine.FIREBALL);
        alt.actionButtons[0] = SpellEngine.FIREBALL;
        alt.setInt(UpdateFields.UNIT_FIELD_POWER1, 2000);
        alt.setInt(UpdateFields.UNIT_FIELD_MAXPOWER1, 2000);
        world.characters.save(alt);
        world.companions.summon(world, owner, "Alt");
        Creature body = owner.companion.worldBody();
        body.x = owner.x;
        body.y = owner.y;
        body.z = owner.z;
        Creature mob = spawnPrey(world, owner, body, 5000);
        mob.x = body.x + 8f;
        mob.y = body.y;
        owner.victim = mob.guid;
        sink.last.clear();
        int hpBefore = mob.health();
        CompanionBehavior.tick(world, owner, 50);
        assertTrue(sink.last.containsKey(Opcodes.SMSG_SPELL_START));
        assertFalse(sink.last.containsKey(Opcodes.SMSG_ATTACKERSTATEUPDATE),
                "ranged caster must not white-swing while casting from range");
        assertEquals(hpBefore, mob.health());
    }

    @Test
    void behaviorWhenMeleeCompanionShouldCloseAndSwing() {
        World world = World.inMemory();
        Sink sink = login(world, "Owner");
        Player owner = sink.session.player();
        world.characters.create(ACC.id(), "Alt", 1, 1, 0, 1, 1, 1, 1, 0, world.objectMgr);
        world.companions.summon(world, owner, "Alt");
        Creature body = owner.companion.worldBody();
        Creature mob = new Creature();
        mob.guid = 0xF1300000000000A2L;
        mob.applyTemplate(6, "Prey", 1, 7, 500, 1);
        mob.applyCombatStats(5f, 5f, 2000, 1.5f);
        mob.mapId = owner.mapId;
        mob.x = body.x + 25f;
        mob.y = body.y;
        mob.z = body.z;
        world.map(owner.mapId, owner.instanceId).creatures.put(mob.guid, mob);
        owner.victim = mob.guid;
        float startDist = (float) body.distance2d(mob);
        for (int i = 0; i < 80; i++) {
            CompanionBehavior.tick(world, owner, 200);
            if (sink.last.containsKey(Opcodes.SMSG_ATTACKERSTATEUPDATE)) {
                break;
            }
        }
        assertTrue(body.distance2d(mob) < startDist - 5f, "melee companion must close distance");
        assertTrue(MeleeReach.canReachWithMeleeAttack(body, mob)
                        || sink.last.containsKey(Opcodes.SMSG_ATTACKERSTATEUPDATE),
                "melee companion reaches melee or has swung");
    }

    @Test
    void behaviorWhenCasterCompanionOutOfManaShouldCloseIntoMeleeReachAndSwing() {
        World world = World.inMemory();
        Sink sink = login(world, "Owner");
        Player owner = sink.session.player();
        Player alt = world.characters.create(ACC.id(), "Alt", 1, Player.CLASS_MAGE, 0, 1, 1, 1, 1, 0,
                world.objectMgr);
        alt.spells.add(SpellEngine.FIREBALL);
        alt.actionButtons[0] = SpellEngine.FIREBALL;
        alt.setInt(UpdateFields.UNIT_FIELD_POWER1, 0);
        alt.setInt(UpdateFields.UNIT_FIELD_MAXPOWER1, 2000);
        world.characters.save(alt);
        world.companions.summon(world, owner, "Alt");
        Creature body = owner.companion.worldBody();
        owner.companion.snapshot().setInt(UpdateFields.UNIT_FIELD_POWER1, 0);
        body.setInt(UpdateFields.UNIT_FIELD_POWER1, 0);
        Creature mob = new Creature();
        mob.guid = 0xF1300000000000A3L;
        mob.applyTemplate(6, "Prey", 1, 7, 500, 1);
        mob.applyCombatStats(5f, 5f, 2000, 1.5f);
        mob.mapId = owner.mapId;
        mob.x = body.x + 25f;
        mob.y = body.y;
        mob.z = body.z;
        world.map(owner.mapId, owner.instanceId).creatures.put(mob.guid, mob);
        owner.victim = mob.guid;

        for (int i = 0; i < 80; i++) {
            CompanionBehavior.tick(world, owner, 200);
            if (sink.last.containsKey(Opcodes.SMSG_ATTACKERSTATEUPDATE)) {
                break;
            }
        }

        float reach = MeleeReach.meleeRange(body, mob);
        double distance = body.distance2d(mob);
        assertTrue(distance < reach * 0.9f,
                "OOM caster must park inside the swing envelope, not on the melee boundary, distance="
                        + distance + " range=" + reach);
        assertTrue(MeleeReach.canReachWithMeleeAttack(body, mob),
                "OOM caster must be able to hit, distance=" + distance + " range=" + reach);
        assertTrue(sink.last.containsKey(Opcodes.SMSG_ATTACKERSTATEUPDATE),
                "OOM caster must white-swing once in reach");
        assertFalse(sink.last.containsKey(Opcodes.SMSG_SPELL_START),
                "OOM must not start Fireball");
    }

    @Test
    void tryAutoCastWhenManaTapOnPreyShouldDrainManaNotHealth() {
        World world = World.inMemory();
        Sink sink = login(world, "Owner");
        Player owner = sink.session.player();
        Player alt = world.characters.create(ACC.id(), "Alt", 1, Player.CLASS_MAGE, 0, 1, 1, 1, 1, 0,
                world.objectMgr);
        alt.spells.add(28734);
        alt.actionButtons[0] = 28734;
        alt.setInt(UpdateFields.UNIT_FIELD_POWER1, 200);
        alt.setInt(UpdateFields.UNIT_FIELD_MAXPOWER1, 200);
        world.characters.save(alt);
        world.companions.summon(world, owner, "Alt");
        Creature body = owner.companion.worldBody();
        body.x = owner.x;
        body.y = owner.y;
        body.z = owner.z;
        int bodyHp = body.health();
        Creature mob = new Creature();
        mob.guid = 0xF1300000000000F1L;
        mob.setHealth(40);
        mob.setInt(UpdateFields.UNIT_FIELD_MAXPOWER1, 100);
        mob.setInt(UpdateFields.UNIT_FIELD_POWER1, 100);
        mob.mapId = owner.mapId;
        mob.x = owner.x + 5f;
        mob.y = owner.y;
        mob.z = owner.z;
        world.map(owner.mapId, owner.instanceId).creatures.put(mob.guid, mob);
        owner.pet.victim = mob.guid;
        owner.companion.requestSpell(28734, mob.guid);
        sink.last.clear();

        CompanionBehavior.tick(world, owner, 50);

        assertEquals(40, mob.health(), "Mana Tap must not strip HP");
        assertTrue(mob.getInt(UpdateFields.UNIT_FIELD_POWER1) < 100, "Mana Tap drains mana");
        assertFalse(sink.last.containsKey(Opcodes.SMSG_SPELLNONMELEEDAMAGELOG),
                "power drain is not a damage combat-log line");
        assertEquals(bodyHp, body.health());
        assertTrue(body.alive());
    }

    @Test
    void tryAutoCastWhenVictimIsCompanionBodyShouldNotDamageSelf() {
        World world = World.inMemory();
        Sink sink = login(world, "Owner");
        Player owner = sink.session.player();
        Player alt = world.characters.create(ACC.id(), "Alt", 1, Player.CLASS_MAGE, 0, 1, 1, 1, 1, 0,
                world.objectMgr);
        alt.spells.add(28734);
        alt.actionButtons[0] = 28734;
        world.characters.save(alt);
        world.companions.summon(world, owner, "Alt");
        Creature body = owner.companion.worldBody();
        int hpBefore = body.health();
        owner.pet.victim = body.guid;
        owner.companion.requestSpell(28734, body.guid);
        sink.last.clear();

        CompanionBehavior.tick(world, owner, 50);

        assertEquals(hpBefore, body.health(), "companion must not damage herself");
        assertTrue(body.alive());
        assertEquals(0L, owner.pet.victim, "self victim must be cleared");
    }

    @Test
    void tryAutoCastWhenOnlyManaTapEnabledShouldNotAutoCastAsDamage() {
        World world = World.inMemory();
        Sink sink = login(world, "Owner");
        Player owner = sink.session.player();
        Player alt = world.characters.create(ACC.id(), "Alt", 1, Player.CLASS_MAGE, 0, 1, 1, 1, 1, 0,
                world.objectMgr);
        alt.spells.add(28734);
        alt.actionButtons[0] = 28734;
        world.characters.save(alt);
        world.companions.summon(world, owner, "Alt");
        Creature body = owner.companion.worldBody();
        body.x = owner.x;
        body.y = owner.y;
        body.z = owner.z;
        Creature mob = new Creature();
        mob.guid = 0xF1300000000000F2L;
        mob.setHealth(40);
        mob.setInt(UpdateFields.UNIT_FIELD_MAXPOWER1, 100);
        mob.setInt(UpdateFields.UNIT_FIELD_POWER1, 100);
        mob.mapId = owner.mapId;
        mob.x = owner.x + 5f;
        mob.y = owner.y;
        mob.z = owner.z;
        world.map(owner.mapId, owner.instanceId).creatures.put(mob.guid, mob);
        owner.victim = mob.guid;
        sink.last.clear();

        CompanionBehavior.tick(world, owner, 50);

        assertTrue(mob.health() > 0 && mob.health() >= 30,
                "Mana Tap must not auto-cast as a 50 HP strip; melee-only is fine, hp=" + mob.health());
        assertFalse(sink.last.containsKey(Opcodes.SMSG_SPELLNONMELEEDAMAGELOG),
                "Mana Tap must not be auto-picked as a damage spell");
    }

    @Test
    void behaviorWhenRangedAutoSpellReadyShouldHoldCastingRange() {
        World world = World.inMemory();
        Sink sink = login(world, "Owner");
        Player owner = sink.session.player();
        Player alt = world.characters.create(ACC.id(), "Alt", 1, Player.CLASS_MAGE, 0, 1, 1, 1, 1, 0,
                world.objectMgr);
        alt.spells.add(SpellEngine.FIREBALL);
        alt.actionButtons[0] = SpellEngine.FIREBALL;
        alt.setInt(UpdateFields.UNIT_FIELD_POWER1, 2000);
        alt.setInt(UpdateFields.UNIT_FIELD_MAXPOWER1, 2000);
        world.characters.save(alt);
        world.companions.summon(world, owner, "Alt");
        Creature body = owner.companion.worldBody();
        Creature mob = new Creature();
        mob.guid = 0xF1300000000000EEL;
        mob.setHealth(5000);
        mob.mapId = owner.mapId;
        mob.x = owner.x + 40f;
        mob.y = owner.y;
        world.map(owner.mapId, owner.instanceId).creatures.put(mob.guid, mob);
        owner.victim = mob.guid;

        for (int i = 0; i < 40; i++) {
            CompanionBehavior.tick(world, owner, 200);
        }

        float spellRange = world.spells.catalog.info(SpellEngine.FIREBALL).maxRange();
        double distance = body.distance2d(mob);
        assertTrue(distance <= spellRange + 0.5f, "must enter cast range, distance=" + distance);
        assertTrue(distance >= spellRange * 0.7f, "ranged caster must not chase to melee, distance=" + distance);
        assertTrue(sink.last.containsKey(Opcodes.SMSG_SPELL_START));
    }

    @Test
    void petSpellButtonWhenTargetOutOfRangeShouldPathIntoRangeThenCast() {
        World world = World.inMemory();
        Sink sink = login(world, "Owner");
        Player owner = sink.session.player();
        Player alt = world.characters.create(ACC.id(), "Alt", 1, Player.CLASS_MAGE, 0, 1, 1, 1, 1, 0,
                world.objectMgr);
        alt.spells.add(SpellEngine.FIREBALL);
        alt.actionButtons[0] = SpellEngine.FIREBALL;
        alt.setInt(UpdateFields.UNIT_FIELD_POWER1, 1000);
        world.characters.save(alt);
        world.companions.summon(world, owner, "Alt");
        Creature mob = new Creature();
        mob.guid = 0xF1300000000000FFL;
        mob.setHealth(5000);
        mob.mapId = owner.mapId;
        mob.x = owner.x + 40f;
        mob.y = owner.y;
        world.map(owner.mapId, owner.instanceId).creatures.put(mob.guid, mob);
        sink.last.clear();

        petAction(sink, world, owner.pet.guid, SpellEngine.FIREBALL, PetHandler.ACT_ENABLED, mob.guid);
        assertEquals(mob.guid, owner.pet.victim);
        assertFalse(sink.last.containsKey(Opcodes.SMSG_SPELL_START));

        for (int i = 0; i < 40 && !sink.last.containsKey(Opcodes.SMSG_SPELL_START); i++) {
            CompanionBehavior.tick(world, owner, 200);
        }

        assertTrue(sink.last.containsKey(Opcodes.SMSG_SPELL_START));
        assertTrue(owner.companion.worldBody().distance2d(mob)
                <= world.spells.catalog.info(SpellEngine.FIREBALL).maxRange() + 0.5f);
    }

    @Test
    void rewardWhenCompanionActiveShouldSplitXp() {
        World world = World.inMemory();
        Sink sink = login(world, "Owner");
        Player owner = sink.session.player();
        owner.level = 1;
        owner.experience.xp = 0;
        Player alt = world.characters.create(ACC.id(), "Alt", 1, 1, 0, 1, 1, 1, 1, 0, world.objectMgr);
        alt.level = 1;
        alt.experience.xp = 0;
        world.characters.save(alt);
        world.companions.summon(world, owner, "Alt");
        Creature mob = new Creature();
        mob.guid = 0xF130000000000088L;
        mob.level = 1;
        mob.entry = 6;
        mob.setHealth(0);
        mob.mapId = owner.mapId;
        int beforeOwner = owner.experience.xp;
        int beforeAlt = owner.companion.snapshot().experience.xp;
        world.onCreatureKilled(owner, mob);
        assertTrue(owner.experience.xp > beforeOwner);
        assertTrue(owner.companion.snapshot().experience.xp > beforeAlt);
    }

    /**
     * TP-COMP-014 — companion heals injured party mate when self and owner do not need a cast.
     */
    @Test
    void allyHealWhenPartyMemberMostInjuredShouldHealThemWithoutMobVictim() {
        World world = World.inMemory();
        Sink ownerSink = login(world, "Owner");
        Player owner = ownerSink.session.player();
        Player alt = world.characters.create(ACC.id(), "Healer", 1, Player.CLASS_PALADIN, 0, 1, 1, 1, 1, 0,
                world.objectMgr);
        alt.spells.add(SpellEngine.HOLY_LIGHT);
        alt.actionButtons[0] = SpellEngine.HOLY_LIGHT;
        alt.setInt(UpdateFields.UNIT_FIELD_POWER1, 2000);
        alt.setInt(UpdateFields.UNIT_FIELD_MAXPOWER1, 2000);
        world.characters.save(alt);
        world.companions.summon(world, owner, "Healer");
        world.companions.setRole(owner, 0, CompanionRole.HEALER);
        Creature body = owner.companion.worldBody();
        body.x = owner.x;
        body.y = owner.y;
        body.z = owner.z;
        body.setInt(UpdateFields.UNIT_FIELD_MAXHEALTH, 200);
        body.setHealth(200);

        Sink mateSink = login(world, new Account(2, "MATE", new byte[40], 0, 1, "Win", "x86"), "Mate");
        Player mate = mateSink.session.player();
        float ox = mate.x;
        float oy = mate.y;
        mate.relocate(owner.x + 2f, owner.y, owner.z, 0f);
        world.map(owner.mapId, owner.instanceId).reindex(mate, ox, oy);
        org.tbc.world.entity.Group group = new org.tbc.world.entity.Group();
        group.members.add(owner);
        group.members.add(mate);
        owner.group = group;
        mate.group = group;

        owner.setInt(UpdateFields.UNIT_FIELD_MAXHEALTH, 200);
        owner.setHealth(200);
        mate.setInt(UpdateFields.UNIT_FIELD_MAXHEALTH, 200);
        mate.setHealth(40);
        int mateBefore = mate.health();
        int ownerBefore = owner.health();

        ownerSink.last.clear();
        CompanionBehavior.tick(world, owner, 50);
        assertTrue(owner.companion.isCasting() || ownerSink.last.containsKey(Opcodes.SMSG_SPELL_GO),
                "heal cast must start or finish");
        if (owner.companion.isCasting()) {
            CompanionBehavior.tick(world, owner, world.spells.catalog.info(SpellEngine.HOLY_LIGHT).castTimeMs());
        }

        assertTrue(mate.health() > mateBefore, "injured party member must be healed when owner is full");
        assertEquals(ownerBefore, owner.health(), "full owner must not be healed");
        assertTrue(ownerSink.last.containsKey(Opcodes.SMSG_SPELL_GO));
        assertTrue(ownerSink.last.containsKey(Opcodes.SMSG_SPELLHEALLOG));
    }

    @Test
    void allyHealWhenOwnerOnlyFivePercentMissingOocShouldNotCast() {
        World world = World.inMemory();
        Sink sink = login(world, "Owner");
        Player owner = sink.session.player();
        Player alt = world.characters.create(ACC.id(), "Healer", 1, Player.CLASS_PALADIN, 0, 1, 1, 1, 1, 0,
                world.objectMgr);
        alt.spells.add(SpellEngine.HOLY_LIGHT);
        alt.actionButtons[0] = SpellEngine.HOLY_LIGHT;
        alt.setInt(UpdateFields.UNIT_FIELD_POWER1, 2000);
        alt.setInt(UpdateFields.UNIT_FIELD_MAXPOWER1, 2000);
        world.characters.save(alt);
        world.companions.summon(world, owner, "Healer");
        world.companions.setRole(owner, 0, CompanionRole.HEALER);
        Creature body = owner.companion.worldBody();
        body.x = owner.x;
        body.y = owner.y;
        body.z = owner.z;
        body.setInt(UpdateFields.UNIT_FIELD_MAXHEALTH, 200);
        body.setHealth(200);
        owner.setInt(UpdateFields.UNIT_FIELD_MAXHEALTH, 200);
        owner.setHealth(190);
        sink.last.clear();
        CompanionBehavior.tick(world, owner, 50);
        assertFalse(owner.companion.isCasting());
        assertFalse(sink.last.containsKey(Opcodes.SMSG_SPELL_START));
        assertFalse(sink.last.containsKey(Opcodes.SMSG_SPELL_GO));
    }

    @Test
    void allyHealWhenSelfAndOwnerInjuredShouldHealCompanionFirst() {
        World world = World.inMemory();
        Sink sink = login(world, "Owner");
        Player owner = sink.session.player();
        Player alt = world.characters.create(ACC.id(), "Healer", 1, Player.CLASS_PALADIN, 0, 1, 1, 1, 1, 0,
                world.objectMgr);
        alt.spells.add(SpellEngine.HOLY_LIGHT);
        alt.actionButtons[0] = SpellEngine.HOLY_LIGHT;
        alt.setInt(UpdateFields.UNIT_FIELD_POWER1, 2000);
        alt.setInt(UpdateFields.UNIT_FIELD_MAXPOWER1, 2000);
        world.characters.save(alt);
        world.companions.summon(world, owner, "Healer");
        world.companions.setRole(owner, 0, CompanionRole.HEALER);
        Creature body = owner.companion.worldBody();
        body.x = owner.x;
        body.y = owner.y;
        body.z = owner.z;
        body.setInt(UpdateFields.UNIT_FIELD_MAXHEALTH, 200);
        body.setHealth(80);
        owner.setInt(UpdateFields.UNIT_FIELD_MAXHEALTH, 200);
        owner.setHealth(40);
        int bodyBefore = body.health();
        int ownerBefore = owner.health();
        sink.last.clear();
        CompanionBehavior.tick(world, owner, 50);
        if (owner.companion.isCasting()) {
            CompanionBehavior.tick(world, owner, world.spells.catalog.info(SpellEngine.HOLY_LIGHT).castTimeMs());
        }
        assertTrue(body.health() > bodyBefore, "self precedes owner");
        assertEquals(ownerBefore, owner.health(), "owner waits while companion heals self");
        assertTrue(sink.last.containsKey(Opcodes.SMSG_SPELLHEALLOG));
        WowBuffer log = new WowBuffer(sink.last.get(Opcodes.SMSG_SPELLHEALLOG));
        assertEquals(body.guid, log.getPackedGuid(), "heal log victim is companion body");
    }

    @Test
    void allyHealWhenOwnerInjuredSoloShouldHealOwner() {
        World world = World.inMemory();
        Sink sink = login(world, "Owner");
        Player owner = sink.session.player();
        Player alt = world.characters.create(ACC.id(), "Healer", 1, Player.CLASS_PALADIN, 0, 1, 1, 1, 1, 0,
                world.objectMgr);
        alt.spells.add(SpellEngine.HOLY_LIGHT);
        alt.actionButtons[0] = SpellEngine.HOLY_LIGHT;
        alt.setInt(UpdateFields.UNIT_FIELD_POWER1, 2000);
        alt.setInt(UpdateFields.UNIT_FIELD_MAXPOWER1, 2000);
        world.characters.save(alt);
        world.companions.summon(world, owner, "Healer");
        world.companions.setRole(owner, 0, CompanionRole.HEALER);
        Creature body = owner.companion.worldBody();
        body.x = owner.x;
        body.y = owner.y;
        body.z = owner.z;

        owner.setInt(UpdateFields.UNIT_FIELD_MAXHEALTH, 200);
        owner.setHealth(50);
        int before = owner.health();
        sink.last.clear();
        CompanionBehavior.tick(world, owner, 50);
        if (owner.companion.isCasting()) {
            CompanionBehavior.tick(world, owner, world.spells.catalog.info(SpellEngine.HOLY_LIGHT).castTimeMs());
        }
        assertTrue(owner.health() > before, "solo companion must heal injured owner");
        assertTrue(sink.last.containsKey(Opcodes.SMSG_SPELLHEALLOG));
    }

    @Test
    void allyHealWhenAlliesFullHealthShouldNotCast() {
        World world = World.inMemory();
        Sink sink = login(world, "Owner");
        Player owner = sink.session.player();
        Player alt = world.characters.create(ACC.id(), "Healer", 1, Player.CLASS_PALADIN, 0, 1, 1, 1, 1, 0,
                world.objectMgr);
        alt.spells.add(SpellEngine.HOLY_LIGHT);
        alt.actionButtons[0] = SpellEngine.HOLY_LIGHT;
        alt.setInt(UpdateFields.UNIT_FIELD_POWER1, 2000);
        alt.setInt(UpdateFields.UNIT_FIELD_MAXPOWER1, 2000);
        world.characters.save(alt);
        world.companions.summon(world, owner, "Healer");
        world.companions.setRole(owner, 0, CompanionRole.HEALER);
        owner.setInt(UpdateFields.UNIT_FIELD_MAXHEALTH, 200);
        owner.setHealth(200);
        sink.last.clear();
        CompanionBehavior.tick(world, owner, 50);
        assertFalse(owner.companion.isCasting());
        assertFalse(sink.last.containsKey(Opcodes.SMSG_SPELL_START));
        assertFalse(sink.last.containsKey(Opcodes.SMSG_SPELL_GO));
    }

    @Test
    void setRoleViaCommandWhenHealerAndCombatChipDamageShouldNotHealSpam() {
        World world = World.inMemory();
        Sink sink = login(world, "Owner");
        Player owner = sink.session.player();
        Player alt = world.characters.create(ACC.id(), "Healer", 1, Player.CLASS_PALADIN, 0, 1, 1, 1, 1, 0,
                world.objectMgr);
        alt.spells.add(SpellEngine.HOLY_LIGHT);
        alt.actionButtons[0] = SpellEngine.HOLY_LIGHT;
        alt.setInt(UpdateFields.UNIT_FIELD_POWER1, 2000);
        alt.setInt(UpdateFields.UNIT_FIELD_MAXPOWER1, 2000);
        world.characters.save(alt);
        world.companions.summon(world, owner, "Healer");
        assertEquals(CompanionService.OK_ROLE,
                world.companions.handleCommand(world, owner,
                        new String[]{"companion", "role", "0", "healer"}));
        assertEquals(CompanionRole.HEALER, owner.companion.role());

        Creature body = owner.companion.worldBody();
        body.x = owner.x;
        body.y = owner.y;
        body.z = owner.z;
        body.setInt(UpdateFields.UNIT_FIELD_MAXHEALTH, 1000);
        body.setHealth(1000);
        owner.setInt(UpdateFields.UNIT_FIELD_MAXHEALTH, 1000);
        owner.setHealth(940); // 6% chip
        owner.inCombat = true;
        body.inCombat = true;
        sink.last.clear();
        CompanionBehavior.tick(world, owner, 50);
        assertFalse(owner.companion.isCasting(), "healer must not spam heal on 6% combat chip");
        assertFalse(sink.last.containsKey(Opcodes.SMSG_SPELL_START));
        assertFalse(sink.last.containsKey(Opcodes.SMSG_SPELL_GO));
    }

    @Test
    void setRoleViaCommandWhenHealerAndOwnerHalfMissingShouldHeal() {
        World world = World.inMemory();
        Sink sink = login(world, "Owner");
        Player owner = sink.session.player();
        Player alt = world.characters.create(ACC.id(), "Healer", 1, Player.CLASS_PALADIN, 0, 1, 1, 1, 1, 0,
                world.objectMgr);
        alt.spells.add(SpellEngine.HOLY_LIGHT);
        alt.actionButtons[0] = SpellEngine.HOLY_LIGHT;
        alt.setInt(UpdateFields.UNIT_FIELD_POWER1, 2000);
        alt.setInt(UpdateFields.UNIT_FIELD_MAXPOWER1, 2000);
        world.characters.save(alt);
        world.companions.summon(world, owner, "Healer");
        assertEquals(CompanionService.OK_ROLE,
                world.companions.handleCommand(world, owner,
                        new String[]{"companion", "role", "0", "healer"}));

        Creature body = owner.companion.worldBody();
        body.x = owner.x;
        body.y = owner.y;
        body.z = owner.z;
        body.setInt(UpdateFields.UNIT_FIELD_MAXHEALTH, 1000);
        body.setHealth(1000);
        owner.setInt(UpdateFields.UNIT_FIELD_MAXHEALTH, 1000);
        owner.setHealth(500);
        owner.inCombat = true;
        body.inCombat = true;
        int before = owner.health();
        sink.last.clear();
        CompanionBehavior.tick(world, owner, 50);
        if (owner.companion.isCasting()) {
            CompanionBehavior.tick(world, owner, world.spells.catalog.info(SpellEngine.HOLY_LIGHT).castTimeMs());
        }
        assertTrue(owner.health() > before, "healer role must heal ~50% missing owner");
        assertTrue(sink.last.containsKey(Opcodes.SMSG_SPELLHEALLOG));
    }

    @Test
    void setRoleViaCommandWhenDpsShouldNotHealInjuredOwner() {
        World world = World.inMemory();
        Sink sink = login(world, "Owner");
        Player owner = sink.session.player();
        Player alt = world.characters.create(ACC.id(), "Healer", 1, Player.CLASS_PALADIN, 0, 1, 1, 1, 1, 0,
                world.objectMgr);
        alt.spells.add(SpellEngine.HOLY_LIGHT);
        alt.actionButtons[0] = SpellEngine.HOLY_LIGHT;
        alt.setInt(UpdateFields.UNIT_FIELD_POWER1, 2000);
        alt.setInt(UpdateFields.UNIT_FIELD_MAXPOWER1, 2000);
        world.characters.save(alt);
        world.companions.summon(world, owner, "Healer");
        assertEquals(CompanionService.OK_ROLE,
                world.companions.handleCommand(world, owner,
                        new String[]{"companion", "role", "0", "dps"}));
        assertEquals(CompanionRole.DPS, owner.companion.role());

        Creature body = owner.companion.worldBody();
        body.x = owner.x;
        body.y = owner.y;
        body.z = owner.z;
        body.setInt(UpdateFields.UNIT_FIELD_MAXHEALTH, 1000);
        body.setHealth(1000);
        owner.setInt(UpdateFields.UNIT_FIELD_MAXHEALTH, 1000);
        owner.setHealth(500);
        sink.last.clear();
        CompanionBehavior.tick(world, owner, 50);
        assertFalse(owner.companion.isCasting(), "DPS role must not top off owner");
        assertFalse(sink.last.containsKey(Opcodes.SMSG_SPELLHEALLOG));
    }

    @Test
    void gmCompanionSummonCommandShouldWork() {
        World world = World.inMemory();
        Sink sink = login(world, "Owner");
        Player owner = sink.session.player();
        owner.gmLevel = 0;
        world.characters.create(ACC.id(), "Alt", 1, 1, 0, 1, 1, 1, 1, 0, world.objectMgr);
        String r = world.gm.handle(world, owner, ".companion summon Alt");
        assertEquals(CompanionService.OK_SUMMON, r);
        assertNotNull(owner.companion);
    }

    @Test
    void gmCompanionWhenPlayerSecurityAndSqlOverlayShouldStillAllow() {
        World world = World.inMemory();
        Sink sink = login(world, "Owner");
        Player owner = sink.session.player();
        owner.gmLevel = 0;
        world.gm.overlay("companion", 3);
        world.gm.overlay("companion summon", 3);
        world.characters.create(ACC.id(), "Alt", 1, 1, 0, 1, 1, 1, 1, 0, world.objectMgr);
        assertEquals(CompanionService.ERR_USAGE, world.gm.handle(world, owner, ".companion"));
        assertEquals(CompanionService.OK_SUMMON, world.gm.handle(world, owner, ".companion summon Alt"));
        assertNotNull(owner.companion);
        world.companions.dismiss(world, owner);
        assertEquals(CompanionService.OK_SUMMON, world.gm.handle(world, owner, ".companion Alt"));
        assertNotNull(owner.companion);
    }

    @Test
    void hunterWhenNoAmmoShouldCloseToMeleeInsteadOfHoldingSpellRange() {
        World world = World.inMemory();
        Sink sink = login(world, "Owner");
        Player owner = sink.session.player();
        world.characters.create(ACC.id(), "Hunt", 4, Player.CLASS_HUNTER, 0, 1, 1, 1, 1, 0, world.objectMgr);
        assertEquals(CompanionService.OK_SUMMON, world.companions.summon(world, owner, "Hunt"));
        Creature body = owner.companion.worldBody();
        Player snap = owner.companion.snapshot();
        armRangedShot(owner, snap);
        Creature mob = spawnPrey(world, owner, body, 50_000);
        body.relocate(mob.x + 40f, mob.y, mob.z, 0f);
        owner.victim = mob.guid;

        CompanionBehavior.tick(world, owner, 50);

        assertEquals(MotionMaster.CHASE, body.motion.type());
        assertTrue(body.motion.chaseDistance() < 8f,
                "dry hunter must close to melee, chase " + body.motion.chaseDistance());
    }

    @Test
    void hunterWhenAmmoEquippedShouldKeepRangedHold() {
        World world = World.inMemory();
        Sink sink = login(world, "Owner");
        Player owner = sink.session.player();
        world.characters.create(ACC.id(), "Hunt", 4, Player.CLASS_HUNTER, 0, 1, 1, 1, 1, 0, world.objectMgr);
        assertEquals(CompanionService.OK_SUMMON, world.companions.summon(world, owner, "Hunt"));
        Creature body = owner.companion.worldBody();
        Player snap = owner.companion.snapshot();
        armRangedShot(owner, snap);
        equipBowAndArrows(snap);
        Creature mob = spawnPrey(world, owner, body, 50_000);
        body.relocate(mob.x + 40f, mob.y, mob.z, 0f);
        owner.victim = mob.guid;

        CompanionBehavior.tick(world, owner, 50);

        assertEquals(MotionMaster.CHASE, body.motion.type());
        assertTrue(body.motion.chaseDistance() > 10f,
                "hunter with ammo must stay at range, chase " + body.motion.chaseDistance());
    }

    @Test
    void hunterCompanionWhenPreyAtTwentyYardsShouldAutoShot() {
        World world = World.inMemory();
        Sink sink = login(world, "Owner");
        Player owner = sink.session.player();
        world.characters.create(ACC.id(), "Hunt", 4, Player.CLASS_HUNTER, 0, 1, 1, 1, 1, 0, world.objectMgr);
        assertEquals(CompanionService.OK_SUMMON, world.companions.summon(world, owner, "Hunt"));
        Creature body = owner.companion.worldBody();
        Player snap = owner.companion.snapshot();
        armRangedShot(owner, snap);
        equipBowAndArrows(snap);
        snap.lastRangedMs = 0L;
        Creature mob = spawnPrey(world, owner, body, 200);
        world.map(owner.mapId, owner.instanceId).add(mob);
        mob.relocate(body.x + 20f, body.y, body.z, 0f);
        owner.victim = mob.guid;
        int before = mob.health();
        int arrows = snap.itemAt(0, 20).count;

        CompanionBehavior.tick(world, owner, 50);

        assertTrue(mob.health() < before, "armed hunter companion must Auto Shot from 20 yards");
        assertEquals(arrows - 1, snap.itemAt(0, 20).count);
        assertTrue(body.distance2d(mob) > MeleeReach.ATTACK_DISTANCE,
                "shot must land before the hunter closes to melee");
    }

    @Test
    void hunterCompanionWhenPreyClosesToMeleeShouldSwing() {
        World world = World.inMemory();
        Sink sink = login(world, "Owner");
        Player owner = sink.session.player();
        world.characters.create(ACC.id(), "Hunt", 4, Player.CLASS_HUNTER, 0, 1, 1, 1, 1, 0, world.objectMgr);
        assertEquals(CompanionService.OK_SUMMON, world.companions.summon(world, owner, "Hunt"));
        Creature body = owner.companion.worldBody();
        Player snap = owner.companion.snapshot();
        armRangedShot(owner, snap);
        equipBowAndArrows(snap);
        snap.lastRangedMs = 0L;
        Creature mob = spawnPrey(world, owner, body, 200);
        world.map(owner.mapId, owner.instanceId).add(mob);
        mob.relocate(body.x + 20f, body.y, body.z, 0f);
        owner.victim = mob.guid;
        CompanionBehavior.tick(world, owner, 50);
        int afterShot = mob.health();
        int arrows = snap.itemAt(0, 20).count;

        mob.relocate(body.x + 2f, body.y, body.z, 0f);
        CompanionBehavior.tick(world, owner, 50);

        assertTrue(mob.health() < afterShot, "hunter companion must swing when the prey enters melee");
        assertEquals(arrows, snap.itemAt(0, 20).count, "melee must not spend an arrow");
    }

    @Test
    void hunterWhenArrowsInBagShouldEquipThemAndKeepRangedHold() {
        World world = World.inMemory();
        Sink sink = login(world, "Owner");
        Player owner = sink.session.player();
        world.characters.create(ACC.id(), "Hunt", 4, Player.CLASS_HUNTER, 0, 1, 1, 1, 1, 0, world.objectMgr);
        assertEquals(CompanionService.OK_SUMMON, world.companions.summon(world, owner, "Hunt"));
        Creature body = owner.companion.worldBody();
        Player snap = owner.companion.snapshot();
        armRangedShot(owner, snap);
        equipBowAndArrows(snap);
        snap.setInt(UpdateFields.PLAYER_AMMO_ID, 0);
        Creature mob = spawnPrey(world, owner, body, 50_000);
        body.relocate(mob.x + 40f, mob.y, mob.z, 0f);
        owner.victim = mob.guid;

        CompanionBehavior.tick(world, owner, 50);

        assertEquals(2512, snap.getInt(UpdateFields.PLAYER_AMMO_ID));
        assertEquals(MotionMaster.CHASE, body.motion.type());
        assertTrue(body.motion.chaseDistance() > 10f,
                "hunter with bagged arrows must stay at range, chase " + body.motion.chaseDistance());
    }

    @Test
    void hunterCompanionWhenBagAmmoEquippedShouldRememberAmmoAfterDismissAndSummon() {
        World world = World.inMemory();
        Sink sink = login(world, "Owner");
        Player owner = sink.session.player();
        world.characters.create(ACC.id(), "Hunt", 4, Player.CLASS_HUNTER, 0, 1, 1, 1, 1, 0, world.objectMgr);
        assertEquals(CompanionService.OK_SUMMON, world.companions.summon(world, owner, "Hunt"));
        Player snap = owner.companion.snapshot();
        equipBowAndArrows(snap);
        snap.setInt(UpdateFields.PLAYER_AMMO_ID, 0);

        CompanionBehavior.tick(world, owner, 50);
        assertEquals(2512, snap.getInt(UpdateFields.PLAYER_AMMO_ID));

        assertEquals(CompanionService.OK_DISMISS, world.companions.dismiss(world, owner));
        assertEquals(CompanionService.OK_SUMMON, world.companions.summon(world, owner, "Hunt"));
        assertEquals(2512, owner.companion.snapshot().getInt(UpdateFields.PLAYER_AMMO_ID));
    }

    @Test
    void tickWhenDefensiveAndPartyMemberAttackedShouldAttackTheAttacker() {
        World world = World.inMemory();
        Player owner = summonedCompanion(world);
        Player mate = partyMate(owner, 0x111L);
        owner.pet.reactState = PetHandler.REACT_DEFENSIVE;
        Creature mob = attackerOf(world, owner, mate.guid, 0xF1300000000000B1L);

        CompanionBehavior.tick(world, owner, 50);

        assertEquals(mob.guid, owner.pet.victim);
    }

    @Test
    void tickWhenPassiveAndPartyMemberAttackedShouldNotAssist() {
        World world = World.inMemory();
        Player owner = summonedCompanion(world);
        Player mate = partyMate(owner, 0x112L);
        owner.pet.reactState = PetHandler.REACT_PASSIVE;
        attackerOf(world, owner, mate.guid, 0xF1300000000000B2L);

        CompanionBehavior.tick(world, owner, 50);

        assertEquals(0L, owner.pet.victim);
    }

    @Test
    void tickWhenAggressiveAndPartyMemberAttackedShouldAttackTheAttacker() {
        World world = World.inMemory();
        Player owner = summonedCompanion(world);
        Player mate = partyMate(owner, 0x113L);
        owner.pet.reactState = PetHandler.REACT_AGGRESSIVE;
        Creature mob = attackerOf(world, owner, mate.guid, 0xF1300000000000B3L);

        CompanionBehavior.tick(world, owner, 50);

        assertEquals(mob.guid, owner.pet.victim);
    }

    @Test
    void tickWhenDefensiveAndOwnerIsAttackedShouldAttackTheAttacker() {
        World world = World.inMemory();
        Player owner = summonedCompanion(world);
        owner.pet.reactState = PetHandler.REACT_DEFENSIVE;
        Creature mob = attackerOf(world, owner, owner.guid, 0xF1300000000000B4L);

        CompanionBehavior.tick(world, owner, 50);

        assertEquals(mob.guid, owner.pet.victim);
    }

    @Test
    void tickWhenCreatureAttacksCompanionShouldFightBack() {
        World world = World.inMemory();
        Player owner = summonedCompanion(world);
        Creature body = owner.companion.worldBody();
        owner.pet.reactState = PetHandler.REACT_DEFENSIVE;
        Creature mob = attackerOf(world, owner, body.guid, 0xF1300000000000C1L);

        CompanionBehavior.tick(world, owner, 50);

        assertEquals(mob.guid, owner.pet.victim);
        assertEquals(mob.guid, body.getGuid(UpdateFields.UNIT_FIELD_TARGET));
    }

    @Test
    void tickWhenPlayerTargetAndSelfAttackedShouldPreferPlayerTarget() {
        World world = World.inMemory();
        Player owner = summonedCompanion(world);
        Creature body = owner.companion.worldBody();
        Creature hittingCompanion = attackerOf(world, owner, body.guid, 0xF1300000000000C2L);
        CompanionBehavior.tick(world, owner, 50);
        assertEquals(hittingCompanion.guid, owner.pet.victim);

        Creature playerPrey = preyBeside(world, owner, body, 0xF1300000000000C3L, 50_000);
        owner.victim = playerPrey.guid;
        CompanionBehavior.tick(world, owner, 50);

        assertEquals(playerPrey.guid, owner.pet.victim);
        assertEquals(playerPrey.guid, body.getGuid(UpdateFields.UNIT_FIELD_TARGET));
    }

    @Test
    void tickWhenStayShouldNotChasePlayerTargetButStillDefend() {
        World world = World.inMemory();
        Player owner = summonedCompanion(world);
        Creature body = owner.companion.worldBody();
        Creature prey = preyBeside(world, owner, body, 0xF1300000000000C4L, 50_000);
        owner.pet.commandState = PetHandler.COMMAND_STAY;
        owner.victim = prey.guid;
        CompanionBehavior.tick(world, owner, 50);
        assertEquals(0L, owner.pet.victim);

        owner.victim = 0;
        Creature attacker = attackerOf(world, owner, body.guid, 0xF1300000000000C5L);
        CompanionBehavior.tick(world, owner, 50);
        assertEquals(attacker.guid, owner.pet.victim);
    }

    @Test
    void tickWhenPassiveShouldNotAssistOrDefend() {
        World world = World.inMemory();
        Player owner = summonedCompanion(world);
        Creature body = owner.companion.worldBody();
        Creature prey = preyBeside(world, owner, body, 0xF1300000000000C6L, 50_000);
        owner.pet.reactState = PetHandler.REACT_PASSIVE;
        owner.victim = prey.guid;
        attackerOf(world, owner, body.guid, 0xF1300000000000C7L);

        CompanionBehavior.tick(world, owner, 50);

        assertEquals(0L, owner.pet.victim);
        assertEquals(0L, body.victim);
    }

    private static Player summonedCompanion(World world) {
        Sink sink = login(world, "Owner");
        Player owner = sink.session.player();
        world.characters.create(ACC.id(), "Alt", 1, 1, 0, 1, 1, 1, 1, 0, world.objectMgr);
        assertEquals(CompanionService.OK_SUMMON, world.companions.summon(world, owner, "Alt"));
        owner.victim = 0;
        return owner;
    }

    private static Player partyMate(Player owner, long guid) {
        Player mate = new Player();
        mate.guid = guid;
        org.tbc.world.entity.Group group = new org.tbc.world.entity.Group();
        group.members.add(owner);
        group.members.add(mate);
        owner.group = group;
        mate.group = group;
        return mate;
    }

    private static Creature attackerOf(World world, Player owner, long victimGuid, long mobGuid) {
        Creature mob = new Creature();
        mob.guid = mobGuid;
        mob.applyTemplate(6, "Attacker", 1, 7, 5_000, 1);
        mob.mapId = owner.mapId;
        mob.relocate(owner.x, owner.y, owner.z, 0f);
        mob.victim = victimGuid;
        world.map(owner.mapId, owner.instanceId).add(mob);
        return mob;
    }

    private static void armRangedShot(Player owner, Player snap) {
        int spellId = 3044;
        owner.pet.spells.add(spellId);
        owner.pet.actionBar[PetHandlerBar.SPELL_SLOT_START] = spellId | (PetHandler.ACT_ENABLED << 24);
        snap.setInt(UpdateFields.UNIT_FIELD_POWER1, 500);
        snap.setInt(UpdateFields.UNIT_FIELD_MAXPOWER1, 500);
    }

    private static void equipBowAndArrows(Player snap) {
        Item bow = new Item(9_001, 2504);
        bow.bag = 0;
        bow.slot = Player.EQUIPMENT_SLOT_RANGED;
        bow.itemClass = Player.ITEM_CLASS_WEAPON;
        bow.subClass = 2;
        bow.dmgMin = 5f;
        bow.dmgMax = 9f;
        snap.items.put(Player.EQUIPMENT_SLOT_RANGED, bow);
        Item arrows = new Item(9_002, 2512);
        arrows.bag = 0;
        arrows.slot = 20;
        arrows.count = 100;
        arrows.itemClass = 6;
        arrows.subClass = 2;
        snap.items.put(20, arrows);
        snap.setInt(UpdateFields.PLAYER_AMMO_ID, arrows.entry);
    }

    @Test
    void hunterPetPathWhenNoCompanionShouldStillWork() {
        World world = World.inMemory();
        Sink sink = login(world, "Hunter");
        Player p = sink.session.player();
        p.clazz = PetHandler.CLASS_HUNTER;
        WowBuffer act = new WowBuffer(20);
        act.putU64(0);
        act.putU32(PetHandler.COMMAND_ATTACK | (PetHandler.ACT_COMMAND << 24));
        act.putU64(2);
        PetHandler.action(sink.session, world, act);
        assertNotNull(p.pet);
        assertNull(p.companion);
        assertTrue(sink.last.containsKey(Opcodes.SMSG_PET_SPELLS));
    }

    private static Creature preyBeside(World world, Player owner, Creature body, long guid, int health) {
        Creature mob = new Creature();
        mob.guid = guid;
        mob.applyTemplate(6, "Prey", 1, 7, health, 1);
        mob.applyCombatStats(5f, 5f, 2000, 1.5f);
        mob.mapId = owner.mapId;
        mob.x = body.x;
        mob.y = body.y;
        mob.z = body.z;
        world.map(owner.mapId, owner.instanceId).creatures.put(guid, mob);
        return mob;
    }

    private static Player accountCharacter(World world, int accountId, String name) {
        for (Player listed : world.characters.enumAccount(accountId, world.objectMgr)) {
            if (listed != null && name.equalsIgnoreCase(listed.name)) {
                return listed;
            }
        }
        return null;
    }

    private static Companion companionNamed(Player owner, String name) {
        if (owner == null || owner.companions == null) {
            return null;
        }
        for (Companion c : owner.companions) {
            if (c != null && c.snapshot() != null && name.equalsIgnoreCase(c.snapshot().name)) {
                return c;
            }
        }
        return null;
    }

    private static Creature spawnPrey(World world, Player owner, Creature body, int health) {
        Creature mob = new Creature();
        mob.guid = 0xF1300000000000A1L;
        mob.applyTemplate(6, "Prey", 1, 7, health, 1);
        mob.applyCombatStats(5f, 5f, 2000, 1.5f);
        mob.mapId = owner.mapId;
        mob.x = body.x;
        mob.y = body.y;
        mob.z = body.z;
        world.map(owner.mapId, owner.instanceId).creatures.put(mob.guid, mob);
        return mob;
    }

    private static float monsterMoveDestZ(byte[] spline) {
        WowBuffer pkt = new WowBuffer(spline);
        pkt.getPackedGuid();
        pkt.getFloat();
        pkt.getFloat();
        pkt.getFloat();
        pkt.getU32();
        pkt.getU8();
        pkt.getU32();
        pkt.getU32();
        pkt.getU32();
        pkt.getFloat();
        pkt.getFloat();
        return pkt.getFloat();
    }

    private static int count(Sink sink, int opcode) {
        int n = 0;
        for (int op : sink.ops) {
            if (op == opcode) {
                n++;
            }
        }
        return n;
    }

    private static int splineId(byte[] spline) {
        WowBuffer pkt = new WowBuffer(spline);
        pkt.getPackedGuid();
        pkt.getFloat();
        pkt.getFloat();
        pkt.getFloat();
        return pkt.getU32();
    }

    private static Sink login(World world, String name) {
        return login(world, ACC, name);
    }

    private static Sink login(World world, Account account, String name) {
        Sink sink = new Sink();
        WorldSession s = new WorldSession(sink, account.id());
        s.injectAccount(account);
        Player created = world.characters.create(account.id(), name, 1, 1, 0, 1, 1, 1, 1, 0, world.objectMgr);
        WowBuffer g = new WowBuffer(8);
        g.putU64(created.guid);
        s.handle(world, Opcodes.CMSG_PLAYER_LOGIN, g.array());
        sink.ops.clear();
        sink.last.clear();
        sink.session = s;
        return sink;
    }

    private static void petNameQuery(Sink sink, World world, int petNumber, long petGuid) {
        WowBuffer query = new WowBuffer(12);
        query.putU32(petNumber);
        query.putU64(petGuid);
        sink.session.handle(world, Opcodes.CMSG_PET_NAME_QUERY, query.array());
    }

    private static String cString(byte[] bytes, int offset) {
        int end = offset;
        while (end < bytes.length && bytes[end] != 0) {
            end++;
        }
        return new String(bytes, offset, end - offset, java.nio.charset.StandardCharsets.UTF_8);
    }

    private static long u64le(byte[] b, int o) {
        return (b[o] & 0xFFL) | ((b[o + 1] & 0xFFL) << 8) | ((b[o + 2] & 0xFFL) << 16)
                | ((b[o + 3] & 0xFFL) << 24) | ((b[o + 4] & 0xFFL) << 32) | ((b[o + 5] & 0xFFL) << 40)
                | ((b[o + 6] & 0xFFL) << 48) | ((b[o + 7] & 0xFFL) << 56);
    }

    private static void petAction(Sink sink, World world, long petGuid, int action, int type, long target) {
        WowBuffer packet = new WowBuffer(20);
        packet.putU64(petGuid);
        packet.putU32(action | (type << 24));
        packet.putU64(target);
        PetHandler.action(sink.session, world, packet);
    }

    private static int u32le(byte[] b, int o) {
        return (b[o] & 0xFF) | ((b[o + 1] & 0xFF) << 8) | ((b[o + 2] & 0xFF) << 16) | ((b[o + 3] & 0xFF) << 24);
    }

    private static final class Sink implements PacketSink {
        final List<Integer> ops = new ArrayList<>();
        final Map<Integer, byte[]> last = new HashMap<>();
        WorldSession session;

        @Override
        public void send(int opcode, byte[] payload) {
            ops.add(opcode);
            last.put(opcode, payload);
        }

        @Override
        public void close() {
        }
    }

    /** Mesh that counts queries and returns a straight chord. */
    private static final class CountingNav implements NavQuery {
        int finds;

        @Override
        public boolean available(int mapId) {
            return true;
        }

        @Override
        public List<Waypoint> findPath(int mapId, float sx, float sy, float sz,
                float dx, float dy, float dz, boolean straightLine) {
            finds++;
            return List.of(new Waypoint(dx, dy, dz));
        }

        @Override
        public List<Waypoint> randomPoint(int mapId, float hx, float hy, float hz, float radius,
                double angle01, double dist01) {
            return List.of();
        }
    }
}
