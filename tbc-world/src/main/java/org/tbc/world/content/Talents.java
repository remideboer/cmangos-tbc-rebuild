package org.tbc.world.content;

import org.tbc.common.WowBuffer;
import org.tbc.world.entity.Creature;
import org.tbc.world.entity.Player;
import org.tbc.world.net.wow8606.Opcodes;
import org.tbc.world.net.wow8606.UpdateFields;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.function.BiConsumer;

/** Talent points and the price of taking talents back (CMaNGOS Player::UpdateFreeTalentPoints, resetTalentsCost). */
public final class Talents {
    public static final int MAX_RANK = 5;
    /** The first point comes at level 10. */
    private static final int LEVELS_WITHOUT_POINT = 9;
    /** SharedDefines.h TRAINER_TYPE_CLASS. */
    private static final int TRAINER_TYPE_CLASS = 0;
    private static final int GOLD = 10_000;
    private static final int STEP = 5 * GOLD;
    private static final int SETTLED = 10 * GOLD;
    private static final int HIGHEST = 50 * GOLD;
    private static final long MONTH_SEC = 30L * 24 * 60 * 60;

    private Talents() {
    }

    /** The talents of the player's own class. A Hero has none. */
    public static List<Talent> own(ObjectMgr mgr, Player p) {
        int mask = 1 << (p.clazz - 1);
        List<Talent> out = new ArrayList<>();
        for (Talent t : mgr.talents.values()) {
            TalentTab tab = mgr.talentTabs.get(t.tab());
            if (tab != null && (tab.classMask() & mask) != 0) {
                out.add(t);
            }
        }
        return out;
    }

    /** Points put into {@code t}. */
    public static int spent(Player p, Talent t) {
        for (int rank = MAX_RANK; rank > 0; rank--) {
            int spell = t.rank(rank - 1);
            if (spell != 0 && p.spells.contains(spell)) {
                return rank;
            }
        }
        return 0;
    }

    public static int spent(ObjectMgr mgr, Player p) {
        return own(mgr, p).stream().mapToInt(t -> spent(p, t)).sum();
    }

    /** The points are not stored: they follow from the level and the known talents. Classes without talents keep theirs. */
    public static void refreshPoints(ObjectMgr mgr, Player p) {
        if (!own(mgr, p).isEmpty()) {
            p.setInt(UpdateFields.PLAYER_CHARACTER_POINTS1,
                    Math.max(0, p.level - LEVELS_WITHOUT_POINT - spent(mgr, p)));
        }
    }

    /** Every rank of every class. */
    public static Set<Integer> ranks(ObjectMgr mgr) {
        Set<Integer> out = new HashSet<>();
        for (Talent t : mgr.talents.values()) {
            for (int i = 0; i < MAX_RANK; i++) {
                out.add(t.rank(i));
            }
        }
        return out;
    }

    /** Known spells that need {@code spell}: a trainer's higher rank of an ability that a talent gave. */
    public static List<Integer> builtOn(ObjectMgr mgr, Player p, int spell) {
        int successor = SpellBook.successor(mgr.skillLineAbilities, spell);
        List<Integer> out = new ArrayList<>();
        for (int known : p.spells) {
            SpellChainNode node = mgr.spellChain.get(known);
            if (known == successor || node != null && (node.prev() == spell || node.req() == spell)) {
                out.add(known);
            }
        }
        return out;
    }

    /** Creature::CanTrainAndResetTalentsOf. */
    public static boolean canReset(ObjectMgr mgr, Player p, Creature c) {
        return p.level > LEVELS_WITHOUT_POINT && mgr.trainerType(c.entry) == TRAINER_TYPE_CLASS
                && mgr.trainerClass.getOrDefault(c.entry, 0) == p.clazz;
    }

    /** 1, 5, 10 gold and 5 more each time up to 50; every month without a reset takes 5 off, down to 10. */
    public static int resetCost(int lastCost, long lastSec, long nowSec) {
        if (lastCost < GOLD) {
            return GOLD;
        }
        if (lastCost < STEP) {
            return STEP;
        }
        if (lastCost < SETTLED) {
            return SETTLED;
        }
        long months = (nowSec - lastSec) / MONTH_SEC;
        return months > 0 ? (int) Math.max(SETTLED, lastCost - STEP * months) : Math.min(HIGHEST, lastCost + STEP);
    }

    public static int resetCost(Player p) {
        return resetCost(p.talentResetCost, p.talentResetSec, System.currentTimeMillis() / 1000);
    }

    /** The client asks "Do you want to unlearn all your talents?" with the price. Guid 0 and price 0: it did not happen. */
    public static void sendConfirm(long trainer, int cost, BiConsumer<Integer, byte[]> send) {
        WowBuffer b = new WowBuffer(12);
        b.putU64(trainer);
        b.putU32(cost);
        send.accept(Opcodes.MSG_TALENT_WIPE_CONFIRM, b.array());
    }
}
