package org.tbc.world.companion;

import org.junit.jupiter.api.Test;
import org.tbc.world.content.Content;
import org.tbc.world.content.ObjectMgr;
import org.tbc.world.content.ItemTemplate;
import org.tbc.world.entity.Creature;
import org.tbc.world.entity.Item;
import org.tbc.world.entity.Player;
import org.tbc.world.net.wow8606.UpdateFields;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Shields on creature/companion bodies use UNIT_VIRTUAL_ITEM_* (display id, not item entry).
 * ItemDisplayInfo 2362 has empty models — using entry as display yields an untextured cube.
 */
class CompanionAppearanceTest {

    @Test
    void applyVirtualWeaponsWhenOffhandShieldShouldUseTemplateDisplayNotEntry() {
        ObjectMgr mgr = new ObjectMgr();
        mgr.load(null, null);
        ItemTemplate proto = mgr.item(Content.ITEM_WORN_WOODEN_SHIELD);
        assertTrue(proto != null && proto.displayId > 0);
        assertTrue(proto.displayId != Content.ITEM_WORN_WOODEN_SHIELD,
                "Worn Wooden Shield display must not equal entry (ItemDisplayInfo 2362 is empty)");

        Player snap = new Player();
        snap.race = 1;
        snap.clazz = 1;
        snap.gender = 0;
        // Stale / mistaken field: entry written into displayId (cube on 8606).
        Item shield = new Item(99L, Content.ITEM_WORN_WOODEN_SHIELD);
        shield.bag = 0;
        shield.slot = Player.EQUIPMENT_SLOT_OFFHAND;
        shield.displayId = Content.ITEM_WORN_WOODEN_SHIELD;
        shield.inventoryType = 14;
        snap.items.put(99, shield);

        Creature body = new Creature();
        CompanionAppearance.applyVirtualWeapons(body, snap, mgr);

        assertEquals(0, body.getInt(UpdateFields.UNIT_VIRTUAL_ITEM_SLOT_DISPLAY),
                "no mainhand");
        assertEquals(proto.displayId, body.getInt(UpdateFields.UNIT_VIRTUAL_ITEM_SLOT_DISPLAY + 1),
                "offhand must be ItemDisplayInfo id, not item entry");
        int info1 = body.getInt(UpdateFields.UNIT_VIRTUAL_ITEM_INFO + 3);
        assertEquals(14, info1 & 0xFF, "INVTYPE_SHIELD on virtual item info");
        assertEquals(proto.sheath & 0xFF, (info1 >> 8) & 0xFF, "sheath from proto");
        int info0 = body.getInt(UpdateFields.UNIT_VIRTUAL_ITEM_INFO + 2);
        assertEquals(4, info0 & 0xFF, "ITEM_CLASS_ARMOR");
        assertEquals(6, (info0 >> 8) & 0xFF, "armor subclass shield");
    }
}
