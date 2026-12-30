package org.tbc.world.entity;

import org.tbc.world.content.Content;
import org.tbc.world.content.SkillLineAbility;
import org.tbc.world.content.SkillRange;
import org.tbc.world.content.WeaponSkills;
import org.tbc.world.net.wow8606.UpdateFields;
import org.tbc.world.training.FreeEquipment;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.function.DoubleSupplier;
import java.util.function.IntSupplier;

/**
 * What a character can do and how well: weapon skills, professions, languages, and how a skill rises by using it.
 *
 * <p>Changes when: skills rise, grow with the level or are shown to the client in another way. Learning a profession
 * from a trainer belongs in {@code content}.
 */
public final class Skills {
    /** CMaNGOS SkillChance.* defaults ×10 (UpdateSkillPro Chance tenths of a percent). */
    public static final int SKILL_CHANCE_ORANGE = 100;
    public static final int SKILL_CHANCE_YELLOW = 75;
    public static final int SKILL_CHANCE_GREEN = 25;
    public static final int SKILL_CHANCE_GREY = 0;
    public static final int SKILL_GAIN_CRAFTING = 1;
    public static final int SKILL_GAIN_GATHERING = 1;
    private final Player player;
    private final java.util.Set<Integer> unlearnableSkills = new java.util.HashSet<>();
    private final List<Integer> dirtySkillFields = new ArrayList<>();
    /** CMaNGOS m_fishingSteps — UpdateFishingSkill grace counter. */
    public int fishingSteps;

    Skills(Player player) {
        this.player = player;
    }

    /** CMaNGOS PLAYER_SKILL_INDEX / MAKE_PAIR32(id, step) / MAKE_SKILL_VALUE. */
    public void setSkill(int slot, int skillId, int value, int max) {
        setSkill(slot, skillId, value, max, 0);
    }

    public void setSkill(int slot, int skillId, int value, int max, int step) {
        if (slot < 0 || slot >= 127) {
            return;
        }
        int base = UpdateFields.PLAYER_SKILL_INFO_1_1 + slot * 3;
        player.setInt(base, (skillId & 0xFFFF) | ((step & 0xFFFF) << 16));
        player.setInt(base + 1, (value & 0xFFFF) | ((max & 0xFFFF) << 16));
    }

    public boolean hasSkill(int skillId) {
        int want = skillId & 0xFFFF;
        for (int slot = 0; slot < 127; slot++) {
            if ((player.getInt(UpdateFields.PLAYER_SKILL_INFO_1_1 + slot * 3) & 0xFFFF) == want) {
                return true;
            }
        }
        return false;
    }

    /**
     * CMaNGOS Player::ModifySkillBonus — temp bonus in low 16 of skill slot word+2;
     * permanent (talent) in high 16. No-op if skill not learned.
     */
    public boolean modifySkillBonus(int skillId, int diff, boolean permanent) {
        if (skillId == 0 || diff == 0) {
            return false;
        }
        int want = skillId & 0xFFFF;
        for (int slot = 0; slot < 127; slot++) {
            int base = UpdateFields.PLAYER_SKILL_INFO_1_1 + slot * 3;
            if ((player.getInt(base) & 0xFFFF) != want) {
                continue;
            }
            int bonus = player.getInt(base + 2);
            int temp = (short) (bonus & 0xFFFF);
            int perm = (short) ((bonus >>> 16) & 0xFFFF);
            if (permanent) {
                perm += diff;
            } else {
                temp += diff;
            }
            player.setInt(base + 2, (temp & 0xFFFF) | ((perm & 0xFFFF) << 16));
            return true;
        }
        return false;
    }

    /** CMaNGOS GetSkillBonus(false) — temporary/item bonus. */
    public int skillTempBonus(int skillId) {
        return skillBonus(skillId, false);
    }

    /** CMaNGOS GetSkillBonus(true) — permanent/talent bonus. */
    public int skillPermBonus(int skillId) {
        return skillBonus(skillId, true);
    }

    private int skillBonus(int skillId, boolean permanent) {
        int want = skillId & 0xFFFF;
        for (int slot = 0; slot < 127; slot++) {
            int base = UpdateFields.PLAYER_SKILL_INFO_1_1 + slot * 3;
            if ((player.getInt(base) & 0xFFFF) != want) {
                continue;
            }
            int bonus = player.getInt(base + 2);
            return permanent ? (short) ((bonus >>> 16) & 0xFFFF) : (short) (bonus & 0xFFFF);
        }
        return 0;
    }

    /** CMaNGOS GetSkillValueBase — low 16 of PLAYER_SKILL_INFO value word. */
    public int skillValue(int skillId) {
        int want = skillId & 0xFFFF;
        for (int slot = 0; slot < 127; slot++) {
            int base = UpdateFields.PLAYER_SKILL_INFO_1_1 + slot * 3;
            if ((player.getInt(base) & 0xFFFF) == want) {
                return player.getInt(base + 1) & 0xFFFF;
            }
        }
        return 0;
    }

    /** CMaNGOS GetSkillValue: with the bonus of talents, gear and lures. */
    public int skillTotal(int skillId) {
        int pure = skillValue(skillId);
        return pure == 0 ? 0 : Math.max(0, pure + skillTempBonus(skillId) + skillPermBonus(skillId));
    }

    /** High 16 of PLAYER_SKILL_INFO value word. */
    public int skillMax(int skillId) {
        int want = skillId & 0xFFFF;
        for (int slot = 0; slot < 127; slot++) {
            int base = UpdateFields.PLAYER_SKILL_INFO_1_1 + slot * 3;
            if ((player.getInt(base) & 0xFFFF) == want) {
                return (player.getInt(base + 1) >>> 16) & 0xFFFF;
            }
        }
        return 0;
    }

    /** The PLAYER_SKILL_INFO fields of one skill; empty when the player does not have it. */
    public List<Integer> skillFields(int skillId) {
        for (int slot = 0; slot < 127; slot++) {
            int base = UpdateFields.PLAYER_SKILL_INFO_1_1 + slot * 3;
            if ((player.getInt(base) & 0xFFFF) == skillId) {
                return List.of(base, base + 1);
            }
        }
        return List.of();
    }

    /** CMaNGOS GetSkillStep — PAIR32 high part of PLAYER_SKILL_INFO. */
    public int skillStep(int skillId) {
        int want = skillId & 0xFFFF;
        for (int slot = 0; slot < 127; slot++) {
            int packed = player.getInt(UpdateFields.PLAYER_SKILL_INFO_1_1 + slot * 3);
            if ((packed & 0xFFFF) == want) {
                return (packed >>> 16) & 0xFFFF;
            }
        }
        return 0;
    }

    public void learnSkill(int skillId, int value, int max, int step) {
        learnSkill(skillId, value, max, step, false);
    }

    /**
     * CMaNGOS Player::UpdateSkill — add {@code diff} toward max; marks dirty skill fields for VALUES.
     * @return true when value changed
     */
    public boolean updateSkill(int skillId, int diff) {
        if (skillId == 0 || diff == 0) {
            return false;
        }
        int want = skillId & 0xFFFF;
        for (int slot = 0; slot < 127; slot++) {
            int base = UpdateFields.PLAYER_SKILL_INFO_1_1 + slot * 3;
            if ((player.getInt(base) & 0xFFFF) != want) {
                continue;
            }
            int packed = player.getInt(base + 1);
            int value = packed & 0xFFFF;
            int max = (packed >>> 16) & 0xFFFF;
            if (max == 0 || value == 0 || value >= max) {
                return false;
            }
            int next = value + diff;
            if (next > max) {
                next = max;
            }
            int step = (player.getInt(base) >>> 16) & 0xFFFF;
            setSkill(slot, skillId, next, max, step);
            // The character of a companion has no client that takes them.
            if (!dirtySkillFields.contains(base)) {
                dirtySkillFields.add(base);
                dirtySkillFields.add(base + 1);
            }
            return true;
        }
        return false;
    }

    /**
     * CMaNGOS Player::UpdateSkillsForLevel (SKILL_RANGE_LEVEL lines): max ← min(level×5, 375);
     * current value unchanged; a line with max 1 is skipped. SKILL_FLAG_MAXIMIZED needs
     * SkillRaceClassInfo.dbc, which is not loaded yet, so no line is maximized.
     * Also run after load: _LoadSkills recomputes the same max from the character's level.
     * @return PLAYER_SKILL_INFO value-word fields whose max changed
     */
    public List<Integer> updateSkillsForLevel() {
        List<Integer> out = new ArrayList<>();
        for (int slot = 0; slot < 127; slot++) {
            int base = UpdateFields.PLAYER_SKILL_INFO_1_1 + slot * 3;
            int skillId = player.getInt(base) & 0xFFFF;
            if (skillId == 0 || !SkillRange.isLevelRange(skillId)) {
                continue;
            }
            int packed = player.getInt(base + 1);
            int value = packed & 0xFFFF;
            int max = (packed >>> 16) & 0xFFFF;
            int maxNew = FreeEquipment.skillMax(player, skillId);
            if (max == 1 || max == maxNew) {
                continue;
            }
            player.setInt(base + 1, (value & 0xFFFF) | ((maxNew & 0xFFFF) << 16));
            out.add(base + 1);
        }
        return out;
    }

    /**
     * CMaNGOS Player::_LoadSkills fixed ranges: SKILL_RANGE_MONO -> 1/1, SKILL_RANGE_LEVEL -> max from
     * the current level (stored max ignored). Value is kept for LEVEL lines.
     */
    public void applySkillRangesOnLoad() {
        for (int slot = 0; slot < 127; slot++) {
            int base = UpdateFields.PLAYER_SKILL_INFO_1_1 + slot * 3;
            int skillId = player.getInt(base) & 0xFFFF;
            if (skillId == 0) {
                continue;
            }
            int value = player.getInt(base + 1) & 0xFFFF;
            if (SkillRange.isMonoRange(skillId)) {
                player.setInt(base + 1, 1 | (1 << 16));
            } else if (SkillRange.isLevelRange(skillId)) {
                player.setInt(base + 1, (value & 0xFFFF) | ((FreeEquipment.skillMax(player, skillId) & 0xFFFF) << 16));
            }
        }
    }

    int[] skillInfoWords() {
        int[] words = new int[127 * 3];
        for (int i = 0; i < words.length; i++) {
            words[i] = player.getInt(UpdateFields.PLAYER_SKILL_INFO_1_1 + i);
        }
        return words;
    }

    /** Level-up VALUES must carry every PLAYER_SKILL_INFO word that changed (new max, new line). */
    void addChangedSkillFields(int[] before, List<Integer> changed) {
        for (int i = 0; i < before.length; i++) {
            int field = UpdateFields.PLAYER_SKILL_INFO_1_1 + i;
            if (player.getInt(field) != before[i] && !changed.contains(field)) {
                changed.add(field);
            }
        }
    }

    /** Fields to push in SMSG_UPDATE_OBJECT VALUES after skill gain; cleared on take. */
    public List<Integer> takeDirtySkillFields() {
        if (dirtySkillFields.isEmpty()) {
            return List.of();
        }
        List<Integer> out = new ArrayList<>(dirtySkillFields);
        dirtySkillFields.clear();
        return out;
    }

    /**
     * CMaNGOS GetWeaponSkillIdForAttack — mainhand/offhand item GetSkill, else UNARMED on BASE.
     */
    public int weaponSkillIdForAttack(int hand) {
        Item weapon = player.durability.usable(Player.EQUIPMENT_SLOT_MAINHAND + hand);
        if (weapon != null) {
            int skill = WeaponSkills.skillForWeaponSubclass(weapon.subClass);
            if (skill != 0) {
                return skill;
            }
        }
        return hand == Unit.BASE_ATTACK ? WeaponSkills.SKILL_UNARMED : 0;
    }

    /**
     * CMaNGOS UpdateCombatSkills — chance from room-to-cap curve; on success UpdateWeaponSkill / UpdateDefense.
     * {@code chanceRoll} is unit [0,1); success when {@code chanceRoll * 100 < finalChancePct}.
     */
    public boolean updateCombatSkills(boolean defence, int hand, DoubleSupplier chanceRoll) {
        int skillId = defence ? WeaponSkills.SKILL_DEFENSE : weaponSkillIdForAttack(hand);
        if (skillId == 0) {
            return false;
        }
        int skill = skillValue(skillId);
        int skillMax = skillMax(skillId);
        boolean untrained = !defence && FreeEquipment.untrained(player, hand);
        // The curve of a trained weapon, although an untrained one stops much earlier.
        int reach = untrained ? SkillRange.maxForLevel(player.level) : skillMax;
        int room = reach - skill;
        if (skillMax == 0 || player.level == 0 || skill >= skillMax) {
            return false;
        }
        double skillGapLogGrowth = 0.22 * (1.0 + (12.0 / player.level));
        double levelCapScale = 1.0;
        double baseChance;
        if (room >= 7) {
            baseChance = (7.0 / reach) * levelCapScale
                    + skillGapLogGrowth * Math.log((room + 5.0) / 12.0);
        } else {
            baseChance = (room * room) / (7.0 * reach) * levelCapScale;
        }
        if (baseChance < 0) {
            baseChance = 0;
        }
        if (baseChance > 1) {
            baseChance = 1;
        }
        double finalChance = baseChance * 100.0 * (untrained ? FreeEquipment.learning() : 1f);
        if (chanceRoll.getAsDouble() * 100.0 >= finalChance) {
            return false;
        }
        if (defence) {
            return updateSkill(WeaponSkills.SKILL_DEFENSE, WeaponSkills.SKILL_GAIN_DEFENSE);
        }
        return updateWeaponSkill(hand);
    }

    /** CMaNGOS UpdateWeaponSkill — gain on equipped weapon skill or unarmed. */
    public boolean updateWeaponSkill(int hand) {
        if (player.attackTimes.claws()) {
            return false;
        }
        Item weapon = player.durability.usable(Player.EQUIPMENT_SLOT_MAINHAND + hand);
        if (weapon != null) {
            if (weapon.subClass == WeaponSkills.ITEM_SUBCLASS_WEAPON_FISHING_POLE) {
                return false;
            }
            int skill = WeaponSkills.skillForWeaponSubclass(weapon.subClass);
            if (skill != 0) {
                return updateSkill(skill, WeaponSkills.SKILL_GAIN_WEAPON);
            }
            return false;
        }
        if (hand == Unit.BASE_ATTACK) {
            return updateSkill(WeaponSkills.SKILL_UNARMED, WeaponSkills.SKILL_GAIN_WEAPON);
        }
        return false;
    }

    /** CMaNGOS SkillGainChance — orange/yellow/green/grey band as tenths (1000 = 100%). */
    public static int skillGainChanceTenths(int skillValue, int grayLevel, int greenLevel, int yellowLevel) {
        if (skillValue >= grayLevel) {
            return SKILL_CHANCE_GREY * 10;
        }
        if (skillValue >= greenLevel) {
            return SKILL_CHANCE_GREEN * 10;
        }
        if (skillValue >= yellowLevel) {
            return SKILL_CHANCE_YELLOW * 10;
        }
        return SKILL_CHANCE_ORANGE * 10;
    }

    /**
     * CMaNGOS UpdateSkillPro — {@code roll1to1000} is irand(1,1000); success when roll ≤ chanceTenths.
     */
    public boolean updateSkillPro(int skillId, int chanceTenths, int diff, IntSupplier roll1to1000) {
        if (skillId == 0 || chanceTenths <= 0 || diff == 0) {
            return false;
        }
        if (skillMax(skillId) == 0 || skillValue(skillId) == 0 || skillValue(skillId) >= skillMax(skillId)) {
            return false;
        }
        int roll = roll1to1000.getAsInt();
        if (roll > chanceTenths) {
            return false;
        }
        return updateSkill(skillId, diff);
    }

    /**
     * CMaNGOS UpdateCraftSkill — SkillLineAbility band + UpdateSkillPro (no alchemy discovery).
     */
    public boolean updateCraftSkill(int spellId, SkillLineAbility catalog, IntSupplier roll1to1000) {
        if (catalog == null || spellId == 0) {
            return false;
        }
        SkillLineAbility.Entry e = catalog.bySpell(spellId);
        if (e == null || e.skillId() == 0) {
            return false;
        }
        int value = skillValue(e.skillId());
        int green = (e.maxValue() + e.minValue()) / 2;
        int chance = skillGainChanceTenths(value, e.maxValue(), green, e.minValue());
        return updateSkillPro(e.skillId(), chance, SKILL_GAIN_CRAFTING, roll1to1000);
    }

    /**
     * CMaNGOS UpdateGatherSkill — herbalism/mining/skinning/lockpicking/jewelcrafting bands.
     * Skinning/mining step-down uses CONFIG defaults 75 when steps &gt; 0.
     */
    public boolean updateGatherSkill(int skillId, int skillValue, int redLevel, int multiplicator,
                                     IntSupplier roll1to1000) {
        int red = redLevel == 1 ? 5 : redLevel;
        int chance = skillGainChanceTenths(skillValue, red + 100, red + 50, red + 25) * Math.max(1, multiplicator);
        return switch (skillId) {
            case Content.SKILL_HERBALISM, Content.SKILL_LOCKPICKING, Content.SKILL_JEWELCRAFTING ->
                    updateSkillPro(skillId, chance, SKILL_GAIN_GATHERING, roll1to1000);
            case Content.SKILL_SKINNING -> {
                int steps = 75;
                yield updateSkillPro(skillId, chance >> (skillValue / steps), SKILL_GAIN_GATHERING, roll1to1000);
            }
            case Content.SKILL_MINING -> {
                int steps = 75;
                yield updateSkillPro(skillId, chance >> (skillValue / steps), SKILL_GAIN_GATHERING, roll1to1000);
            }
            default -> false;
        };
    }

    /**
     * CMaNGOS UpdateFishingSkill — grace steps then UpdateSkillPro(1000, 1).
     * {@code fishingSteps} accumulates; on threshold, skill +1 and steps reduce.
     */
    public boolean updateFishingSkill(IntSupplier roll0InclusiveSteps) {
        int value = skillValue(Content.SKILL_FISHING);
        if (value >= skillMax(Content.SKILL_FISHING) || skillMax(Content.SKILL_FISHING) == 0) {
            return false;
        }
        int stepsNeeded = fishingStepsNeededToLevelUp(value);
        fishingSteps++;
        if (roll0InclusiveSteps.getAsInt() == 0) {
            fishingSteps++;
        }
        if (fishingSteps < stepsNeeded) {
            return false;
        }
        fishingSteps -= stepsNeeded;
        return updateSkillPro(Content.SKILL_FISHING, 1000, 1, () -> 1);
    }

    /** CMaNGOS GetFishingStepsNeededToLevelUp. */
    public static int fishingStepsNeededToLevelUp(int skillValue) {
        if (skillValue < 75) {
            return 1;
        }
        if (skillValue <= 300) {
            return skillValue / 44;
        }
        return skillValue / 31;
    }

    /** When canUnlearn, CMSG_UNLEARN_SKILL may clear the skill (SkillRaceClassInfo SKILL_FLAG_CAN_UNLEARN). */
    public void learnSkill(int skillId, int value, int max, int step, boolean canUnlearn) {
        int free = -1;
        int want = skillId & 0xFFFF;
        for (int slot = 0; slot < 127; slot++) {
            int id = player.getInt(UpdateFields.PLAYER_SKILL_INFO_1_1 + slot * 3) & 0xFFFF;
            if (id == want) {
                setSkill(slot, skillId, value, max, step);
                if (canUnlearn) {
                    unlearnableSkills.add(want);
                }
                return;
            }
            if (free < 0 && id == 0) {
                free = slot;
            }
        }
        if (free >= 0) {
            setSkill(free, skillId, value, max, step);
            if (canUnlearn) {
                unlearnableSkills.add(want);
            }
        }
    }

    /** SetSkillStep(id, 0) — clear skill when SKILL_FLAG_CAN_UNLEARN. */
    public boolean unlearnSkill(int skillId) {
        int want = skillId & 0xFFFF;
        if (!unlearnableSkills.contains(want)) {
            return false;
        }
        for (int slot = 0; slot < 127; slot++) {
            int base = UpdateFields.PLAYER_SKILL_INFO_1_1 + slot * 3;
            if ((player.getInt(base) & 0xFFFF) == want) {
                setSkill(slot, 0, 0, 0, 0);
                unlearnableSkills.remove(want);
                return true;
            }
        }
        return false;
    }

    void applyLanguageSkills() {
        for (int skill : org.tbc.world.content.ChrStatic.languageSkills(player.race)) {
            learnSkill(skill, 300, 300, 0);
        }
        for (int spell : org.tbc.world.content.ChrStatic.languageSpells(player.race)) {
            if (!player.spells.contains(spell)) {
                player.spells.add(spell);
            }
        }
    }
}
