package org.tbc.world.content;

/** One npc_trainer / npc_trainer_template spell row. */
public record TrainerSpell(int spell, int cost, int reqLevel, int reqSkill, int reqSkillValue,
                           int reqAbility0, int reqAbility1, int reqAbility2,
                           boolean primaryProfessionFirstRank) {
    public TrainerSpell(int spell, int cost, int reqLevel) {
        this(spell, cost, reqLevel, 0, 0, 0, 0, 0, false);
    }

    public TrainerSpell(int spell, int cost, int reqLevel, int reqSkill, int reqSkillValue) {
        this(spell, cost, reqLevel, reqSkill, reqSkillValue, 0, 0, 0, false);
    }

    /** Same row, different spell id. Used when a classless trainer offers Judgement 20271 instead of 10321. */
    public TrainerSpell withSpell(int spell) {
        return new TrainerSpell(spell, cost, reqLevel, reqSkill, reqSkillValue,
                reqAbility0, reqAbility1, reqAbility2, primaryProfessionFirstRank);
    }
}
