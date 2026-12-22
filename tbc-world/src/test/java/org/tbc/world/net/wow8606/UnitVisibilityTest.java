package org.tbc.world.net.wow8606;

import org.junit.jupiter.api.Test;
import org.tbc.world.entity.Creature;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * GAMEOBJECT / CORPSE / ITEM fields share offsets 6-63 with UNIT fields. A unit update must use the
 * unit flags (context pack companion-ranged-visuals): the ranged virtual item and focus were never sent.
 */
class UnitVisibilityTest {
    private static final int RANGED_DISPLAY = UpdateFields.UNIT_VIRTUAL_ITEM_SLOT_DISPLAY + 2;

    @Test
    void unitWhenFieldSharesAnOffsetWithACorpseOrGameObjectFieldShouldUseTheUnitFlags() {
        assertEquals(UpdateFields.CORPSE_FIELD_PAD, RANGED_DISPLAY, "the collision this guards");
        assertEquals(UpdateFields.PUBLIC, UpdateFields.unitVisibility(RANGED_DISPLAY));
        assertEquals(UpdateFields.PUBLIC, UpdateFields.unitVisibility(UpdateFields.UNIT_VIRTUAL_ITEM_SLOT_DISPLAY + 1));
        assertEquals(UpdateFields.PUBLIC, UpdateFields.unitVisibility(UpdateFields.UNIT_FIELD_POWER3));
        assertEquals(UpdateFields.PUBLIC, UpdateFields.unitVisibility(UpdateFields.UNIT_FIELD_AURA + 9));
        assertEquals(UpdateFields.PRIVATE, UpdateFields.unitVisibility(929), "skill block stays private");
        assertEquals(0, UpdateFields.visibility(UpdateFields.CORPSE_FIELD_PAD), "corpse table unchanged");
    }

    @Test
    void creatureWithARangedVirtualItemShouldSendItsDisplayToOtherPlayers() {
        Creature c = new Creature();
        c.guid = 0xF140000000001234L;
        c.setVirtualItem(2, 20718, 2, 2, -1, 0, 15, 0);
        c.setInt(UpdateFields.UNIT_FIELD_POWER3, 100);
        assertTrue(c.visibleToOwner(RANGED_DISPLAY, false));
        assertTrue(c.visibleToOwner(UpdateFields.UNIT_FIELD_POWER3, false));
        assertTrue(c.visibleToOwner(UpdateFields.UNIT_FIELD_AURA + 13, false));
    }
}
