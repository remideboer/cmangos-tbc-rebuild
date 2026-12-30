package org.tbc;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.sql.Connection;
import java.sql.SQLException;
import java.sql.Statement;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

import org.junit.jupiter.api.Test;
import org.tbc.common.Conf;
import org.tbc.common.DbPool;
import org.tbc.world.content.CreatureTemplate;
import org.tbc.world.content.Spawn;
import org.tbc.world.entity.Creature;
import org.tbc.world.entity.Guid;
import org.tbc.world.net.wow8606.Opcodes;
import org.tbc.world.net.wow8606.UpdateFields;
import org.tbc.world.spell.AuraEngine;
import org.tbc.world.spell.SpellEngine;

/** TP-SL34-833 and 834: what a player next to it sees of a holiday that starts and ends. */
class WorldEventTest extends NpcScriptFixture {
    private static final int HOLIDAY = 902;
    private static final int GUARD = 61_001;
    private static final int GUEST = 61_002;
    private static final int FESTIVE_GUARD = 61_003;
    private static final int GUARD_GUID = 7_001;
    private static final int GUEST_GUID = 7_002;
    private static final int ABSENT_GUID = 7_003;
    private static final int HAT = 99_201;
    private static final int FESTIVE_MODEL = 15_732;

    private static final int WINTER_VEIL = 2;
    private int event = HOLIDAY;

    private void creature(int entry, int model) {
        world.objectMgr.creatures.put(entry, new CreatureTemplate(entry, "Actor " + entry, model, 35, 1000, 1, 0, "", "", 0));
    }

    private Spawn spawn(int guid, int entry, float away) {
        return new Spawn(guid, entry, p.mapId, p.x + away, p.y, p.z, 0f);
    }

    private static long guid(int low) {
        return Guid.HIGH_CREATURE | low;
    }

    /** A guard who changes and one who has the day off, and a guest who is only there on the holiday. */
    private void holiday(String look) throws SQLException {
        creature(GUARD, 5_446);
        creature(GUEST, 5_447);
        creature(FESTIVE_GUARD, 5_448);
        world.spells.catalog.putTemplate(HAT, SpellEngine.EFFECT_APPLY_AURA, AuraEngine.SPELL_AURA_MOD_RESISTANCE, 1, 0, 5, 5, 100f,
                0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0);
        world.spells.rules.noteDuration(HAT, 21);
        Spawn guard = spawn(GUARD_GUID, GUARD, 5);
        Spawn absent = spawn(ABSENT_GUID, GUARD, 7);
        world.objectMgr.spawns.addAll(List.of(guard, absent));
        for (Spawn s : List.of(guard, absent)) {
            map.add(world.objectMgr.spawnCreature(s, world.scripts));
        }
        map.spawnsPlaced = true;
        world.objectMgr.eventCreatures.put(event, new ArrayList<>(List.of(spawn(GUEST_GUID, GUEST, 6))));
        world.objectMgr.eventCreatures.put(-event, new ArrayList<>(List.of(absent)));
        DbPool db = new DbPool("jdbc:h2:mem:" + UUID.randomUUID().toString().replace("-", "") + ";MODE=MySQL;DB_CLOSE_DELAY=-1",
                "sa", "", "events");
        try (Connection c = db.get(); Statement st = c.createStatement()) {
            st.execute("CREATE TABLE game_event (entry INT, schedule_type INT, occurence INT, length INT, linkedTo INT, EventGroup INT, description VARCHAR(50))");
            st.execute("CREATE TABLE game_event_time (entry INT, start_time DATETIME, end_time DATETIME)");
            st.execute("CREATE TABLE game_event_creature_data (event INT, guid INT, entry_id INT, modelid INT, equipment_id INT, spell_start INT)");
            st.execute("INSERT INTO game_event VALUES (" + event + ", 1, 2880, 1440, 0, 0, 'Feast'), (903, 1, 60, 60, " + event + ", 0, 'Fire'), (904, 1, 2880, 1440, 0, 0, 'Faire')");
            st.execute("INSERT INTO game_event_time VALUES (" + event + ", CURRENT_DATE, DATEADD(YEAR, 5, CURRENT_DATE)), "
                    + "(903, CURRENT_DATE, DATEADD(YEAR, 5, CURRENT_DATE)), (904, CURRENT_DATE, DATEADD(YEAR, 5, CURRENT_DATE))");
            st.execute("INSERT INTO game_event_creature_data VALUES (" + event + ", " + GUARD_GUID + ", " + look + ")");
        }
        world.events.load(db);
        db.close();
        run(1_000);
    }

    private Creature guard() {
        return map.creatures.get(guid(GUARD_GUID));
    }

    private void dayPasses() {
        world.advanceMs(24 * 3_600_000L);
        run(61_000);
    }

    /** TP-SL34-833: the guest comes, the other guard goes, and the day after it is as before. */
    @Test
    void guestsComeAndGoWithTheHoliday() throws Exception {
        client.clear();
        holiday("0, 0, 0, 0");
        run(61_000);
        assertTrue(world.events.isActive(HOLIDAY));
        assertTrue(world.events.isActive(903), "what belongs to the holiday runs along");
        assertTrue(client.sawCreateObject(guid(GUEST_GUID)));
        assertFalse(map.creatures.containsKey(guid(ABSENT_GUID)));
        assertFalse(client.session().hasSeen(guid(ABSENT_GUID)), "gone from the client as well");

        client.clear();
        dayPasses();
        assertFalse(world.events.isActive(HOLIDAY));
        assertFalse(world.events.isActive(903));
        assertFalse(map.creatures.containsKey(guid(GUEST_GUID)));
        assertFalse(client.session().hasSeen(guid(GUEST_GUID)));
        assertTrue(client.sawCreateObject(guid(ABSENT_GUID)));
    }

    /** TP-SL34-835: by hand it stays as it was said, whatever the day is. */
    @Test
    void aHolidayCanBeStartedAndStoppedByHand() throws Exception {
        holiday("0, 0, 0, 0");
        run(61_000);
        client.say(world, ".holiday stop " + HOLIDAY);
        assertFalse(client.session().hasSeen(guid(GUEST_GUID)));
        run(61_000);
        assertFalse(world.events.isActive(HOLIDAY));

        dayPasses();
        client.clear();
        client.say(world, ".holiday start " + HOLIDAY);
        assertTrue(client.sawCreateObject(guid(GUEST_GUID)));
        run(61_000);
        assertTrue(world.events.isActive(HOLIDAY));
        assertTrue(answer(".holiday list").contains(HOLIDAY + " Feast"));
        assertTrue(answer(".holiday start 12345").contains("Usage"));
        p.gmLevel = 0;
        assertTrue(answer(".holiday stop " + HOLIDAY).contains("access"));
        assertTrue(world.events.isActive(HOLIDAY));
    }

    /** TP-SL34-840: without holidays Winter Veil stays away, with what is linked to it; other events go on. */
    @Test
    void holidaysCanBeSwitchedOff() throws Exception {
        event = WINTER_VEIL;
        world.events.configure(settings("Holidays.Enable = 0"));
        holiday("0, 0, 0, 0");
        run(61_000);
        assertFalse(world.events.isActive(WINTER_VEIL));
        assertFalse(world.events.isActive(903));
        assertFalse(client.session().hasSeen(guid(GUEST_GUID)));
        assertTrue(world.events.isActive(904), "not a holiday");
        client.say(world, ".holiday start " + WINTER_VEIL);
        run(61_000);
        assertTrue(client.session().hasSeen(guid(GUEST_GUID)), "by hand it still comes");
    }

    /** TP-SL34-840: without the setting they are on. */
    @Test
    void holidaysAreOnByDefault() throws Exception {
        event = WINTER_VEIL;
        world.events.configure(settings(""));
        holiday("0, 0, 0, 0");
        run(61_000);
        assertTrue(world.events.isActive(WINTER_VEIL));
        assertTrue(client.session().hasSeen(guid(GUEST_GUID)));
    }

    private static Conf settings(String line) throws java.io.IOException {
        java.nio.file.Path file = java.nio.file.Files.createTempFile("holidays", ".conf");
        java.nio.file.Files.writeString(file, line + "\n");
        Conf conf = Conf.load(file, null);
        java.nio.file.Files.delete(file);
        return conf;
    }

    private String answer(String command) {
        client.clear();
        client.say(world, command);
        return new String(client.payload(Opcodes.SMSG_MESSAGECHAT), java.nio.charset.StandardCharsets.UTF_8);
    }

    /** TP-SL34-834: a hat for as long as the holiday lasts. */
    @Test
    void aGuardWearsAHatForTheHoliday() throws Exception {
        holiday("0, 0, 0, " + HAT);
        run(61_000);
        assertTrue(guard().hasAura(HAT));
        assertTrue(guard().wears(HAT), "a guard that comes back from the dead puts it on again");
        dayPasses();
        assertFalse(guard().hasAura(HAT));
        assertTrue(guard().spawnCasts.isEmpty());
    }

    /** TP-SL34-834: another look, and the own one again afterwards. */
    @Test
    void aGuardLooksDifferentOnTheHoliday() throws Exception {
        holiday("0, " + FESTIVE_MODEL + ", 0, 0");
        run(61_000);
        assertEquals(FESTIVE_MODEL, guard().getInt(UpdateFields.UNIT_FIELD_DISPLAYID));
        guard().restoreAfterScripts();
        assertEquals(FESTIVE_MODEL, guard().getInt(UpdateFields.UNIT_FIELD_DISPLAYID));
        dayPasses();
        assertEquals(5_446, guard().getInt(UpdateFields.UNIT_FIELD_DISPLAYID));
        assertEquals(GUARD, guard().entry);
    }

    /** TP-SL34-834: somebody else for the day, such as a dancing guard, under the same guid. */
    @Test
    void aGuardIsSomebodyElseOnTheHoliday() throws Exception {
        holiday(FESTIVE_GUARD + ", 0, 0, 0");
        run(61_000);
        assertEquals(FESTIVE_GUARD, guard().entry);
        assertEquals(FESTIVE_GUARD, guard().spawnEntry);
        dayPasses();
        assertEquals(GUARD, guard().entry);
        assertEquals(GUARD, guard().spawnEntry);
    }
}
