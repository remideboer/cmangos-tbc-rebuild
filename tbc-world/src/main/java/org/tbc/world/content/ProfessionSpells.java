package org.tbc.world.content;

import org.tbc.world.entity.Player;

import java.util.function.BiConsumer;

/** Teaches gather spells when herbalism, mining, or skinning is learned. */
public final class ProfessionSpells {
    /** Apprentice cap. Create skills were stored as level×5, which shows as 1/5. */
    public static final int APPRENTICE_MAX = 75;

    private ProfessionSpells() {}

    public static void grantKnown(Player p, SkillLineAbility catalog, BiConsumer<Integer, byte[]> send) {
        if (p == null) {
            return;
        }
        grant(p, Content.SKILL_HERBALISM, catalog, send);
        grant(p, Content.SKILL_MINING, catalog, send);
        grant(p, Content.SKILL_SKINNING, catalog, send);
    }

    public static void grant(Player p, int skillId, SkillLineAbility catalog, BiConsumer<Integer, byte[]> send) {
        if (p == null || catalog == null || p.skills.skillValue(skillId) < 1) {
            return;
        }
        if (skillId != Content.SKILL_HERBALISM && skillId != Content.SKILL_MINING
                && skillId != Content.SKILL_SKINNING) {
            return;
        }
        learn(p, catalog, catalog.baseGatherSpell(skillId), send);
        for (int spellId : catalog.learnedOnProfessionGet(skillId)) {
            learn(p, catalog, spellId, send);
        }
        if (p.skills.skillMax(skillId) > 0 && p.skills.skillMax(skillId) < APPRENTICE_MAX) {
            p.skills.learnSkill(skillId, Math.max(1, p.skills.skillValue(skillId)), APPRENTICE_MAX, p.skills.skillStep(skillId));
        }
    }

    private static void learn(Player p, SkillLineAbility catalog, int spellId, BiConsumer<Integer, byte[]> send) {
        if (spellId <= 0 || p.spells.contains(spellId)) {
            return;
        }
        p.spells.add(spellId);
        if (send != null) {
            SpellBook.sendLearned(p, catalog, spellId, send);
        }
    }
}
