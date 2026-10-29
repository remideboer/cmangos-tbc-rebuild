package org.tbc.world.content;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** Characterization for Extract Class of ObjectMgr.petitions. */
class PetitionRegistryTest {
    @Test
    void putGetRemoveWhenPetitionShouldRoundTripAndValuesRemoveIf() {
        PetitionRegistry r = new PetitionRegistry();
        ObjectMgr.Petition pet = new ObjectMgr.Petition();
        pet.guidLow = 3;
        pet.ownerGuid = 99L;
        r.put(3, pet);
        assertEquals(pet, r.get(3));
        r.values().removeIf(p -> p.ownerGuid == 99L);
        assertNull(r.get(3));
        assertTrue(r.isEmpty());
    }
}
