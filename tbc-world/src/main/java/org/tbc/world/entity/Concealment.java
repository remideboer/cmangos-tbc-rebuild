package org.tbc.world.entity;

import org.tbc.world.net.wow8606.UpdateFields;

/**
 * Who can see a unit: stealth and invisibility, how well it hides, and how well it sees others that hide.
 *
 * <p>Changes when: a unit can hide or find in another way. The kinds of invisibility are in {@link Invisibility}, the
 * chance to notice somebody that sneaks is in {@code StealthDetection}.
 */
public final class Concealment {
    private final Unit unit;

    Concealment(Unit unit) {
        this.unit = unit;
    }

    /** Active SPELL_AURA_MOD_STEALTH holders — HasAuraType before clearing visibility. */
    private int stealthAuraCount;
    /** Active SPELL_AURA_DETECT_STEALTH holders — Shadow Sight / isVisibleForOrDetect. */
    private int detectStealthAuraCount;
    /** Active SPELL_AURA_MOD_INVISIBILITY holders. */
    private int invisAuraCount;
    /** ObjectVisibility.h StealthType — unit vs trap. */
    public static final int STEALTH_UNIT = 0;
    public static final int STEALTH_TRAP = 1;
    public static final int STEALTH_TYPE_MAX = 2;
    /** ObjectVisibility.h InvisibilityType. */
    public static final int INVISIBILITY_TRAP = 3;
    public static final int INVISIBILITY_TYPE_MAX = 32;
    /** CMaNGOS VisibilityData::m_stealthDetectStrength[STEALTH_TYPE_MAX]. */
    private final int[] stealthDetectStrength = new int[STEALTH_TYPE_MAX];
    /** CMaNGOS VisibilityData::m_stealthStrength[STEALTH_TYPE_MAX]. */
    private final int[] stealthStrength = new int[STEALTH_TYPE_MAX];
    /** CMaNGOS VisibilityData::m_detectInvisibilityMask. */
    private int invisibilityDetectMask;
    /** CMaNGOS VisibilityData::m_invisibilityDetectValues. */
    private final int[] invisibilityDetectValues = new int[INVISIBILITY_TYPE_MAX];
    /** SPELL_AURA_MOD_DETECT_RANGE — GetTotalAuraModifier in GetAttackDistance. */
    private int detectRangeBonus;
    /** SPELL_AURA_MOD_DETECTED_RANGE — target GetTotalAuraModifier in GetAttackDistance. */
    private int detectedRangeBonus;
    /**
     * CMaNGOS UnitVisibility — stealth/invis adjust who sees unit unit (UpdateVisibilityAndView).
     * Default VISIBILITY_ON.
     */
    private Visibility visibility = Visibility.ON;
    /** UNIT_FIELD_BYTES_1 byte 2 — UNIT_VIS_FLAG_CREEP (Unit.h). */
    public static final int UNIT_VIS_FLAG_CREEP = 0x02;
    /** UNIT_FIELD_BYTES_1 byte 2 — UNIT_VIS_FLAG_UNTRACKABLE (Unit.h). */
    public static final int UNIT_VIS_FLAG_UNTRACKABLE = 0x04;

    /**
     * CMaNGOS UnitVisibility (Unit.h). Values match the C++ enum.
     */
    public enum Visibility {
        OFF(0),
        ON(1),
        GROUP_STEALTH(2),
        GROUP_INVISIBILITY(3),
        GROUP_NO_DETECT(4);

        public final int code;

        Visibility(int code) {
            this.code = code;
        }
    }

    public Visibility visibility() {
        return visibility;
    }

    public void setVisibility(Visibility v) {
        if (v != null) {
            visibility = v;
        }
    }

    /** Set/clear UNIT_VIS_FLAG_CREEP on UNIT_FIELD_BYTES_1 offset 2. */
    public void setVisFlagCreep(boolean apply) {
        int bytes = unit.getInt(UpdateFields.UNIT_FIELD_BYTES_1);
        int mask = UNIT_VIS_FLAG_CREEP << 16;
        unit.setInt(UpdateFields.UNIT_FIELD_BYTES_1, apply ? bytes | mask : bytes & ~mask);
    }

    public boolean hasVisFlagCreep() {
        return ((unit.getInt(UpdateFields.UNIT_FIELD_BYTES_1) >>> 16) & 0xFF & UNIT_VIS_FLAG_CREEP) != 0;
    }

    /** Set/clear UNIT_VIS_FLAG_UNTRACKABLE on UNIT_FIELD_BYTES_1 offset 2. */
    public void setVisFlagUntrackable(boolean apply) {
        int bytes = unit.getInt(UpdateFields.UNIT_FIELD_BYTES_1);
        int mask = UNIT_VIS_FLAG_UNTRACKABLE << 16;
        unit.setInt(UpdateFields.UNIT_FIELD_BYTES_1, apply ? bytes | mask : bytes & ~mask);
    }

    public boolean hasVisFlagUntrackable() {
        return ((unit.getInt(UpdateFields.UNIT_FIELD_BYTES_1) >>> 16) & 0xFF & UNIT_VIS_FLAG_UNTRACKABLE) != 0;
    }

    public int stealthAuraCount() {
        return stealthAuraCount;
    }

    /** CMaNGOS HasAuraType(SPELL_AURA_DETECT_STEALTH). */
    public boolean hasDetectStealth() {
        return detectStealthAuraCount > 0;
    }

    /** Stacking SPELL_AURA_DETECT_STEALTH apply/unapply. */
    public void applyDetectStealth(boolean apply) {
        if (apply) {
            detectStealthAuraCount++;
        } else if (detectStealthAuraCount > 0) {
            detectStealthAuraCount--;
        }
    }

    /** CMaNGOS VisibilityData::GetStealthDetectionStrength. */
    public int stealthDetectionStrength(int stealthType) {
        if (stealthType < 0 || stealthType >= STEALTH_TYPE_MAX) {
            return 0;
        }
        return stealthDetectStrength[stealthType];
    }

    /** CMaNGOS VisibilityData::AddStealthDetectionStrength. */
    public void addStealthDetectionStrength(int stealthType, int delta) {
        if (stealthType < 0 || stealthType >= STEALTH_TYPE_MAX || delta == 0) {
            return;
        }
        stealthDetectStrength[stealthType] += delta;
        if (stealthDetectStrength[stealthType] < 0) {
            stealthDetectStrength[stealthType] = 0;
        }
    }

    /** CMaNGOS VisibilityData::GetStealthStrength. */
    public int stealthStrength(int stealthType) {
        if (stealthType < 0 || stealthType >= STEALTH_TYPE_MAX) {
            return 0;
        }
        return stealthStrength[stealthType];
    }

    /** CMaNGOS VisibilityData::AddStealthStrength. */
    public void addStealthStrength(int stealthType, int delta) {
        if (stealthType < 0 || stealthType >= STEALTH_TYPE_MAX || delta == 0) {
            return;
        }
        stealthStrength[stealthType] += delta;
        if (stealthStrength[stealthType] < 0) {
            stealthStrength[stealthType] = 0;
        }
    }

    /** CMaNGOS VisibilityData::GetInvisibilityDetectMask bit. */
    public boolean hasInvisibilityDetectMask(int index) {
        if (index < 0 || index >= INVISIBILITY_TYPE_MAX) {
            return false;
        }
        return (invisibilityDetectMask & (1 << index)) != 0;
    }

    /** CMaNGOS VisibilityData::SetInvisibilityDetectMask. */
    public void setInvisibilityDetectMask(int index, boolean apply) {
        if (index < 0 || index >= INVISIBILITY_TYPE_MAX) {
            return;
        }
        if (apply) {
            invisibilityDetectMask |= (1 << index);
        } else {
            invisibilityDetectMask &= ~(1 << index);
        }
    }

    /** CMaNGOS VisibilityData::GetInvisibilityDetectValue. */
    public int invisibilityDetectValue(int index) {
        if (index < 0 || index >= INVISIBILITY_TYPE_MAX) {
            return 0;
        }
        return invisibilityDetectValues[index];
    }

    /** CMaNGOS VisibilityData::AddInvisibilityDetectValue. */
    public void addInvisibilityDetectValue(int index, int delta) {
        if (index < 0 || index >= INVISIBILITY_TYPE_MAX || delta == 0) {
            return;
        }
        invisibilityDetectValues[index] += delta;
    }

    /** CMaNGOS SPELL_AURA_MOD_DETECT_RANGE apply/unapply. */
    public void applyDetectRangeMod(int amount, boolean apply) {
        if (amount == 0) {
            return;
        }
        detectRangeBonus += apply ? amount : -amount;
    }

    /** CMaNGOS GetTotalAuraModifier(SPELL_AURA_MOD_DETECT_RANGE). */
    public int detectRangeBonus() {
        return detectRangeBonus;
    }

    /** CMaNGOS SPELL_AURA_MOD_DETECTED_RANGE apply/unapply. */
    public void applyDetectedRangeMod(int amount, boolean apply) {
        if (amount == 0) {
            return;
        }
        detectedRangeBonus += apply ? amount : -amount;
    }

    /** CMaNGOS GetTotalAuraModifier(SPELL_AURA_MOD_DETECTED_RANGE) on the detected unit. */
    public int detectedRangeBonus() {
        return detectedRangeBonus;
    }

    public boolean addStealthAura() {
        stealthAuraCount++;
        return stealthAuraCount == 1;
    }

    public boolean removeStealthAura() {
        if (stealthAuraCount > 0) {
            stealthAuraCount--;
        }
        return stealthAuraCount == 0;
    }

    public int invisAuraCount() {
        return invisAuraCount;
    }

    public boolean addInvisAura() {
        invisAuraCount++;
        return invisAuraCount == 1;
    }

    public boolean removeInvisAura() {
        if (invisAuraCount > 0) {
            invisAuraCount--;
        }
        return invisAuraCount == 0;
    }

    /**
     * CMaNGOS isVisibleForOrDetect (simplified): self always; stealth hidden unless observer
     * has SPELL_AURA_DETECT_STEALTH (Shadow Sight); no-detect still hidden.
     */
    public boolean isVisibleTo(Unit observer) {
        if (observer == null || observer.guid == unit.guid) {
            return true;
        }
        if (unit.separatedFrom(observer)) {
            return false;
        }
        return switch (visibility) {
            case GROUP_STEALTH -> observer.concealment.hasDetectStealth();
            case GROUP_INVISIBILITY -> invisAuraCount > 0;
            case GROUP_NO_DETECT, OFF -> false;
            case ON -> true;
        };
    }
}
