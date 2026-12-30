package org.tbc.world.entity;

import org.tbc.common.WowBuffer;
import org.tbc.world.net.wow8606.Opcodes;
import org.tbc.world.net.wow8606.UpdateFields;

/**
 * Whether a unit stands, sits, kneels, sleeps or lies dead. Standing up ends what it only has while it sits, such as
 * food and drink.
 *
 * <p>Changes when: a unit can take another posture, or something else has to happen when it changes.
 */
public final class Posture {
    private final Unit unit;

    Posture(Unit unit) {
        this.unit = unit;
    }

    public static final int UNIT_STAND_STATE_STAND = 0;
    public static final int UNIT_STAND_STATE_SIT = 1;
    public static final int UNIT_STAND_STATE_SLEEP = 3;
    public static final int UNIT_STAND_STATE_DEAD = 7;
    public static final int UNIT_STAND_STATE_KNEEL = 8;
    /** UNIT_FIELD_BYTES_1 byte 3 — ghosts (BuildPlayerRepop). */
    public static final int UNIT_BYTE1_FLAG_ALWAYS_STAND = 0x01;
    /**
     * CMaNGOS Unit::SetStandState → RemoveAurasWithInterruptFlags(STANDING_CANCELS) when leaving
     * a seated state. Wired by WorldSession to SpellEngine.
     */
    public java.util.function.Consumer<Unit> leaveSeatedAuras;

    public void sit() {
        setStandState(UNIT_STAND_STATE_SIT);
    }

    public void stand() {
        setStandState(UNIT_STAND_STATE_STAND);
    }

    public boolean isStanding() {
        return standState() == UNIT_STAND_STATE_STAND;
    }

    /** CMaNGOS Unit::IsSitState — sit / chair (v1: UNIT_STAND_STATE_SIT). */
    public boolean isSitState() {
        return standState() == UNIT_STAND_STATE_SIT;
    }

    /** CMaNGOS Unit::IsSeatedState — anything but stand or sleep. */
    public boolean isSeatedState() {
        int s = standState();
        return s != UNIT_STAND_STATE_SLEEP && s != UNIT_STAND_STATE_STAND;
    }

    public int standState() {
        return unit.getInt(UpdateFields.UNIT_FIELD_BYTES_1) & 0xFF;
    }

    /**
     * Client-requested anim (CMSG_STANDSTATECHANGE). The client already played it, so
     * CMaNGOS SetStandState(state, acknowledge=true) does not echo SMSG_STANDSTATE_UPDATE.
     */
    public void applyStandState(int state) {
        setStandState(state, true);
    }

    private void setStandState(int state) {
        setStandState(state, false);
    }

    private void setStandState(int state, boolean acknowledge) {
        int next = state & 0xFF;
        if (standState() == next) {
            return;
        }
        int bytes = unit.getInt(UpdateFields.UNIT_FIELD_BYTES_1);
        unit.setInt(UpdateFields.UNIT_FIELD_BYTES_1, (bytes & ~0xFF) | next);
        if (!isSeatedState() && leaveSeatedAuras != null) {
            leaveSeatedAuras.accept(unit);
        }
        if (!acknowledge && unit instanceof Player player && player.session != null) {
            WowBuffer stand = new WowBuffer(1);
            stand.putU8(next);
            player.session.send(Opcodes.SMSG_STANDSTATE_UPDATE, stand.array());
        }
    }

    /** UNIT_FIELD_BYTES_1 byte 3 (UNIT_BYTES_1_OFFSET_MISC_FLAGS). */
    public void setBytes1MiscFlags(int flags) {
        int bytes = unit.getInt(UpdateFields.UNIT_FIELD_BYTES_1);
        unit.setInt(UpdateFields.UNIT_FIELD_BYTES_1, (bytes & 0x00FFFFFF) | ((flags & 0xFF) << 24));
    }
}
