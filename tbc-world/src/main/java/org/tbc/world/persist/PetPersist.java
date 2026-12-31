package org.tbc.world.persist;

import org.tbc.world.entity.Guid;
import org.tbc.world.entity.Pet;
import org.tbc.world.entity.Player;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * The pets of a hunter and the demons of a warlock ({@code character_pet} and what hangs from it).
 *
 * <p>Changes when: a pet has to remember something else, or another kind of pet has to stay.
 * <p>Works with: {@link Pet} (what is stored), {@link PlayerPersist} (copies it for the writer), {@link SavedRows}
 * (skips what did not change).
 */
final class PetPersist {
    private static final String WITH_OWNER = "with_owner";
    private static final String STABLED = "stabled";
    private static final String AWAY = "away";
    /** Of the own pet; the stalls, or the other demons, count on from there. */
    private static final int OWN = 0;

    private static final SavedRows.Table PETS = SavedRows.Table.of("character_pet", 1, "number", "creature_id", "place",
            "pet_type", "level", "xp", "health", "power", "happiness", "reaction", "loyalty", "loyalty_points",
            "loyalty_xp", "training_points", "can_rename");
    private static final SavedRows.Table NAMES = SavedRows.Table.of("character_pet_name", 1, "number", "name");
    private static final SavedRows.Table RESETS =
            SavedRows.Table.of("character_pet_training_reset", 1, "number", "cost", "reset_at");
    private static final SavedRows.Table SPELLS = SavedRows.Table.of("character_pet_spell", 2, "number", "spell_id");
    private static final SavedRows.Table BUTTONS =
            SavedRows.Table.of("character_pet_button", 2, "number", "button", "action_type", "action_id");

    /** The rows of all pets of one character. */
    private static final class Rows {
        final List<List<Object>> pets = new ArrayList<>();
        final List<List<Object>> names = new ArrayList<>();
        final List<List<Object>> resets = new ArrayList<>();
        final List<List<Object>> spells = new ArrayList<>();
        final List<List<Object>> buttons = new ArrayList<>();

        void add(int number, Pet pet, String place) {
            pets.add(List.of(number, pet.entry, place, pet.petType, Math.max(1, pet.level), pet.experience,
                    pet.alive ? Math.max(1, pet.savedHealth) : 0, pet.savedPower, pet.happiness, pet.reactState,
                    pet.loyalty, pet.loyaltyPoints, pet.loyaltyXp, pet.trainingPoints, pet.canRename ? 1 : 0));
            if (pet.name != null && !pet.name.isEmpty()) {
                names.add(List.of(number, pet.name));
            }
            if (pet.unlearnCost != 0 || pet.unlearnSec != 0) {
                resets.add(List.of(number, pet.unlearnCost, pet.unlearnSec * 1000));
            }
            pet.spells.forEach(spell -> spells.add(List.of(number, spell)));
            for (int i = 0; i < pet.actionBar.length; i++) {
                if (pet.actionBar[i] != 0) {
                    buttons.add(List.of(number, i, pet.actionBar[i] >>> 24, pet.actionBar[i] & 0xFFFFFF));
                }
            }
        }
    }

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

    static void write(Connection c, Player p, SavedRows saved) throws SQLException {
        Rows rows = rows(p);
        saved.write(c, Guid.low(p.guid), new SavedRows.Rows(PETS, rows.pets), new SavedRows.Rows(NAMES, rows.names),
                new SavedRows.Rows(RESETS, rows.resets), new SavedRows.Rows(SPELLS, rows.spells),
                new SavedRows.Rows(BUTTONS, rows.buttons));
    }

    private static Rows rows(Player p) {
        Rows rows = new Rows();
        Pet own = p.ownPet();
        if (ownsPet(p)) {
            rows.add(OWN, own, stands(p) ? WITH_OWNER : AWAY);
        }
        if (p.clazz == Player.CLASS_HUNTER) {
            for (int i = 0; i < p.stabled.length; i++) {
                if (p.stabled[i] != null) {
                    rows.add(i + 1, p.stabled[i], STABLED);
                }
            }
        }
        int others = OWN;
        for (Pet demon : p.demons.values()) {
            if (p.clazz == Player.CLASS_WARLOCK && (own == null || demon.entry != own.entry)) {
                rows.add(++others, demon, AWAY);
            }
        }
        return rows;
    }

    static void load(Connection c, Player p) throws SQLException {
        if (p == null || p.clazz != Player.CLASS_HUNTER && p.clazz != Player.CLASS_WARLOCK) {
            return;
        }
        Map<Integer, Pet> pets = new LinkedHashMap<>();
        each(c, p, "SELECT p.*, n.name, r.cost, r.reset_at FROM character_pet p LEFT JOIN character_pet_name n "
                + "ON n.character_id = p.character_id AND n.number = p.number LEFT JOIN character_pet_training_reset r "
                + "ON r.character_id = p.character_id AND r.number = p.number "
                + "WHERE p.character_id = ? ORDER BY p.number", rs -> {
                    Pet pet = read(rs);
                    pets.put(rs.getInt("number"), pet);
                    take(p, pet, rs.getInt("number"), rs.getString("place"));
                });
        each(c, p, "SELECT number, button, action_type, action_id FROM character_pet_button WHERE character_id = ?",
                rs -> pets.get(rs.getInt(1)).actionBar[rs.getInt(2)] = rs.getInt(3) << 24 | rs.getInt(4));
        each(c, p, "SELECT number, spell_id FROM character_pet_spell WHERE character_id = ? ORDER BY number, spell_id",
                rs -> pets.get(rs.getInt(1)).learnSpell(rs.getInt(2)));
    }

    private static void take(Player p, Pet pet, int number, String place) {
        if (p.clazz == Player.CLASS_WARLOCK) {
            p.demons.put(pet.entry, pet);
        }
        if (STABLED.equals(place)) {
            if (number <= p.stabled.length) {
                p.stabled[number - 1] = pet;
            }
            return;
        }
        pet.returns = pet.alive && WITH_OWNER.equals(place);
        // The demons that stay away are only remembered for what they learned.
        if (p.pet == null && (p.clazz == Player.CLASS_HUNTER || pet.returns)) {
            p.pet = pet;
        }
    }

    private interface Row {
        void read(ResultSet rs) throws SQLException;
    }

    private static void each(Connection c, Player p, String sql, Row row) throws SQLException {
        try (PreparedStatement ps = c.prepareStatement(sql)) {
            ps.setInt(1, Guid.low(p.guid));
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    row.read(rs);
                }
            }
        }
    }

    private static Pet read(ResultSet rs) throws SQLException {
        Pet pet = new Pet();
        pet.entry = rs.getInt("creature_id");
        pet.petType = rs.getInt("pet_type");
        pet.level = rs.getInt("level");
        pet.experience = rs.getInt("xp");
        pet.savedHealth = rs.getInt("health");
        pet.alive = pet.savedHealth > 0;
        pet.savedPower = rs.getInt("power");
        pet.happiness = rs.getInt("happiness");
        pet.reactState = rs.getInt("reaction");
        pet.loyalty = rs.getInt("loyalty");
        pet.loyaltyPoints = rs.getInt("loyalty_points");
        pet.loyaltyXp = rs.getInt("loyalty_xp");
        pet.trainingPoints = rs.getInt("training_points");
        pet.canRename = rs.getInt("can_rename") != 0;
        pet.name = rs.getString("name");
        if (pet.name == null) {
            pet.name = "";
        }
        pet.unlearnCost = rs.getInt("cost");
        pet.unlearnSec = rs.getLong("reset_at") / 1000;
        return pet;
    }
}
