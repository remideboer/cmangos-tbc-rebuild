package org.tbc;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.tbc.bdd.WowClientDouble;
import org.tbc.common.WowBuffer;
import org.tbc.world.companion.Companion;
import org.tbc.world.content.GameObjectTemplate;
import org.tbc.world.content.ItemTemplate;
import org.tbc.world.entity.Creature;
import org.tbc.world.entity.GameObject;
import org.tbc.world.entity.Group;
import org.tbc.world.entity.Guid;
import org.tbc.world.entity.Player;
import org.tbc.world.net.wow8606.Opcodes;
import org.tbc.world.net.wow8606.UpdateFields;
import org.tbc.world.spell.GameObjectUse;
import org.tbc.world.spell.Rituals;
import org.tbc.world.spell.SpellEngine;
import org.tbc.world.world.Account;
import org.tbc.world.world.Teleports;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** TP-SL34-980 to 989: rituals that take several people, with companions as helpers. */
class RitualTest extends NpcScriptFixture {
    private static final Account FRIEND = new Account(2, "FRIEND", new byte[40], 3, 1, "Win", "x86");
    private static final int IS_CHANNELED = 0x4;
    private static final int BY_MOVEMENT = 0x8;
    private static final int LASTS_MS = 60_000;
    /** The next companion comes within this time. */
    private static final int A_HELPER = 1_600;
    private static final int SOULS = 29893;
    private static final int SOUL_PORTAL = 181622;
    private static final int CREATE_WELL = 29886;
    private static final int WELL = 181621;
    private static final int BIG_WELL = 183511;
    private static final int TALENT = 18693;
    private static final int MAKE_STONE = 34130;
    private static final int STONE = 22103;
    private static final int CHARGES = 3;
    private static final int SUMMONING = 698;
    private static final int SUMMONING_CHANNEL = 46546;
    private static final int SUMMONING_PORTAL = 36727;
    private static final int HELP_POSE = 32929;
    private static final int ASK = 7720;
    private static final int STONE_SUMMON = 23598;
    private static final int STONE_PORTAL = 179944;
    private static final int MEETING_STONE = 178824;
    private static final int ALTAR = 175706;
    private static final int ALTAR_POSE = 16532;
    private static final int WAKE = 16533;
    private static final int KALIMDOR = 1;

    @BeforeEach
    void setUp() {
        for (String name : List.of("Helper", "Second")) {
            world.characters.save(world.characters.create(ACC.id(), name, 1, 1, 0, 1, 1, 1, 1, 0, world.objectMgr));
        }
        world.addSession(client.session());
        object(SOUL_PORTAL, Rituals.TYPE_RITUAL, 3, CREATE_WELL, 0, 0, 0, 1, 1, 0);
        object(WELL, GameObjectUse.TYPE_SPELLCASTER, MAKE_STONE, CHARGES, 1);
        object(BIG_WELL, GameObjectUse.TYPE_SPELLCASTER, MAKE_STONE, CHARGES, 1);
        object(SUMMONING_PORTAL, Rituals.TYPE_RITUAL, 3, ASK, HELP_POSE, 0, 0, 1, 1, 1);
        object(STONE_PORTAL, Rituals.TYPE_RITUAL, 2, ASK, HELP_POSE, 0, 1, 1, 1, 0);
        object(MEETING_STONE, Rituals.TYPE_MEETING_STONE, 1, 70, 0);
        object(ALTAR, Rituals.TYPE_RITUAL, 3, WAKE, ALTAR_POSE, 1, 0, 0, 1, 0);
        channel(SOULS, SpellEngine.EFFECT_TRANS_DOOR, SOUL_PORTAL);
        channel(SUMMONING_CHANNEL, SpellEngine.EFFECT_TRANS_DOOR, SUMMONING_PORTAL);
        channel(STONE_SUMMON, SpellEngine.EFFECT_TRANS_DOOR, STONE_PORTAL);
        channel(HELP_POSE, SpellEngine.EFFECT_APPLY_AURA, 0);
        channel(ALTAR_POSE, SpellEngine.EFFECT_APPLY_AURA, 0);
        put(SUMMONING, SpellEngine.EFFECT_TRIGGER_SPELL_2, SUMMONING_CHANNEL, 0, 0);
        world.spells.rules.noteChannel(SUMMONING, IS_CHANNELED);
        put(CREATE_WELL, SpellEngine.EFFECT_TRANS_DOOR, WELL, 0, LASTS_MS);
        put(MAKE_STONE, SpellEngine.EFFECT_CREATE_ITEM, STONE, 1, 0);
        put(ASK, SpellEngine.EFFECT_SUMMON_PLAYER, 0, 0, 0);
        put(WAKE, SpellEngine.EFFECT_SEND_EVENT, 4_884, 0, 0);
        ItemTemplate stone = new ItemTemplate();
        stone.entry = STONE;
        stone.name = "Master Healthstone";
        stone.stackable = 1;
        stone.maxCount = 1;
        world.objectMgr.items.put(STONE, stone);
        p.spells.addAll(List.of(SOULS, SUMMONING));
    }

    private void object(int entry, int type, int... data) {
        world.objectMgr.gameObjects.put(entry, new GameObjectTemplate(entry, type, 100, "Object " + entry, "", "", "",
                data, 1f));
    }

    private void put(int spell, int effect, int misc, int amount, int lastsMs) {
        world.spells.catalog.putTemplate(spell, effect, 0, 1, 0, amount, amount, 100f, 0, 0, 0, lastsMs,
                0, 0, 0, 0, 0, 0, 0, 0, 0, 0, misc, 0, 0);
    }

    private void channel(int spell, int effect, int misc) {
        put(spell, effect, misc, 0, LASTS_MS);
        world.spells.rules.noteChannel(spell, IS_CHANNELED);
        world.spells.rules.channels.put(spell, BY_MOVEMENT, 0);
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

    private WowClientDouble friend(boolean grouped) {
        WowClientDouble other = enter(FRIEND, "Friend", 1);
        Player who = other.session().player();
        map.remove(who);
        who.relocate(p.x + 2, p.y, p.z, 0);
        map.add(who);
        world.addSession(other.session());
        if (grouped) {
            Group group = new Group();
            group.leaderGuid = p.guid;
            group.members.addAll(List.of(p, who));
            p.group = group;
            who.group = group;
        }
        return other;
    }

    private GameObject standing(int entry) {
        return map.gameObjects.values().stream().filter(o -> o.entry == entry).findFirst().orElse(null);
    }

    private GameObject placed(int entry) {
        GameObject go = new GameObject();
        go.entry = entry;
        go.type = world.objectMgr.gameObjects.get(entry).type;
        go.guid = Guid.HIGH_GAMEOBJECT | 77_001;
        go.relocate(p.x + 1, p.y, p.z, 0);
        map.add(go);
        return go;
    }

    private void click(WowClientDouble who, GameObject go) {
        WowBuffer use = new WowBuffer(8);
        use.putU64(go.guid);
        who.handle(world, Opcodes.CMSG_GAMEOBJ_USE, use.array());
    }

    private static int channeled(Creature body) {
        return body.getInt(UpdateFields.UNIT_CHANNEL_SPELL);
    }

    private static long channelObject(org.tbc.world.entity.Unit unit) {
        return unit.getGuid(UpdateFields.UNIT_FIELD_CHANNEL_OBJECT);
    }

    /** TP-SL34-980. */
    @Test
    void twoCompanionsHelpTheWarlock() {
        Creature first = companion("Helper").worldBody();
        Creature second = companion("Second").worldBody();
        client.clear();

        client.castSpell(world, SOULS, 1, p.guid);
        GameObject portal = standing(SOUL_PORTAL);
        assertNotNull(portal, "the portal stands");
        assertEquals(p.x, portal.x, "where the warlock stands");
        assertTrue(client.saw(Opcodes.MSG_CHANNEL_START));
        assertEquals(portal.guid, channelObject(p));

        run(A_HELPER);
        assertEquals(SOULS, channeled(first), "the first one helps");
        assertEquals(portal.guid, channelObject(first));
        assertEquals(0, channeled(second), "the second one comes after it");
        assertNull(standing(WELL));

        client.clear();
        run(A_HELPER);
        assertNotNull(standing(WELL), "three take part: the well is there");
        assertNull(standing(SOUL_PORTAL), "and the portal is gone");
        assertEquals(portal.guid, new WowBuffer(client.payload(Opcodes.SMSG_DESTROY_OBJECT)).getU64());
        assertFalse(p.channeling);
        assertTrue(client.saw(Opcodes.MSG_CHANNEL_UPDATE), "the channel bar of the warlock goes");
        assertEquals(0, channeled(first));
        assertEquals(0L, channelObject(first));
    }

    /** TP-SL34-981. */
    @Test
    void oneCompanionIsNotEnough() {
        Creature body = companion("Helper").worldBody();

        client.castSpell(world, SOULS, 1, p.guid);
        run(LASTS_MS - 1_000);
        assertNull(standing(WELL));
        assertNotNull(standing(SOUL_PORTAL), "it waits for one more");
        run(1_500);

        assertNull(standing(SOUL_PORTAL), "nobody came");
        assertNull(standing(WELL));
        assertEquals(0, channeled(body));
    }

    /** TP-SL34-982. */
    @Test
    void aStepOfTheWarlockClosesThePortal() {
        Creature body = companion("Helper").worldBody();
        client.castSpell(world, SOULS, 1, p.guid);
        run(A_HELPER);

        client.heartbeat(world, p.x + 1, p.y, p.z, p.o);
        run(100);

        assertNull(standing(SOUL_PORTAL));
        assertEquals(0, channeled(body), "the companion stops as well");
        assertFalse(world.spells.rules.rituals.holds(body));
    }

    /** TP-SL34-983. */
    @Test
    void aCompanionStaysAtThePortalUntilItHasToFight() {
        Companion helper = companion("Helper");
        Creature body = helper.worldBody();
        client.castSpell(world, SOULS, 1, p.guid);
        run(A_HELPER);
        float x = body.x;
        run(5_000);
        assertEquals(x, body.x, "it does not walk about");

        Creature foe = npc(MONSTER, 5f);
        foe.victim = p.guid;
        run(500);

        assertTrue(body.inCombat, "it defends the warlock");
        assertEquals(0, channeled(body));
        assertNotNull(standing(SOUL_PORTAL), "the warlock goes on");
    }

    /** TP-SL34-984. */
    @Test
    void aFriendHelpsWithAClickAndAStrangerDoesNot() {
        companion("Helper");
        WowClientDouble other = friend(false);
        client.castSpell(world, SOULS, 1, p.guid);
        GameObject portal = standing(SOUL_PORTAL);
        run(A_HELPER);
        other.session().player().selection = p.guid;

        click(other, portal);
        assertNull(standing(WELL), "a stranger does not count");
        assertFalse(client.saw(Opcodes.SMSG_DUEL_REQUESTED), "nor challenges the selected player");
        click(client, portal);
        assertNull(standing(WELL), "and the warlock counts once");

        Group group = new Group();
        group.members.addAll(List.of(p, other.session().player()));
        p.group = group;
        other.session().player().group = group;
        click(other, portal);

        assertNotNull(standing(WELL));
        assertFalse(other.session().player().channeling);
    }

    /** TP-SL34-985. */
    @Test
    void ritualOfSummoningAsksTheFriendAndBringsHim() {
        companion("Helper");
        companion("Second");
        WowClientDouble other = friend(true);
        Player far = other.session().player();
        Teleports.teleport(world, far, KALIMDOR, 10, 20, 30, 0);
        far.teleportPending = false;
        p.selection = far.guid;

        client.castSpell(world, SUMMONING, 1, 0);
        GameObject portal = standing(SUMMONING_PORTAL);
        assertNotNull(portal);
        assertTrue(p.channeling, "the second spell is the channel");
        assertEquals(SUMMONING_CHANNEL, p.getInt(UpdateFields.UNIT_CHANNEL_SPELL));
        run(A_HELPER);
        assertEquals(HELP_POSE, channeled(p.companions[0].worldBody()), "a helper has a pose of its own");
        // Another selection during the ritual changes nothing.
        p.selection = 0;
        run(A_HELPER);

        WowBuffer ask = new WowBuffer(other.payload(Opcodes.SMSG_SUMMON_REQUEST));
        assertEquals(p.guid, ask.getU64());
        ask.getU32();
        assertEquals(120_000, ask.getU32());
        run(60_000);
        WowBuffer yes = new WowBuffer(9);
        yes.putU64(p.guid);
        yes.putU8(1);
        other.handle(world, Opcodes.CMSG_SUMMON_RESPONSE, yes.array());
        assertEquals(p.mapId, far.mapId);
        assertEquals(p.x, far.x, "beside the warlock, a minute later");
    }

    /** TP-SL34-986. */
    @Test
    void ritualOfSummoningNeedsAFriendInTheGroup() {
        WowClientDouble other = friend(false);
        p.selection = other.session().player().guid;

        client.castSpell(world, SUMMONING, 1, 0);

        assertEquals(SpellEngine.SPELL_FAILED_BAD_TARGETS, client.payload(Opcodes.SMSG_CAST_RESULT)[4] & 0xFF);
        assertNull(standing(SUMMONING_PORTAL));
    }

    /** TP-SL34-987. */
    @Test
    void aMeetingStoneTakesOneCompanion() {
        companion("Helper");
        WowClientDouble other = friend(true);
        GameObject stone = placed(MEETING_STONE);

        click(client, stone);
        assertNull(standing(STONE_PORTAL), "nobody is selected");

        p.selection = other.session().player().guid;
        click(client, stone);
        assertNotNull(standing(STONE_PORTAL));
        assertFalse(other.saw(Opcodes.SMSG_DUEL_REQUESTED));
        run(A_HELPER);

        assertTrue(other.saw(Opcodes.SMSG_SUMMON_REQUEST));
        assertNull(standing(STONE_PORTAL));
    }

    /** TP-SL34-988. */
    @Test
    void anAltarWorksWithCompanionsAndCanBeUsedAgain() {
        companion("Helper");
        companion("Second");
        GameObject altar = placed(ALTAR);

        for (int time = 0; time < 2; time++) {
            client.clear();
            click(client, altar);
            assertEquals(ALTAR_POSE, p.getInt(UpdateFields.UNIT_CHANNEL_SPELL));
            assertEquals(0, woken());
            run(2 * A_HELPER);
            assertEquals(1, woken(), "the altar did its work");
            assertFalse(p.channeling);
            assertEquals(altar, standing(ALTAR));
        }
        click(client, altar);
        client.heartbeat(world, p.x, p.y + 1, p.z, p.o);
        run(2 * A_HELPER);
        assertEquals(1, woken(), "who walks away starts over");
    }

    private long woken() {
        return packets(Opcodes.SMSG_SPELL_GO).stream().map(WowBuffer::new).filter(b -> {
            b.getPackedGuid();
            b.getPackedGuid();
            return b.getU32() == WAKE;
        }).count();
    }

    /** TP-SL34-989. */
    @Test
    void theWellGivesOneStoneEachUntilItIsEmpty() {
        p.spells.add(TALENT);
        companion("Helper");
        companion("Second");
        client.castSpell(world, SOULS, 1, p.guid);
        run(2 * A_HELPER);
        assertNull(standing(WELL));
        GameObject well = standing(BIG_WELL);
        assertNotNull(well, "the talent makes a better well");

        click(client, well);
        assertEquals(1, stones());
        for (int i = 0; i < CHARGES; i++) {
            click(client, well);
        }
        assertEquals(1, stones(), "one is the most that a player can carry");
        assertNotNull(standing(BIG_WELL), "a refused click takes nothing");

        for (int i = 1; i < CHARGES; i++) {
            p.items.values().removeIf(it -> it.entry == STONE);
            click(client, well);
            assertEquals(1, stones());
        }
        assertNull(standing(BIG_WELL), "the well is empty");
    }

    private long stones() {
        return p.items.values().stream().filter(it -> it.entry == STONE).count();
    }
}
