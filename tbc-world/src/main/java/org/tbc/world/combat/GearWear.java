package org.tbc.world.combat;

import org.tbc.world.entity.Item;
import org.tbc.world.entity.Player;
import org.tbc.world.entity.Unit;
import org.tbc.world.net.wow8606.UpdateBuilder;
import org.tbc.world.net.wow8606.UpdateFields;

import java.util.concurrent.ThreadLocalRandom;
import java.util.function.BiConsumer;

/** Unit::DealDamage: a blow can cost a point of durability, for the player who gives it and the one who takes it. */
public final class GearWear {
    /** mangosd.conf DurabilityLossChance.Damage. */
    public static final String KEY = "DurabilityLossChance.Damage";
    public static final String DEFAULT_PERCENT = "0.5";
    private static final double SPIRIT_HEALER = 0.25;

    private double percent;

    /** Nothing wears before the world sets its chance. */
    public void chance(double percent) {
        this.percent = percent;
    }

    public void blow(Unit from, Unit victim) {
        wear(from);
        wear(victim);
    }

    private void wear(Unit who) {
        if (!(who instanceof Player p) || ThreadLocalRandom.current().nextDouble() * 100 >= percent) {
            return;
        }
        Item item = p.itemAt(0, ThreadLocalRandom.current().nextInt(Player.EQUIPMENT_SLOT_END));
        if (item != null && item.durability > 0) {
            p.durability.durabilityPointsLoss(item, 1);
            show(item, sink(p));
        }
    }

    /** Player::DurabilityLossAll(0.25, true): what is worn and carried, not what is in the bank. */
    public static void spiritHealer(Player p) {
        for (Item item : p.items.values()) {
            int before = item.durability;
            boolean carried = item.bag == 0 ? item.slot < Player.BANK_SLOT_ITEM_START
                    : item.bag < Player.INVENTORY_SLOT_BAG_END;
            if (carried) {
                p.durability.durabilityLoss(item, SPIRIT_HEALER);
            }
            if (item.durability != before) {
                show(item, sink(p));
            }
        }
    }

    private static BiConsumer<Integer, byte[]> sink(Player p) {
        return p.session == null ? null : p.session::send;
    }

    static void show(Item item, BiConsumer<Integer, byte[]> send) {
        if (send != null) {
            var upd = UpdateBuilder.maybeCompress(UpdateBuilder.valuesItem(item, UpdateFields.ITEM_FIELD_DURABILITY));
            send.accept(upd.opcode(), upd.payload());
        }
    }
}
