package org.tbc.world.companion;

import org.tbc.world.Deviation;
import org.tbc.world.content.ItemTemplate;
import org.tbc.world.entity.Item;
import org.tbc.world.entity.Player;
import org.tbc.world.world.World;

import java.util.List;
import java.util.StringJoiner;

/**
 * Companions sell their gray items when the player opens the window of a vendor, by the rules of our add-on SellJunk: every
 * gray item in the backpack and bags that a vendor pays for. Each one keeps its own money.
 *
 * <p>Changes when: something else counts as junk, or something else makes them sell it.
 * <p>Works with: {@code VendorHandler} (sees the window open), {@link CompanionBags} (what is in the bags).
 */
public final class CompanionJunk {
    private static final int GRAY = 0;
    private static final int COPPER_PER_SILVER = 100;
    private static final int COPPER_PER_GOLD = 10_000;

    private CompanionJunk() {
    }

    public static void sell(World world, Player owner) {
        if (!Deviation.COMPANION_SELL_JUNK.on() || owner == null || owner.companions == null) {
            return;
        }
        for (Companion companion : owner.companions) {
            if (companion != null && companion.snapshot() != null && companion.snapshot().trade == null) {
                sell(world, owner, companion);
            }
        }
    }

    /** New gear stays until the companion has compared it with what it wears. */
    private static void sell(World world, Player owner, Companion companion) {
        Player snap = companion.snapshot();
        List<Item> junk = CompanionBags.items(snap).stream()
                .filter(it -> price(world, it) > 0 && !companion.newGear.contains(it)).toList();
        if (junk.isEmpty()) {
            return;
        }
        int copper = 0;
        int count = 0;
        for (Item it : junk) {
            copper += price(world, it) * it.count;
            count += it.count;
            CompanionBags.remove(snap, it);
        }
        snap.setMoney(snap.money + copper);
        CompanionBags.tell(owner, snap.name + " sells " + count + (count == 1 ? " gray item for " : " gray items for ")
                + coins(copper) + ".");
        world.characters.save(snap);
    }

    /** Of one; 0 for what stays. */
    private static int price(World world, Item it) {
        ItemTemplate t = world.objectMgr.item(it.entry);
        return t == null || t.quality != GRAY ? 0 : Math.max(0, t.sellPrice);
    }

    static String coins(int copper) {
        StringJoiner text = new StringJoiner(" ");
        int[] amounts = {copper / COPPER_PER_GOLD, copper % COPPER_PER_GOLD / COPPER_PER_SILVER, copper % COPPER_PER_SILVER};
        String[] names = {"gold", "silver", "copper"};
        for (int i = 0; i < names.length; i++) {
            if (amounts[i] > 0) {
                text.add(amounts[i] + " " + names[i]);
            }
        }
        return text.toString();
    }
}
