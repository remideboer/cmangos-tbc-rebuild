package org.tbc.world.world;

import org.tbc.world.combat.XpFormulas;
import org.tbc.world.entity.Creature;
import org.tbc.world.entity.Pet;
import org.tbc.world.entity.Player;
import org.tbc.world.net.wow8606.UpdateFields;

/** Pet::GivePetXP: the beast of a hunter learns from the kills of its owner, up to the level of its owner. */
final class PetExperience {
    private PetExperience() {
    }

    static void kill(World world, Player owner, Creature victim) {
        Creature body = StockPets.bodyOf(owner);
        if (body == null || !body.alive() || owner.pet.petType != Pet.HUNTER_PET || body.level >= owner.level) {
            return;
        }
        int gained = XpFormulas.gain(body.level, victim);
        if (gained <= 0) {
            return;
        }
        Pet pet = owner.pet;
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
            world.spells.rules.pets.apply(world.spells, body, pet, level);
            Broadcaster.fields(world.map(owner.mapId, owner.instanceId), body, UpdateFields.UNIT_FIELD_LEVEL,
                    UpdateFields.UNIT_FIELD_MAXHEALTH, UpdateFields.UNIT_FIELD_HEALTH);
        }
        Broadcaster.fields(world.map(owner.mapId, owner.instanceId), body, UpdateFields.UNIT_FIELD_PETEXPERIENCE,
                UpdateFields.UNIT_FIELD_PETNEXTLEVELEXP);
    }

    /** ObjectMgr::GetXPForPetLevel. */
    private static int needed(World world, int level) {
        return world.objectMgr.levelStats.xpForLevel(level) / 4;
    }
}
