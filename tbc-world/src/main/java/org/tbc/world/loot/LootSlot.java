package org.tbc.world.loot;

import org.tbc.common.WowBuffer;

/**
 * One visible SMSG_LOOT_RESPONSE slot. loot.md
 *
 * @param property the random property the item will have, negative for a suffix; {@code seed} are its points
 */
public record LootSlot(int slot, int itemId, int count, int displayId, int property, int seed) {
    private static final int OWNER = 4;

    public LootSlot(int slot, int itemId, int count, int displayId) {
        this(slot, itemId, count, displayId, 0, 0);
    }

    public void write(WowBuffer b) {
        write(b, OWNER);
    }

    /** {@code type}: LootSlotType, what this player may do with it. */
    void write(WowBuffer b, int type) {
        b.putU8(slot);
        b.putU32(itemId);
        b.putU32(count);
        b.putU32(displayId);
        b.putU32(seed);
        b.putU32(property);
        b.putU8(type);
    }
}
