package org.tbc.world.loot;

import org.tbc.world.content.Content;
import org.tbc.world.content.StoredItem;
import org.tbc.world.content.StoredItemAnnounce;
import org.tbc.world.entity.Item;
import org.tbc.world.entity.Player;
import org.tbc.world.net.wow8606.Opcodes;
import org.tbc.world.net.wow8606.UpdateBuilder;
import org.tbc.world.net.wow8606.UpdateFields;
import org.tbc.world.world.World;

import java.util.List;

/** What a client sees when loot arrives. Player::SendNewItem. */
public final class LootReceipt {
    private LootReceipt() {}

    /** The new item or the bigger stack, the line in the chat of the whole group, and the quests that wanted it. */
    public static void show(World world, Player p, List<StoredItem> stored) {
        Item it = stored.get(0).item();
        int added = stored.stream().mapToInt(StoredItem::added).sum();
        int total = p.items.values().stream().filter(x -> x.entry == it.entry).mapToInt(x -> x.count).sum();
        boolean anyCreated = false;
        for (StoredItem st : stored) {
            if (st.created()) {
                anyCreated = true;
                StoredItemAnnounce.send(p, st.item(), p.session::send);
            } else {
                var stack = UpdateBuilder.maybeCompress(
                        UpdateBuilder.valuesItem(st.item(), UpdateFields.ITEM_FIELD_STACK_COUNT));
                p.session.send(stack.opcode(), stack.payload());
            }
        }
        int slot = anyCreated ? stored.get(stored.size() - 1).item().slot : 0xFFFFFFFF;
        byte[] push = Content.encodePush(p, it, added, 0, total, slot);
        for (Player m : p.group == null ? List.of(p) : p.group.members) {
            if (m.session != null) {
                m.session.send(Opcodes.SMSG_ITEM_PUSH_RESULT, push);
            }
        }
        world.content.itemAddedQuestCheck(p, world.map(p.mapId, p.instanceId), it.entry, added, p.session::send);
    }
}
