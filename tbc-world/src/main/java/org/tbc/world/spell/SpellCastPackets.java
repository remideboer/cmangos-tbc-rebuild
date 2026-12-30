package org.tbc.world.spell;

import org.tbc.common.WowBuffer;
import org.tbc.world.entity.Unit;

import java.util.List;
import java.util.Map;

/**
 * Writes what clients see of a cast: start, launch, a miss, healing and damage (SMSG_SPELL_START, SMSG_SPELL_GO and
 * the combat log). Knows no rules of spells.
 *
 * <p>Changes when: the layout of one of these packets turns out to be different.
 * <p>Works with: {@link SpellCastTargets} (the block with the targets), {@link SpellCastFinish}, {@link MeleeAbility}
 * and {@link Drains} (send them).
 */
public final class SpellCastPackets {
    private static final int CAST_FLAG_AMMO = 0x20;
    /** SpellDefines.h CAST_FLAG_UNKNOWN7: the first guid is the cast item, which starts its cooldown in the client. */
    static final int CAST_FLAG_CAST_ITEM = 0x40;

    /** The counts are one byte. */
    private static final int GO_LIST = 255;

    private SpellCastPackets() {}

    public static byte[] encodeStart(long caster, int spellId, int castCount, SpellCastTargets targets) {
        return encodeStart(caster, spellId, castCount, 0, targets);
    }

    /** spell.md SMSG_SPELL_START: cast item or caster packed, caster packed, spellId, castCount, castFlags, timer (ms), targets. */
    public static byte[] encodeStart(long caster, int spellId, int castCount, int timerMs, SpellCastTargets targets) {
        WowBuffer b = new WowBuffer(64);
        b.putPackedGuid(targets.castItemGuid != 0 ? targets.castItemGuid : caster);
        b.putPackedGuid(caster);
        b.putU32(spellId);
        b.putU8(castCount);
        b.putU16(SpellEngine.CAST_FLAG_UNKNOWN2 | ammoFlag(targets));
        b.putU32(timerMs);
        targets.write(b);
        writeAmmo(b, targets);
        return b.array();
    }

    public static byte[] encodeGo(long caster, long hit, int spellId, long nowMs, SpellCastTargets targets) {
        return encodeGo(caster, hit, spellId, nowMs, targets, 0);
    }

    public static byte[] encodeGo(long caster, long target, int spellId, long nowMs, SpellCastTargets targets, int missInfo) {
        return missInfo == 0 ? encodeGo(caster, List.of(target), Map.of(), spellId, nowMs, targets)
                : encodeGo(caster, List.of(), Map.of(target, missInfo), spellId, nowMs, targets);
    }

    public static byte[] encodeGo(long caster, List<Unit> hits, int spellId, long nowMs, SpellCastTargets targets) {
        return encodeGo(caster, hits.stream().map(u -> u.guid).toList(), Map.of(), spellId, nowMs, targets);
    }

    /** {@code misses}: who the spell missed, with the SpellMissInfo. */
    public static byte[] encodeGo(long caster, List<Long> hits, Map<Long, Integer> misses, int spellId, long nowMs,
                           SpellCastTargets targets) {
        WowBuffer b = new WowBuffer(80);
        b.putPackedGuid(targets.castItemGuid != 0 ? targets.castItemGuid : caster);
        b.putPackedGuid(caster);
        b.putU32(spellId);
        b.putU16(SpellEngine.CAST_FLAG_UNKNOWN9 | (targets.castItemGuid != 0 ? CAST_FLAG_CAST_ITEM : 0) | ammoFlag(targets));
        b.putU32((int) nowMs);
        b.putU8(Math.min(hits.size(), GO_LIST));
        hits.stream().limit(GO_LIST).forEach(b::putU64);
        b.putU8(Math.min(misses.size(), GO_LIST));
        misses.entrySet().stream().limit(GO_LIST).forEach(miss -> {
            b.putU64(miss.getKey());
            b.putU8(miss.getValue() & 0xFF);
            if ((miss.getValue() & 0xFF) == Reflection.MISS_REFLECT) {
                b.putU8(miss.getValue() >>> 8);
            }
        });
        targets.write(b);
        writeAmmo(b, targets);
        return b.array();
    }

    private static int ammoFlag(SpellCastTargets targets) {
        return targets.ammo == null ? 0 : CAST_FLAG_AMMO;
    }

    /** Spell::WriteAmmoToPacket. */
    private static void writeAmmo(WowBuffer b, SpellCastTargets targets) {
        if (targets.ammo != null) {
            b.putU32(targets.ammo[0]);
            b.putU32(targets.ammo[1]);
        }
    }

    /** SharedDefines.h SpellHitType: the client writes "crits" instead of "hits". */
    static final int SPELL_HIT_TYPE_CRIT = 0x02;

    public static byte[] encodeSpellLogMiss(int spellId, long caster, long target) {
        return encodeSpellLogMiss(spellId, caster, target, SpellEngine.SPELL_MISS_RESIST);
    }

    public static byte[] encodeSpellLogMiss(int spellId, long caster, long target, int missInfo) {
        WowBuffer b = new WowBuffer(32);
        b.putU32(spellId);
        b.putU64(caster);
        b.putU8(0);
        b.putU32(1);
        b.putU64(target);
        b.putU8(missInfo);
        return b.array();
    }

    /** Unit::SendEnergizeSpellLog — packed victim, packed caster, spellId, powerType, amount. */
    public static byte[] encodeEnergizeLog(long victim, long caster, int spellId, int powerType, int amount) {
        WowBuffer b = new WowBuffer(32);
        b.putPackedGuid(victim);
        b.putPackedGuid(caster);
        b.putU32(spellId);
        b.putU32(powerType);
        b.putU32(amount);
        return b.array();
    }

    /** Unit::SendHealSpellLog — packed victim, packed caster, spellId, amount, critical, unused. */
    public static byte[] encodeHealLog(long victim, long caster, int spellId, int amount, boolean critical) {
        WowBuffer b = new WowBuffer(32);
        b.putPackedGuid(victim);
        b.putPackedGuid(caster);
        b.putU32(spellId);
        b.putU32(amount);
        b.putU8(critical ? 1 : 0);
        b.putU8(0);
        return b.array();
    }

    public static byte[] encodeDamageLog(long target, long attacker, SpellEngine.SpellInfo sp, int damage) {
        return encodeDamageLog(target, attacker, sp, damage, 0, 0);
    }

    /**
     * {@code SMSG_SPELLNONMELEEDAMAGELOG}: damage is after absorb/resist; resist field is signed
     * amount resisted (holy school is never partial-resisted — CMaNGOS clears HOLY from the mask).
     */
    public static byte[] encodeDamageLog(long target, long attacker, SpellEngine.SpellInfo sp, int damage,
                                  int absorb, int resist) {
        return encodeDamageLog(target, attacker, sp, damage, absorb, resist, 0, false);
    }

    public static byte[] encodeDamageLog(long target, long attacker, SpellEngine.SpellInfo sp, int damage,
                                  int absorb, int resist, int blocked, boolean crit) {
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
        b.putU32(blocked);
        b.putU32(crit ? SPELL_HIT_TYPE_CRIT : 0);
        b.putU8(0);
        return b.array();
    }
}
