package org.tbc.world.content;

import org.tbc.world.entity.Player;

import java.util.List;

/**
 * Gives a new character the skills of its race and class, from {@code playercreateinfo_skills} (CMaNGOS
 * LearnDefaultSkills).
 */
final class CreateSkillApplier {
    private CreateSkillApplier() {}

    static void apply(Player p, List<CreateSkill> createSkills, SkillLineAbility catalog) {
        if (p == null) {
            return;
        }
        if (!createSkills.isEmpty()) {
            int raceBit = p.race <= 0 ? 0 : 1 << (p.race - 1);
            int classBit = p.clazz <= 0 ? 0 : 1 << (p.clazz - 1);
            for (CreateSkill cs : createSkills) {
                if (cs.skill() == 0 || CreateSecondaries.withheld(cs.skill())) {
                    continue;
                }
                if (cs.raceMask() != 0 && (cs.raceMask() & raceBit) == 0) {
                    continue;
                }
                if (cs.classMask() != 0 && (cs.classMask() & classBit) == 0) {
                    continue;
                }
                if (ChrStatic.isLanguageSkill(cs.skill())) {
                    p.skills.learnSkill(cs.skill(), 300, 300, cs.step());
                } else if (SkillRange.isMonoRange(cs.skill())) {
                    // LearnDefaultSkills / addSpell end state for SKILL_RANGE_MONO: grey 1/1 bar.
                    p.skills.learnSkill(cs.skill(), 1, 1, cs.step());
                } else {
                    p.skills.learnSkill(cs.skill(), 1, Math.max(1, p.level * 5), cs.step());
                }
            }
        }
        if (p.clazz == 3 && p.skills.skillValue(Content.SKILL_SKINNING) < 1 && !CreateSecondaries.withheld(Content.SKILL_SKINNING)) {
            p.skills.learnSkill(Content.SKILL_SKINNING, 1, Math.max(1, p.level * 5), 0);
        }
        ProfessionSpells.grantKnown(p, catalog, null);
    }
}
