package org.tbc.world.world;

import org.tbc.world.combat.XpFormulas;
import org.tbc.world.entity.Creature;
import org.tbc.world.entity.Pet;
import org.tbc.world.entity.Player;
import org.tbc.world.net.wow8606.UpdateFields;
import org.tbc.world.spell.PetCare;

/** Pet::GivePetXP: the beast of a hunter learns from the kills of its owner, up to the level of its owner. */
final class PetExperience {
    private PetExperience() {
    }

    static void kill(World world, Player owner, Creature victim) {
        Creature body = StockPets.bodyOf(owner);
        Pet pet = owner.controlledPet();
        if (body == null || !body.alive() || pet.petType != Pet.HUNTER_PET) {
            return;
        }
        int gained = XpFormulas.gain(body.level, victim);
        if (gained <= 0) {
            return;
        }
        if (body.level < owner.level) {
            grow(world, owner, pet, body, gained);
        }
        StockPets.feels(world, world.map(owner.mapId, owner.instanceId), owner, pet, body,
                world.spells.rules.petCare.killed(world.spells, owner, pet, body, gained));
    }

    private static void grow(World world, Player owner, Pet pet, Creature body, int gained) {
        int level = body.level;
        int now = pet.experience + gained;
        int next = needed(world, level);
        while (next > 0 && now >= next && level < owner.level) {
            now -= next;
            level++;
            next = needed(world, level);
        }
        pet.experience = level < owner.level ? now : 0;
        body.setInt(UpdateFields.UNIT_FIELD_PETEXPERIENCE, pet.experience);
        body.setInt(UpdateFields.UNIT_FIELD_PETNEXTLEVELEXP, next);
        if (level > body.level) {
            pet.trainingPoints += (level - body.level) * (pet.loyalty - 1);
            PetCare.show(pet, body);
            world.spells.rules.pets.apply(world.spells, body, pet, level);
            Broadcaster.fields(world.map(owner.mapId, owner.instanceId), body, UpdateFields.UNIT_FIELD_LEVEL,
                    UpdateFields.UNIT_FIELD_MAXHEALTH, UpdateFields.UNIT_FIELD_HEALTH, UpdateFields.UNIT_TRAINING_POINTS);
        }
        Broadcaster.fields(world.map(owner.mapId, owner.instanceId), body, UpdateFields.UNIT_FIELD_PETEXPERIENCE,
                UpdateFields.UNIT_FIELD_PETNEXTLEVELEXP);
    }

    /** ObjectMgr::GetXPForPetLevel. */
    private static int needed(World world, int level) {
        return world.objectMgr.levelStats.xpForLevel(level) / 4;
    }
}
