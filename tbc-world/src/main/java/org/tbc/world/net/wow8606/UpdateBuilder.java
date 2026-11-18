package org.tbc.world.net.wow8606;

import org.tbc.common.WowBuffer;
import org.tbc.world.entity.Guid;
import org.tbc.world.entity.Item;
import org.tbc.world.entity.Player;
import org.tbc.world.entity.Unit;

import java.util.function.IntUnaryOperator;
import java.util.zip.Deflater;
import java.io.ByteArrayOutputStream;

/** SMSG_UPDATE_OBJECT / compressed. spec/03-protocol/packets/update-object.md */
public final class UpdateBuilder {
    public static final int UPDATETYPE_VALUES = 0;
    public static final int UPDATETYPE_CREATE_OBJECT = 2;
    public static final int UPDATETYPE_CREATE_OBJECT2 = 3;
    public static final int UPDATETYPE_OUT_OF_RANGE = 4;
    public static final int TYPEID_ITEM = 1;
    public static final int TYPEID_CONTAINER = 2;
    public static final int TYPEMASK_OBJECT_ITEM = 0x0003;
    /** OBJECT | ITEM | CONTAINER. CMaNGOS Bag sets this; a class-1 item sent as a plain item crashes Bag_C. */
    public static final int TYPEMASK_CONTAINER = 0x0007;
    public static final int ITEM_HIGHGUID = 0x4000;
    public static final int ITEM_CREATE_FLAGS = Unit.UPDATEFLAG_LOWGUID | Unit.UPDATEFLAG_HIGHGUID;
    public static final float WALK = 2.5f;
    public static final float RUN = 7f;
    public static final float RUN_BACK = 4.5f;
    public static final float SWIM = 4.722222f;
    public static final float SWIM_BACK = 2.5f;
    public static final float FLIGHT = 7f;
    public static final float FLIGHT_BACK = 4.5f;
    public static final float TURN = 3.141594f;

    private UpdateBuilder() {}

    public static byte[] createUnit(Unit u, boolean self, int serverTime) {
        u.movement.x = u.x;
        u.movement.y = u.y;
        u.movement.z = u.z;
        u.movement.o = u.o;
        WowBuffer block = new WowBuffer(2048);
        block.putU8(UPDATETYPE_CREATE_OBJECT2);
        block.putPackedGuid(u.guid);
        block.putU8(u.typeId);
        int flags = self && u instanceof Player p ? p.createSelfFlags() : u.updateFlags;
        if (self && u instanceof Player) {
            flags = Player.PLAYER_CREATE_FLAGS;
        }
        block.putU8(flags);
        if ((flags & Unit.UPDATEFLAG_LIVING) != 0) {
            u.movement.write(block, false, u.guid, serverTime);
            block.putFloat(WALK);
            block.putFloat(RUN);
            block.putFloat(RUN_BACK);
            block.putFloat(SWIM);
            block.putFloat(SWIM_BACK);
            block.putFloat(FLIGHT);
            block.putFloat(FLIGHT_BACK);
            block.putFloat(TURN);
        }
        if ((flags & Unit.UPDATEFLAG_HIGHGUID) != 0) {
            block.putU32(0);
        }
        writeValues(block, u, self);
        return wrap(block);
    }

    public static long itemGuid(Item it) {
        return Guid.HIGH_ITEM | (Guid.low(it.guid) & 0xFFFFFFFFL);
    }

    /** Item.dbc class 1, or a template that already copied ContainerSlots. */
    public static boolean isContainer(Item it) {
        return it != null && (it.containerSlots > 0 || it.itemClass == 1);
    }

    public static byte[] createItem(Item it, long ownerGuid) {
        return createItem(it, ownerGuid, null);
    }

    /**
     * Bag create includes {@code CONTAINER_FIELD_SLOT_*} for carried items whose {@code bag}
     * is this bag's equipment slot. An item stored in that bag gets {@code ITEM_FIELD_CONTAINED}
     * of the bag, not the player.
     */
    public static byte[] createItem(Item it, long ownerGuid, Iterable<Item> carried) {
        long guid = itemGuid(it);
        boolean bag = isContainer(it);
        long contained = containedGuid(it, ownerGuid, carried);
        int[] v = new int[bag ? UpdateFields.CONTAINER_END : UpdateFields.ITEM_END];
        v[UpdateFields.OBJECT_FIELD_GUID] = (int) guid;
        v[UpdateFields.OBJECT_FIELD_GUID + 1] = (int) (guid >>> 32);
        v[UpdateFields.OBJECT_FIELD_TYPE] = bag ? TYPEMASK_CONTAINER : TYPEMASK_OBJECT_ITEM;
        v[UpdateFields.OBJECT_FIELD_ENTRY] = it.entry;
        v[UpdateFields.OBJECT_FIELD_SCALE_X] = Float.floatToIntBits(1.0f);
        v[UpdateFields.ITEM_FIELD_OWNER] = (int) ownerGuid;
        v[UpdateFields.ITEM_FIELD_OWNER + 1] = (int) (ownerGuid >>> 32);
        v[UpdateFields.ITEM_FIELD_CONTAINED] = (int) contained;
        v[UpdateFields.ITEM_FIELD_CONTAINED + 1] = (int) (contained >>> 32);
        v[UpdateFields.ITEM_FIELD_STACK_COUNT] = Math.max(1, it.count);
        if (it.durability > 0) {
            v[UpdateFields.ITEM_FIELD_DURABILITY] = it.durability;
            v[UpdateFields.ITEM_FIELD_MAXDURABILITY] = Math.max(it.durability, 1);
        }
        if (it.enchant != 0) {
            v[UpdateFields.ITEM_FIELD_ENCHANTMENT_1_1 + 5 * 3] = it.enchant;
        }
        if (bag) {
            if (it.containerSlots > 0) {
                v[UpdateFields.CONTAINER_FIELD_NUM_SLOTS] = it.containerSlots;
            }
            writeBagSlots(v, it, carried);
        }
        WowBuffer block = new WowBuffer(256);
        block.putU8(UPDATETYPE_CREATE_OBJECT);
        block.putPackedGuid(guid);
        block.putU8(bag ? TYPEID_CONTAINER : TYPEID_ITEM);
        block.putU8(ITEM_CREATE_FLAGS);
        block.putU32(Guid.low(guid));
        block.putU32(ITEM_HIGHGUID);
        writeValues(block, v);
        return wrap(block);
    }

    private static long containedGuid(Item it, long ownerGuid, Iterable<Item> carried) {
        if (it.bag == 0 || carried == null) {
            return ownerGuid;
        }
        for (Item holder : carried) {
            if (holder != it && holder.bag == 0 && holder.slot == it.bag && isContainer(holder)) {
                return itemGuid(holder);
            }
        }
        return ownerGuid;
    }

    private static void writeBagSlots(int[] values, Item bag, Iterable<Item> carried) {
        if (carried == null || bag.slot == 0) {
            return;
        }
        for (Item child : carried) {
            if (child == bag || child.bag == 0 || child.bag != bag.slot) {
                continue;
            }
            int field = UpdateFields.CONTAINER_FIELD_SLOT_1 + child.slot * 2;
            if (field < 0 || field + 1 >= values.length) {
                continue;
            }
            long guid = itemGuid(child);
            values[field] = (int) guid;
            values[field + 1] = (int) (guid >>> 32);
        }
    }

    public static byte[] values(Unit u, int... fields) {
        return values(u, i -> u.values[i], fields);
    }

    /** VALUES block where {@code viewerValue} may replace a field per viewer (Object::BuildValuesUpdate). */
    public static byte[] values(Unit u, IntUnaryOperator viewerValue, int... fields) {
        return values(u.guid, u.values.length, viewerValue, fields);
    }

    /** One GUID field on an item or bag (slot clear writes 0). CMaNGOS SetGuidValue. */
    public static byte[] valuesItemGuid(Item it, int field, long guid) {
        int end = isContainer(it) ? UpdateFields.CONTAINER_END : UpdateFields.ITEM_END;
        return values(itemGuid(it), end, f -> {
            if (f == field) {
                return (int) guid;
            }
            if (f == field + 1) {
                return (int) (guid >>> 32);
            }
            return 0;
        }, field, field + 1);
    }

    public static byte[] valuesItem(Item it, int... fields) {
        int end = isContainer(it) ? UpdateFields.CONTAINER_END : UpdateFields.ITEM_END;
        return values(itemGuid(it), end, f -> {
            if (f == UpdateFields.ITEM_FIELD_STACK_COUNT) {
                return Math.max(1, it.count);
            }
            if (f == UpdateFields.ITEM_FIELD_DURABILITY) {
                return it.durability;
            }
            if (f == UpdateFields.ITEM_FIELD_MAXDURABILITY) {
                return it.maxDurability;
            }
            if (f == UpdateFields.ITEM_FIELD_FLAGS) {
                return it.flags;
            }
            return 0;
        }, fields);
    }

    static byte[] values(long guid, int count, IntUnaryOperator viewerValue, int... fields) {
        WowBuffer block = new WowBuffer(64 + fields.length * 4);
        block.putU8(UPDATETYPE_VALUES);
        block.putPackedGuid(guid);
        int nblocks = (count + 31) / 32;
        block.putU8(nblocks);
        int[] mask = new int[nblocks];
        for (int f : fields) {
            if (f >= 0 && f < count) {
                mask[f / 32] |= 1 << (f % 32);
            }
        }
        for (int m : mask) {
            block.putU32(m);
        }
        for (int i = 0; i < count; i++) {
            if ((mask[i / 32] & (1 << (i % 32))) != 0) {
                block.putU32(viewerValue.applyAsInt(i));
            }
        }
        return wrap(block);
    }

    public static void writeValues(WowBuffer out, Unit u, boolean owner) {
        int count = u.values.length;
        int blocks = (count + 31) / 32;
        out.putU8(blocks);
        int[] mask = new int[blocks];
        for (int i = 0; i < count; i++) {
            if (u.values[i] != 0 && u.visibleToOwner(i, owner)) {
                mask[i / 32] |= 1 << (i % 32);
            }
        }
        for (int m : mask) {
            out.putU32(m);
        }
        for (int i = 0; i < count; i++) {
            if ((mask[i / 32] & (1 << (i % 32))) != 0) {
                out.putU32(u.values[i]);
            }
        }
    }

    static void writeValues(WowBuffer out, int[] values) {
        int count = values.length;
        int blocks = (count + 31) / 32;
        out.putU8(blocks);
        int[] mask = new int[blocks];
        for (int i = 0; i < count; i++) {
            if (values[i] != 0) {
                mask[i / 32] |= 1 << (i % 32);
            }
        }
        for (int m : mask) {
            out.putU32(m);
        }
        for (int i = 0; i < count; i++) {
            if ((mask[i / 32] & (1 << (i % 32))) != 0) {
                out.putU32(values[i]);
            }
        }
    }

    static byte[] wrap(WowBuffer block) {
        WowBuffer pkt = new WowBuffer(block.size() + 8);
        pkt.putU32(1);
        pkt.putU8(0);
        pkt.putBytes(block.array());
        return pkt.array();
    }

    private static final ThreadLocal<Deflater> DEFLATER = ThreadLocal.withInitial(() -> new Deflater(1));

    public static Compressed maybeCompress(byte[] uncompressed) {
        if (uncompressed.length <= 100) {
            return new Compressed(Opcodes.SMSG_UPDATE_OBJECT, uncompressed);
        }
        Deflater def = DEFLATER.get();
        def.reset();
        def.setInput(uncompressed);
        def.finish();
        ByteArrayOutputStream bos = new ByteArrayOutputStream(uncompressed.length);
        byte[] buf = new byte[1024];
        while (!def.finished()) {
            int n = def.deflate(buf);
            bos.write(buf, 0, n);
        }
        byte[] z = bos.toByteArray();
        WowBuffer out = new WowBuffer(z.length + 4);
        out.putU32(uncompressed.length);
        out.putBytes(z);
        return new Compressed(Opcodes.SMSG_COMPRESSED_UPDATE_OBJECT, out.array());
    }

    public record Compressed(int opcode, byte[] payload) {}
}
