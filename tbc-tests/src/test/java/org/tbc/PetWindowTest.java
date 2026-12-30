package org.tbc;

import org.junit.jupiter.api.Test;
import org.tbc.common.DbPool;
import org.tbc.common.WowBuffer;
import org.tbc.world.content.CreatureTemplate;
import org.tbc.world.entity.Creature;
import org.tbc.world.entity.Pet;
import org.tbc.world.entity.Player;
import org.tbc.world.net.wow8606.Opcodes;
import org.tbc.world.net.wow8606.UpdateFields;
import org.tbc.world.spell.SpellEngine;
import org.tbc.world.world.StockPets;
import org.tbc.world.world.World;

import java.sql.Connection;
import java.sql.Statement;
import java.util.List;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** TP-SL34-634 to 637, 669, 670 and 673: what client 8606 needs before it can draw the window of a pet. It crashes without. */
class PetWindowTest extends NpcScriptFixture {
    private static final int IMP = 416;
    private static final int FELHUNTER = 417;
    private static final int UNKNOWN_DEMON = 99_710;
    private static final int TREANT = 99_711;
    private static final int SUMMON = 74_000;
    private static final int CALL_TREANT = 74_010;
    private static final int WARLOCK = 9;
    private static final int ORC = 2;
    private static final int FEMALE = 1;

    /** TP-SL34-634: the tables for hit and critical strikes start at class 1; class 0 is crash 006ED9FF. */
    @Test
    void whateverBelongsToThePlayerHasAClass() {
        p.clazz = WARLOCK;
        world.objectMgr.models.unitClasses.put(IMP, Player.CLASS_MAGE);
        world.objectMgr.models.unitClasses.put(FELHUNTER, Player.CLASS_PALADIN);
        assertEquals(Player.CLASS_MAGE, classOf(summon(IMP)));
        assertEquals(Player.CLASS_PALADIN, classOf(summon(FELHUNTER)));
        assertEquals(Player.CLASS_WARRIOR, classOf(summon(UNKNOWN_DEMON)), "a template without a class");
        world.objectMgr.creatures.put(TREANT, new CreatureTemplate(TREANT, "Treant", 1, MONSTER, 40, 1, 0, "", "", 0));
        world.spells.catalog.putTemplate(CALL_TREANT, SpellEngine.EFFECT_SUMMON, 0, 8, 0, 1, 1, 0f, 0, 0, 0, 30_000,
                0, 0, 0, 0, 0, 0, 0, 0, 0, 0, TREANT, 0, 0);
        p.spells.add(CALL_TREANT);
        client.castSpell(world, CALL_TREANT, 1, p.guid);
        companion(Player.CLASS_HUNTER);
        List<Creature> mine = map.creatures.values().stream()
                .filter(c -> c.getGuid(UpdateFields.UNIT_FIELD_CREATEDBY) == p.guid || c.playerControlledPet).toList();
        assertTrue(mine.stream().anyMatch(c -> c.entry == TREANT), "a guardian");
        assertEquals(Player.CLASS_HUNTER, classOf(p.companion.worldBody()));
        mine.forEach(c -> assertTrue(classOf(c) > 0, c.name));
    }

    /** TP-SL34-634 */
    @Test
    void aPetThatComesBackAfterALoginHasAClass() {
        p.clazz = WARLOCK;
        summon(IMP);
        long guid = p.guid;
        client.session().logout(world, true);
        client.login(world, guid);
        p = client.session().player();
        map = world.map(p.mapId, p.instanceId);
        StockPets.attend(world, p);
        assertTrue(classOf(map.creatures.get(p.pet.guid)) > 0);
    }

    /** TP-SL34-635: with half a GUID the client takes the companion for a player without a race, crash 0055DD41. */
    @Test
    void theClientGetsTheWholeGuidOfACompanion() {
        companion(Player.CLASS_WARRIOR);
        long body = p.companion.worldBody().guid;
        assertEquals((int) body, client.valuesField(p.guid, UpdateFields.UNIT_FIELD_SUMMON));
        assertEquals((int) (body >>> 32), client.valuesField(p.guid, UpdateFields.UNIT_FIELD_SUMMON + 1));
        world.companions.dismiss(world, p);
        assertEquals(0, client.valuesField(p.guid, UpdateFields.UNIT_FIELD_SUMMON));
        assertEquals(0, client.valuesField(p.guid, UpdateFields.UNIT_FIELD_SUMMON + 1));
    }

    /** TP-SL34-636 */
    @Test
    void theServerDoesNotMakeUpAPersonForAnUnknownGuid() {
        client.clear();
        client.nameQuery(world, 0x7D00237DL);
        client.nameQuery(world, 0xF14000237D00237DL);
        assertFalse(client.saw(Opcodes.SMSG_NAME_QUERY_RESPONSE));
    }

    /** TP-SL34-637: a name in the friends list or in old mail is known, with its race. */
    @Test
    void theNameOfSomeoneWhoIsNotOnlineComesFromTheDatabase() throws Exception {
        try (DbPool chars = new DbPool("jdbc:h2:mem:names_" + UUID.randomUUID().toString().replace("-", "")
                + ";MODE=MySQL;DB_CLOSE_DELAY=-1", "sa", "", "name-test")) {
            try (Connection c = chars.get(); Statement st = c.createStatement()) {
                st.execute("CREATE TABLE characters (guid INT PRIMARY KEY, account INT, name VARCHAR(12), race INT, "
                        + "class INT, gender INT, level INT, deleteDate BIGINT)");
                st.execute("INSERT INTO characters VALUES (40, 8, 'Sleeper', 2, 9, 1, 12, NULL)");
            }
            world = new World(null, null, null, chars);
            client = enter(ACC, "Asker", 1);
            client.clear();
            client.nameQuery(world, 40);
            WowBuffer b = new WowBuffer(client.payload(Opcodes.SMSG_NAME_QUERY_RESPONSE));
            assertEquals(40, b.getU64());
            assertEquals("Sleeper", b.getCString());
            b.getU8();
            assertEquals(ORC, b.getU32());
            assertEquals(FEMALE, b.getU32());
            assertEquals(WARLOCK, b.getU32());
        }
    }

    /** TP-SL34-669: without a name the client writes "Unknown" and asks again every second. */
    @Test
    void aDemonGetsANameOfItsOwnAndKeepsIt() {
        p.clazz = WARLOCK;
        world.objectMgr.models.petNames.put(IMP, false, "Zig");
        world.objectMgr.models.petNames.put(IMP, true, "tik");
        Creature imp = summon(IMP);
        assertEquals("Zigtik", nameOf(imp));
        assertEquals("Zigtik", imp.name, "in the combat log and for somebody else");
        world.objectMgr.models.petNames.put(IMP, false, "Bel");
        assertEquals("Demon", nameOf(summon(FELHUNTER)), "no halves: the name of its kind");
        assertEquals("Zigtik", nameOf(summon(IMP)));
        long guid = p.guid;
        client.session().logout(world, true);
        client.login(world, guid);
        p = client.session().player();
        map = world.map(p.mapId, p.instanceId);
        StockPets.attend(world, p);
        assertEquals("Zigtik", nameOf(map.creatures.get(p.pet.guid)));
    }

    /** TP-SL34-670: demons that were saved before they got names. */
    @Test
    void aDemonThatWasSavedWithoutANameGetsOne() {
        p.clazz = WARLOCK;
        Pet old = new Pet();
        old.entry = IMP;
        old.name = "";
        p.demons.put(IMP, old);
        assertEquals("Demon", nameOf(summon(IMP)));
    }

    /** TP-SL34-673: the name that its hunter gave it, with a time that the client has not seen before. */
    @Test
    void aSavedBeastComesBackUnderItsOwnName() {
        p.clazz = Player.CLASS_HUNTER;
        Pet cat = new Pet();
        cat.entry = TREANT;
        cat.petType = Pet.HUNTER_PET;
        cat.level = 1;
        cat.name = "Mittens";
        p.pet = cat;
        world.spells.catalog.putTemplate(SUMMON, SpellEngine.EFFECT_SUMMON_PET, 0, 1, 0, 0, 0, 0f, 0, 0, 0, 0,
                0, 0, 0, 0, 0, 0, 0, 0, 0, 0);
        p.spells.add(SUMMON);
        client.castSpell(world, SUMMON, 1, p.guid);
        assertEquals("Mittens", nameOf(map.creatures.get(cat.guid)));
    }

    /** What the client is told when it asks as it does: with the number and the time from the fields of the pet. */
    private String nameOf(Creature pet) {
        int number = pet.getInt(UpdateFields.UNIT_FIELD_PETNUMBER);
        client.clear();
        WowBuffer query = new WowBuffer(12);
        query.putU32(number);
        query.putU64(pet.guid);
        client.session().handle(world, Opcodes.CMSG_PET_NAME_QUERY, query.array());
        WowBuffer b = new WowBuffer(client.payload(Opcodes.SMSG_PET_NAME_QUERY_RESPONSE));
        assertEquals(number, b.getU32());
        String name = b.getCString();
        int time = pet.getInt(UpdateFields.UNIT_FIELD_PET_NAME_TIMESTAMP);
        assertTrue(time > 0, "a new time, or the client uses a name it remembers from before a restart");
        assertEquals(time, b.getU32());
        return name;
    }

    private static int classOf(Creature c) {
        assertNotNull(c);
        return c.getInt(UpdateFields.UNIT_FIELD_BYTES_0) >>> 8 & 0xFF;
    }

    private Creature summon(int demon) {
        if (demon != UNKNOWN_DEMON) {
            world.objectMgr.creatures.put(demon, new CreatureTemplate(demon, "Demon", 1, MONSTER, 40, 1, 0, "", "", 0));
        }
        int spell = SUMMON + demon % 10;
        world.spells.catalog.putTemplate(spell, SpellEngine.EFFECT_SUMMON_PET, 0, 32, 0, 0, 0, 0f, 0, 0, 0, 0,
                0, 0, 0, 0, 0, 0, 0, 0, 0, 0, demon, 0, 0);
        p.spells.add(spell);
        client.castSpell(world, spell, 1, p.guid);
        assertEquals(demon, p.pet.entry);
        return map.creatures.get(p.pet.guid);
    }

    private void companion(int clazz) {
        Player alt = world.characters.create(client.session().account().id(), "Helper", 1, clazz, 0, 1, 1, 1, 1, 0,
                world.objectMgr);
        world.characters.save(alt);
        client.clear();
        world.companions.summon(world, p, "Helper");
    }
}
