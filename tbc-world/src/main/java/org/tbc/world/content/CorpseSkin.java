package org.tbc.world.content;

import org.tbc.world.entity.Creature;
import org.tbc.world.entity.Player;
import org.tbc.world.entity.Unit;
import org.tbc.world.map.GameMap;
import org.tbc.world.net.wow8606.UpdateBuilder;
import org.tbc.world.net.wow8606.UpdateFields;
import org.tbc.world.world.World;

/** Whether a corpse is empty, so that it can be skinned (CMaNGOS SetLootStatus). */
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

    /** LOOTED + SkinningLootId sets UNIT_FLAG_SKINNABLE. After the skin is taken, the corpse expires. */
    public static void looted(World world, Creature c, int instanceId) {
        if (c.skinned) {
            c.clearSkinnableFlag();
            c.corpseExpireAtMs = world.nowMs();
            return;
        }
        Integer skin = world.objectMgr.skinning.lootIdByEntry.get(c.entry);
        if (skin == null || skin <= 0) {
            world.combat.reduceCorpseDecayTimer(c, world.nowMs());
            return;
        }
        int flags = c.getInt(UpdateFields.UNIT_FIELD_FLAGS);
        if ((flags & Unit.UNIT_FLAG_SKINNABLE) == 0) {
            c.setInt(UpdateFields.UNIT_FIELD_FLAGS, flags | Unit.UNIT_FLAG_SKINNABLE);
            var upd = UpdateBuilder.maybeCompress(UpdateBuilder.values(c, UpdateFields.UNIT_FIELD_FLAGS));
            for (Player pl : world.map(c.mapId, instanceId).nearbyPlayers(c, GameMap.VISIBILITY)) {
                if (pl.session != null) {
                    pl.session.send(upd.opcode(), upd.payload());
                }
            }
        }
    }
}
