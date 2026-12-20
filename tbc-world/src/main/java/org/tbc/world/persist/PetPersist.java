package org.tbc.world.persist;

import org.tbc.world.entity.Guid;
import org.tbc.world.entity.Pet;
import org.tbc.world.entity.Player;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;

/** character_pet current hunter pet (slot 0). CMaNGOS Pet::SavePetToDB / LoadPetFromDB. */
final class PetPersist {
    private PetPersist() {
    }

    static void write(Connection c, Player p) throws Exception {
        if (p == null) {
            return;
        }
        int owner = Guid.low(p.guid);
        PreparedStatement del = c.prepareStatement(
                "DELETE FROM character_pet WHERE owner = ? AND slot = ?");
        del.setInt(1, owner);
        del.setInt(2, 0);
        del.executeUpdate();
        Pet pet = p.pet;
        if (pet == null || pet.petType != Pet.HUNTER_PET || pet.entry <= 0) {
            return;
        }
        int id = Guid.low(pet.guid);
        if (id == 0) {
            id = owner;
        }
        PreparedStatement ins = c.prepareStatement(
                "INSERT INTO character_pet (id, entry, owner, modelid, CreatedBySpell, PetType, level, exp, "
                        + "Reactstate, loyaltypoints, loyalty, xpForNextLoyalty, trainpoint, name, renamed, slot, "
                        + "curhealth, curmana, curhappiness, savetime, resettalents_cost, resettalents_time, "
                        + "abdata, teachspelldata) VALUES (?,?,?,?,?,?,?,?,?,?,?,?,?,?,?,?,?,?,?,?,?,?,?,?)");
        ins.setInt(1, id);
        ins.setInt(2, pet.entry);
        ins.setInt(3, owner);
        ins.setInt(4, 0);
        ins.setInt(5, 0);
        ins.setInt(6, pet.petType);
        ins.setInt(7, Math.max(1, pet.level));
        ins.setInt(8, 0);
        ins.setInt(9, pet.reactState);
        ins.setInt(10, 0);
        ins.setInt(11, 1);
        ins.setInt(12, 0);
        ins.setInt(13, 0);
        ins.setString(14, pet.name == null ? "" : pet.name);
        ins.setInt(15, pet.canRename ? 0 : 1);
        ins.setInt(16, 0);
        ins.setInt(17, 1);
        ins.setInt(18, 0);
        ins.setInt(19, pet.happiness);
        ins.setLong(20, System.currentTimeMillis() / 1000L);
        ins.setInt(21, 0);
        ins.setLong(22, 0);
        ins.setString(23, "");
        ins.setString(24, "");
        ins.executeUpdate();
    }

    static void load(Connection c, Player p) throws Exception {
        if (p == null || p.clazz != Player.CLASS_HUNTER) {
            return;
        }
        PreparedStatement ps = c.prepareStatement(
                "SELECT id, entry, PetType, level, Reactstate, name, renamed, curhappiness "
                        + "FROM character_pet WHERE owner = ? AND slot = ?");
        ps.setInt(1, Guid.low(p.guid));
        ps.setInt(2, 0);
        ResultSet rs = ps.executeQuery();
        if (!rs.next()) {
            return;
        }
        Pet pet = new Pet();
        pet.guid = Guid.HIGH_PET | (rs.getInt(1) & 0xFFFFFFFFL);
        pet.entry = rs.getInt(2);
        pet.petType = rs.getInt(3);
        pet.level = Math.max(1, rs.getInt(4));
        pet.reactState = rs.getInt(5);
        pet.name = rs.getString(6);
        if (pet.name == null) {
            pet.name = "";
        }
        pet.canRename = rs.getInt(7) == 0;
        pet.happiness = rs.getInt(8);
        pet.summoned = false;
        pet.slot = 0;
        p.pet = pet;
    }
}
