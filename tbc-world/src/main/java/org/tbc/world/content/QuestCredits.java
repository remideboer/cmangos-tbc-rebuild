package org.tbc.world.content;

import org.tbc.common.WowBuffer;
import org.tbc.world.entity.Creature;
import org.tbc.world.entity.Entity;
import org.tbc.world.entity.GameObject;
import org.tbc.world.entity.Player;
import org.tbc.world.map.GameMap;
import org.tbc.world.net.wow8606.Opcodes;

import java.util.function.BiConsumer;

/**
 * Objectives that ask for a creature or an object: killed or used, or struck by the spell that the quest names
 * (Player::KilledMonsterCredit and Player::CastedCreatureOrGO).
 */
final class QuestCredits {
    /** Marks the entry of an object in SMSG_QUESTUPDATE_ADD_KILL. */
    private static final int OBJECT = 0x80000000;

    private final ObjectMgr mgr;
    private final QuestGiver quests;

    QuestCredits(ObjectMgr mgr, QuestGiver quests) {
        this.mgr = mgr;
        this.quests = quests;
    }

    /** As in quest_template: positive for a creature, negative for an object, 0 for anything else. */
    private static int objectiveOf(Entity target) {
        return target instanceof GameObject go ? -go.entry
                : target instanceof Creature c && !c.playerControlledPet ? c.entry : 0;
    }

    /** {@code own} is false for somebody else in the group of the caster: that counts for a quest that can be shared. */
    void struck(Player p, GameMap map, Entity target, int spell, boolean own, BiConsumer<Integer, byte[]> send) {
        int objective = objectiveOf(target);
        if (objective != 0) {
            count(p, map, objective, target.guid, spell, own, send);
        }
    }

    /** One more of {@code objective}; {@code spell} is 0 for a kill or a click. */
    boolean count(Player p, GameMap map, int objective, long guid, int spell, boolean own,
                  BiConsumer<Integer, byte[]> send) {
        boolean credited = false;
        for (int slot = 0; slot < p.questLogId.length; slot++) {
            QuestTemplate q = p.questLogId[slot] == 0 || p.questLogState[slot] != 0 ? null
                    : mgr.quest(p.questLogId[slot]);
            int i = q == null ? -1 : wanted(p, slot, q, objective, spell);
            if (i < 0 || !own && !sharable(q.id())) {
                continue;
            }
            p.questLogCounts[slot][i]++;
            WowBuffer add = new WowBuffer(24);
            add.putU32(q.id());
            add.putU32(objective < 0 ? -objective | OBJECT : objective);
            add.putU32(p.questLogCounts[slot][i]);
            add.putU32(q.reqCreatureOrGOCount(i));
            add.putU64(guid);
            send.accept(Opcodes.SMSG_QUESTUPDATE_ADD_KILL, add.array());
            quests.objectives.progressed(p, map, slot, q, send);
            credited = true;
        }
        return credited;
    }

    private int wanted(Player p, int slot, QuestTemplate q, int objective, int spell) {
        QuestExtras extra = mgr.questExtras.get(q.id());
        for (int i = 0; i < 4; i++) {
            if (q.reqCreatureOrGOId(i) == objective && (extra == null ? 0 : extra.cast(i)) == spell
                    && p.questLogCounts[slot][i] < q.reqCreatureOrGOCount(i)) {
                return i;
            }
        }
        return -1;
    }

    private boolean sharable(int questId) {
        QuestExtras extra = mgr.questExtras.get(questId);
        return extra != null && (extra.questFlags() & QuestExtras.SHARABLE) != 0;
    }
}
