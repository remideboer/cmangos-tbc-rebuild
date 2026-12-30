package org.tbc.world.content;

import org.tbc.world.classless.ClasslessCharacterPolicy;
import org.tbc.world.entity.Player;
import org.tbc.world.net.wow8606.UpdateBuilder;
import org.tbc.world.net.wow8606.UpdateFields;
import org.tbc.world.training.FreeEquipment;

import java.util.ArrayList;
import java.util.List;

/**
 * CMaNGOS Player::UpdateSpellTrainedSkills(spellId, apply = true), SkillLineAbility branch
 * (Player.cpp UpdateSpellTrainedSkills). Learning e.g. a weapon or armor spell adds its skill line:
 * LANGUAGE 300/300, LEVEL 1/level x 5, MONO 1/1. Only rows with learnOnGetSkill =
 * ABILITY_LEARNED_ON_GET_RACE_OR_CLASS_SKILL, plus Poisons / Lockpicking rows without max_value.
 * SkillRaceClassInfo.dbc is not loaded: the "obtainable" check uses the SkillLineAbility race/class
 * masks instead (classless heroes always pass), and SKILL_FLAG_MAXIMIZED is not applied.
 * The SpellLearnSkill branch (SPELL_EFFECT_SKILL step) is {@link SkillRanks}.
 */
public final class SpellTrainedSkills {
    /** DBCEnums.h ABILITY_LEARNED_ON_GET_RACE_OR_CLASS_SKILL. */
    public static final int LEARN_ON_GET_RACE_OR_CLASS = 2;

    private SpellTrainedSkills() {
    }

    /** {@link #apply}, then VALUES with the new skill words to the player's own client. */
    public static List<Integer> applyAndSend(Player p, SkillLineAbility sla, int spellId) {
        return show(p, apply(p, sla, spellId));
    }

    /** Skill fields that changed, to the player's own client. */
    public static List<Integer> show(Player p, List<Integer> fields) {
        if (!fields.isEmpty() && p.session != null) {
            int[] arr = fields.stream().mapToInt(Integer::intValue).toArray();
            var upd = UpdateBuilder.maybeCompress(UpdateBuilder.values(p, arr));
            p.session.send(upd.opcode(), upd.payload());
        }
        return fields;
    }

    /** @return PLAYER_SKILL_INFO fields written (id word + value word per new line) for VALUES. */
    public static List<Integer> apply(Player p, SkillLineAbility sla, int spellId) {
        List<Integer> fields = new ArrayList<>();
        if (p == null || sla == null || spellId <= 0) {
            return fields;
        }
        SkillLineAbility.Rank rank = sla.ranks.get(spellId);
        if (rank != null) {
            return SkillRanks.raise(p, rank.skill(), rank.step());
        }
        for (SkillLineAbility.Entry e : sla.entriesBySpell(spellId)) {
            int skillId = e.skillId();
            if (skillId == SkillRange.SKILL_POISONS || skillId == Content.SKILL_LOCKPICKING) {
                if (e.maxValue() != 0) {
                    continue;
                }
            } else if (e.learnOnGet() != LEARN_ON_GET_RACE_OR_CLASS) {
                continue;
            }
            if (p.skills.hasSkill(skillId) || !obtainable(p, e)) {
                continue;
            }
            int value;
            int max;
            if (ChrStatic.isLanguageSkill(skillId)) {
                value = 300;
                max = 300;
            } else if (SkillRange.isLevelRange(skillId)) {
                value = 1;
                max = SkillRange.maxForLevel(p.level);
            } else if (SkillRange.isMonoRange(skillId)) {
                value = 1;
                max = 1;
            } else {
                continue;
            }
            p.skills.learnSkill(skillId, value, max, 0);
            addSlotFields(p, skillId, fields);
        }
        return fields;
    }

    private static boolean obtainable(Player p, SkillLineAbility.Entry e) {
        if (ClasslessCharacterPolicy.isClassless(p) || FreeEquipment.opens(p, e.spellId())) {
            return true;
        }
        int raceBit = p.race <= 0 ? 0 : 1 << (p.race - 1);
        int classBit = p.clazz <= 0 ? 0 : 1 << (p.clazz - 1);
        return (e.raceMask() == 0 || (e.raceMask() & raceBit) != 0)
                && (e.classMask() == 0 || (e.classMask() & classBit) != 0);
    }

    private static void addSlotFields(Player p, int skillId, List<Integer> fields) {
        int want = skillId & 0xFFFF;
        for (int slot = 0; slot < 127; slot++) {
            int base = UpdateFields.PLAYER_SKILL_INFO_1_1 + slot * 3;
            if ((p.getInt(base) & 0xFFFF) == want) {
                fields.add(base);
                fields.add(base + 1);
                return;
            }
        }
    }
}
