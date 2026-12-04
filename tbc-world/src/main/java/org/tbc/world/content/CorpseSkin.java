package org.tbc.world.content;

import org.tbc.world.entity.Creature;
import org.tbc.world.entity.Unit;
import org.tbc.world.net.wow8606.UpdateFields;

/** CMaNGOS SetLootStatus(LOOTED) when the corpse has nothing left to loot. */
public final class CorpseSkin {
    private CorpseSkin() {}

    /** Empty corpse with SkinningLootId is skinnable in the death create/values packet. */
    public static void markIfNothingToLoot(Creature c, ObjectMgr mgr) {
        if (c == null || mgr == null || c.skinned || c.pet || c.playerControlledPet) {
            return;
        }
        if (!c.lootItems.isEmpty() || c.lootGold > 0) {
            return;
        }
        Integer skin = mgr.skinning.lootIdByEntry.get(c.entry);
        if (skin == null || skin <= 0) {
            return;
        }
        c.lootable = false;
        int flags = c.getInt(UpdateFields.UNIT_FIELD_FLAGS);
        c.setInt(UpdateFields.UNIT_FIELD_FLAGS, flags | Unit.UNIT_FLAG_SKINNABLE);
    }
}
