package org.tbc;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.tbc.bdd.WowClientDouble;
import org.tbc.common.WowBuffer;
import org.tbc.world.companion.CompanionBehavior;
import org.tbc.world.companion.CompanionService;
import org.tbc.world.ai.DbScriptStore;
import org.tbc.world.ai.DbScriptStore.Step;
import org.tbc.world.ai.EventAi;
import org.tbc.world.content.AreaTrigger;
import org.tbc.world.content.Content;
import org.tbc.world.content.CreatureTemplate;
import org.tbc.world.content.GameObjectTemplate;
import org.tbc.world.content.ItemTemplate;
import org.tbc.world.content.Spawn;
import org.tbc.world.dbscript.BroadcastText;
import org.tbc.world.entity.Creature;
import org.tbc.world.entity.GameObject;
import org.tbc.world.entity.Guid;
import org.tbc.world.entity.Item;
import org.tbc.world.entity.Player;
import org.tbc.world.map.GameMap;
import org.tbc.world.map.GraveyardManager;
import org.tbc.world.net.wow8606.Opcodes;
import org.tbc.world.net.wow8606.UpdateBuilder;
import org.tbc.world.net.wow8606.UpdateFields;
import org.tbc.world.spell.GameObjectUse;
import org.tbc.world.spell.SpellCastTargets;
import org.tbc.world.spell.SpellEngine;
import org.tbc.world.world.Account;
import org.tbc.world.world.KillRewardService;
import org.tbc.world.world.EngageService;
import org.tbc.world.world.World;

import java.util.ArrayList;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** TP-SL10-010..027 — the Deadmines as the 8606 client is told about it. spec/05-domain/scripts/deadmines.md */
class DeadminesInstanceTest {
    private static final Account ACC =
            new Account(1, "PLAYER", new byte[40], 0, 1, "Win", "x86");
    private static final int ENTER = 78;
    private static final int EXIT = 119;
    private static final float X = -14.57f;
    private static final float Y = -385.47f;
    private static final float Z = 62.45f;
    private static final int GUIDS = 3_600_000;
    private static final int HOSTILE = 14;

    private World world;
    private WowClientDouble client;
    private Player p;

    @BeforeEach
    void login() {
        world = World.inMemory();
        var mgr = world.objectMgr;
        mgr.areaTriggers.put(ENTER, new AreaTrigger(ENTER, 36, X, Y, Z, 0f));
        mgr.areaTriggers.put(EXIT, new AreaTrigger(EXIT, 0, -11208.7f, 1675.9f, 24.57f, 0f));
        npc(1, 644, 1, "", 60);
        npc(2, 643, 1, "", 60);
        npc(3, 1763, 1, "", 60);
        npc(4, 646, 1, "boss_mr_smite", 5);
        npc(200, 634, 0, "", 8);
        npc(201, 1729, 0, "", 8);
        npc(9, 9_001, 2, "", 8);
        door(1, 13965, GameObjectUse.TYPE_DOOR, 0, 0);
        door(2, 16397, GameObjectUse.TYPE_DOOR, 0, GameObjectUse.GO_FLAG_LOCKED);
        door(3, 16398, GameObjectUse.TYPE_GOOBER, 0, 0);
        door(9, 101831, GameObjectUse.TYPE_BUTTON, 3 << 16, 0);
        door(20, 144111, GameObjectUse.TYPE_CHEST, 0, 0);
        door(21, 180024, GameObjectUse.TYPE_CHEST, 0, 0);
        client = new WowClientDouble();
        client.connect(ACC);
        Player created = world.characters.create(ACC.id(), "Miner", 1, 1, 0, 1, 1, 1, 1, 0, mgr);
        client.login(world, created.guid);
        p = client.session().player();
        p.setInt(UpdateFields.UNIT_FIELD_MAXHEALTH, 100_000);
        p.setHealth(100_000);
    }

    /** TP-SL10-010 */
    @Test
    void enterWhenLeavingAndReturningAloneShouldComeBackToTheSameDungeon() {
        enter();
        int first = p.instanceId;
        Creature boss = one(644);
        kill(boss);
        leave();
        assertFalse(world.map(36, first).players.containsKey(p.guid));
        enter();
        assertEquals(first, p.instanceId);
        assertFalse(one(644).alive());
        assertEquals(1, p.enteredInstances.size());
    }

    /** TP-SL10-011 */
    @Test
    void resetWhenAloneShouldRefuseInsideAndGiveANewDungeonOutside() {
        enter();
        int first = p.instanceId;
        client.clear();
        client.resetInstances(world);
        byte[] failed = client.payload(Opcodes.SMSG_INSTANCE_RESET_FAILED);
        assertEquals(0, WowClientDouble.u32le(failed, 0));
        assertEquals(36, WowClientDouble.u32le(failed, 4));
        leave();
        client.clear();
        client.resetInstances(world);
        assertEquals(36, WowClientDouble.u32le(client.payload(Opcodes.SMSG_INSTANCE_RESET), 0));
        client.clear();
        client.resetInstances(world);
        assertFalse(client.saw(Opcodes.SMSG_INSTANCE_RESET));
        enter();
        assertNotEquals(first, p.instanceId);
        assertTrue(one(644).alive());
    }

    /** TP-SL10-012 */
    @Test
    void dungeonWhenEmptyForHalfAnHourShouldBeNewOnTheNextVisit() {
        enter();
        int first = p.instanceId;
        leave();
        world.tick(50);
        world.advanceMs(29 * 60_000);
        world.tick(50);
        enter();
        assertEquals(first, p.instanceId);
        leave();
        world.tick(50);
        world.advanceMs(31 * 60_000);
        world.tick(50);
        enter();
        assertNotEquals(first, p.instanceId);
    }

    /** TP-SL10-013 */
    @Test
    void loginWhenLoggedOutInsideShouldReturnToTheSameDungeon() {
        enter();
        int first = p.instanceId;
        long guid = p.guid;
        client.session().logout(world, true);
        client.clear();
        client.login(world, guid);
        p = client.session().player();
        assertEquals(36, p.mapId);
        assertEquals(first, p.instanceId);
        assertTrue(client.sawCreateObject(one(646).guid));
    }

    /** TP-SL10-014 */
    @Test
    void ghostWhenWalkingIntoTheDungeonOfItsCorpseShouldRiseWithHalfHealth() {
        world.instances.entrance(36, new GraveyardManager.Loc(0, 0, -11208f, 1681f, 24f, 0f));
        enter();
        p.setHealth(0);
        client.clear();
        client.handle(world, Opcodes.CMSG_REPOP_REQUEST, new byte[0]);
        client.worldportAck(world);
        assertTrue(p.ghost);
        assertEquals(0, p.mapId);
        WowBuffer q = new WowBuffer(client.payload(Opcodes.MSG_CORPSE_QUERY));
        assertEquals(1, q.getU8());
        assertEquals(0, q.getU32());
        assertEquals(-11208f, q.getFloat());
        q.getFloat();
        q.getFloat();
        assertEquals(36, q.getU32());
        client.clear();
        enter();
        assertFalse(p.ghost);
        assertEquals(p.maxHealth() / 2, client.valuesField(p.guid, UpdateFields.UNIT_FIELD_HEALTH));
    }

    /** TP-SL10-015 */
    @Test
    void spawnsWhenMaskLeavesOutNormalShouldStayAway() {
        enter();
        assertTrue(all(634).isEmpty());
        assertTrue(all(9_001).isEmpty());
        assertEquals(1, all(644).size());
    }

    /** TP-SL10-016 */
    @Test
    void leverWhenPulledShouldTurnAndOpenTheDoorForThePlayer() {
        world.objectMgr.dbScriptStore.add(new Step(DbScriptStore.GAMEOBJECT, GUIDS + 9, 0, 11, GUIDS + 1, 15,
                0, 0, 0, 0, 0, 0, 0, 0, 0f, 0, 0, 0, 0, 0f, 0));
        enter();
        client.clear();
        use(go(101831));
        assertEquals(GameObjectUse.STATE_ACTIVE, field(13965, UpdateFields.GAMEOBJECT_STATE));
        assertEquals(GameObjectUse.STATE_ACTIVE, field(101831, UpdateFields.GAMEOBJECT_STATE));
        ticks(3_500);
        assertEquals(GameObjectUse.STATE_READY, field(101831, UpdateFields.GAMEOBJECT_STATE));
        assertEquals(0, field(101831, UpdateFields.GAMEOBJECT_FLAGS));
        assertEquals(GameObjectUse.STATE_ACTIVE, go(13965).state);
    }

    /** TP-SL10-017 */
    @Test
    void lockedDoorWhenClickedShouldStayShut() {
        enter();
        client.clear();
        use(go(16397));
        assertEquals(GameObjectUse.STATE_READY, go(16397).state);
        assertFalse(client.saw(Opcodes.SMSG_LOOT_RESPONSE));
    }

    /** TP-SL10-018 */
    @Test
    void rhahkzorWhenKilledShouldOpenTheFactoryDoorAndBringThePatrol() {
        enter();
        client.clear();
        kill(one(644));
        world.tick(50);
        assertEquals(GameObjectUse.STATE_ACTIVE, field(13965, UpdateFields.GAMEOBJECT_STATE));
        assertTrue(client.sawCreateObject(Guid.HIGH_CREATURE | GUIDS + 200));
        assertTrue(client.sawCreateObject(Guid.HIGH_CREATURE | GUIDS + 201));
        ticks(16_000);
        assertEquals(GameObjectUse.STATE_ACTIVE, go(13965).state);
        assertEquals(1, all(634).size());
    }

    /** TP-SL10-019 */
    @Test
    void cannonWhenFiredWithGunpowderShouldBlowTheDoorAndMakeSmiteYell() {
        ItemTemplate powder = new ItemTemplate();
        powder.entry = 5397;
        powder.spellId[0] = 6250;
        powder.spellCharges[0] = -1;
        world.objectMgr.items.put(5397, powder);
        world.spells.catalog.putTemplate(6250, SpellEngine.EFFECT_OPEN_LOCK_ITEM, 0, 1, 0, 0, 0, 10f, 0, 0, 0, 0,
                0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0);
        enter();
        Item it = new Item(world.nextItemGuid(), 5397);
        it.slot = p.firstFreeBagSlot();
        p.items.put((int) it.guid, it);
        client.clear();
        WowBuffer b = new WowBuffer(32);
        b.putU8(255);
        b.putU8(it.slot);
        b.putU8(0);
        b.putU8(1);
        b.putU64(UpdateBuilder.itemGuid(it));
        b.putU32(SpellCastTargets.GO_READ & 0x0800);
        b.putPackedGuid(go(16398).guid);
        client.handle(world, Opcodes.CMSG_USE_ITEM, b.array());
        assertFalse(p.items.containsKey((int) it.guid));
        ticks(400);
        assertEquals(GameObjectUse.STATE_READY, go(16397).state);
        ticks(200);
        assertEquals(GameObjectUse.STATE_ACTIVE_ALTERNATIVE, field(16397, UpdateFields.GAMEOBJECT_STATE));
        assertEquals(List.of("You there! Check out that noise."), lines());
        assertEquals(5775, WowClientDouble.u32le(client.payload(Opcodes.SMSG_PLAY_SOUND), 0));
        assertEquals(0x0E, client.payload(Opcodes.SMSG_MESSAGECHAT)[0]);
        ticks(15_100);
        assertEquals(2, lines().size());
        use(go(16398));
        ticks(16_000);
        assertEquals(2, lines().size());
    }

    /** TP-SL10-020 */
    @Test
    void smiteWhenBelowTwoThirdsAndOneThirdShouldStunAndChangeWeapons() {
        weapon(2183, 7427);
        weapon(10756, 19766);
        for (int spell : new int[] {6432, 6433, 6435, 6436, 12787}) {
            world.spells.catalog.putTemplate(spell, SpellEngine.EFFECT_APPLY_AURA, spell == 6432 || spell == 6435 ? 12 : 42,
                    1, 0, 0, 0, 0f, 0, 0, 0, 10_000, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0);
        }
        enter();
        Creature smite = one(646);
        smite.setInt(UpdateFields.UNIT_FIELD_MAXHEALTH, 100_000);
        smite.setHealth(100_000);
        ticks(1_000);
        assertTrue(smite.hasAura(6433));
        world.engage(smite, p);
        smite.threatManager.add(p, 100f);
        smite.setHealth(60_000);
        client.clear();
        ticks(100);
        assertTrue(p.hasAura(6432));
        assertFalse(smite.hasAura(6433));
        assertEquals(List.of("You land lubbers are tougher than I thought! I'll have to improvise!"), lines());
        int swings = count(Opcodes.SMSG_ATTACKERSTATEUPDATE);
        ticks(5_500);
        assertEquals(swings, count(Opcodes.SMSG_ATTACKERSTATEUPDATE), "no swings while he changes weapons");
        assertEquals(8, client.valuesField(smite.guid, UpdateFields.UNIT_FIELD_BYTES_1) & 0xFF);
        assertTrue(smite.distance2d(go(144111)) < 2);
        ticks(4_000);
        assertEquals(7427, client.valuesField(smite.guid, UpdateFields.UNIT_VIRTUAL_ITEM_SLOT_DISPLAY));
        assertEquals(7427, client.valuesField(smite.guid, UpdateFields.UNIT_VIRTUAL_ITEM_SLOT_DISPLAY + 1));
        assertTrue(smite.hasAura(12787));
        ticks(4_000);
        assertTrue(count(Opcodes.SMSG_ATTACKERSTATEUPDATE) > swings, "he fights on");
        smite.setHealth(30_000);
        ticks(12_000);
        assertEquals("D'ah! Now you're making me angry!", lines().getLast());
        assertEquals(19766, client.valuesField(smite.guid, UpdateFields.UNIT_VIRTUAL_ITEM_SLOT_DISPLAY));
        assertEquals(0, client.valuesField(smite.guid, UpdateFields.UNIT_VIRTUAL_ITEM_SLOT_DISPLAY + 1));
        assertFalse(started(6435));
        ticks(9_000);
        assertTrue(started(6435), "Smite Slam");
    }

    /** TP-SL10-021 */
    @Test
    void npcWhenSummoningShouldBringCreaturesOfTheirOwnTemplate() {
        world.objectMgr.creatures.put(636, new CreatureTemplate(636, "Defias Blackguard", 100, HOSTILE, 70, 3, 0, "", "", 0));
        world.spells.catalog.putTemplate(5200, SpellEngine.EFFECT_SUMMON, 0, 1, 0, 2, 2, 0f, 0, 0, 0, 300_000,
                0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 636, 0, 0, 0, 0, 0, 0);
        world.objectMgr.dbScriptData.put(new BroadcastText(1048, "Lapdogs, all of you!", "", 1, 0, 0, 0));
        world.objectMgr.eventAiStore.put(646, new EventAi.Script(EventAi.EVENT_AGGRO, 0, 100, 0, 0, 0, 0, 0,
                EventAi.Action.cast(5200, EventAi.TARGET_NONE), new EventAi.Action(EventAi.ACTION_TEXT, 1048, 0, 0),
                EventAi.Action.none()));
        world.objectMgr.creatures.put(646, new CreatureTemplate(646, "Edwin", 100, HOSTILE, 100, 3, 0, "", "", 0));
        enter();
        client.clear();
        world.engage(one(646), p);
        assertEquals(2, all(636).size());
        Creature guard = one(636);
        assertEquals("Defias Blackguard", guard.name);
        assertEquals(HOSTILE, guard.faction);
        assertEquals(70, guard.maxHealth());
        assertTrue(client.sawCreateObject(guard.guid));
        assertEquals(List.of("Lapdogs, all of you!"), lines());
    }

    /** TP-SL10-022 */
    @Test
    void mysteriousChestShouldOnlyBeThereForTheFinishedQuest() {
        enter();
        assertFalse(go(180024).spawned);
        leave();
        p.questLogId[0] = 7938;
        p.questLogState[0] = Content.QUEST_STATE_COMPLETE;
        client.clear();
        enter();
        assertTrue(client.sawCreateObject(go(180024).guid));
    }

    /** TP-SL10-023 */
    @Test
    void playerWhenKilledByACreatureSpellShouldLieDownAndLoseTheCreature() {
        world.spells.catalog.putTemplate(99_010, SpellEngine.EFFECT_SCHOOL_DAMAGE, 0, 1, 0, 200_000, 200_000, 30f, 0, 0, 0, 0,
                0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0);
        enter();
        Creature smite = one(646);
        world.engage(smite, p);
        world.sendEventAiCast(map(), smite, null, 99_010);
        assertFalse(p.alive());
        assertFalse(smite.inCombat);
        assertTrue(client.saw(Opcodes.SMSG_FORCE_MOVE_ROOT));
    }

    /** TP-SL10-024 */
    @Test
    void smiteWhenStompingShouldStunTheCompanionToo() {
        world.spells.catalog.putTemplate(6432, SpellEngine.EFFECT_APPLY_AURA, 12, 1, 0, 0, 0, 0f, 0, 0, 0, 10_000,
                0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0);
        Creature body = companion();
        Creature smite = one(646);
        world.engage(smite, p);
        smite.threatManager.add(body, 5_000f);
        ticks(200);
        client.clear();
        smite.setHealth(60);
        ticks(100);
        assertTrue(p.hasAura(6432));
        assertTrue(body.hasAura(6432));
        assertEquals(6432, client.valuesField(body.guid, UpdateFields.UNIT_FIELD_AURA));
    }

    /** TP-SL10-025 */
    @Test
    void creatureWhenAimingAtTheSecondOnItsThreatListShouldHitThem() {
        world.spells.catalog.putTemplate(99_011, SpellEngine.EFFECT_SCHOOL_DAMAGE, 0, 1, 0, 7, 7, 100f, 0, 0, 0, 0,
                0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0);
        world.objectMgr.eventAiStore.put(643, EventAi.Script.timerInCombat(500, 60_000, 99_011,
                EventAi.TARGET_HOSTILE_SECOND_AGGRO));
        Creature body = companion();
        Creature sneed = one(643);
        world.engage(sneed, p);
        sneed.threatManager.add(p, 1_000f);
        sneed.threatManager.add(body, 5f);
        client.clear();
        ticks(1_000);
        WowBuffer log = new WowBuffer(client.payload(Opcodes.SMSG_SPELLNONMELEEDAMAGELOG));
        assertEquals(body.guid, log.getPackedGuid());
    }

    /** TP-SL10-026 */
    @Test
    void creatureWhenKilledByADotShouldStillRunItsDeathScript() {
        world.objectMgr.creatures.put(643, new CreatureTemplate(643, "Sneed", 100, 35, 100, 3, 0, "", "", 0));
        world.spells.catalog.putTemplate(5141, SpellEngine.EFFECT_SUMMON, 0, 1, 0, 1, 1, 0f, 0, 0, 0, 120_000,
                0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 643, 0, 0, 0, 0, 0, 0);
        world.objectMgr.dbScriptStore.add(DbScriptStore.castSpell(DbScriptStore.CREATURE_DEATH, 644, 3_500, 5141));
        enter();
        Creature shredder = one(644);
        shredder.setHealth(0);
        KillRewardService.finishEffectDeath(world, map(), shredder, p);
        client.clear();
        ticks(3_000);
        assertEquals(1, all(643).size());
        ticks(1_000);
        assertEquals(2, all(643).size());
        assertTrue(client.sawCreateObject(all(643).stream().filter(c -> c.temporarySummon).findFirst().orElseThrow().guid));
    }

    /** TP-SL10-027 */
    @Test
    void creatureWhenJoiningTheFightShouldNotTakeOverThePlayersTarget() {
        enter();
        Creature first = one(644);
        Creature second = one(646);
        first.setInt(UpdateFields.UNIT_FIELD_MAXHEALTH, 100_000);
        first.setHealth(100_000);
        first.relocate(p.x + 2, p.y, p.z, 0);
        EngageService.playerStarts(world, first, p);
        client.clear();
        second.setFaction(21);
        ticks(2_000);
        assertTrue(second.inCombat);
        assertEquals(p.guid, second.victim);
        for (int i = 0; i < client.opcodes.size(); i++) {
            if (client.opcodes.get(i) == Opcodes.SMSG_ATTACKSTART) {
                assertNotEquals(p.guid, WowClientDouble.u64le(client.payloads.get(i), 0));
            }
        }
        client.clear();
        client.session().tick(world, 50);
        WowBuffer swing = new WowBuffer(client.payload(Opcodes.SMSG_ATTACKERSTATEUPDATE));
        swing.getU32();
        assertEquals(p.guid, swing.getPackedGuid());
        assertEquals(first.guid, swing.getPackedGuid());
    }

    /** Companions helped because the player always hit back; they still do now that it does not. */
    @Test
    void companionShouldHelpAnAttackedOwnerWhoDoesNotSwingUntilCalledOff() {
        Creature body = companion();
        Creature foe = one(644);
        foe.setInt(UpdateFields.UNIT_FIELD_MAXHEALTH, 100_000);
        foe.setHealth(100_000);
        foe.setFaction(14);
        foe.relocate(p.x + 2, p.y, p.z, 0);
        world.engage(foe, p);
        ticks(1_000);
        CompanionBehavior.tick(world, p, 50);
        assertEquals(0, p.victim);
        assertEquals(foe.guid, body.victim);

        CompanionService.stopAttacking(world, p);
        ticks(1_000);
        CompanionBehavior.tick(world, p, 50);
        assertEquals(0, body.victim);
    }

    private Creature companion() {
        world.characters.create(ACC.id(), "Helper", 1, 1, 0, 1, 1, 1, 1, 0, world.objectMgr);
        enter();
        world.companions.summon(world, p, "Helper");
        Creature body = p.companion.worldBody();
        body.setInt(UpdateFields.UNIT_FIELD_MAXHEALTH, 100_000);
        body.setHealth(100_000);
        return body;
    }

    private void npc(int guid, int entry, int mask, String script, float away) {
        world.objectMgr.creatures.put(entry,
                new CreatureTemplate(entry, "Defias " + entry, 100, 35, 100, 3, 0, script, "", 0));
        world.objectMgr.spawns.add(new Spawn(GUIDS + guid, entry, 36, X + away, Y, Z, 0f).withMask(mask));
    }

    private void door(int guid, int entry, int type, int autoClose, int flags) {
        int[] data = new int[24];
        data[2] = autoClose;
        GameObjectTemplate t = new GameObjectTemplate(entry, type, 1, "Object", "", "", "", data, 1f, flags);
        world.objectMgr.gameObjects.put(entry, t);
        world.objectMgr.goSpawns.add(new Spawn(GUIDS + guid, entry, 36, X, Y + 2, Z, 0f, 0f, 0f, 0f, 1f));
    }

    private void weapon(int entry, int display) {
        ItemTemplate t = new ItemTemplate();
        t.entry = entry;
        t.displayId = display;
        world.objectMgr.items.put(entry, t);
    }

    private void enter() {
        client.areaTrigger(world, ENTER);
        client.worldportAck(world);
        assertEquals(36, p.mapId);
        assertNotEquals(0, p.instanceId);
    }

    private void leave() {
        client.areaTrigger(world, EXIT);
        client.worldportAck(world);
        assertEquals(0, p.mapId);
    }

    private GameMap map() {
        return world.map(36, p.instanceId);
    }

    private List<Creature> all(int entry) {
        return map().creatures.values().stream().filter(c -> c.entry == entry).toList();
    }

    private Creature one(int entry) {
        return all(entry).getFirst();
    }

    private GameObject go(int entry) {
        GameObject go = map().gameObjects.values().stream().filter(g -> g.entry == entry).findFirst().orElse(null);
        assertNotNull(go);
        return go;
    }

    private int field(int entry, int field) {
        return client.valuesField(go(entry).guid, field);
    }

    private void kill(Creature c) {
        c.setHealth(0);
        world.onCreatureKilledBySpell(p, c);
        world.tick(50);
    }

    private void use(GameObject go) {
        WowBuffer b = new WowBuffer(8);
        b.putU64(go.guid);
        client.handle(world, Opcodes.CMSG_GAMEOBJ_USE, b.array());
    }

    private void ticks(int ms) {
        for (int t = 0; t < ms; t += 50) {
            world.advanceMs(50);
            world.tick(50);
        }
    }

    private int count(int opcode) {
        return (int) client.opcodes.stream().filter(o -> o == opcode).count();
    }

    private boolean started(int spell) {
        for (int i = 0; i < client.opcodes.size(); i++) {
            if (client.opcodes.get(i) == Opcodes.SMSG_SPELL_START) {
                WowBuffer b = new WowBuffer(client.payloads.get(i));
                b.getPackedGuid();
                b.getPackedGuid();
                if (b.getU32() == spell) {
                    return true;
                }
            }
        }
        return false;
    }

    /** What creatures said, oldest first. */
    private List<String> lines() {
        List<String> out = new ArrayList<>();
        for (int i = 0; i < client.opcodes.size(); i++) {
            if (client.opcodes.get(i) == Opcodes.SMSG_MESSAGECHAT) {
                WowBuffer b = new WowBuffer(client.payloads.get(i));
                b.getU8();
                b.getU32();
                b.getU64();
                b.getU32();
                b.getU32();
                b.getCString();
                b.getU64();
                b.getU32();
                out.add(b.getCString());
            }
        }
        return out;
    }
}
