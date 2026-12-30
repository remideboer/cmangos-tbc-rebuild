package org.tbc.world.spell;

import org.tbc.common.WowBuffer;

/**
 * The targets of a cast: a unit, an object, an item, a place or a name. Reads them as the client sends them and writes
 * them as the client expects them, which is not the same (spell.md).
 *
 * <p>Changes when: the client turns out to send or expect them in another way.
 * <p>Works with: {@code CombatHandler} (reads them from a cast), {@link SpellCastPackets} (writes them),
 * {@link AreaTargets} (starts from the place).
 */
public final class SpellCastTargets {
    public static final int UNIT = 0x00000002;
    public static final int ITEM = 0x00000010;
    public static final int SOURCE_LOCATION = 0x00000020;
    public static final int DEST_LOCATION = 0x00000040;
    public static final int UNIT_ENEMY = 0x00000080;
    public static final int GAMEOBJECT = 0x00000800;
    public static final int TRADE_ITEM = 0x00001000;
    public static final int STRING = 0x00002000;
    public static final int LOCKED = 0x00004000;
    public static final int UNIT_MINIPET = 0x00010000;
    public static final int UNIT_READ = UNIT | UNIT_ENEMY | UNIT_MINIPET;
    public static final int GO_READ = GAMEOBJECT | LOCKED;
    public static final int ITEM_READ = ITEM | TRADE_ITEM;

    public int mask;
    public long unitGuid;
    public long gameObjectGuid;
    public long itemGuid;
    public float srcX;
    public float srcY;
    public float srcZ;
    public float destX;
    public float destY;
    public float destZ;
    public String targetString = "";
    /** Spell::m_CastItem as the client knows it; 0 when no item was used. Not part of the target block. */
    public long castItemGuid;
    /** Display id and inventory type of the projectile of a shot; null for any other spell. Follows the target block. */
    public int[] ammo;

    public static SpellCastTargets read(WowBuffer in, long castItemGuid) {
        SpellCastTargets t = read(in);
        t.castItemGuid = castItemGuid;
        return t;
    }

    public static SpellCastTargets read(WowBuffer in) {
        SpellCastTargets t = new SpellCastTargets();
        if (in.remaining() < 4) {
            return t;
        }
        t.mask = in.getU32();
        if (t.mask == 0) {
            return t;
        }
        if ((t.mask & UNIT_READ) != 0 && in.remaining() > 0) {
            t.unitGuid = in.getPackedGuid();
        }
        if ((t.mask & GO_READ) != 0 && in.remaining() > 0) {
            t.gameObjectGuid = in.getPackedGuid();
        }
        if ((t.mask & ITEM_READ) != 0 && in.remaining() > 0) {
            t.itemGuid = in.getPackedGuid();
        }
        if ((t.mask & SOURCE_LOCATION) != 0 && in.remaining() >= 12) {
            t.srcX = in.getFloat();
            t.srcY = in.getFloat();
            t.srcZ = in.getFloat();
        }
        if ((t.mask & DEST_LOCATION) != 0 && in.remaining() >= 12) {
            t.destX = in.getFloat();
            t.destY = in.getFloat();
            t.destZ = in.getFloat();
        }
        if ((t.mask & STRING) != 0 && in.remaining() > 0) {
            t.targetString = in.getCString();
        }
        return t;
    }

    /** The block of a cast at one unit. */
    public static SpellCastTargets unit(long guid) {
        SpellCastTargets t = new SpellCastTargets();
        t.mask = UNIT;
        t.unitGuid = guid;
        return t;
    }

    SpellCastTargets copy() {
        SpellCastTargets t = new SpellCastTargets();
        t.mask = mask;
        t.unitGuid = unitGuid;
        t.gameObjectGuid = gameObjectGuid;
        t.itemGuid = itemGuid;
        t.ammo = ammo;
        t.source(srcX, srcY, srcZ);
        t.dest(destX, destY, destZ);
        t.mask = mask;
        t.targetString = targetString;
        t.castItemGuid = castItemGuid;
        return t;
    }

    void source(float x, float y, float z) {
        mask |= SOURCE_LOCATION;
        srcX = x;
        srcY = y;
        srcZ = z;
    }

    void dest(float x, float y, float z) {
        mask |= DEST_LOCATION;
        destX = x;
        destY = y;
        destZ = z;
    }

    /** The block of a second spell at {@code guid}, on the spot that the first one was aimed at. */
    SpellCastTargets passedOn(long guid) {
        SpellCastTargets t = unit(guid);
        if ((mask & DEST_LOCATION) != 0) {
            t.dest(destX, destY, destZ);
        }
        return t;
    }

    public void write(WowBuffer out) {
        out.putU32(mask);
        if ((mask & UNIT) != 0) {
            out.putPackedGuid(unitGuid);
        } else if ((mask & GAMEOBJECT) != 0) {
            out.putPackedGuid(gameObjectGuid);
        } else if ((mask & UNIT_MINIPET) != 0) {
            out.putU8(0);
        }
        if ((mask & ITEM_READ) != 0) {
            if (itemGuid != 0) {
                out.putPackedGuid(itemGuid);
            } else {
                out.putU8(0);
            }
        }
        if ((mask & SOURCE_LOCATION) != 0) {
            out.putFloat(srcX);
            out.putFloat(srcY);
            out.putFloat(srcZ);
        }
        if ((mask & DEST_LOCATION) != 0) {
            out.putFloat(destX);
            out.putFloat(destY);
            out.putFloat(destZ);
        }
        if ((mask & STRING) != 0) {
            out.putCString(targetString == null ? "" : targetString);
        }
    }
}
