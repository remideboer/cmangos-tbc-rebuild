package org.tbc;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.tbc.bdd.WowClientDouble;
import org.tbc.common.Conf;
import org.tbc.common.WowBuffer;
import org.tbc.world.ai.DbScriptStore;
import org.tbc.world.ai.WaypointNode;
import org.tbc.world.combat.FactionTemplate;
import org.tbc.world.content.AreaTrigger;
import org.tbc.world.content.CreatureTemplate;
import org.tbc.world.content.GameObjectTemplate;
import org.tbc.world.content.ItemTemplate;
import org.tbc.world.content.Spawn;
import org.tbc.world.entity.Creature;
import org.tbc.world.entity.GameObject;
import org.tbc.world.entity.Guid;
import org.tbc.world.entity.Player;
import org.tbc.world.entity.Posture;
import org.tbc.world.entity.Unit;
import org.tbc.world.map.GameMap;
import org.tbc.world.net.wow8606.Opcodes;
import org.tbc.world.net.wow8606.UpdateFields;
import org.tbc.world.spell.AreaTargets;
import org.tbc.world.spell.AuraTargets;
import org.tbc.world.spell.GameObjectUse;
import org.tbc.world.spell.SpellEngine;
import org.tbc.world.spell.SpellScriptTargets;
import org.tbc.world.spell.effects.ItemEffects;
import org.tbc.world.world.Account;
import org.tbc.world.world.Teleports;
import org.tbc.world.world.World;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.stream.IntStream;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** TP-SL10-047..065: Scarlet Monastery as the 8606 client is told about it. spec/05-domain/scripts/scarlet-monastery.md */
class ScarletMonasteryInstanceTest {
    private static final Account ACC =
            new Account(1, "PLAYER", new byte[40], 0, 1, "Win", "x86");
    private static final int GRAVEYARD = 45;
    private static final int CATHEDRAL = 610;
    private static final int ARMORY = 612;
    private static final int LIBRARY = 614;
    private static final int CHAPEL_TRIGGER = 4089;
    private static final float Z = 32.5f;
    private static final int GUIDS = 1_890_000;
    private static final int SCARLET = 67;
    private static final int FRIENDLY = 35;
    private static final int HEROD = 3975;
    private static final int MOGRAINE = 3976;
    private static final int WHITEMANE = 3977;
    private static final int DOAN = 6487;
    private static final int MONK = 4540;
    private static final int TRAINEE = 6575;
    private static final int HIGHLORD = 16440;
    private static final int WHITEMANE_DOOR = 104600;
    private static final int CHAPEL_DOOR = 104591;
    private static final int ASHBRINGER = 22691;
    private static final int STAND_DEAD = 7;
    private static final int OUT_OF_REACH = Unit.UNIT_FLAG_IMMUNE_TO_NPC | Unit.UNIT_FLAG_UNINTERACTIBLE;

    private World world;
    private WowClientDouble client;
    private Player p;

    @TempDir
    private Path dir;

    /** With the bosses that the server reads. */
    @BeforeEach
    void login() throws Exception {
        world = World.inMemory();
        Path conf = dir.resolve("world.conf");
        Files.writeString(conf, "Scripts.BossDir = " + Path.of("..", "content", "bosses").toAbsolutePath() + "\n");
        world.scripts.host.start(world, Conf.load(conf, null));
        var mgr = world.objectMgr;
        world.factions.add(new FactionTemplate(new FactionTemplate.Identity(SCARLET, SCARLET, 0),
                new FactionTemplate.GroupMasks(FactionTemplate.GROUP_MONSTER, 0, FactionTemplate.GROUP_PLAYER),
                new FactionTemplate.FactionLists(null, new int[] {SCARLET, 0, 0, 0})));
        mgr.areaTriggers.put(GRAVEYARD, new AreaTrigger(GRAVEYARD, 189, 1687.27f, 1050.09f, 18.68f, 1.57f));
        mgr.areaTriggers.put(CATHEDRAL, new AreaTrigger(CATHEDRAL, 189, 1140f, 1398f, Z, 0f));
        mgr.areaTriggers.put(ARMORY, new AreaTrigger(ARMORY, 189, 1960f, -431f, 6.2f, 4.71f));
        mgr.areaTriggers.put(LIBRARY, new AreaTrigger(LIBRARY, 189, 146f, -428f, 18.5f, 4.71f));
        npc(5, 3981, FRIENDLY, "", 1700f, 1050f, 18.7f);
        npc(10, 3983, FRIENDLY, "", 1695f, 1050f, 18.7f);
        npc(6, HEROD, SCARLET, "boss_herod", 1985f, -431.6f, 6.2f);
        npc(335, DOAN, SCARLET, "boss_arcanist_doan", 186f, -428.7f, 18.5f);
        npc(7, MOGRAINE, SCARLET, "boss_scarlet_commander_mograine", 1175f, 1398.4f, Z);
        npc(8, WHITEMANE, SCARLET, "boss_high_inquisitor_whitemane", 1202.13f, 1399.07f, Z);
        npc(336, 6490, FRIENDLY, "", 1800f, 1200f, 10f);
        npc(337, 6488, FRIENDLY, "", 1810f, 1200f, 10f);
        npc(340, 6489, FRIENDLY, "", 1820f, 1200f, 10f);
        template(TRAINEE, SCARLET, "mob_scarlet_trainee");
        door(45, WHITEMANE_DOOR, 1180f);
        door(44, CHAPEL_DOOR, 1070f);
        for (int guid : new int[] {111, 112, 113, 114, 121, 122, 123, 131, 132, 133, 134}) {
            chest(guid);
        }
        mgr.waypoints.putEscortPath(TRAINEE, IntStream.rangeClosed(1, 12).mapToObj(i ->
                new WaypointNode(1939f, -431f - i, 17f, Float.NaN, i == 12 ? 300_000 : 0, 0)).toList());
        client = new WowClientDouble();
        client.connect(ACC);
        Player created = world.characters.create(ACC.id(), "Hunter", 1, 1, 0, 1, 1, 1, 1, 0, mgr);
        client.login(world, created.guid);
        p = client.session().player();
        strong(p, 1_000_000);
        bossSpells();
    }

    /** What the bosses cast, with the ranges and times of the client data. */
    private void bossSpells() {
        aura(8260, 13, 60_000);
        spell(15496, SpellEngine.EFFECT_SCHOOL_DAMAGE, 0, 10, 5f, 0, 0);
        aura(8989, 13, 10_000);
        aura(8269, 13, 120_000);
        spell(13323, SpellEngine.EFFECT_APPLY_AURA, 5, 0, 30f, 1_500, 8_000);
        area(8988, SpellEngine.EFFECT_APPLY_AURA, 27, 0, 20f, 1_500, 10_000);
        area(9433, SpellEngine.EFFECT_SCHOOL_DAMAGE, 0, 200, 10f, 0, 0);
        aura(9438, 25, 8_000);
        area(9435, SpellEngine.EFFECT_SCHOOL_DAMAGE, 0, 700, 30f, 5_000, 0);
        aura(8990, 15, 0);
        spell(14518, SpellEngine.EFFECT_SCHOOL_DAMAGE, 0, 10, 5f, 0, 0);
        spell(5589, SpellEngine.EFFECT_APPLY_AURA, 12, 0, 10f, 0, 5_000);
        aura(642, 14, 12_000);
        spell(9481, SpellEngine.EFFECT_SCHOOL_DAMAGE, 0, 100, 40f, 2_500, 0);
        spell(12039, SpellEngine.EFFECT_HEAL, 0, 600, 40f, 3_000, 0);
        aura(22187, 13, 30_000);
        area(9256, SpellEngine.EFFECT_APPLY_AURA, 12, 0, 100f, 0, 10_000);
        spell(14515, SpellEngine.EFFECT_APPLY_AURA, 6, 0, 30f, 2_000, 15_000);
        spell(9232, SpellEngine.EFFECT_HEAL_MAX_HEALTH, 0, 0, 50_000f, 2_000, 0);
        spell(9257, SpellEngine.EFFECT_HEAL_MAX_HEALTH, 0, 0, 50_000f, 0, 0);
        finds(9232, MOGRAINE);
        finds(9257, WHITEMANE);
    }

    /** TP-SL10-047 */
    @Test
    void portalsWhenTakenShouldLeadToFourWingsOfOneCopy() {
        enter(GRAVEYARD);
        int copy = p.instanceId;
        for (int wing : new int[] {LIBRARY, ARMORY, CATHEDRAL}) {
            Teleports.teleport(world, p, 0, 2_800f, -700f, 140f, 0f);
            client.worldportAck(world);
            enter(wing);
            assertEquals(copy, p.instanceId);
            assertEquals(world.objectMgr.areaTriggers.get(wing).x(), p.x);
        }
    }

    /** TP-SL10-048 */
    @Test
    void newDungeonShouldHoldOneRareAndTheChestsOfItsPools() {
        enter(GRAVEYARD);
        assertEquals(1, all(6488).size() + all(6489).size() + all(6490).size());
        assertEquals(1, chests(111, 112, 113, 114), "graveyard");
        assertEquals(1, chests(121, 122, 123), "library");
        assertEquals(2, chests(131, 132, 133, 134), "armory");
    }

    /** TP-SL10-049 */
    @Test
    void vorrelWhenVishasDiesShouldBeGlad() {
        enter(GRAVEYARD);
        client.clear();
        kill(one(3983));
        assertEquals(List.of("Finally. The bastard got what he deserved."), lines());
    }

    /** TP-SL10-050 */
    @Test
    void herodWhenKilledShouldBeAvengedByTwentyTrainees() {
        enter(ARMORY);
        p.gmMode = true;
        client.clear();
        kill(one(HEROD));
        List<Creature> trainees = all(TRAINEE);
        assertEquals(20, trainees.size());
        assertEquals(List.of("The master has fallen!  Avenge him, my brethren!"), lines());
        assertTrue(trainees.stream().allMatch(c -> client.sawCreateObject(c.guid)));
        ticks(900);
        assertTrue(trainees.stream().allMatch(c -> c.y == -431.58f), "nobody leaves at once");
        ticks(15_000);
        assertTrue(trainees.stream().allMatch(c -> Math.abs(c.y + 443f) < 1), "all at the end of the path, once");
        ticks(275_000);
        assertEquals(20, all(TRAINEE).size());
        ticks(40_000);
        assertTrue(gone(TRAINEE));
    }

    /** TP-SL10-051 */
    @Test
    void herodWhenFightingShouldCleaveAndWhirl() {
        Creature herod = fight(ARMORY, HEROD);
        assertTrue(lines().contains("Ah - I've been waiting for a real challenge!"));
        assertTrue(started(8260));
        ticks(7_000);
        assertFalse(started(15496));
        ticks(1_000);
        assertTrue(started(15496));
        assertFalse(started(8989));
        ticks(7_000);
        assertTrue(started(8989));
        assertTrue(lines().contains("Blades of light!"));
        client.clear();
        ticks(26_000);
        assertTrue(started(8989));
        assertTrue(started(15496));
        assertFalse(herod.hasAura(8269));
    }

    /** TP-SL10-052 */
    @Test
    void herodWhenBelowThirtyPercentShouldEnrageOnce() {
        Creature herod = fight(ARMORY, HEROD);
        health(herod, 31);
        ticks(1_000);
        assertFalse(started(8269));
        health(herod, 30);
        ticks(1_000);
        assertTrue(started(8269));
        assertTrue(lines().contains("%s becomes enraged!"));
        assertTrue(lines().contains("Light, give me strength!"));
        client.clear();
        ticks(10_000);
        assertFalse(started(8269));
    }

    /** TP-SL10-053 */
    @Test
    void doanWhenAtHalfHealthShouldDetonateFromHisBubbleOnce() {
        Creature doan = fight(LIBRARY, DOAN);
        assertTrue(lines().contains("You will not defile these mysteries!"));
        health(doan, 50);
        ticks(3_500);
        assertTrue(doan.hasAura(9438));
        assertTrue(started(9435));
        assertTrue(lines().contains("Burn in righteous fire!"));
        int before = p.health();
        client.clear();
        ticks(2_500);
        assertTrue(doan.hasAura(9438));
        assertEquals(before, p.health(), "nothing but the cast bar");
        assertFalse(started(9433));
        ticks(3_500);
        assertTrue(p.health() <= before - 600, "the explosion came");
        client.clear();
        ticks(20_000);
        assertFalse(started(9438));
        assertTrue(started(9433), "back to normal");
    }

    /** TP-SL10-054 */
    @Test
    void doanWhenFightingTwoShouldSilenceExplodeAndPolymorphTheOther() {
        Creature doan = fight(LIBRARY, DOAN);
        Creature body = helper(doan);
        doan.threatManager.add(body, 10_000_000f);
        doan.victim = body.guid;
        ticks(4_500);
        assertTrue(started(9433));
        ticks(6_000);
        assertTrue(p.hasAura(8988));
        boolean sheep = false;
        for (int i = 0; i < 200 && !sheep; i++) {
            ticks(100);
            sheep = p.hasAura(13323);
            strong(body, 1_000_000);
        }
        assertTrue(sheep);
    }

    /** TP-SL10-055 */
    @Test
    void mograineWhenAttackedShouldCallTheChapelToArms() {
        npc(60, MONK, SCARLET, "", 1175f, 1440f, Z);
        npc(61, MONK, SCARLET, "", 1175f, 1498f, Z);
        Creature mograine = fight(CATHEDRAL, MOGRAINE);
        assertTrue(lines().contains("Infidels! They must be purified!"));
        assertTrue(mograine.hasAura(8990));
        List<Creature> monks = all(MONK).stream().sorted((a, b) -> Float.compare(a.spawnY, b.spawnY)).toList();
        assertTrue(monks.get(0).inCombat, "within 80 yards");
        assertFalse(monks.get(1).inCombat);
        assertFalse(one(WHITEMANE).inCombat);
        ticks(11_000);
        assertTrue(started(14518));
        assertTrue(started(5589));
        health(mograine, 40);
        ticks(5_000);
        assertFalse(started(642));
        ticks(26_000);
        assertTrue(started(642));
    }

    /** TP-SL10-056 */
    @Test
    void mograineWhenStruckDownShouldPlayDeadAndLetWhitemaneOut() {
        Creature mograine = fight(CATHEDRAL, MOGRAINE);
        Creature body = helper(mograine);
        p.victim = mograine.guid;
        client.clear();
        mograine.setHealth(0);
        ticks(200);
        assertTrue(mograine.alive());
        assertEquals(1, client.valuesField(mograine.guid, UpdateFields.UNIT_FIELD_HEALTH));
        assertEquals(STAND_DEAD, client.valuesField(mograine.guid, UpdateFields.UNIT_FIELD_BYTES_1) & 0xFF);
        assertEquals(OUT_OF_REACH, client.valuesField(mograine.guid, UpdateFields.UNIT_FIELD_FLAGS) & OUT_OF_REACH);
        assertTrue(client.saw(Opcodes.SMSG_ATTACKSTOP));
        assertEquals(0, p.victim);
        assertFalse(mograine.hasAura(8990));
        assertEquals(GameObjectUse.STATE_ACTIVE, field(WHITEMANE_DOOR, UpdateFields.GAMEOBJECT_STATE));
        assertTrue(lines().contains("Mograine has fallen? You shall pay for this treachery!"));
        client.clear();
        client.attackSwing(world, mograine.guid);
        ticks(3_000);
        assertEquals(1, mograine.health());
        assertNotEquals(mograine.guid, body.victim, "the companion lets go too");
        assertTrue(p.inCombat);
        assertTrue(mograine.inCombat);
        assertFalse(started(14518));
    }

    /** TP-SL10-057 */
    @Test
    void whitemaneWhenMograineHasFallenShouldRunInAndSmite() {
        fight(CATHEDRAL, MOGRAINE);
        ticks(3_000);
        assertEquals(1202.13f, one(WHITEMANE).x, "she waits");
        one(MOGRAINE).setHealth(0);
        ticks(1_000);
        assertFalse(one(WHITEMANE).inCombat);
        ticks(6_000);
        Creature whitemane = one(WHITEMANE);
        assertTrue(whitemane.inCombat);
        assertEquals(p.guid, whitemane.victim);
        ticks(3_000);
        assertTrue(started(9481));
        whitemane.setHealth(whitemane.maxHealth() * 3 / 4);
        ticks(15_000);
        assertTrue(started(12039));
        ticks(10_000);
        assertTrue(started(22187));
        whitemane.setHealth(0);
        assertTrue(whitemane.alive(), "she cannot die before she has brought him back");
    }

    /** TP-SL10-058 */
    @Test
    void whitemaneWhenAtHalfHealthShouldBringMograineBack() {
        fight(CATHEDRAL, MOGRAINE);
        one(MOGRAINE).setHealth(0);
        ticks(10_000);
        Creature mograine = one(MOGRAINE);
        Creature whitemane = one(WHITEMANE);
        client.clear();
        health(whitemane, 50);
        ticks(300);
        assertTrue(p.hasAura(9256), "everyone sleeps");
        ticks(5_500);
        assertTrue(lines().contains("Arise, my champion!"));
        assertTrue(started(9232));
        assertTrue(whitemane.distance2d(mograine) < 5);
        ticks(2_500);
        assertEquals(mograine.maxHealth(), mograine.health());
        assertEquals(STAND_DEAD, mograine.posture.standState());
        ticks(3_000);
        assertTrue(lines().contains("At your side, milady!"));
        assertEquals(Posture.UNIT_STAND_STATE_STAND,
                client.valuesField(mograine.guid, UpdateFields.UNIT_FIELD_BYTES_1) & 0xFF);
        assertEquals(whitemane.maxHealth(), whitemane.health(), "Lay on Hands");
        ticks(3_000);
        assertEquals(0, client.valuesField(mograine.guid, UpdateFields.UNIT_FIELD_FLAGS) & OUT_OF_REACH);
        client.clear();
        ticks(20_000);
        assertTrue(started(14518), "he fights again");
        assertTrue(started(9481), "and so does she");
        health(mograine, 50);
        ticks(10_000);
        assertTrue(started(642), "his shield is ready at once");
    }

    /** TP-SL10-059 */
    @Test
    void pairWhenTheSceneIsOverShouldDieForGood() {
        fight(CATHEDRAL, MOGRAINE);
        scene();
        kill(one(WHITEMANE));
        kill(one(MOGRAINE));
        assertFalse(one(WHITEMANE).alive());
        assertFalse(one(MOGRAINE).alive());
        ticks(40_000);
        assertFalse(one(WHITEMANE).alive());
        assertEquals(GameObjectUse.STATE_ACTIVE, go(WHITEMANE_DOOR).state);
    }

    /** TP-SL10-060 */
    @Test
    void pairWhenEveryoneIsDeadShouldBeBackBehindAShutDoorAfterHalfAMinute() {
        fight(CATHEDRAL, MOGRAINE);
        one(MOGRAINE).setHealth(0);
        ticks(10_000);
        client.clear();
        giveUp();
        assertTrue(gone(MOGRAINE));
        assertTrue(gone(WHITEMANE));
        assertEquals(GameObjectUse.STATE_READY, field(WHITEMANE_DOOR, UpdateFields.GAMEOBJECT_STATE));
        ticks(28_000);
        assertTrue(gone(MOGRAINE));
        ticks(3_000);
        Creature mograine = one(MOGRAINE);
        assertTrue(mograine.alive());
        assertEquals(mograine.maxHealth(), mograine.health());
        assertEquals(Posture.UNIT_STAND_STATE_STAND, mograine.posture.standState());
        assertEquals(0, mograine.getInt(UpdateFields.UNIT_FIELD_FLAGS) & OUT_OF_REACH);
        assertEquals(1202.13f, one(WHITEMANE).x);
        again(mograine);
        mograine.setHealth(0);
        ticks(200);
        assertTrue(lines().contains("Mograine has fallen? You shall pay for this treachery!"), "the whole scene again");
    }

    /** TP-SL10-061 */
    @Test
    void survivorWhenEveryoneIsDeadShouldComeBackAloneAndStayBeatable() {
        fight(CATHEDRAL, MOGRAINE);
        scene();
        kill(one(MOGRAINE));
        giveUp();
        assertTrue(gone(WHITEMANE));
        ticks(31_000);
        Creature whitemane = one(WHITEMANE);
        assertTrue(whitemane.alive());
        assertFalse(one(MOGRAINE).alive());
        assertEquals(GameObjectUse.STATE_ACTIVE, go(WHITEMANE_DOOR).state);
        again(whitemane);
        health(whitemane, 40);
        ticks(10_000);
        assertFalse(started(9256), "nobody to bring back");
        assertTrue(started(9481));
        kill(whitemane);
        assertFalse(whitemane.alive());
    }

    /** TP-SL10-062 */
    @Test
    void chapelWhenTheAshbringerEntersShouldKneelInsteadOfFight() {
        npc(60, MONK, SCARLET, "", 1175f, 1440f, Z);
        enter(CATHEDRAL);
        p.relocate(1000f, 1398f, Z, 0f);
        client.clear();
        client.areaTrigger(world, CHAPEL_TRIGGER);
        assertTrue(lines().isEmpty());
        assertEquals(GameObjectUse.STATE_READY, go(CHAPEL_DOOR).state);
        carryAshbringer();
        client.areaTrigger(world, CHAPEL_TRIGGER);
        assertTrue(lines().getFirst().startsWith("Bow down! Kneel before the Ashbringer!"));
        assertEquals(GameObjectUse.STATE_ACTIVE, field(CHAPEL_DOOR, UpdateFields.GAMEOBJECT_STATE));
        assertEquals(FRIENDLY, one(MOGRAINE).faction);
        assertEquals(FRIENDLY, one(MONK).faction);
        assertTrue(gone(WHITEMANE));
        client.clear();
        client.areaTrigger(world, CHAPEL_TRIGGER);
        assertTrue(lines().isEmpty(), "once");
    }

    /** TP-SL10-063 */
    @Test
    void mograineWhenHeSeesTheAshbringerDrawnShouldPlayHisSceneOnce() {
        world.objectMgr.dbScriptStore.add(new DbScriptStore.Step(DbScriptStore.RELAY, 9001, 0, 1, 1, 0, 0, 0, 0, 0,
                0, 0, 0, 0, 0f, 0, 0, 0, 0, 0f, 0));
        enter(CATHEDRAL);
        carryAshbringer();
        client.areaTrigger(world, CHAPEL_TRIGGER);
        move(1165f);
        client.clear();
        ticks(6_000);
        assertEquals(0, emotes(), "the sword is still in the bag");
        draw(ASHBRINGER);
        move(1150f);
        ticks(6_000);
        assertEquals(0, emotes(), "too far away");
        move(1165f);
        ticks(6_000);
        assertEquals(1, emotes());
        ticks(12_000);
        assertEquals(1, emotes());
    }

    /** TP-SL10-065: he appears out of sight and has to walk in all the same. */
    @Test
    void highlordWhenCalledShouldWalkAllTheWayIntoTheChapel() {
        template(HIGHLORD, FRIENDLY, "");
        world.objectMgr.waypoints.putScriptedPath(HIGHLORD, 1, List.of(
                new WaypointNode(1084.7f, 1399f, Z, Float.NaN, 1_000, 0),
                new WaypointNode(1148.5f, 1399f, Z, Float.NaN, 60_000, 0)));
        world.objectMgr.dbScriptStore.add(new DbScriptStore.Step(DbScriptStore.RELAY, 9001, 0, 10, HIGHLORD, 60_000, 1,
                0, 0, 8, 0, 0, 0, 0, 0f, 1065f, 1399f, Z, 0f, 0f, 0));
        npc(60, MONK, SCARLET, "", 1175f, 1440f, Z);
        enter(CATHEDRAL);
        kill(one(MONK));
        carryAshbringer();
        client.areaTrigger(world, CHAPEL_TRIGGER);
        draw(ASHBRINGER);
        move(1165f);
        ticks(6_000);
        Creature highlord = one(HIGHLORD);
        assertFalse(client.sawCreateObject(highlord.guid));
        ticks(45_000);
        assertTrue(client.sawCreateObject(highlord.guid));
        assertEquals(1148.5f, highlord.x, 1f);
        ticks(17_000);
        assertEquals(1, all(HIGHLORD).size(), "his last words come 61 s after his call");
        ticks(15_000);
        assertTrue(all(HIGHLORD).isEmpty());
        for (int i = 0; i < 6_000 && !one(MONK).alive(); i++) {
            ticks(1_000);
        }
        ticks(100);
        assertTrue(one(MONK).alive());
        assertEquals(FRIENDLY, one(MONK).faction, "who comes back after the scene kneels too");
    }

    /** TP-SL10-064 */
    @Test
    void whitemaneShouldDominateAMindOnlyWhenSheHasAnotherEnemy() {
        fight(CATHEDRAL, MOGRAINE);
        scene();
        client.clear();
        ticks(60_000);
        assertFalse(started(14515), "alone he would end the fight by it");
        Creature body = helper(one(WHITEMANE));
        boolean charmed = false;
        for (int i = 0; i < 10_000 && !charmed; i++) {
            ticks(100);
            strong(p, 1_000_000);
            strong(body, 1_000_000);
            charmed = p.hasAura(14515);
        }
        assertTrue(charmed);
        ticks(1_000);
        assertTrue(one(WHITEMANE).inCombat);
    }

    /** TP-SL10-066, D-83: the creatures of every copy have the same guids. */
    @Test
    void mograineWhenACompanionStrikesFirstShouldCallTheChapelOfHisOwnCopy() {
        npc(60, MONK, SCARLET, "", 1175f, 1440f, Z);
        WowClientDouble one = client;
        WowClientDouble other = new WowClientDouble();
        other.connect(new Account(2, "OTHER", new byte[40], 0, 1, "Win", "x86"));
        other.login(world, world.characters.create(2, "Second", 1, 1, 0, 1, 1, 1, 1, 0, world.objectMgr).guid);
        Creature[] mine = moveInWithCompanion(one, "Helpera");
        Creature[] theirs = moveInWithCompanion(other, "Helperb");
        assertNotEquals(one.session().player().instanceId, other.session().player().instanceId);
        for (WowClientDouble struck : List.of(one, other)) {
            Creature[] here = struck == one ? mine : theirs;
            Creature[] there = struck == one ? theirs : mine;
            WowClientDouble quiet = struck == one ? other : one;
            one.clear();
            other.clear();
            boolean before = there[1].inCombat;
            world.engage(here[0], here[2]);
            ticks(200);
            assertTrue(here[1].inCombat, "the monk of this copy helps");
            assertEquals(before, there[1].inCombat, "nobody in the other copy");
            client = struck;
            assertTrue(lines().getFirst().startsWith("Infidels!"));
            client = quiet;
            assertTrue(lines().isEmpty());
            one.clear();
            other.clear();
            world.creatureMeleeHit(here[0], here[2]);
            assertTrue(struck.opcodes.contains(Opcodes.SMSG_ATTACKERSTATEUPDATE));
            assertFalse(quiet.opcodes.contains(Opcodes.SMSG_ATTACKERSTATEUPDATE));
            assertSame(world.map(189, struck.session().player().instanceId), world.mapOf(here[0]));
        }
    }

    /** @return Mograine, the monk and the companion in the copy of this player */
    private Creature[] moveInWithCompanion(WowClientDouble who, String companion) {
        client = who;
        p = who.session().player();
        strong(p, 1_000_000);
        enter(CATHEDRAL);
        ticks(100);
        Creature boss = one(MOGRAINE);
        strong(boss, 1_000_000);
        move(boss.x - 2);
        world.characters.create(p.accountId, companion, 1, 1, 0, 1, 1, 1, 1, 0, world.objectMgr);
        world.companions.summon(world, p, companion);
        Creature body = p.companion.worldBody();
        strong(body, 1_000_000);
        return new Creature[] {boss, one(MONK), body};
    }

    private void carryAshbringer() {
        ItemTemplate sword = new ItemTemplate();
        sword.entry = ASHBRINGER;
        sword.name = "Corrupted Ashbringer";
        sword.stackable = 1;
        sword.itemClass = Player.ITEM_CLASS_WEAPON;
        sword.subClass = 8;
        sword.inventoryType = 17;
        world.objectMgr.items.put(ASHBRINGER, sword);
        ItemEffects.createItem(world.spells, p, ASHBRINGER, 1, 0L, client.session()::send);
    }

    private void draw(int entry) {
        p.items.values().stream().filter(it -> it.entry == entry).findFirst().orElseThrow().slot =
                Player.EQUIPMENT_SLOT_MAINHAND;
    }

    private int emotes() {
        return (int) client.opcodes.stream().filter(op -> op == Opcodes.SMSG_EMOTE).count();
    }

    // The scene up to the point where both fight again

    private void scene() {
        one(MOGRAINE).setHealth(0);
        ticks(10_000);
        health(one(WHITEMANE), 50);
        ticks(18_000);
        assertEquals(0, one(MOGRAINE).getInt(UpdateFields.UNIT_FIELD_FLAGS) & OUT_OF_REACH);
    }

    /** The only player is struck down. */
    private void giveUp() {
        for (int i = 0; i < 300 && p.alive(); i++) {
            p.setHealth(1);
            ticks(100);
        }
        assertFalse(p.alive());
        ticks(200);
    }

    private void again(Creature boss) {
        strong(p, 1_000_000);
        world.engage(boss, p);
        ticks(1_000);
        client.clear();
    }

    private Creature fight(int wing, int entry) {
        enter(wing);
        Creature boss = one(entry);
        strong(boss, 1_000_000);
        strong(one(WHITEMANE), 1_000_000);
        move(boss.x - 2);
        client.clear();
        world.engage(boss, p);
        ticks(200);
        return boss;
    }

    private void move(float x) {
        float oldX = p.x;
        float oldY = p.y;
        p.relocate(x, p.y, p.z, 0f);
        map().reindex(p, oldX, oldY);
    }

    /** A companion that fights along. */
    private Creature helper(Creature boss) {
        world.characters.create(ACC.id(), "Helper", 1, 1, 0, 1, 1, 1, 1, 0, world.objectMgr);
        world.companions.summon(world, p, "Helper");
        Creature body = p.companion.worldBody();
        strong(body, 1_000_000);
        boss.threatManager.add(body, 100f);
        boss.threatManager.add(p, 100f);
        ticks(100);
        return body;
    }

    private static void strong(Unit u, int health) {
        u.setInt(UpdateFields.UNIT_FIELD_MAXHEALTH, health);
        u.setHealth(health);
    }

    private static void health(Creature c, int percent) {
        c.setHealth((int) (c.maxHealth() * (long) percent / 100));
    }

    private void aura(int id, int aura, int durationMs) {
        spell(id, SpellEngine.EFFECT_APPLY_AURA, aura, 0, 0f, 0, durationMs);
    }

    private void spell(int id, int effect, int aura, int points, float range, int castMs, int durationMs) {
        world.spells.catalog.putTemplate(id, effect, aura, 5, 0, points, points, range, castMs, 0, 0, durationMs,
                0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0);
        if (effect == SpellEngine.EFFECT_APPLY_AURA && range == 0f) {
            world.spells.rules.auraTargets.put(id, new AuraTargets.Row(0, 0, 0, new int[] {effect, 0, 0},
                    new int[] {1, 0, 0}, new int[3]));
        }
    }

    /** Everyone hostile around the caster: implicit targets 22 and 15. */
    private void area(int id, int effect, int aura, int points, float yards, int castMs, int durationMs) {
        spell(id, effect, aura, points, 0f, castMs, durationMs);
        world.spells.rules.area.put(id, new AreaTargets.Row(new int[] {22, 0, 0}, new int[] {15, 0, 0},
                new float[] {yards, 0f, 0f}, new int[3], new float[] {1f, 1f, 1f}, 0, false, false));
    }

    private void finds(int spell, int entry) {
        world.spells.rules.scriptTargets.noteTarget(spell, 38);
        world.spells.rules.scriptTargets.add(spell, SpellScriptTargets.TYPE_CREATURE, entry, 0);
    }

    private void template(int entry, int faction, String script) {
        world.objectMgr.creatures.put(entry,
                new CreatureTemplate(entry, "Scarlet " + entry, 100, faction, 100, 3, 0, script, "", 0));
    }

    private void npc(int guid, int entry, int faction, String script, float x, float y, float z) {
        template(entry, faction, script);
        world.objectMgr.spawns.add(new Spawn(GUIDS + guid, entry, 189, x, y, z, 0f));
    }

    private void door(int guid, int entry, float x) {
        object(guid, entry, GameObjectUse.TYPE_DOOR, x);
    }

    private void chest(int guid) {
        object(guid, 75299, 3, 1_700f + guid);
    }

    private void object(int guid, int entry, int type, float x) {
        world.objectMgr.gameObjects.put(entry,
                new GameObjectTemplate(entry, type, 1, "Object", "", "", "", new int[24], 1f, 0));
        world.objectMgr.goSpawns.add(new Spawn(GUIDS + guid, entry, 189, x, 1399f, Z, 0f, 0f, 0f, 0f, 1f));
    }

    private long chests(int... guids) {
        return Arrays.stream(guids).filter(g -> map().gameObjects.get(Guid.HIGH_GAMEOBJECT | (GUIDS + g)).spawned).count();
    }

    private void enter(int trigger) {
        client.areaTrigger(world, trigger);
        client.worldportAck(world);
        assertEquals(189, p.mapId);
        assertNotEquals(0, p.instanceId);
    }

    private GameMap map() {
        return world.map(189, p.instanceId);
    }

    private List<Creature> all(int entry) {
        return map().creatures.values().stream().filter(c -> c.entry == entry).toList();
    }

    private boolean gone(int entry) {
        return all(entry).stream().allMatch(c -> c.corpseRemoved);
    }

    private Creature one(int entry) {
        return all(entry).getFirst();
    }

    private GameObject go(int entry) {
        return map().gameObjects.values().stream().filter(g -> g.entry == entry).findFirst().orElseThrow();
    }

    private int field(int entry, int field) {
        return client.valuesField(go(entry).guid, field);
    }

    private void kill(Creature c) {
        c.setHealth(0);
        world.onCreatureKilledBySpell(p, c);
        world.tick(50);
    }

    private void ticks(int ms) {
        for (int t = 0; t < ms; t += 50) {
            world.advanceMs(50);
            world.tick(50);
        }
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
                String line = b.getCString();
                if (!line.endsWith("answers the first blow.")) {
                    out.add(line);
                }
            }
        }
        return out;
    }
}
