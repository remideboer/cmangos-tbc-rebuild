package org.tbc.world.entity;

import org.tbc.common.WowBuffer;
import org.tbc.world.net.wow8606.Opcodes;

/**
 * The combo points of a character, and the enemy that they are on.
 *
 * <p>Changes when: points are gained, kept or lost in another way.
 */
public final class ComboPoints {
    private final Player player;
    public int comboPoints;
    private long comboTargetGuid;
    /** Unit currently holding this player in its combo-point holder list. */
    private Unit comboTarget;

    ComboPoints(Player player) {
        this.player = player;
    }

    public int comboPoints() {
        return comboPoints;
    }

    public long comboTargetGuid() {
        return comboTargetGuid;
    }

    /**
     * CMaNGOS HandleAuraRetainComboPoints on AURA_REMOVE_BY_EXPIRE —
     * AddComboPoints(comboTarget, -amount) when a combo target is set.
     */
    public void expireRetainComboPoints(int amount) {
        if (amount == 0 || comboTargetGuid == 0) {
            return;
        }
        comboPoints -= amount;
        if (comboPoints < 0) {
            comboPoints = 0;
        }
        sendComboPoints();
    }

    /** CMaNGOS Unit::ClearComboPoints — tell the client 0, then drop the target. */
    public void clearComboPoints() {
        if (comboTargetGuid == 0) {
            return;
        }
        comboPoints = 0;
        sendComboPoints();
        detachComboTarget();
        comboTargetGuid = 0;
    }

    /** CMaNGOS Unit::AddComboPoints — same target accumulates, else reset; clamp 0..5. */
    public void addComboPoints(Unit target, int count) {
        if (target == null || count == 0) {
            return;
        }
        if (target.guid == comboTargetGuid) {
            comboPoints += count;
        } else {
            detachComboTarget();
            comboTarget = target;
            comboTargetGuid = target.guid;
            comboPoints = count;
            target.addComboHolder(player);
        }
        if (comboPoints > 5) {
            comboPoints = 5;
        }
        if (comboPoints < 0) {
            comboPoints = 0;
        }
        sendComboPoints();
    }

    private void detachComboTarget() {
        if (comboTarget != null) {
            comboTarget.removeComboHolder(player);
            comboTarget = null;
        }
    }

    /** Player::SendComboPoints — packed target guid, uint8 points. No-op once the target is gone. */
    private void sendComboPoints() {
        if (player.session == null || comboTargetGuid == 0) {
            return;
        }
        WowBuffer data = new WowBuffer(16);
        data.putPackedGuid(comboTargetGuid);
        data.putU8(comboPoints);
        player.session.send(Opcodes.SMSG_UPDATE_COMBO_POINTS, data.array());
    }
}
