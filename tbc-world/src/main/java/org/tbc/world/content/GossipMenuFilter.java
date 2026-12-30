package org.tbc.world.content;

import org.tbc.world.dbscript.Conditions;
import org.tbc.world.entity.Creature;
import org.tbc.world.entity.Player;

import java.util.ArrayList;
import java.util.List;

/**
 * Which options of a menu a player sees: whether the NPC can do it, the conditions of the row, and whether the player
 * is alive.
 */
final class GossipMenuFilter {
    private GossipMenuFilter() {}

    static List<GossipMenuItem> select(ObjectMgr mgr, Player p, Creature c, List<GossipMenuItem> rows, int max) {
        List<GossipMenuItem> out = new ArrayList<>();
        for (GossipMenuItem it : rows) {
            if (include(mgr, p, c, it)) {
                out.add(it);
                if (out.size() == max) {
                    break;
                }
            }
        }
        return out;
    }

    private static boolean include(ObjectMgr mgr, Player p, Creature c, GossipMenuItem it) {
        if (it.conditionId() != 0) {
            // Hero (classless): waive SQL classmask/level gates on Train only; isTrainerOf still applies.
            boolean classlessTrainer = it.optionId() == ObjectMgr.GOSSIP_OPTION_TRAINER
                    && org.tbc.world.classless.ClasslessCharacterPolicy.isClassless(p);
            if (!classlessTrainer && !Conditions.met(mgr.dbScriptData, it.conditionId(), p, c)) {
                return false;
            }
        }
        if ((it.npcFlag() & c.npcFlags) == 0) {
            return false;
        }
        return switch (it.optionId()) {
            case ObjectMgr.GOSSIP_OPTION_GOSSIP -> true;
            case ObjectMgr.GOSSIP_OPTION_QUESTGIVER, ObjectMgr.GOSSIP_OPTION_ARMORER, ObjectMgr.GOSSIP_OPTION_BOT,
                    ObjectMgr.GOSSIP_OPTION_BATTLEFIELD -> false;
            case ObjectMgr.GOSSIP_OPTION_UNLEARNPETSKILLS -> p != null && Stables.unlearns(mgr, p, c);
            case ObjectMgr.GOSSIP_OPTION_UNLEARNTALENTS -> p != null && Talents.canReset(mgr, p, c);
            case ObjectMgr.GOSSIP_OPTION_VENDOR -> mgr.hasVendorStock(c);
            case ObjectMgr.GOSSIP_OPTION_TRAINER -> mgr.isTrainerOf(p, c);
            case ObjectMgr.GOSSIP_OPTION_SPIRITHEALER -> p != null && (p.ghost || !p.alive());
            case ObjectMgr.GOSSIP_OPTION_STABLEPET -> p != null && p.clazz == ObjectMgr.CLASS_HUNTER;
            case ObjectMgr.GOSSIP_OPTION_TAXIVENDOR, ObjectMgr.GOSSIP_OPTION_SPIRITGUIDE, ObjectMgr.GOSSIP_OPTION_INNKEEPER,
                    ObjectMgr.GOSSIP_OPTION_BANKER, ObjectMgr.GOSSIP_OPTION_PETITIONER, ObjectMgr.GOSSIP_OPTION_TABARDDESIGNER,
                    ObjectMgr.GOSSIP_OPTION_AUCTIONEER -> true;
            default -> false;
        };
    }
}
