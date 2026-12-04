package org.tbc.world.spell;

import org.tbc.common.WowBuffer;
import org.tbc.world.content.Content;
import org.tbc.world.content.ItemTemplate;
import org.tbc.world.content.LootRow;
import org.tbc.world.content.ObjectMgr;
import org.tbc.world.entity.Creature;
import org.tbc.world.entity.Player;
import org.tbc.world.entity.Unit;
import org.tbc.world.loot.LootSlot;
import org.tbc.world.net.wow8606.Opcodes;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ThreadLocalRandom;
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
        List<LootRow> loose = new ArrayList<>();
        Map<Integer, List<LootRow>> groups = new LinkedHashMap<>();
        for (LootRow row : rows) {
            if (row.minCount() < 0) {
                continue;
            }
            if (row.needsQuest() && !objects.hasQuestForItem(p, row.item())) {
                continue;
            }
            if (row.group() > 0) {
                groups.computeIfAbsent(row.group(), k -> new ArrayList<>()).add(row);
            } else {
                loose.add(row);
            }
        }
        int slot = 0;
        for (LootRow row : loose) {
            if (row.chance() < 100f && ThreadLocalRandom.current().nextFloat() * 100f >= row.chance()) {
                continue;
            }
            slot = addLoot(objects, c, row, slot);
        }
        for (List<LootRow> group : groups.values()) {
            LootRow picked = rollGroup(group, ThreadLocalRandom.current().nextFloat() * 100f);
            if (picked != null) {
                slot = addLoot(objects, c, picked, slot);
            }
        }
    }

    /** One roll across the group. Chances that sum to 100 always yield one row. */
    static LootRow rollGroup(List<LootRow> group, float roll) {
        float left = roll;
        for (LootRow row : group) {
            if (row.chance() >= 100f) {
                return row;
            }
            left -= row.chance();
            if (left < 0f) {
                return row;
            }
        }
        return null;
    }

    private static int addLoot(ObjectMgr objects, Creature c, LootRow row, int slot) {
        int count = row.minCount();
        if (row.maxCount() > row.minCount()) {
            count += ThreadLocalRandom.current().nextInt(row.maxCount() - row.minCount() + 1);
        }
        ItemTemplate it = objects.item(row.item());
        int display = it == null ? 0 : it.displayId;
        c.lootItems.add(new LootSlot(slot, row.item(), Math.max(1, count), display));
        return slot + 1;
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
