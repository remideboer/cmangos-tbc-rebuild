package org.tbc.world.combat;

import org.tbc.common.WowBuffer;
import org.tbc.world.entity.Unit;

/**
 * The packets of an ordinary fight: the start, the stop, and what became of a blow.
 *
 * <p>Changes when: the layout of those packets changes, or a blow has another outcome to show.
 * <p>Works with: {@link MeleeTable} (the outcomes), {@link Combat} (whose fights it shows).
 */
public final class CombatPackets {
    public static final int HITINFO_NORMALSWING2 = 0x00000002;
    public static final int HITINFO_LEFTSWING = 0x00000004;
    public static final int HITINFO_MISS = 0x00000010;
    public static final int HITINFO_ABSORB = 0x00000020;
    public static final int HITINFO_RESIST = 0x00000040;
    public static final int HITINFO_CRITICALHIT = 0x00000080;
    public static final int HITINFO_BLOCK = 0x00000800;
    public static final int HITINFO_GLANCING = 0x00004000;
    public static final int HITINFO_CRUSHING = 0x00008000;
    public static final int HITINFO_NOACTION = 0x00010000;
    public static final int HITINFO_SWINGNOHITSOUND = 0x00080000;
    public static final int VICTIM_UNAFFECTED = 0;
    public static final int VICTIM_NORMAL = 1;
    public static final int VICTIM_DODGE = 2;
    public static final int VICTIM_PARRY = 3;
    public static final int VICTIM_BLOCKS = 5;
    public static final int VICTIM_EVADES = 6;
    public static final int VICTIM_IS_IMMUNE = 7;

    public static byte[] encodeAttack(Unit attacker, Unit victim, MeleeTable.Result r) {
        return encodeAttack(attacker, victim, r, false);
    }

    public static byte[] encodeAttack(Unit attacker, Unit victim, MeleeTable.Result r, boolean spellSwing) {
        return encodeAttack(attacker, victim, r, spellSwing, false);
    }

    public static byte[] encodeAttack(Unit attacker, Unit victim, MeleeTable.Result r, boolean spellSwing, boolean leftSwing) {
        int hitInfo = leftSwing ? HITINFO_LEFTSWING : HITINFO_NORMALSWING2;
        int victimState = VICTIM_NORMAL;
        switch (r.outcome()) {
            case MISS -> {
                hitInfo |= HITINFO_MISS;
                victimState = VICTIM_UNAFFECTED;
            }
            case DODGE -> victimState = VICTIM_DODGE;
            case PARRY -> victimState = VICTIM_PARRY;
            case BLOCK -> {
                hitInfo |= HITINFO_BLOCK;
                victimState = VICTIM_BLOCKS;
            }
            case IMMUNE -> victimState = VICTIM_IS_IMMUNE;
            case GLANCE -> hitInfo |= HITINFO_GLANCING;
            case CRIT -> hitInfo |= HITINFO_CRITICALHIT;
            case CRUSH -> hitInfo |= HITINFO_CRUSHING;
            case EVADE -> {
                hitInfo |= HITINFO_MISS | HITINFO_SWINGNOHITSOUND;
                victimState = VICTIM_EVADES;
            }
            default -> {
            }
        }
        if (r.absorbed() > 0) {
            hitInfo |= HITINFO_ABSORB;
        }
        if (r.resisted() != 0) {
            hitInfo |= HITINFO_RESIST;
        }
        if (spellSwing) {
            hitInfo |= HITINFO_NOACTION;
        }
        WowBuffer b = new WowBuffer(64);
        b.putU32(hitInfo);
        b.putPackedGuid(attacker.guid);
        b.putPackedGuid(victim.guid);
        b.putU32(r.damage());
        b.putU8(1);
        b.putU32(r.school());
        b.putFloat(r.damage());
        b.putU32(r.damage());
        b.putU32(r.absorbed());
        b.putU32(r.resisted());
        b.putU32(victimState);
        b.putU32(0);
        b.putU32(0);
        b.putU32(r.blocked());
        return b.array();
    }

    public static byte[] encodeAttackStart(long attacker, long victim) {
        return attackStartPacket(attacker, victim);
    }

    static byte[] attackStartPacket(long attacker, long victim) {
        WowBuffer b = new WowBuffer(16);
        b.putU64(attacker);
        b.putU64(victim);
        return b.array();
    }

    public static byte[] encodeAttackStop(long attacker, long victim, boolean attackerDead) {
        WowBuffer b = new WowBuffer(24);
        b.putPackedGuid(attacker);
        b.putPackedGuid(victim);
        b.putU32(attackerDead ? 1 : 0);
        return b.array();
    }

    private CombatPackets() {
    }
}
