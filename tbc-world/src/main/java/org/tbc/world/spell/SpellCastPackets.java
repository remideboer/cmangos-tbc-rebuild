package org.tbc.world.spell;

import org.tbc.common.WowBuffer;

/** SMSG_SPELL_START / GO / miss / heal / non-melee damage wire codecs. */
final class SpellCastPackets {
    private SpellCastPackets() {}

    static byte[] encodeStart(long caster, int spellId, int castCount, SpellCastTargets targets) {
        return encodeStart(caster, spellId, castCount, 0, targets);
    }

    /** spell.md SMSG_SPELL_START: caster ×2 packed, spellId, castCount, castFlags, timer (ms), targets. */
    static byte[] encodeStart(long caster, int spellId, int castCount, int timerMs, SpellCastTargets targets) {
        WowBuffer b = new WowBuffer(64);
        b.putPackedGuid(caster);
        b.putPackedGuid(caster);
        b.putU32(spellId);
        b.putU8(castCount);
        b.putU16(SpellEngine.CAST_FLAG_UNKNOWN2);
        b.putU32(timerMs);
        targets.write(b);
        return b.array();
    }

    static byte[] encodeGo(long caster, long hit, int spellId, long nowMs, SpellCastTargets targets) {
        return encodeGo(caster, hit, spellId, nowMs, targets, 0);
    }

    static byte[] encodeGo(long caster, long target, int spellId, long nowMs, SpellCastTargets targets, int missInfo) {
        WowBuffer b = new WowBuffer(80);
        b.putPackedGuid(caster);
        b.putPackedGuid(caster);
        b.putU32(spellId);
        b.putU16(SpellEngine.CAST_FLAG_UNKNOWN9);
        b.putU32((int) nowMs);
        if (missInfo == 0) {
            b.putU8(1);
            b.putU64(target);
            b.putU8(0);
        } else {
            b.putU8(0);
            b.putU8(1);
            b.putU64(target);
            b.putU8(missInfo);
        }
        targets.write(b);
        return b.array();
    }

    static byte[] encodeSpellLogMiss(int spellId, long caster, long target) {
        WowBuffer b = new WowBuffer(32);
        b.putU32(spellId);
        b.putU64(caster);
        b.putU8(0);
        b.putU32(1);
        b.putU64(target);
        b.putU8(SpellEngine.SPELL_MISS_MISS);
        return b.array();
    }

    /** Unit::SendEnergizeSpellLog — packed victim, packed caster, spellId, powerType, amount. */
    static byte[] encodeEnergizeLog(long victim, long caster, int spellId, int powerType, int amount) {
        WowBuffer b = new WowBuffer(32);
        b.putPackedGuid(victim);
        b.putPackedGuid(caster);
        b.putU32(spellId);
        b.putU32(powerType);
        b.putU32(amount);
        return b.array();
    }

    /** Unit::SendHealSpellLog — packed victim, packed caster, spellId, amount, critical, unused. */
    static byte[] encodeHealLog(long victim, long caster, int spellId, int amount, boolean critical) {
        WowBuffer b = new WowBuffer(32);
        b.putPackedGuid(victim);
        b.putPackedGuid(caster);
        b.putU32(spellId);
        b.putU32(amount);
        b.putU8(critical ? 1 : 0);
        b.putU8(0);
        return b.array();
    }

    static byte[] encodeDamageLog(long target, long attacker, SpellEngine.SpellInfo sp, int damage) {
        return encodeDamageLog(target, attacker, sp, damage, 0, 0);
    }

    /**
     * {@code SMSG_SPELLNONMELEEDAMAGELOG}: damage is after absorb/resist; resist field is signed
     * amount resisted (holy school is never partial-resisted — CMaNGOS clears HOLY from the mask).
     */
    static byte[] encodeDamageLog(long target, long attacker, SpellEngine.SpellInfo sp, int damage,
                                  int absorb, int resist) {
        WowBuffer b = new WowBuffer(64);
        b.putPackedGuid(target);
        b.putPackedGuid(attacker);
        b.putU32(sp.id());
        b.putU32(damage);
        b.putU8(sp.school());
        b.putU32(absorb);
        b.putU32(resist);
        b.putU8(0);
        b.putU8(0);
        b.putU32(0);
        b.putU32(0);
        b.putU8(0);
        return b.array();
    }
}
