package org.tbc.world.net.wow8606;

import org.tbc.common.WowBuffer;
import org.tbc.world.entity.DynamicObject;
import org.tbc.world.entity.GameObject;
import org.tbc.world.entity.Guid;
import org.tbc.world.entity.Item;
import org.tbc.world.entity.Player;
import org.tbc.world.entity.Unit;
import org.tbc.world.spell.GameObjectUse;

import java.util.Arrays;
import java.util.Collection;
import java.util.function.IntUnaryOperator;
import java.util.stream.IntStream;
import java.util.zip.Deflater;
import java.io.ByteArrayOutputStream;

/**
 * Writes SMSG_UPDATE_OBJECT, the packet that makes a unit, an item or an object appear at a client, or changes the
 * values of one that it knows. It leaves out what only the owner may see, and compresses what is long.
 * spec/03-protocol/packets/update-object.md
 *
 * <p>Changes when: the layout of that packet changes, or another kind of object is sent.
 * <p>Works with: {@link UpdateFields} (the numbers of the fields), {@code Entity} (the values), {@code Broadcaster}
 * (sends the packet to who is near).
 */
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
    /** GameObject::m_updateFlag on 2.4.3 — LOWGUID | HIGHGUID | HAS_POSITION. */
    public static final int GO_CREATE_FLAGS =
            Unit.UPDATEFLAG_LOWGUID | Unit.UPDATEFLAG_HIGHGUID | Unit.UPDATEFLAG_HAS_POSITION;
    /** ObjectGuid::GetHigh() for HIGHGUID_GAMEOBJECT. */
    public static final int GO_HIGHGUID = 0xF110;
    /** SharedDefines GO_DYNFLAG_LO_ACTIVATE | GO_DYNFLAG_LO_SPARKLE. */
    public static final int GO_DYNFLAG_SPARKLE = 0x09;
    public static final int GO_DYNFLAG_ACTIVATE = 0x01;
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
            block.putFloat(u instanceof Player ? u.speeds.walkSpeed() : u.speeds.shownWalkSpeed());
            block.putFloat(u.runSpeed());
            block.putFloat(RUN_BACK);
            block.putFloat(u.speeds.swimSpeed());
            block.putFloat(SWIM_BACK);
            block.putFloat(u.speeds.flightSpeed());
            block.putFloat(FLIGHT_BACK);
            block.putFloat(TURN);
        }
        if ((flags & Unit.UPDATEFLAG_HIGHGUID) != 0) {
            block.putU32(0);
        }
        writeValues(block, u, self);
        return wrap(block);
    }

    /** TEMP_ENCHANTMENT_SLOT (1) of the enchantment fields: id, duration, charges. */
    public static final int ITEM_TEMP_ENCHANT = UpdateFields.ITEM_FIELD_ENCHANTMENT_1_1 + 3;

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
        System.arraycopy(it.charges, 0, v, UpdateFields.ITEM_FIELD_SPELL_CHARGES, it.charges.length);
        v[UpdateFields.ITEM_FIELD_FLAGS] = it.dynamicFlags();
        if (it.maxDurability > 0) {
            v[UpdateFields.ITEM_FIELD_DURABILITY] = it.durability;
            v[UpdateFields.ITEM_FIELD_MAXDURABILITY] = it.maxDurability;
        }
        for (int slot = 0; slot < Item.ENCHANT_SLOTS; slot++) {
            v[UpdateFields.ITEM_FIELD_ENCHANTMENT_1_1 + slot * Item.ENCHANT_FIELDS] = it.enchantIn(slot);
        }
        v[UpdateFields.ITEM_FIELD_PROPERTY_SEED] = it.propertySeed;
        v[UpdateFields.ITEM_FIELD_RANDOM_PROPERTIES_ID] = it.randomProperty;
        if (it.tempEnchant != 0) {
            v[ITEM_TEMP_ENCHANT] = it.tempEnchant;
            v[ITEM_TEMP_ENCHANT + 1] = it.tempEnchantMs;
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

    /**
     * First create of a game object. update-object.md typeId 5, flags 0x58, position then low/high guid.
     * Chests, generics, spell foci and goobers sparkle; quest givers are only activatable.
     */
    public static byte[] createGameObject(GameObject go) {
        return createGameObject(go, true);
    }

    /** {@code sparkle} is false when this viewer no longer has a quest reason to use the chest. */
    public static byte[] createGameObject(GameObject go, boolean sparkle) {
        go.setGuid(UpdateFields.OBJECT_FIELD_GUID, go.guid);
        go.setInt(UpdateFields.OBJECT_FIELD_TYPE, 0x21);
        go.setInt(UpdateFields.OBJECT_FIELD_ENTRY, go.entry);
        go.setFloat(UpdateFields.OBJECT_FIELD_SCALE_X, go.size > 0f ? go.size : 1f);
        go.setInt(UpdateFields.GAMEOBJECT_DISPLAYID, go.displayId);
        go.setInt(UpdateFields.GAMEOBJECT_FLAGS, go.flags);
        go.setFloat(UpdateFields.GAMEOBJECT_ROTATION, go.rot0);
        go.setFloat(UpdateFields.GAMEOBJECT_ROTATION + 1, go.rot1);
        float rot2 = go.rot2;
        float rot3 = go.rot3;
        if (rot2 == 0f && rot3 == 0f) {
            rot2 = (float) Math.sin(go.o / 2.0);
            rot3 = (float) Math.cos(go.o / 2.0);
        }
        go.setFloat(UpdateFields.GAMEOBJECT_ROTATION + 2, rot2);
        go.setFloat(UpdateFields.GAMEOBJECT_ROTATION + 3, rot3);
        go.setFloat(UpdateFields.GAMEOBJECT_FACING, go.o);
        go.setInt(UpdateFields.GAMEOBJECT_STATE, go.state);
        go.setFloat(UpdateFields.GAMEOBJECT_POS_X, go.x);
        go.setFloat(UpdateFields.GAMEOBJECT_POS_Y, go.y);
        go.setFloat(UpdateFields.GAMEOBJECT_POS_Z, go.z);
        boolean lootSparkle = go.type == GameObjectUse.TYPE_CHEST || go.type == GameObjectUse.TYPE_GENERIC
                || go.type == GameObjectUse.TYPE_SPELL_FOCUS || go.type == GameObjectUse.TYPE_GOOBER;
        if (sparkle && lootSparkle) {
            go.setInt(UpdateFields.GAMEOBJECT_DYN_FLAGS, GO_DYNFLAG_SPARKLE);
        } else if (go.type == GameObject.TYPE_QUESTGIVER) {
            go.setInt(UpdateFields.GAMEOBJECT_DYN_FLAGS, GO_DYNFLAG_ACTIVATE);
        } else if (lootSparkle) {
            go.setInt(UpdateFields.GAMEOBJECT_DYN_FLAGS, 0);
        }
        go.setInt(UpdateFields.GAMEOBJECT_FACTION, go.faction);
        go.setInt(UpdateFields.GAMEOBJECT_TYPE_ID, go.type);
        WowBuffer block = new WowBuffer(256);
        block.putU8(UPDATETYPE_CREATE_OBJECT2);
        block.putPackedGuid(go.guid);
        block.putU8(GameObject.TYPEID_GAMEOBJECT);
        block.putU8(GO_CREATE_FLAGS);
        block.putFloat(go.x);
        block.putFloat(go.y);
        block.putFloat(go.z);
        block.putFloat(go.o);
        block.putU32(Guid.low(go.guid));
        block.putU32((int) ((go.guid >>> 48) & 0xFFFFL));
        writeValues(block, go.values, sparkle ? -1 : UpdateFields.GAMEOBJECT_DYN_FLAGS);
        return wrap(block);
    }

    /** update-object.md typeId 6: the flags, position and guid of a game object. */
    public static byte[] createDynamicObject(DynamicObject patch) {
        patch.setGuid(UpdateFields.OBJECT_FIELD_GUID, patch.guid);
        patch.setFloat(UpdateFields.OBJECT_FIELD_SCALE_X, 1f);
        WowBuffer block = new WowBuffer(128);
        block.putU8(UPDATETYPE_CREATE_OBJECT2);
        block.putPackedGuid(patch.guid);
        block.putU8(DynamicObject.TYPEID_DYNAMICOBJECT);
        block.putU8(GO_CREATE_FLAGS);
        block.putFloat(patch.x);
        block.putFloat(patch.y);
        block.putFloat(patch.z);
        block.putFloat(patch.o);
        block.putU32(Guid.low(patch.guid));
        block.putU32((int) ((patch.guid >>> 48) & 0xFFFFL));
        writeValues(block, patch.values, -1);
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

    /** The client drops these objects without a sound: they, or it, went too far away. */
    public static byte[] outOfRange(Collection<Long> guids) {
        WowBuffer b = new WowBuffer(10 + guids.size() * 9);
        b.putU32(1);
        b.putU8(0);
        b.putU8(UPDATETYPE_OUT_OF_RANGE);
        b.putU32(guids.size());
        guids.forEach(b::putPackedGuid);
        return b.array();
    }

    /** VALUES block where {@code viewerValue} may replace a field per viewer (Object::BuildValuesUpdate). */
    public static byte[] values(Unit u, IntUnaryOperator viewerValue, int... fields) {
        return values(u.guid, u.values.length, viewerValue, withAuraState(withWholeGuids(fields)));
    }

    /** VALUES block of a game object; state and flags come from its fields, as in the create packet. */
    public static byte[] valuesGameObject(GameObject go, int... fields) {
        go.setInt(UpdateFields.GAMEOBJECT_STATE, go.state);
        go.setInt(UpdateFields.GAMEOBJECT_FLAGS, go.flags);
        return values(go.guid, go.values.length, i -> go.values[i], fields);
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
            if (f >= UpdateFields.ITEM_FIELD_SPELL_CHARGES
                    && f < UpdateFields.ITEM_FIELD_SPELL_CHARGES + it.charges.length) {
                return it.charges[f - UpdateFields.ITEM_FIELD_SPELL_CHARGES];
            }
            if (f == UpdateFields.ITEM_FIELD_DURABILITY) {
                return it.durability;
            }
            if (f == UpdateFields.ITEM_FIELD_MAXDURABILITY) {
                return it.maxDurability;
            }
            if (f == UpdateFields.ITEM_FIELD_FLAGS) {
                return it.dynamicFlags();
            }
            if (f == ITEM_TEMP_ENCHANT) {
                return it.tempEnchant;
            }
            if (f == ITEM_TEMP_ENCHANT + 1) {
                return it.tempEnchantMs;
            }
            int enchant = f - UpdateFields.ITEM_FIELD_ENCHANTMENT_1_1;
            if (enchant >= 0 && enchant % Item.ENCHANT_FIELDS == 0) {
                return it.enchantIn(enchant / Item.ENCHANT_FIELDS);
            }
            return 0;
        }, fields);
    }

    /**
     * A GUID takes two fields. With only the first half of UNIT_FIELD_SUMMON client 8606 takes the pet for a player,
     * asks for its name and crashes on the race of nobody when it draws PetFrame (0055DD41).
     */
    private static int[] withWholeGuids(int[] fields) {
        return IntStream.of(fields).flatMap(f -> f >= UpdateFields.UNIT_FIELD_CHARM
                && f <= UpdateFields.UNIT_FIELD_CHANNEL_OBJECT && (f - UpdateFields.UNIT_FIELD_CHARM) % 2 == 0
                ? IntStream.of(f, f + 1) : IntStream.of(f)).toArray();
    }

    /**
     * Health decides the under-20% and under-35% aura states, and an aura can give one as well (Immolate), so those
     * fields travel together.
     */
    private static int[] withAuraState(int[] fields) {
        for (int f : fields) {
            if (f == UpdateFields.UNIT_FIELD_HEALTH || f >= UpdateFields.UNIT_FIELD_AURA
                    && f < UpdateFields.UNIT_FIELD_AURAFLAGS) {
                int[] both = Arrays.copyOf(fields, fields.length + 1);
                both[fields.length] = UpdateFields.UNIT_FIELD_AURASTATE;
                return both;
            }
        }
        return fields;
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
        writeValues(out, values, -1);
    }

    /** {@code forceField} is written even when it is 0, so a chest can be created with no sparkle. */
    static void writeValues(WowBuffer out, int[] values, int forceField) {
        int count = values.length;
        int blocks = (count + 31) / 32;
        out.putU8(blocks);
        int[] mask = new int[blocks];
        for (int i = 0; i < count; i++) {
            if (values[i] != 0 || i == forceField) {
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
