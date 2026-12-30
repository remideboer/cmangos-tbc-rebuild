package org.tbc.world.content;

import java.util.List;

import org.tbc.world.classless.ClasslessTrainerPolicy;
import org.tbc.world.entity.Creature;
import org.tbc.world.entity.Player;
import org.tbc.world.session.TrainerHandler;

/**
 * Whether an NPC is a trainer for this player: it has lessons, and the class or profession fits (CMaNGOS
 * Creature::IsTrainerOf). It does not look at the standing that a riding trainer asks for.
 */
public final class TrainerEligibility {

    private TrainerEligibility() {
    }

    public static boolean isTrainerOf(ObjectMgr mgr, Player p, Creature c) {
        if (p == null || c == null) {
            return false;
        }
        List<TrainerSpell> spells = mgr.spellsForTrainer(c.entry);
        if (spells.isEmpty()) {
            return false;
        }
        if (ClasslessTrainerPolicy.isTrainerOf(p, c, mgr)) {
            return true;
        }
        int type = mgr.trainerType(c.entry);
        int reqClass = mgr.trainerClass.getOrDefault(c.entry, 0);
        return switch (type) {
            case TrainerHandler.TRAINER_TYPE_CLASS -> p.clazz == reqClass;
            case TrainerHandler.TRAINER_TYPE_TRADESKILLS -> true;
            case TrainerHandler.TRAINER_TYPE_PETS -> p.clazz == ObjectMgr.CLASS_HUNTER;
            case TrainerHandler.TRAINER_TYPE_MOUNTS -> true;
            default -> false;
        };
    }
}
