package org.tbc.world.session;

import org.tbc.world.classless.ClasslessCharacterPolicy;
import org.tbc.world.content.SpellChainNode;
import org.tbc.world.content.TrainerSpell;
import org.tbc.world.content.ObjectMgr;
import org.tbc.world.entity.Player;
import org.tbc.world.training.FreeEquipment;
import org.tbc.world.training.PrimaryProfessions;

/**
 * Whether a player can take a lesson of a trainer: green for now, red for not yet, grey for known (CMaNGOS
 * Player::GetTrainerSpellState). A Hero needs no skill or earlier ability for it, but does need the level and the rank
 * before it.
 */
public final class TrainerService {
    private TrainerService() {}

    public static int state(Player p, TrainerSpell t) {
        return state(p, t, null);
    }

    public static int state(Player p, TrainerSpell t, ObjectMgr mgr) {
        if (p == null || t == null) {
            return TrainerHandler.TRAINER_SPELL_RED;
        }
        if (p.spells.containsAll(t.lessons())) {
            return TrainerHandler.TRAINER_SPELL_GRAY;
        }
        int reqLevel = t.reqLevel();
        if (reqLevel <= 0 && mgr != null && !FreeEquipment.opens(p, t.spell())) {
            reqLevel = mgr.spellBaseLevel.getOrDefault(t.spell(), 0);
        }
        if (p.level < reqLevel) {
            return TrainerHandler.TRAINER_SPELL_RED;
        }
        boolean classless = ClasslessCharacterPolicy.isClassless(p);
        if (!classless) {
            if (t.reqSkill() != 0 && p.skills.skillValue(t.reqSkill()) < t.reqSkillValue()) {
                return TrainerHandler.TRAINER_SPELL_RED;
            }
            if (t.reqAbility0() != 0 && !p.spells.contains(t.reqAbility0())) {
                return TrainerHandler.TRAINER_SPELL_RED;
            }
            if (t.reqAbility1() != 0 && !p.spells.contains(t.reqAbility1())) {
                return TrainerHandler.TRAINER_SPELL_RED;
            }
            if (t.reqAbility2() != 0 && !p.spells.contains(t.reqAbility2())) {
                return TrainerHandler.TRAINER_SPELL_RED;
            }
        }
        if (mgr != null) {
            for (int lesson : t.lessons()) {
                SpellChainNode chain = mgr.spellChain.get(lesson);
                if (chain == null) {
                    continue;
                }
                if (chain.prev() != 0 && !p.spells.contains(chain.prev())) {
                    return TrainerHandler.TRAINER_SPELL_RED;
                }
                if (!classless && chain.req() != 0 && !p.spells.contains(chain.req())) {
                    return TrainerHandler.TRAINER_SPELL_RED;
                }
            }
        }
        if (PrimaryProfessions.places(p) == 0 && PrimaryProfessions.begins(mgr, t)) {
            return TrainerHandler.TRAINER_SPELL_RED;
        }
        return TrainerHandler.TRAINER_SPELL_GREEN;
    }
}
