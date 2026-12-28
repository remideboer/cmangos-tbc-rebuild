package org.tbc.world.content;

import java.util.List;

/**
 * One npc_trainer / npc_trainer_template spell row. {@code teaches} is what a row that only casts a learn spell gives:
 * Judgement (10321) teaches Judgement and the second Seal of Righteousness, Journeyman Miner teaches Mining.
 */
public record TrainerSpell(int spell, int cost, int reqLevel, int reqSkill, int reqSkillValue,
                           int reqAbility0, int reqAbility1, int reqAbility2,
                           boolean primaryProfessionFirstRank, List<Integer> teaches) {
    public TrainerSpell(int spell, int cost, int reqLevel, int reqSkill, int reqSkillValue,
                        int reqAbility0, int reqAbility1, int reqAbility2, boolean primaryProfessionFirstRank) {
        this(spell, cost, reqLevel, reqSkill, reqSkillValue, reqAbility0, reqAbility1, reqAbility2,
                primaryProfessionFirstRank, List.of());
    }

    public TrainerSpell(int spell, int cost, int reqLevel) {
        this(spell, cost, reqLevel, 0, 0, 0, 0, 0, false);
    }

    public TrainerSpell(int spell, int cost, int reqLevel, int reqSkill, int reqSkillValue) {
        this(spell, cost, reqLevel, reqSkill, reqSkillValue, 0, 0, 0, false);
    }

    /** Same row, different spell id. Used when a trainer offers Judgement 20271 instead of 10321. */
    public TrainerSpell withSpell(int spell) {
        return new TrainerSpell(spell, cost, reqLevel, reqSkill, reqSkillValue,
                reqAbility0, reqAbility1, reqAbility2, primaryProfessionFirstRank, teaches);
    }

    public TrainerSpell teaching(List<Integer> spells) {
        return new TrainerSpell(spell, cost, reqLevel, reqSkill, reqSkillValue,
                reqAbility0, reqAbility1, reqAbility2, primaryProfessionFirstRank, List.copyOf(spells));
    }

    /** What the player knows afterwards: the spell itself, unless the row teaches others. */
    public List<Integer> lessons() {
        return teaches.isEmpty() ? List.of(spell) : teaches;
    }
}
