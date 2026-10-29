package org.tbc.world.spell;

import org.tbc.common.WowBuffer;

/** Small S2C codecs for totem, duel, and play-sound spell effects. */
final class SpellMiscPackets {
    private SpellMiscPackets() {}

    /** SMSG_TOTEM_CREATED 0x412: slot, GO guid, extra 0, duration 0. */
    static byte[] encodeTotemCreated(int slot, long guid) {
        WowBuffer b = new WowBuffer(17);
        b.putU8(slot);
        b.putU64(guid);
        b.putU32(0);
        b.putU32(0);
        return b.array();
    }

    /** SMSG_DUEL_REQUESTED 0x167: raw arbiter GO guid, raw caster guid. */
    static byte[] encodeDuelRequested(long flagGuid, long casterGuid) {
        WowBuffer b = new WowBuffer(16);
        b.putU64(flagGuid);
        b.putU64(casterGuid);
        return b.array();
    }

    /** SMSG_PLAY_SOUND 0x2D2: uint32 soundId. */
    static byte[] encodePlaySound(int soundId) {
        WowBuffer b = new WowBuffer(4);
        b.putU32(soundId);
        return b.array();
    }

    /** SMSG_PLAY_MUSIC 0x277: uint32 soundId. */
    static byte[] encodePlayMusic(int soundId) {
        WowBuffer b = new WowBuffer(4);
        b.putU32(soundId);
        return b.array();
    }
}
