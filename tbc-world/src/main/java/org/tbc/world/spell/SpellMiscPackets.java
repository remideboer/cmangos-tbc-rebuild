package org.tbc.world.spell;

import org.tbc.common.WowBuffer;
import org.tbc.world.entity.Unit;

/** Small S2C codecs for totem, duel, play-sound, summon, and proficiency spell effects. */
public final class SpellMiscPackets {
    private SpellMiscPackets() {}

    /** SMSG_SUMMON_REQUEST 0x2AB: summoner guid, area, auto-decline ms. */
    static byte[] encodeSummonRequest(Unit caster, int delayMs) {
        if (caster == null) {
            return new byte[0];
        }
        WowBuffer b = new WowBuffer(16);
        b.putU64(caster.guid);
        b.putU32(caster.areaId);
        b.putU32(delayMs);
        return b.array();
    }

    /** SMSG_SET_PROFICIENCY 0x127: uint8 itemClass, uint32 subclassMask. */
    static byte[] encodeSetProficiency(int itemClass, int itemSubclassMask) {
        WowBuffer b = new WowBuffer(5);
        b.putU8(itemClass);
        b.putU32(itemSubclassMask);
        return b.array();
    }

    /** SMSG_TOTEM_CREATED 0x412 for a trap: no duration and no spell. */
    static byte[] encodeTotemCreated(int slot, long guid) {
        return encodeTotemCreated(slot, guid, 0, 0);
    }

    /** SMSG_TOTEM_CREATED 0x412: slot, raw guid, duration in ms, spell. */
    static byte[] encodeTotemCreated(int slot, long guid, int durationMs, int spell) {
        WowBuffer b = new WowBuffer(17);
        b.putU8(slot);
        b.putU64(guid);
        b.putU32(durationMs);
        b.putU32(spell);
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

    /**
     * SMSG_SPELLSTEALLOG: packed victim, packed caster, steal spellId, unused 0, stolen
     * count, then each stolen spellId + uint8 0 (steal not transfer).
     */
    static byte[] encodeSpellStealLog(Unit victim, Unit caster, int stealSpellId, int stolenSpellId) {
        WowBuffer b = new WowBuffer(32);
        b.putPackedGuid(victim.guid);
        b.putPackedGuid(caster.guid);
        b.putU32(stealSpellId);
        b.putU8(0);
        b.putU32(1);
        b.putU32(stolenSpellId);
        b.putU8(0);
        return b.array();
    }

    /**
     * movement.md SMSG_MOVE_KNOCK_BACK (0x0EF): packed GUID, counter, vcos, vsin, horiz, -vert.
     */
    public static byte[] encodeMoveKnockBack(Unit who, int counter) {
        if (who == null || !who.knockBack.hasKnockBack()) {
            return new byte[0];
        }
        WowBuffer b = new WowBuffer(32);
        b.putPackedGuid(who.guid);
        b.putU32(counter);
        b.putFloat(who.knockBack.knockBackVcos());
        b.putFloat(who.knockBack.knockBackVsin());
        b.putFloat(who.knockBack.knockBackHoriz());
        b.putFloat(-who.knockBack.knockBackVert());
        return b.array();
    }
}
