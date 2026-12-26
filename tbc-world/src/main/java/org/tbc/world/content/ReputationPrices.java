package org.tbc.world.content;

import org.tbc.world.combat.FactionTemplate;
import org.tbc.world.entity.Creature;
import org.tbc.world.entity.Player;
import org.tbc.world.entity.ReputationMgr;

/** What a standing is worth to a customer. CMaNGOS Player::GetReputationPriceDiscount. */
public final class ReputationPrices {
    private static final float OFF_PER_RANK = 0.05f;

    private ReputationPrices() {}

    /** One, or a twentieth less for every rank above neutral with the faction of {@code npc}. */
    public static float rate(ObjectMgr mgr, Player p, Creature npc) {
        FactionTemplate faction = mgr.factions == null ? null : mgr.factions.template(npc);
        int rank = faction == null ? ReputationMgr.REP_NEUTRAL : p.reputations.rank(faction.faction);
        return 1 - OFF_PER_RANK * Math.max(0, rank - ReputationMgr.REP_NEUTRAL);
    }

    public static int price(ObjectMgr mgr, Player p, Creature npc, int full) {
        return (int) Math.floor(full * rate(mgr, p, npc));
    }

    /** Whether the standing of {@code p} is high enough for an item. */
    public static boolean earned(Player p, ItemTemplate t) {
        return t.requiredReputationFaction == 0
                || p.reputations.rank(t.requiredReputationFaction) >= t.requiredReputationRank;
    }
}
