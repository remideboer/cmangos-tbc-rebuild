package org.tbc.world.content;

import org.tbc.world.entity.Creature;
import org.tbc.world.entity.Posture;
import org.tbc.world.entity.Unit;
import org.tbc.world.net.wow8606.UpdateFields;

import java.util.Arrays;
import java.util.List;

/** One row of creature_addon or creature_template_addon: how a creature stands around, and the auras it always has. */
public record CreatureAddon(int mount, int standState, int sheath, int emote, List<Integer> auras) {

    /** The {@code auras} column: spell ids with spaces between them. */
    static List<Integer> spells(String column) {
        if (column == null || column.isBlank()) {
            return List.of();
        }
        return Arrays.stream(column.trim().split("\\s+")).filter(id -> id.matches("\\d{1,9}")).map(Integer::valueOf)
                .filter(id -> id > 0).toList();
    }

    /** Creature::LoadCreatureAddon without the auras: a value of 0 leaves what is there, except for the sheath. */
    public void pose(Creature c) {
        c.mount(mount, true);
        if (standState != 0) {
            c.posture.applyStandState(standState);
        }
        c.setInt(UpdateFields.UNIT_FIELD_BYTES_2, c.getInt(UpdateFields.UNIT_FIELD_BYTES_2) & ~0xFF | sheath & 0xFF);
        if (emote != 0) {
            c.setInt(UpdateFields.UNIT_NPC_EMOTESTATE, emote);
        }
    }

    /** Unit::SetInCombatState and UnitAI::HandleMovementOnAttackStart: up, off the mount, and done with the emote. */
    public void readyToFight(Creature c) {
        if (c.posture.standState() == standState) {
            c.posture.applyStandState(Posture.UNIT_STAND_STATE_STAND);
        }
        if (emote != 0 && c.getInt(UpdateFields.UNIT_NPC_EMOTESTATE) == emote) {
            c.setInt(UpdateFields.UNIT_NPC_EMOTESTATE, 0);
        }
        if (mount != 0) {
            c.mount(0, false);
        }
    }
}
