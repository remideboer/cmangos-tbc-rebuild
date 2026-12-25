package org.tbc.world.session;

import org.tbc.world.entity.Guid;
import org.tbc.world.entity.Item;
import org.tbc.world.entity.Player;
import org.tbc.world.net.wow8606.UpdateBuilder;
import org.tbc.world.net.wow8606.UpdateFields;
import org.tbc.world.spell.SpellReagents;

/** An item that leaves the bags for the post or an auction, and the purse: what the client has to hear about it. */
final class ItemHandover {
    private ItemHandover() {}

    /** Player::MoveItemFromInventory: gone from the bags, also on the screen. */
    static void leave(Player p, Item it) {
        p.items.remove(Guid.low(it.guid));
        p.dirty = true;
        SpellReagents.clearSlot(p, it, p.session == null ? null : p.session::send);
        it.bag = 0;
    }

    /** Player::ModifyMoney, shown at once. */
    static void money(Player p, int change) {
        p.setMoney(p.money + change);
        if (p.session == null) {
            return;
        }
        var pkt = UpdateBuilder.maybeCompress(UpdateBuilder.values(p, UpdateFields.PLAYER_FIELD_COINAGE));
        p.session.send(pkt.opcode(), pkt.payload());
    }
}
