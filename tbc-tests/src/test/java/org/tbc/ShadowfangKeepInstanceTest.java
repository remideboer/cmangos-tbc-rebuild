package org.tbc;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.tbc.bdd.WowClientDouble;
import org.tbc.common.WowBuffer;
import org.tbc.world.ai.WaypointNode;
import org.tbc.world.combat.FactionTemplate;
import org.tbc.world.content.AreaTrigger;
import org.tbc.world.content.CreatureTemplate;
import org.tbc.world.content.GameObjectTemplate;
import org.tbc.world.content.Spawn;
import org.tbc.world.entity.Creature;
import org.tbc.world.entity.GameObject;
import org.tbc.world.entity.Player;
import org.tbc.world.entity.Posture;
import org.tbc.world.entity.Unit;
import org.tbc.world.map.GameMap;
import org.tbc.world.net.wow8606.Opcodes;
import org.tbc.world.net.wow8606.UpdateFields;
import org.tbc.world.spell.GameObjectUse;
import org.tbc.world.spell.SpellDestinations;
import org.tbc.world.spell.SpellEngine;
import org.tbc.world.world.Account;
import org.tbc.world.world.Teleports;
import org.tbc.world.world.World;

import java.util.ArrayList;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** TP-SL10-029..042 — Shadowfang Keep as the 8606 client is told about it. spec/05-domain/scripts/shadowfang-keep.md */
class ShadowfangKeepInstanceTest {
    private static final Account ACC =
            new Account(1, "PLAYER", new byte[40], 0, 1, "Win", "x86");
    private static final int ENTER = 145;
    private static final float X = -228.19f;
    private static final float Y = 2111.41f;
    private static final float Z = 76.89f;
    private static final int GUIDS = 3_300_000;
    private static final int FRIENDLY = 35;
    private static final int HOSTILE = 14;
    /** Faction of the keep. */
    private static final int WORGEN = 24;
    private static final int VOID_BOLT = 7588;
    private static final int THUNDERSHOCK = 7803;
    private static final int CURSE = 7621;
    private static final int[] SHADOW_PORT = {7586, 7587, 7136};
    private static final int STAND_DEAD = 7;

    private World world;
    private WowClientDouble client;
    private Player p;

    @BeforeEach
    void login() throws Exception {
        world = World.inMemory();
        var mgr = world.objectMgr;
        world.factions.add(new FactionTemplate(new FactionTemplate.Identity(WORGEN, WORGEN, 0),
                new FactionTemplate.GroupMasks(FactionTemplate.GROUP_MONSTER, 0, FactionTemplate.GROUP_PLAYER),
                new FactionTemplate.FactionLists(null, new int[] {WORGEN, 0, 0, 0})));
        mgr.areaTriggers.put(ENTER, new AreaTrigger(ENTER, 33, X, Y, Z, 0f));
        npc(22, 3850, FRIENDLY, "npc_shadowfang_prisoner", 2);
        npc(21, 3849, FRIENDLY, "npc_shadowfang_prisoner", 3);
        npc(142, 4444, FRIENDLY, "npc_deathstalker_vincent", 10);
        npc(144, 10000, FRIENDLY, "", 12);
        npc(136, 3914, FRIENDLY, "", 60);
        npc(140, 4274, FRIENDLY, "", 60);
        npc(137, 3927, FRIENDLY, "", 60);
        npc(98, 3872, FRIENDLY, "", 60);
        npc(100, 3854, FRIENDLY, "", 60);
        wolf(74, 3861);
        wolf(77, 3862);
        npc(150, 3863, FRIENDLY, "", 60);
        template(4275, HOSTILE, "boss_arugal");
        template(4627, FRIENDLY, "mob_arugal_voidwalker");
        door(1, 18895);
        door(2, 18972);
        door(3, 18971);
        door(4, 18973);
        mgr.waypoints.putEscortPath(3850, path(12));
        mgr.waypoints.putEscortPath(3849, path(31));
        client = new WowClientDouble();
        client.connect(ACC);
        Player created = world.characters.create(ACC.id(), "Hunter", 1, 1, 0, 1, 1, 1, 1, 0, mgr);
        client.login(world, created.guid);
        p = client.session().player();
        p.setInt(UpdateFields.UNIT_FIELD_MAXHEALTH, 100_000);
        p.setHealth(100_000);
        prepare(world);
    }

    /** For the same dungeon with another Arugal. */
    void prepare(World world) throws Exception {
    }

    /** TP-SL10-029 */
    @Test
    void arugalWhenThePlayerEntersShouldKillVincentWithHisSpeechAndLeave() {
        enter();
        Creature arugal = one(10000);
        Creature vincent = one(4444);
        assertFalse(client.sawCreateObject(arugal.guid));
        assertEquals(Posture.UNIT_STAND_STATE_STAND, vincent.posture.standState());
        client.clear();
        ticks(3_100);
        assertEquals(STAND_DEAD, client.valuesField(vincent.guid, UpdateFields.UNIT_FIELD_BYTES_1) & 0xFF);
        ticks(8_100);
        assertTrue(client.sawCreateObject(arugal.guid));
        ticks(25_000);
        assertEquals(4, lines().size());
        assertTrue(lines().getFirst().startsWith("I have changed my mind loyal servants"));
        assertTrue(lines().getLast().startsWith("Your moldering remains"));
        assertTrue(gone(10000));
        client.clear();
        leaveAndReturn();
        ticks(40_000);
        assertTrue(lines().isEmpty(), "once per dungeon");
    }

    /** TP-SL10-030 */
    @Test
    void ashcrombeWhenAskedShouldWalkToTheDoorOpenItAndVanish() {
        enter();
        Creature ash = one(3850);
        askForDoor(ash);
        assertEquals(List.of("Follow me and I'll open the courtyard door for you."), lines());
        assertEquals(0, client.valuesField(ash.guid, UpdateFields.UNIT_NPC_FLAGS));
        float from = ash.x;
        ticks(2_000);
        assertEquals(from, ash.x);
        ticks(14_000);
        assertTrue(lines().contains("I have just the spell to get this door open. "
                + "Too bad the cell doors weren't locked so haphazardly."));
        assertEquals(GameObjectUse.STATE_READY, go(18895).state);
        ticks(5_000);
        assertEquals(GameObjectUse.STATE_ACTIVE, field(18895, UpdateFields.GAMEOBJECT_STATE));
        assertTrue(lines().stream().anyMatch(l -> l.startsWith("There it is! Wide open.")));
        ticks(5_000);
        assertTrue(lines().contains("%s vanishes."));
        assertTrue(gone(3850));
        client.clear();
        client.gossipHello(world, one(3849).guid);
        assertFalse(offersDoor(), "the door is open already");
    }

    /** TP-SL10-031 */
    @Test
    void adamantWhenAskedShouldUnlockTheDoorAndRunHome() {
        enter();
        Creature ada = one(3849);
        askForDoor(ada);
        ticks(16_000);
        assertTrue(lines().contains("%s fumbles with the rusty lock on the courtyard door."));
        assertEquals(GameObjectUse.STATE_READY, go(18895).state);
        ticks(5_000);
        assertEquals(GameObjectUse.STATE_ACTIVE, field(18895, UpdateFields.GAMEOBJECT_STATE));
        ticks(3_000);
        assertTrue(lines().contains("Good luck with Arugal. I must hurry back to Hadrec now."));
        ticks(30_000);
        assertTrue(gone(3849));
    }

    /** TP-SL10-032 */
    @Test
    void prisonersWhenRethilgoreDiesShouldRejoiceOnlyTogether() {
        enter();
        client.clear();
        kill(one(3914));
        assertEquals(List.of("About time someone killed the wretch.", "For once I agree with you... scum."), lines());
    }

    /** TP-SL10-033 */
    @Test
    void fenrusWhenKilledShouldBringArugalAndFourVoidwalkersWhoGuardTheDoor() {
        world.objectMgr.waypoints.putEntryPath(4627, List.of(
                new WaypointNode(-150f, 2172f, 128f, Float.NaN, 0, 0), new WaypointNode(-170f, 2172f, 128f, Float.NaN, 0, 0)));
        enter();
        p.relocate(-185f, 2150f, 100f, 0f);
        client.clear();
        kill(one(4274));
        ticks(300);
        Creature arugal = one(4275);
        assertTrue(client.sawCreateObject(arugal.guid));
        assertEquals(List.of("Who dares interfere with the Sons of Arugal?"), lines());
        ticks(7_000);
        assertEquals(GameObjectUse.STATE_ACTIVE, field(18973, UpdateFields.GAMEOBJECT_STATE));
        assertFalse(arugal.inCombat);
        ticks(6_000);
        assertTrue(arugal.invisible);
        List<Creature> walkers = all(4627);
        assertEquals(4, walkers.size());
        assertTrue(walkers.stream().allMatch(c -> client.sawCreateObject(c.guid)));
        ticks(12_000);
        Creature leader = walkers.stream().min((a, b) -> Float.compare(a.x, b.x)).orElseThrow();
        for (Creature c : walkers) {
            assertTrue(c.distance2d(leader) < 8, "they walk as a group");
            assertTrue(c.x < -156, "they left the ledge: " + c.x);
        }
        for (int i = 0; i < 3; i++) {
            kill(walkers.get(i));
        }
        assertEquals(GameObjectUse.STATE_READY, go(18972).state);
        kill(walkers.get(3));
        assertEquals(GameObjectUse.STATE_ACTIVE, field(18972, UpdateFields.GAMEOBJECT_STATE));
        ticks(20_000);
        assertTrue(gone(4275));
    }

    /** TP-SL10-034 */
    @Test
    void voidwalkerWhenAFriendIsHurtShouldGiveItsOwnHealth() {
        world.spells.catalog.putTemplate(7154, SpellEngine.EFFECT_HEAL, 0, 5, 0, 300, 300, 0f, 0, 0, 0, 0,
                0, 0, 0, 0, 0, 0, 0, 0, 0, 0);
        npc(160, 4627, WORGEN, "mob_arugal_voidwalker", 6);
        npc(161, 4627, WORGEN, "mob_arugal_voidwalker", 7);
        enter();
        Creature giver = all(4627).get(0);
        Creature hurt = all(4627).get(1);
        for (Creature c : List.of(giver, hurt)) {
            c.setInt(UpdateFields.UNIT_FIELD_MAXHEALTH, 10_000);
            c.setHealth(10_000);
            world.engage(c, p);
        }
        hurt.setHealth(150);
        client.clear();
        ticks(13_000);
        int given = 10_000 - client.valuesField(giver.guid, UpdateFields.UNIT_FIELD_HEALTH);
        assertTrue(given > 0 && given % 180 == 0, "given: " + given);
        assertTrue(hurt.health() > 150);
    }

    /** TP-SL10-035 */
    @Test
    void nandosWhenHisPackIsDeadShouldComeAndOpenArugalsDoorWithHisDeath() {
        enter();
        Creature nandos = one(3927);
        client.clear();
        kill(one(3861));
        assertTrue(lines().isEmpty());
        kill(one(3862));
        assertEquals(List.of("I can't believe it! You've destroyed my pack... Now face my wrath!"), lines());
        ticks(15_000);
        assertTrue(Math.hypot(nandos.x + 170.6, nandos.y - 2182.45) < 2);
        kill(nandos);
        assertEquals(GameObjectUse.STATE_ACTIVE, field(18971, UpdateFields.GAMEOBJECT_STATE));
    }

    /** TP-SL10-036 */
    @Test
    void arugalWhenFightingShouldCastFromAfarAndJumpThroughHisRoom() {
        Creature arugal = arugalFight();
        world.engage(arugal, p);
        ticks(300);
        assertTrue(lines().contains("You, too, shall serve!"));
        assertTrue(started(VOID_BOLT));
        assertTrue(arugal.distance2d(p) > 15, "he stays where he is");
        List<Float> places = new ArrayList<>();
        for (int i = 0; i < 200; i++) {
            ticks(1_000);
            p.setHealth(100_000);
            if (!places.contains(arugal.x) && arugal.y == Y + 12) {
                places.add(arugal.x);
            }
        }
        assertTrue(places.size() >= 2, "places: " + places);
        assertTrue(client.saw(Opcodes.SMSG_MONSTER_MOVE));
    }

    /** TP-SL34-344: a jump of more than 30 yards ended the fight 15 seconds after the last blow, with full health. */
    @Test
    void arugalWhenTheCompanionFallsFarAwayShouldGoOnWithThePlayer() {
        Creature arugal = arugalFight();
        spell(VOID_BOLT, SpellEngine.EFFECT_SCHOOL_DAMAGE, 0, 5, 100f, 1_000, 0, 0);
        Creature body = helper(arugal);
        arugal.threatManager.add(body, 10_000f);
        arugal.victim = body.guid;
        arugal.setHealth(500_000);
        for (int port : SHADOW_PORT) {
            world.spells.rules.destinations.put(port, new SpellDestinations.Place(33, p.x + 40, p.y, p.z, 0f));
        }
        world.creatureCast(arugal, arugal, SHADOW_PORT[0]);
        assertTrue(arugal.distance2d(p) > 33);
        body.relocate(arugal.x - 1, arugal.y, arugal.z, 0f);
        body.meleeCooldownMs = 0;
        world.companionAssistMelee(p, body, arugal);
        assertTrue(arugal.health() < 500_000, "the companion followed him and hits him there");
        body.setHealth(1);
        for (int i = 0; i < 400 && body.alive(); i++) {
            ticks(50);
        }
        assertFalse(body.alive());
        client.clear();
        ticks(20_000);
        assertTrue(arugal.inCombat);
        assertEquals(p.guid, arugal.victim);
        assertEquals((int) p.guid, arugal.getInt(UpdateFields.UNIT_FIELD_TARGET));
        assertTrue(arugal.health() <= 500_000, "no full health");
        assertTrue(started(VOID_BOLT));
    }

    /** TP-SL10-037 */
    @Test
    void arugalWhenThePlayerStandsNextToHimShouldThundershock() {
        Creature arugal = arugalFight();
        p.relocate(arugal.x + 1, arugal.y, arugal.z, 0f);
        world.engage(arugal, p);
        for (int i = 0; i < 100 && !p.hasAura(THUNDERSHOCK); i++) {
            ticks(50);
        }
        assertTrue(p.hasAura(THUNDERSHOCK));
    }

    /** TP-SL10-038 */
    @Test
    void arugalWhenFightingTwoShouldTurnThePlayerIntoAWorgenForAWhile() {
        Creature arugal = arugalFight();
        Creature body = helper(arugal);
        arugal.victim = body.guid;
        waitForCurse(p);
        assertTrue(lines().contains("Release your rage!"));
        assertEquals(1_234, client.valuesField(p.guid, UpdateFields.UNIT_FIELD_DISPLAYID));
        assertEquals(HOSTILE, client.valuesField(p.guid, UpdateFields.UNIT_FIELD_FACTIONTEMPLATE));
        assertFalse(inControl());
        assertEquals(body.guid, arugal.victim);
        client.clear();
        ticks(10_500);
        assertFalse(p.hasAura(CURSE));
        assertTrue(inControl());
        assertNotEquals(1_234, client.valuesField(p.guid, UpdateFields.UNIT_FIELD_DISPLAYID));
        assertNotEquals(HOSTILE, client.valuesField(p.guid, UpdateFields.UNIT_FIELD_FACTIONTEMPLATE));
    }

    /** TP-SL10-041 */
    @Test
    void arugalWhenCursingTheCompanionShouldTakeItOutOfTheFight() {
        Creature arugal = arugalFight();
        Creature body = helper(arugal);
        waitForCurse(body);
        assertEquals(1_234, client.valuesField(body.guid, UpdateFields.UNIT_FIELD_DISPLAYID));
        ticks(500);
        int health = arugal.health();
        ticks(5_000);
        assertFalse(body.inCombat);
        assertEquals(health, arugal.health());
        ticks(5_000);
        assertFalse(body.hasAura(CURSE));
        assertNotEquals(1_234, body.getInt(UpdateFields.UNIT_FIELD_DISPLAYID));
        assertNotEquals(HOSTILE, body.faction);
    }

    /** TP-SL10-039 */
    @Test
    void vincentWhenBeatenShouldGiveInInsteadOfDying() {
        enter();
        Creature vincent = one(4444);
        ticks(3_100);
        client.clear();
        vincent.setFaction(HOSTILE);
        ticks(1_000);
        assertFalse(vincent.inCombat, "he starts nothing");
        world.engage(vincent, p);
        ticks(100);
        assertEquals(Posture.UNIT_STAND_STATE_STAND, client.valuesField(vincent.guid, UpdateFields.UNIT_FIELD_BYTES_1) & 0xFF);
        vincent.setHealth(0);
        ticks(200);
        assertTrue(vincent.alive());
        assertTrue(lines().contains("Arrrgh!"));
        assertEquals(FRIENDLY, client.valuesField(vincent.guid, UpdateFields.UNIT_FIELD_FACTIONTEMPLATE));
        ticks(5_000);
        assertFalse(vincent.inCombat);
        assertEquals(STAND_DEAD, vincent.posture.standState());
    }

    /** TP-SL10-040 */
    @Test
    void captainShouldTakeTheWalkOfAnOrdinaryGuardOrStayAway() {
        enter();
        assertEquals(1, all(3872).size() + all(3854).size());
    }

    /** TP-SL10-042 */
    @Test
    void creatureWhenSummoningACompanionShouldBringAnEnemyAndNoPet() {
        world.objectMgr.creatures.put(3872, new CreatureTemplate(3872, "Captain", 100, FRIENDLY, 70, 3, 0, "", "", 0));
        world.spells.catalog.putTemplate(99_056, SpellEngine.EFFECT_SUMMON_PET, 0, 1, 0, 1, 1, 0f, 0, 0, 0, 60_000,
                0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 3872, 0, 0);
        enter();
        int before = all(3872).size();
        one(3914).setFaction(WORGEN);
        client.clear();
        world.sendEventAiCast(map(), one(3914), null, 99_056);
        assertEquals(before + 1, all(3872).size());
        Creature summoned = all(3872).stream().filter(c -> c.temporarySummon).findFirst().orElseThrow();
        assertTrue(client.sawCreateObject(summoned.guid));
        assertEquals(WORGEN, summoned.faction, "Spell::EffectSummonPet gives it the faction of its summoner");
        assertFalse(summoned.playerControlledPet);
    }

    private Creature arugalFight() {
        spell(VOID_BOLT, SpellEngine.EFFECT_SCHOOL_DAMAGE, 0, 5, 30f, 1_000, 0, 0);
        spell(THUNDERSHOCK, SpellEngine.EFFECT_APPLY_AURA, 12, 0, 0f, 0, 2_000, 0);
        world.spells.catalog.putTemplate(CURSE, SpellEngine.EFFECT_APPLY_AURA, 6, 5, 0, 0, 0, 30f, 0, 0, 0, 10_000,
                SpellEngine.EFFECT_APPLY_AURA, 56, 0, 0, 0, 0, 0, 0, 0, 0, 0, 7079, 0);
        for (int i = 0; i < SHADOW_PORT.length; i++) {
            spell(SHADOW_PORT[i], SpellEngine.EFFECT_TELEPORT_UNITS, 0, 0, 0f, 0, 0, 0);
            world.spells.rules.destinations.put(SHADOW_PORT[i],
                    new SpellDestinations.Place(33, X + 10 * i, Y + 12, Z, 0f));
        }
        npc(139, 4275, HOSTILE, "boss_arugal", 20);
        enter();
        Creature arugal = one(4275);
        arugal.setInt(UpdateFields.UNIT_FIELD_MAXHEALTH, 1_000_000);
        arugal.setHealth(1_000_000);
        client.clear();
        return arugal;
    }

    /** A companion that fights along; the player does nothing. */
    private Creature helper(Creature arugal) {
        world.characters.create(ACC.id(), "Helper", 1, 1, 0, 1, 1, 1, 1, 0, world.objectMgr);
        world.objectMgr.creatures.put(7079, new CreatureTemplate(7079, "Worgen", 1_234, HOSTILE, 100, 3, 0, "", "", 0));
        world.companions.summon(world, p, "Helper");
        Creature body = p.companion.worldBody();
        body.setInt(UpdateFields.UNIT_FIELD_MAXHEALTH, 1_000_000);
        body.setHealth(1_000_000);
        world.engage(arugal, p);
        arugal.threatManager.add(body, 100f);
        arugal.threatManager.add(p, 100f);
        client.clear();
        return body;
    }

    private void waitForCurse(Unit who) {
        for (int i = 0; i < 700 && !who.hasAura(CURSE); i++) {
            p.setHealth(100_000);
            ticks(50);
        }
        assertTrue(who.hasAura(CURSE));
    }

    private boolean inControl() {
        byte[] control = client.payload(Opcodes.SMSG_CLIENT_CONTROL_UPDATE);
        return control[control.length - 1] == 1;
    }

    private void spell(int id, int effect, int aura, int points, float range, int castMs, int durationMs, int misc) {
        world.spells.catalog.putTemplate(id, effect, aura, 5, 0, points, points, range, castMs, 0, 0, durationMs,
                0, 0, 0, 0, 0, 0, 0, 0, 0, 0, misc, 0, 0);
    }

    /** Each prisoner walks one yard from point to point. */
    private static List<WaypointNode> path(int points) {
        List<WaypointNode> out = new ArrayList<>();
        for (int i = 1; i <= points; i++) {
            out.add(new WaypointNode(X + 3, Y + 2 * i, Z, Float.NaN, 0, 0));
        }
        return out;
    }

    private void askForDoor(Creature prisoner) {
        p.relocate(prisoner.x, prisoner.y + 1, prisoner.z, 0f);
        client.clear();
        client.gossipHello(world, prisoner.guid);
        assertTrue(offersDoor());
        WowBuffer menu = new WowBuffer(client.payload(Opcodes.SMSG_GOSSIP_MESSAGE));
        menu.getU64();
        int id = menu.getU32();
        client.clear();
        client.gossipSelect(world, prisoner.guid, id, 0);
    }

    private boolean offersDoor() {
        return client.saw(Opcodes.SMSG_GOSSIP_MESSAGE)
                && new String(client.payload(Opcodes.SMSG_GOSSIP_MESSAGE), java.nio.charset.StandardCharsets.ISO_8859_1)
                .contains("Please unlock the courtyard door.");
    }

    private void template(int entry, int faction, String script) {
        int npcFlags = entry == 3850 || entry == 3849 ? 1 : 0;
        world.objectMgr.creatures.put(entry,
                new CreatureTemplate(entry, "Keep " + entry, 100, faction, 100, 3, npcFlags, script, "", 0));
    }

    private void npc(int guid, int entry, int faction, String script, float away) {
        template(entry, faction, script);
        world.objectMgr.spawns.add(new Spawn(GUIDS + guid, entry, 33, X + away, Y, Z, 0f));
    }

    /** One of the four in front of Nandos, who are on the roof. */
    private void wolf(int guid, int entry) {
        template(entry, FRIENDLY, "");
        world.objectMgr.spawns.add(new Spawn(GUIDS + guid, entry, 33, -170f, 2180f, 152f, 0f));
    }

    private void door(int guid, int entry) {
        GameObjectTemplate t = new GameObjectTemplate(entry, entry == 18973 ? GameObjectUse.TYPE_GOOBER
                : GameObjectUse.TYPE_DOOR, 1, "Object", "", "", "", new int[24], 1f, 0);
        world.objectMgr.gameObjects.put(entry, t);
        world.objectMgr.goSpawns.add(new Spawn(GUIDS + guid, entry, 33, X, Y + 26, Z, 0f, 0f, 0f, 0f, 1f));
    }

    private void enter() {
        client.areaTrigger(world, ENTER);
        client.worldportAck(world);
        assertEquals(33, p.mapId);
        assertNotEquals(0, p.instanceId);
    }

    private void leaveAndReturn() {
        Teleports.teleport(world, p, 0, -233f, 1567f, 76f, 0f);
        client.worldportAck(world);
        assertEquals(0, p.mapId);
        enter();
    }

    private GameMap map() {
        return world.map(33, p.instanceId);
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
