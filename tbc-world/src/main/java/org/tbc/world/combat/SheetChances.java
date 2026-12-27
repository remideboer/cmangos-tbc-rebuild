package org.tbc.world.combat;

import org.tbc.world.content.CombatRatings;
import org.tbc.world.content.LevelStats;
import org.tbc.world.entity.Creature;
import org.tbc.world.entity.Item;
import org.tbc.world.entity.Player;
import org.tbc.world.entity.Unit;
import org.tbc.world.net.wow8606.UpdateBuilder;
import org.tbc.world.net.wow8606.UpdateFields;
import org.tbc.world.training.FreeEquipment;

import java.util.function.BiConsumer;

/**
 * Crit, dodge, parry and block of the character sheet, without which a player never crits or avoids.
 * CMaNGOS StatSystem.cpp UpdateAllCritPercentages, UpdateDodgePercentage, UpdateParryPercentage and
 * UpdateBlockPercentage. Auras add to the same fields by themselves, so only the change of the base is written.
 * Ratings count, whether they come from gear or from an aura. Haste goes to the attack times and the cast speed.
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
        UpdateFields.PLAYER_BLOCK_PERCENTAGE, UpdateFields.PLAYER_SPELL_CRIT_PERCENTAGE1,
        UpdateFields.PLAYER_SPELL_CRIT_PERCENTAGE1 + 1, UpdateFields.PLAYER_SPELL_CRIT_PERCENTAGE1 + 2,
        UpdateFields.PLAYER_SPELL_CRIT_PERCENTAGE1 + 3, UpdateFields.PLAYER_SPELL_CRIT_PERCENTAGE1 + 4,
        UpdateFields.PLAYER_SPELL_CRIT_PERCENTAGE1 + 5, UpdateFields.PLAYER_SPELL_CRIT_PERCENTAGE1 + 6};
    private static final int[] HASTE_FIELDS = {UpdateFields.UNIT_FIELD_BASEATTACKTIME,
        UpdateFields.UNIT_FIELD_BASEATTACKTIME + 1, UpdateFields.UNIT_FIELD_RANGEDATTACKTIME,
        UpdateFields.UNIT_MOD_CAST_SPEED};
    /** The first fields are the critical chance of the main hand, the off hand and the ranged weapon. */
    private static final int CRIT_FIELDS = 3;
    private static final int BLOCK_FIELD = 5;
    private static final float ROUNDING = 0.001f;
    /** One point of defense above the maximum of the level shows as this much dodge, parry and block. */
    private static final float PER_DEFENSE = 0.04f;

    private SheetChances() {
    }

    /** Brings the sheet up to date with level, agility, learned defenses and shield. Cheap when nothing changed. */
    public static void refresh(Player p, LevelStats stats, BiConsumer<Integer, byte[]> send) {
        refresh(p, p, stats, send);
    }

    /**
     * The sheet of the character behind a companion, before {@code body} comes and while it is there. The buffs are on the
     * body: their stats count here, and what their haste rating changes goes to the swings and casts of the body.
     */
    public static void ofCompanion(Player snap, Creature body, LevelStats stats) {
        float[] before = body == null ? null : speeds(snap);
        refresh(snap, body == null ? snap : body, stats, null);
        if (body == null) {
            return;
        }
        float[] after = speeds(snap);
        for (int i = 0; i < before.length; i++) {
            if (after[i] == before[i]) {
                continue;
            }
            if (i < CRIT_FIELDS) {
                body.setInt(HASTE_FIELDS[i], Math.max(1, Math.round(body.getInt(HASTE_FIELDS[i]) * after[i] / before[i])));
            } else {
                body.setFloat(HASTE_FIELDS[i], body.getFloat(HASTE_FIELDS[i]) * after[i] / before[i]);
            }
        }
    }

    /** Of both hands, the bow and spells. */
    private static float[] speeds(Player p) {
        return new float[] {p.attackTimes.factor(Unit.BASE_ATTACK), p.attackTimes.factor(Unit.OFF_ATTACK),
            p.attackTimes.factor(Unit.RANGED_ATTACK), p.getFloat(UpdateFields.UNIT_MOD_CAST_SPEED)};
    }

    /** {@code buffed} has the stats of the buffs of {@code p}. */
    private static void refresh(Player p, Unit buffed, LevelStats stats, BiConsumer<Integer, byte[]> send) {
        float agility = stat(p, buffed, UpdateFields.UNIT_FIELD_STAT1);
        float ratio = stats.meleeCritPerAgility(p.clazz, p.level);
        float crit = Math.max(0f, 100f * (stats.meleeCritBase(p.clazz) + agility * ratio));
        float melee = crit + p.ratingBonus(CombatRatings.CR_CRIT_MELEE);
        float spell = 100f * (stats.spellCritBase(p.clazz)
                + stat(p, buffed, UpdateFields.UNIT_FIELD_STAT3) * stats.spellCritPerIntellect(p.clazz, p.level))
                + p.ratingBonus(CombatRatings.CR_CRIT_SPELL);
        float defense = Math.max(0, MeleeTable.defenseSkill(p, null) - p.level * 5) * PER_DEFENSE;
        int clazz = Math.min(p.clazz, BASE_DODGE.length - 1);
        float agile = ratio <= 0f ? 0f : BASE_DODGE[clazz] + 100f * agility * ratio * CRIT_TO_DODGE[clazz];
        float dodge = Math.max(0f, agile) + p.ratingBonus(CombatRatings.CR_DODGE) + defense;
        float parry = p.spells.contains(SPELL_PARRY) ? PARRY + p.ratingBonus(CombatRatings.CR_PARRY) + defense : 0f;
        float block = (p.spells.contains(SPELL_BLOCK) || FreeEquipment.applies(p)) && carriesShield(p)
                ? BLOCK + p.ratingBonus(CombatRatings.CR_BLOCK) + defense : 0f;
        float[] base = {melee, melee, crit + p.ratingBonus(CombatRatings.CR_CRIT_RANGED), dodge, parry, block,
            spell, spell, spell, spell, spell, spell, spell};
        keepPart(p, base, defense);
        p.defenseShown = defense;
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
        haste(p, send);
    }

    /**
     * What an untrained weapon, shield or armor leaves of a chance. Auras are in the field already, so the base makes up
     * the difference. Block from defense stays.
     */
    private static void keepPart(Player p, float[] base, float defense) {
        for (int i = 0; i < FIELDS.length; i++) {
            float part = i < CRIT_FIELDS ? FreeEquipment.crit(p, i) : i == BLOCK_FIELD ? FreeEquipment.block(p)
                    : i > BLOCK_FIELD ? FreeEquipment.crit(p) : 1f;
            if (part == 1f) {
                continue;
            }
            float auras = p.getFloat(FIELDS[i]) - p.sheetBase[i];
            float fixed = i == BLOCK_FIELD ? defense : 0f;
            float next = (base[i] - fixed + auras) * part + fixed - auras;
            // Rounding alone is no news for the client.
            base[i] = Math.abs(next - p.sheetBase[i]) < ROUNDING ? p.sheetBase[i] : next;
        }
    }

    /** Player::ApplyRatingMod for the three haste ratings, and the quiver. */
    private static void haste(Player p, BiConsumer<Integer, byte[]> send) {
        float melee = p.ratingBonus(CombatRatings.CR_HASTE_MELEE);
        float ranged = (1f + p.ratingBonus(CombatRatings.CR_HASTE_RANGED) / 100f) * (100f + p.gear.ammoHaste) - 100f;
        boolean changed = p.attackTimes.haste(Unit.BASE_ATTACK, melee);
        changed |= p.attackTimes.haste(Unit.OFF_ATTACK, melee);
        changed |= p.attackTimes.haste(Unit.RANGED_ATTACK, ranged);
        changed |= p.refreshCastHaste();
        if (changed && send != null) {
            var upd = UpdateBuilder.maybeCompress(UpdateBuilder.values(p, HASTE_FIELDS));
            send.accept(upd.opcode(), upd.payload());
        }
    }

    private static int stat(Player p, Unit buffed, int field) {
        return p.getInt(field) + (buffed == p ? 0 : buffed.getInt(field));
    }

    private static boolean carriesShield(Player p) {
        Item held = p.usable(Player.EQUIPMENT_SLOT_OFFHAND);
        return held != null && held.inventoryType == INVTYPE_SHIELD;
    }
}
