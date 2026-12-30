package org.tbc.world.persist;

import org.tbc.world.entity.Guid;
import org.tbc.world.entity.Pet;
import org.tbc.world.entity.Player;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.util.ArrayList;
import java.util.List;

/**
 * character_pet: the pet of a hunter or a warlock. CMaNGOS Pet::SavePetToDB / LoadPetFromDB.
 *
 * <p>Changes when: a pet has to remember something else, or another kind of pet has to stay.
 * <p>Works with: {@link Pet} (what is stored), {@link PlayerPersist} (copies it for the writer), {@link SavedRows}
 * (skips what did not change).
 */
final class PetPersist {
    /** PET_SAVE_AS_CURRENT and PET_SAVE_NOT_IN_SLOT. */
    private static final int CURRENT = 0;
    private static final int NOT_IN_SLOT = 100;
    private static final int ACT_DISABLED = 0x81;
    /** Character numbers stay below this bit. */
    private static final int DEMON_SHIFT = 24;

    /** What {@link SavedRows} remembers it by: both tables together. */
    private static final String PART = "character_pet";

    private PetPersist() {
    }

    /** Pet::SavePetToDB keeps a living pet that is out as the current one; a dead or dismissed one waits for its call. */
    static boolean stands(Player p) {
        Pet pet = p.ownPet();
        return ownsPet(p) && pet.alive && (pet.summoned || pet.returns);
    }

    /** Not the elemental of a mage nor the shadowfiend of a priest: those last for a while only. */
    private static boolean ownsPet(Player p) {
        Pet pet = p.ownPet();
        return pet != null && pet.entry > 0 && pet.untilMs == 0
                && (p.clazz == Player.CLASS_HUNTER && pet.petType == Pet.HUNTER_PET || p.clazz == Player.CLASS_WARLOCK);
    }

    /** Also while a companion is out: the copy has the own pet in its usual place. */
    static void copyPets(Player from, Player to) {
        Pet own = from.ownPet();
        to.pet = PlayerPersist.copyPet(own);
        if (to.pet != null) {
            to.pet.returns = stands(from);
        }
        from.demons.forEach((entry, demon) ->
                to.demons.put(entry, demon == own ? to.pet : PlayerPersist.copyPet(demon)));
        to.stableSlots = from.stableSlots;
        for (int i = 0; i < from.stabled.length; i++) {
            to.stabled[i] = PlayerPersist.copyPet(from.stabled[i]);
        }
    }

    static void write(Connection c, Player p, SavedRows saved) throws Exception {
        if (p == null) {
            return;
        }
        int owner = Guid.low(p.guid);
        places(c, p);
        List<List<Object>> pets = new ArrayList<>();
        List<List<Object>> spells = new ArrayList<>();
        rows(p, owner, pets, spells);
        List<Object> now = List.of(pets, spells);
        if (now.equals(saved.take(owner, PART))) {
            saved.remember(owner, PART, now);
            return;
        }
        PreparedStatement forget = c.prepareStatement(
                "DELETE FROM pet_spell WHERE guid = ? OR guid IN (SELECT id FROM character_pet WHERE owner = ?)");
        forget.setInt(1, owner);
        forget.setInt(2, owner);
        forget.executeUpdate();
        PreparedStatement del = c.prepareStatement("DELETE FROM character_pet WHERE owner = ?");
        del.setInt(1, owner);
        del.executeUpdate();
        insert(c, pets, spells);
        saved.remember(owner, PART, now);
    }

    private static void rows(Player p, int owner, List<List<Object>> pets, List<List<Object>> spells) {
        // The number of its owner: no other character has it, also after a restart. The other demons count on from there.
        Pet own = p.ownPet();
        if (ownsPet(p)) {
            add(pets, spells, owner, owner, own, stands(p) ? CURRENT : NOT_IN_SLOT);
        }
        if (p.clazz == Player.CLASS_HUNTER) {
            for (int i = 0; i < p.stabled.length; i++) {
                if (p.stabled[i] != null) {
                    add(pets, spells, owner | i + 1 << DEMON_SHIFT, owner, p.stabled[i], i + 1);
                }
            }
        }
        int others = 0;
        for (Pet demon : p.demons.values()) {
            if (p.clazz == Player.CLASS_WARLOCK && (own == null || demon.entry != own.entry)) {
                add(pets, spells, owner | ++others << DEMON_SHIFT, owner, demon, NOT_IN_SLOT);
            }
        }
    }

    /** After the characters row was written anew; without a place in the stable the default (0) is right. */
    private static void places(Connection c, Player p) throws Exception {
        if (p.clazz != Player.CLASS_HUNTER || p.stableSlots == 0) {
            return;
        }
        try (PreparedStatement ps = c.prepareStatement("UPDATE characters SET stable_slots = ? WHERE guid = ?")) {
            ps.setInt(1, p.stableSlots);
            ps.setInt(2, Guid.low(p.guid));
            ps.executeUpdate();
        }
    }

    /** Without the time of saving, which alone is no reason to write. */
    private static void add(List<List<Object>> pets, List<List<Object>> spells, int id, int owner, Pet pet, int slot) {
        pets.add(List.of(id, pet.entry, owner, 0, 0, pet.petType, Math.max(1, pet.level), pet.experience,
                pet.reactState, pet.loyaltyPoints, pet.loyalty, pet.loyaltyXp, pet.trainingPoints,
                pet.name == null ? "" : pet.name, pet.canRename ? 0 : 1, slot,
                pet.alive ? Math.max(1, pet.savedHealth) : 0, pet.savedPower, pet.happiness,
                pet.unlearnCost, pet.unlearnSec, bar(pet), ""));
        for (int spell : pet.spells) {
            spells.add(List.of(id, spell, state(pet, spell)));
        }
    }

    private static void insert(Connection c, List<List<Object>> pets, List<List<Object>> spells) throws Exception {
        PreparedStatement ins = c.prepareStatement(
                "INSERT INTO character_pet (id, entry, owner, modelid, CreatedBySpell, PetType, level, exp, "
                        + "Reactstate, loyaltypoints, loyalty, xpForNextLoyalty, trainpoint, name, renamed, slot, "
                        + "curhealth, curmana, curhappiness, resettalents_cost, resettalents_time, "
                        + "abdata, teachspelldata, savetime) VALUES (?,?,?,?,?,?,?,?,?,?,?,?,?,?,?,?,?,?,?,?,?,?,?,?)");
        for (List<Object> pet : pets) {
            fill(ins, pet);
            ins.setLong(pet.size() + 1, System.currentTimeMillis() / 1000L);
            ins.executeUpdate();
        }
        if (spells.isEmpty()) {
            return;
        }
        PreparedStatement knows = c.prepareStatement("INSERT INTO pet_spell (guid, spell, active) VALUES (?,?,?)");
        for (List<Object> spell : spells) {
            fill(knows, spell);
            knows.addBatch();
        }
        knows.executeBatch();
    }

    private static void fill(PreparedStatement ps, List<Object> row) throws Exception {
        for (int i = 0; i < row.size(); i++) {
            ps.setObject(i + 1, row.get(i));
        }
    }

    static void load(Connection c, Player p) throws Exception {
        if (p == null || p.clazz != Player.CLASS_HUNTER && p.clazz != Player.CLASS_WARLOCK) {
            return;
        }
        PreparedStatement ps = c.prepareStatement(
                "SELECT entry, PetType, level, Reactstate, name, renamed, curhappiness, slot, curhealth, curmana, abdata, exp, "
                        + "id, loyaltypoints, loyalty, xpForNextLoyalty, trainpoint, resettalents_cost, resettalents_time FROM character_pet WHERE owner = ? ORDER BY slot, id");
        ps.setInt(1, Guid.low(p.guid));
        ResultSet rs = ps.executeQuery();
        while (rs.next()) {
            Pet pet = read(c, rs);
            if (p.clazz == Player.CLASS_WARLOCK) {
                p.demons.put(pet.entry, pet);
            }
            int slot = rs.getInt(8);
            if (p.clazz == Player.CLASS_HUNTER && slot >= 1 && slot <= p.stabled.length) {
                p.stabled[slot - 1] = pet;
                continue;
            }
            // The demons that stay away are only remembered for what they learned.
            if (p.pet == null && (p.clazz == Player.CLASS_HUNTER || pet.returns)) {
                p.pet = pet;
            }
        }
        if (p.clazz == Player.CLASS_HUNTER) {
            try (PreparedStatement bought = c.prepareStatement("SELECT stable_slots FROM characters WHERE guid = ?")) {
                bought.setInt(1, Guid.low(p.guid));
                ResultSet slots = bought.executeQuery();
                if (slots.next()) {
                    p.stableSlots = slots.getInt(1);
                }
            }
        }
    }

    private static Pet read(Connection c, ResultSet rs) throws Exception {
        Pet pet = new Pet();
        pet.entry = rs.getInt(1);
        pet.petType = rs.getInt(2);
        pet.level = Math.max(1, rs.getInt(3));
        pet.reactState = rs.getInt(4);
        pet.name = rs.getString(5);
        if (pet.name == null) {
            pet.name = "";
        }
        pet.canRename = rs.getInt(6) == 0;
        pet.happiness = rs.getInt(7);
        pet.savedHealth = rs.getInt(9);
        pet.savedPower = rs.getInt(10);
        pet.alive = pet.savedHealth > 0;
        pet.returns = pet.alive && rs.getInt(8) == CURRENT;
        readBar(rs.getString(11), pet);
        pet.experience = rs.getInt(12);
        pet.loyalty = Math.max(1, Math.min(6, rs.getInt(15)));
        // Rows from before loyalty was counted have 0; the pet would run away at once.
        pet.loyaltyPoints = rs.getInt(14) > 0 ? rs.getInt(14) : Pet.START_LOYALTY_POINTS;
        pet.loyaltyXp = rs.getInt(16);
        pet.trainingPoints = rs.getInt(17);
        pet.unlearnCost = rs.getInt(18);
        pet.unlearnSec = rs.getLong(19);
        PreparedStatement knows = c.prepareStatement("SELECT spell FROM pet_spell WHERE guid = ? ORDER BY spell");
        knows.setInt(1, rs.getInt(13));
        ResultSet spells = knows.executeQuery();
        while (spells.next()) {
            pet.learnSpell(spells.getInt(1));
        }
        return pet;
    }

    /** ActiveStates of the button: cast by itself or only on a click. */
    private static int state(Pet pet, int spell) {
        for (int button : pet.actionBar) {
            if ((button & 0xFFFFFF) == spell && button >>> 24 >= ACT_DISABLED) {
                return button >>> 24;
            }
        }
        return ACT_DISABLED;
    }

    /** abdata: kind and spell or command of each of the ten buttons. */
    private static String bar(Pet pet) {
        StringBuilder sb = new StringBuilder();
        for (int button : pet.actionBar) {
            sb.append(button >>> 24).append(' ').append(button & 0xFFFFFF).append(' ');
        }
        return sb.toString();
    }

    /** What is not a whole bar is left out: the pet then gets the first one of its kind. */
    private static void readBar(String data, Pet pet) {
        String[] words = data == null ? new String[0] : data.trim().split(" ");
        if (words.length == pet.actionBar.length * 2) {
            for (int i = 0; i < pet.actionBar.length; i++) {
                pet.actionBar[i] = Integer.parseInt(words[i * 2]) << 24 | Integer.parseInt(words[i * 2 + 1]);
            }
        }
    }
}
