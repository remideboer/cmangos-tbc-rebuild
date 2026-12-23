package org.tbc.world.combat;

import org.tbc.world.content.LevelStats;
import org.tbc.world.entity.Item;
import org.tbc.world.entity.Player;
import org.tbc.world.net.wow8606.UpdateBuilder;
import org.tbc.world.net.wow8606.UpdateFields;

import java.util.function.BiConsumer;

/**
 * Crit, dodge, parry and block of the character sheet, without which a player never crits or avoids.
 * CMaNGOS StatSystem.cpp UpdateAllCritPercentages, UpdateDodgePercentage, UpdateParryPercentage and
 * UpdateBlockPercentage. Auras add to the same fields by themselves, so only the change of the base is written.
 * Item ratings are not counted.
 */
public final class SheetChances {
    private static final int SPELL_PARRY = 3127;
    private static final int SPELL_BLOCK = 107;
    private static final int INVTYPE_SHIELD = 14;
    private static final float PARRY = 5f;
    private static final float BLOCK = 5f;
    /** PLAYER_BASE_DODGE and PLAYER_AGI_TO_CRIT_TO_DODGE by class id. */
    private static final float[] BASE_DODGE =
        {0f, 0.75f, 0.652f, -5.45f, -0.59f, 3.183f, 1.14f, 1.67f, 3.4575f, 2.011f, 0f, -1.87f};
    private static final float[] CRIT_TO_DODGE = {0f, 1.1f, 1f, 1.6f, 2f, 1f, 1f, 1f, 1f, 1f, 0f, 1.7f};

    private static final int[] FIELDS = {UpdateFields.PLAYER_CRIT_PERCENTAGE,
        UpdateFields.PLAYER_OFFHAND_CRIT_PERCENTAGE, UpdateFields.PLAYER_RANGED_CRIT_PERCENTAGE,
        UpdateFields.PLAYER_DODGE_PERCENTAGE, UpdateFields.PLAYER_PARRY_PERCENTAGE,
        UpdateFields.PLAYER_BLOCK_PERCENTAGE};

    private SheetChances() {
    }

    /** Brings the sheet up to date with level, agility, learned defenses and shield. Cheap when nothing changed. */
    public static void refresh(Player p, LevelStats stats, BiConsumer<Integer, byte[]> send) {
        float agility = p.getInt(UpdateFields.UNIT_FIELD_STAT1);
        float ratio = stats.meleeCritPerAgility(p.clazz, p.level);
        float crit = Math.max(0f, 100f * (stats.meleeCritBase(p.clazz) + agility * ratio));
        int clazz = Math.min(p.clazz, BASE_DODGE.length - 1);
        float dodge = ratio <= 0f ? 0f : Math.max(0f, BASE_DODGE[clazz] + 100f * agility * ratio * CRIT_TO_DODGE[clazz]);
        float parry = p.spells.contains(SPELL_PARRY) ? PARRY : 0f;
        float block = p.spells.contains(SPELL_BLOCK) && carriesShield(p) ? BLOCK : 0f;
        float[] base = {crit, crit, crit, dodge, parry, block};
        boolean changed = false;
        for (int i = 0; i < FIELDS.length; i++) {
            if (base[i] != p.sheetBase[i]) {
                p.setFloat(FIELDS[i], Math.max(0f, p.getFloat(FIELDS[i]) + base[i] - p.sheetBase[i]));
                p.sheetBase[i] = base[i];
                changed = true;
            }
        }
        if (changed && send != null) {
            var upd = UpdateBuilder.maybeCompress(UpdateBuilder.values(p, FIELDS));
            send.accept(upd.opcode(), upd.payload());
        }
    }

    private static boolean carriesShield(Player p) {
        Item held = p.itemAt(0, Player.EQUIPMENT_SLOT_OFFHAND);
        return held != null && held.inventoryType == INVTYPE_SHIELD;
    }
}
