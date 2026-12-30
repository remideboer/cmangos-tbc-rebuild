package org.tbc.world.entity;

/**
 * The number that names every object in the game for client and server, and says of which kind it is: player,
 * creature, item, object, pet. The high part is the kind; that of a player is 0.
 */
public final class Guid {
    public static final int HIGH_PLAYER = 0;
    public static final int HIGH_UNIT = 0xF1300000; // packed in high 32 of 64-bit in TBC variants
    public static final long HIGH_CREATURE = 0xF130000000000000L;
    /** ObjectGuid HIGHGUID_PET — the 8606 client uses this identity for pet UI/control. */
    public static final long HIGH_PET = 0xF140000000000000L;
    public static final long HIGH_GAMEOBJECT = 0xF110000000000000L;
    public static final long HIGH_DYNAMICOBJECT = 0xF100000000000000L;
    public static final long HIGH_ITEM = 0x4000000000000000L;
    public static final long HIGH_CORPSE = 0xF101000000000000L;
    /** ObjectGuid(HIGHGUID_GROUP, id) — high 16 bits 0x1F50. */
    public static final long HIGH_GROUP = 0x1F50000000000000L;

    private Guid() {}

    public static long player(int low) {
        return low & 0xFFFFFFFFL;
    }

    public static int low(long guid) {
        return (int) guid;
    }

    public static boolean isPlayer(long guid) {
        return (guid >>> 48) == 0;
    }

    /** CMaNGOS ObjectGuid(HIGHGUID_PET, pet_number, counter). */
    public static long pet(int petNumber, int counter) {
        return HIGH_PET | ((petNumber & 0xFFFFFFL) << 24) | (counter & 0xFFFFFFL);
    }

    public static int petNumber(long guid) {
        return (int) ((guid >>> 24) & 0xFFFFFFL);
    }
}
