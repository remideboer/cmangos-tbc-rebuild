package org.tbc.world.training;

import org.tbc.world.content.ObjectMgr;
import org.tbc.world.content.TrainerSpell;
import org.tbc.world.entity.Player;
import org.tbc.world.spell.Judgement;

import java.util.Collection;
import java.util.Map;
import java.util.stream.Stream;

/**
 * A trainer used to give the learn spell itself, or only Judgement, instead of all that it teaches. Who paid then gets
 * the rest at login.
 */
public final class TrainerLessons {
    private TrainerLessons() {
    }

    public static void catchUp(Player p, ObjectMgr mgr) {
        Stream.of(mgr.trainerSpells, mgr.trainerTemplateSpells).map(Map::values).flatMap(Collection::stream)
                .flatMap(Collection::stream).filter(row -> !row.teaches().isEmpty() && paid(p, row))
                .forEach(row -> give(p, row));
    }

    private static boolean paid(Player p, TrainerSpell row) {
        return p.spells.contains(row.spell())
                || row.spell() == Judgement.TRAINER_SPELL && p.spells.contains(Judgement.SPELL);
    }

    private static void give(Player p, TrainerSpell row) {
        for (int lesson : row.teaches()) {
            if (!p.spells.contains(lesson)) {
                p.spells.add(lesson);
                p.dirty = true;
            }
        }
        // Judgement.replaceTrainerSpell takes that one out, together with its button.
        if (row.spell() != Judgement.TRAINER_SPELL && p.spells.remove(Integer.valueOf(row.spell()))) {
            p.dirty = true;
        }
    }
}
