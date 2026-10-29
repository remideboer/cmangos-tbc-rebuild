package org.tbc.world.spell;

import org.tbc.common.WowBuffer;

/** Loot / skin / open-lock S2C codecs used by spell effects. */
final class SpellLootPackets {
    private SpellLootPackets() {}

    /** SMSG_LOOT_RESPONSE 0x160: item guid + clientLootType 2. */
    static byte[] encodeOpenLockLoot(long guid) {
        return encodeSkinningLoot(guid);
    }

    /** SMSG_LOOT_RESPONSE 0x160: item guid + clientLootType 2. */
    static byte[] encodeProspectingLoot(long guid) {
        return encodeSkinningLoot(guid);
    }

    /** SMSG_LOOT_RESPONSE 0x160: item guid + clientLootType 2. */
    static byte[] encodeDisenchantLoot(long guid) {
        return encodeSkinningLoot(guid);
    }

    /** SMSG_LOOT_RESPONSE 0x160: guid + clientLootType 2 + gold 0 + itemCount 0. */
    static byte[] encodePickpocketLoot(long guid) {
        return encodeSkinningLoot(guid);
    }

    /** SMSG_LOOT_RESPONSE 0x160: guid + clientLootType 2 + gold 0 + itemCount 0. */
    static byte[] encodeSkinningLoot(long guid) {
        WowBuffer b = new WowBuffer(16);
        b.putU64(guid);
        b.putU8(2);
        b.putU32(0);
        b.putU8(0);
        return b.array();
    }

    /** SMSG_PLAYER_SKINNED 0x2BC: uint8 repop (Released spirit this skin). */
    static byte[] encodePlayerSkinned(int repop) {
        WowBuffer b = new WowBuffer(1);
        b.putU8(repop);
        return b.array();
    }

    /** SMSG_LOOT_RESPONSE 0x160: corpse guid + CLIENT_LOOT_CORPSE (1). */
    static byte[] encodeInsigniaLoot(long guid) {
        WowBuffer b = new WowBuffer(16);
        b.putU64(guid);
        b.putU8(1);
        b.putU32(0);
        b.putU8(0);
        return b.array();
    }
}
