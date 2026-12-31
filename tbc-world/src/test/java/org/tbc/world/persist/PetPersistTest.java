package org.tbc.world.persist;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.tbc.world.entity.Pet;
import org.tbc.world.entity.Player;
import org.tbc.world.net.wow8606.UpdateFields;

import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.ResultSet;
import java.sql.Statement;
import java.util.List;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** TP-SL34-374: character_pet keeps the pet of a hunter and a warlock over a restart. */
class PetPersistTest {
    private static final int IMP = 416;
    private static final int VOIDWALKER = 1860;
    private static final int TORMENT = 3716;
    private static final int TIGER = 681;
    private static final int FIREBOLT = 3110;
    private static final int FIRE_SHIELD = 2947;
    private Connection db;

    @BeforeEach
    void table() throws Exception {
        db = DriverManager.getConnection("jdbc:h2:mem:pet_" + UUID.randomUUID().toString().replace("-", "")
                + ";MODE=MySQL", "sa", "");
        try (Statement st = db.createStatement()) {
            st.execute("CREATE TABLE character_pet (id INT PRIMARY KEY, entry INT, owner INT, modelid INT, "
                    + "CreatedBySpell INT, PetType INT, level INT, exp INT, Reactstate INT, loyaltypoints INT, "
                    + "loyalty INT, xpForNextLoyalty INT, trainpoint INT, name VARCHAR(100), renamed INT, slot INT, "
                    + "curhealth INT, curmana INT, curhappiness INT, savetime BIGINT, resettalents_cost INT, "
                    + "resettalents_time BIGINT, abdata VARCHAR(1000), teachspelldata VARCHAR(1000))");
            st.execute("CREATE TABLE characters (guid INT PRIMARY KEY, stable_slots INT DEFAULT 0)");
            st.execute("INSERT INTO characters (guid) VALUES (7), (8)");
            st.execute("CREATE TABLE pet_spell (guid INT, spell INT, active INT, PRIMARY KEY (guid, spell))");
        }
    }

    @AfterEach
    void close() throws Exception {
        db.close();
    }

    private static Player owner(int guid, int clazz) {
        Player p = new Player();
        p.guid = guid;
        p.clazz = clazz;
        return p;
    }

    private static Pet pet(Player p, int entry, int type) {
        Pet pet = new Pet();
        pet.entry = entry;
        pet.petType = type;
        pet.level = 36;
        pet.summoned = true;
        pet.savedHealth = 321;
        pet.savedPower = 45;
        p.pet = pet;
        return pet;
    }

    private Pet saveAndLoad(Player p) throws Exception {
        PetPersist.write(db, p, new SavedRows());
        Player again = owner((int) p.guid, p.clazz);
        PetPersist.load(db, again);
        return again.pet;
    }

    @Test
    void demonThatIsOutShouldComeBackWithItsBar() throws Exception {
        Player p = owner(7, Player.CLASS_WARLOCK);
        Pet imp = pet(p, IMP, Pet.SUMMON_PET);
        imp.actionBar[0] = 2 | 7 << 24;
        imp.actionBar[3] = FIREBOLT | 0xC1 << 24;
        imp.reactState = 0;
        imp.learnSpell(FIREBOLT);
        imp.learnSpell(FIRE_SHIELD);
        imp.experience = 77;
        Pet again = saveAndLoad(p);
        assertTrue(again.returns);
        assertFalse(again.summoned);
        assertEquals(IMP, again.entry);
        assertEquals(321, again.savedHealth);
        assertEquals(45, again.savedPower);
        assertEquals(List.of(FIRE_SHIELD, FIREBOLT), again.spells);
        assertEquals(77, again.experience);
        assertEquals(0, again.reactState);
        assertArrayEquals(imp.actionBar, again.actionBar);
    }

    /** TP-SL34-397 */
    @Test
    void everyDemonShouldKeepWhatItLearned() throws Exception {
        Player p = owner(7, Player.CLASS_WARLOCK);
        Pet voidwalker = pet(p, VOIDWALKER, Pet.SUMMON_PET);
        voidwalker.learnSpell(TORMENT);
        p.demons.put(VOIDWALKER, voidwalker);
        Pet imp = pet(p, IMP, Pet.SUMMON_PET);
        imp.learnSpell(FIRE_SHIELD);
        p.demons.put(IMP, imp);
        PetPersist.write(db, p, new SavedRows());
        PetPersist.write(db, p, new SavedRows());
        Player again = owner(7, Player.CLASS_WARLOCK);
        PetPersist.load(db, again);
        assertEquals(IMP, again.pet.entry);
        assertTrue(again.pet.returns);
        assertEquals(List.of(FIRE_SHIELD), again.demons.get(IMP).spells);
        assertEquals(List.of(TORMENT), again.demons.get(VOIDWALKER).spells);

        p.pet = null;
        PetPersist.write(db, p, new SavedRows());
        again = owner(7, Player.CLASS_WARLOCK);
        PetPersist.load(db, again);
        assertNull(again.pet, "dismissed, but not forgotten");
        assertEquals(2, again.demons.size());
    }

    @Test
    void dismissedOrDeadBeastShouldWaitForItsCall() throws Exception {
        Player p = owner(7, Player.CLASS_HUNTER);
        Pet tiger = pet(p, TIGER, Pet.HUNTER_PET);
        tiger.summoned = false;
        Pet again = saveAndLoad(p);
        assertTrue(again.alive);
        assertFalse(again.returns);

        tiger.summoned = true;
        tiger.alive = false;
        again = saveAndLoad(p);
        assertFalse(again.alive);
        assertFalse(again.returns);
    }

    @Test
    void petsOfTwoOwnersShouldNotTakeEachOthersRow() throws Exception {
        Player a = owner(7, Player.CLASS_HUNTER);
        pet(a, TIGER, Pet.HUNTER_PET).guid = 1;
        Player b = owner(8, Player.CLASS_HUNTER);
        pet(b, TIGER + 1, Pet.HUNTER_PET).guid = 1;
        assertEquals(TIGER, saveAndLoad(a).entry);
        assertEquals(TIGER + 1, saveAndLoad(b).entry);
        a.pet = null;
        assertNull(saveAndLoad(a));
        try (Statement st = db.createStatement(); ResultSet rs = st.executeQuery("SELECT owner FROM character_pet")) {
            assertTrue(rs.next());
            assertEquals(8, rs.getInt(1));
            assertFalse(rs.next());
        }
    }

    /** TP-SL34-553 */
    @Test
    void theStableAndWhatABeastThinksOfItsHunterShouldBeKept() throws Exception {
        Player p = owner(7, Player.CLASS_HUNTER);
        Pet out = pet(p, TIGER, Pet.HUNTER_PET);
        out.loyalty = 3;
        out.loyaltyPoints = 7_123;
        out.loyaltyXp = 456;
        out.trainingPoints = -12;
        out.unlearnCost = 5_000;
        out.unlearnSec = 1_700_000_000L;
        out.happiness = 400_000;
        p.stabled[1] = pet(owner(9, Player.CLASS_HUNTER), TIGER + 1, Pet.HUNTER_PET);
        p.stabled[1].learnSpell(FIREBOLT);
        PetPersist.write(db, p, new SavedRows());
        PetPersist.write(db, p, new SavedRows());
        try (Statement st = db.createStatement()) {
            st.execute("UPDATE characters SET stable_slots = 2 WHERE guid = 7"); // CharacterWritePersist does this
        }
        Player again = owner(7, Player.CLASS_HUNTER);
        PetPersist.load(db, again);
        assertEquals(TIGER, again.pet.entry);
        assertEquals(List.of(3, 7_123, 456, -12, 5_000, 400_000), List.of(again.pet.loyalty, again.pet.loyaltyPoints,
                again.pet.loyaltyXp, again.pet.trainingPoints, again.pet.unlearnCost, again.pet.happiness));
        assertEquals(1_700_000_000L, again.pet.unlearnSec);
        assertEquals(2, again.stableSlots);
        assertNull(again.stabled[0]);
        assertEquals(TIGER + 1, again.stabled[1].entry);
        assertEquals(List.of(FIREBOLT), again.stabled[1].spells);
    }

    /** A row from before loyalty was counted: the beast does not run away at once. */
    @Test
    void anOldBeastShouldStartWithTheTrustOfANewOne() throws Exception {
        Player p = owner(7, Player.CLASS_HUNTER);
        pet(p, TIGER, Pet.HUNTER_PET).loyaltyPoints = 0;
        assertEquals(Pet.START_LOYALTY_POINTS, saveAndLoad(p).loyaltyPoints);
    }

    @Test
    void elementalOfAMageShouldNotBeKept() throws Exception {
        Player p = owner(7, Player.CLASS_MAGE);
        pet(p, 510, Pet.SUMMON_PET);
        assertNull(saveAndLoad(p));
    }

    @Test
    void hurtPetShouldNotComeBackInFull() {
        Pet pet = new Pet();
        pet.asUnit().setInt(UpdateFields.UNIT_FIELD_MAXHEALTH, 700);
        pet.asUnit().setHealth(700);
        pet.restore();
        assertEquals(700, pet.asUnit().health());
        pet.asUnit().setHealth(120);
        pet.remember();
        pet.asUnit().setHealth(700);
        pet.restore();
        assertEquals(120, pet.asUnit().health());
    }
}
