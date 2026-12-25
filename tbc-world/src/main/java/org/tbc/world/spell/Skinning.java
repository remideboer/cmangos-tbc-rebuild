package org.tbc.world.spell;

import org.tbc.common.WowBuffer;
import org.tbc.world.content.Content;
import org.tbc.world.content.LootRow;
import org.tbc.world.content.ObjectMgr;
import org.tbc.world.entity.Creature;
import org.tbc.world.entity.Player;
import org.tbc.world.entity.Unit;
import org.tbc.world.loot.LootSlot;
import org.tbc.world.net.wow8606.Opcodes;

import java.util.List;
import java.util.function.BiConsumer;
import java.util.function.IntSupplier;

/** SPELL_EFFECT_SKINNING. Flag must already be set; loot comes from SkinningLootId. */
final class Skinning {
    private Skinning() {}

    static void open(SpellEngine engine, Unit caster, Unit target, ObjectMgr objects,
                     IntSupplier gatherRoll, BiConsumer<Integer, byte[]> send) {
        if (!(caster instanceof Player p) || !(target instanceof Creature c)) {
            return;
        }
        if ((c.getInt(org.tbc.world.net.wow8606.UpdateFields.UNIT_FIELD_FLAGS) & Unit.UNIT_FLAG_SKINNABLE) == 0) {
            return;
        }
        c.clearSkinnableFlag();
        c.skinned = true;
        int pure = p.skillValue(Content.SKILL_SKINNING);
        if (pure > 0) {
            int reqValue = c.level < 10 ? 0 : c.level < 20 ? (c.level - 10) * 10 : c.level * 5;
            int mult = c.rank > 0 ? 2 : 1;
            p.updateGatherSkill(Content.SKILL_SKINNING, pure, reqValue, mult,
                    gatherRoll != null ? gatherRoll : () -> 1);
        }
        fill(objects, p, c);
        p.showSkinningLoot(c.guid);
        p.lootGuid = c.guid;
        if (send != null) {
            send.accept(Opcodes.SMSG_LOOT_RESPONSE, encode(c));
        }
    }

    private static void fill(ObjectMgr objects, Player p, Creature c) {
        if (objects == null || objects.skinning == null) {
            return;
        }
        Integer lootId = objects.skinning.lootIdByEntry.get(c.entry);
        if (lootId == null || lootId <= 0) {
            return;
        }
        List<LootRow> rows = objects.skinning.rows.get(lootId);
        if (rows == null) {
            return;
        }
        c.lootItems.clear();
        objects.loot.roll(rows, p, c.lootItems);
    }

    private static byte[] encode(Creature c) {
        WowBuffer b = new WowBuffer(16 + c.lootItems.size() * 26);
        b.putU64(c.guid);
        b.putU8(Gathering.LOOT_CLIENT_GATHER);
        b.putU32(0);
        b.putU8(c.lootItems.size());
        for (LootSlot it : c.lootItems) {
            b.putU8(it.slot());
            b.putU32(it.itemId());
            b.putU32(it.count());
            b.putU32(it.displayId());
            b.putU32(0);
            b.putU32(0);
            b.putU8(4);
        }
        return b.array();
    }
}
