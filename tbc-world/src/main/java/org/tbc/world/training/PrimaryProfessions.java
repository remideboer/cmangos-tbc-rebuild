package org.tbc.world.training;

import org.tbc.world.Deviation;
import org.tbc.world.content.ObjectMgr;
import org.tbc.world.content.SkillLineAbility;
import org.tbc.world.content.SkillRanks;
import org.tbc.world.content.TrainerSpell;
import org.tbc.world.entity.Player;
import org.tbc.world.net.wow8606.UpdateFields;

/**
 * How many primary professions a character can still begin. 2.4.3 has room for two; {@link Deviation#UNLIMITED_PROFESSIONS}
 * makes room for all. A character that has more than two when that is turned off keeps them.
 */
public final class PrimaryProfessions {
    /** CMaNGOS MaxPrimaryTradeSkill. */
    private static final int STANDARD = 2;

    private PrimaryProfessions() {
    }

    /** CMaNGOS IsPrimaryProfessionFirstRankSpell: Apprentice in a primary profession, which takes one of the places. */
    public static boolean begins(ObjectMgr mgr, TrainerSpell row) {
        if (row.primaryProfessionFirstRank()) {
            return true;
        }
        SkillLineAbility.Rank rank = mgr == null ? null : mgr.skillLineAbilities.ranks.get(row.spell());
        return rank != null && rank.step() == 1 && SkillRanks.PRIMARY.contains(rank.skill());
    }

    public static int places(Player p) {
        int most = Deviation.UNLIMITED_PROFESSIONS.on() ? SkillRanks.PRIMARY.size() : STANDARD;
        return Math.max(0, most - (int) SkillRanks.PRIMARY.stream().filter(p::hasSkill).count());
    }

    /**
     * What the trainer list says a profession costs in places. The client disables Train when PLAYER_CHARACTER_POINTS2 is
     * lower, and with a cost it asks for a confirmation that names the limit of two. Without a limit nothing is counted.
     */
    public static int cost(ObjectMgr mgr, TrainerSpell row) {
        return !Deviation.UNLIMITED_PROFESSIONS.on() && begins(mgr, row) ? 1 : 0;
    }

    /** @return whether the client has to hear of it */
    public static boolean refresh(Player p) {
        int places = places(p);
        if (p.getInt(UpdateFields.PLAYER_CHARACTER_POINTS2) == places) {
            return false;
        }
        p.setInt(UpdateFields.PLAYER_CHARACTER_POINTS2, places);
        return true;
    }
}
