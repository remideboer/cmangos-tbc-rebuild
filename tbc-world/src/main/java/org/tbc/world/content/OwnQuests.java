package org.tbc.world.content;

import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

/** The quests that lie next to the scripts of the owner (docs/features/lua-scripts.md). They can come and go while the world runs. */
public final class OwnQuests {
    /** As in content/quests/README.md. */
    private static final int FIRST = 95_000;
    private static final int LAST = 99_999;
    /** UNIT_NPC_FLAG_QUESTGIVER: the client only asks these NPCs for their mark. */
    private static final int QUESTGIVER = 0x2;

    private final ObjectMgr mgr;
    private final Set<Integer> loaded = new HashSet<>();
    /** The NPCs that only became quest givers for these quests, as they were. */
    private final Map<Integer, CreatureTemplate> before = new HashMap<>();

    public OwnQuests(ObjectMgr mgr) {
        this.mgr = mgr;
    }

    /** @return what is wrong with {@code o}, or null */
    public String problem(QuestOverlayYaml.Overlay o) {
        if (o.id < FIRST || o.id > LAST) {
            return "id must be " + FIRST + " to " + LAST;
        }
        if (mgr.quest(o.id) != null && !loaded.contains(o.id)) {
            return "there is a quest " + o.id + " already";
        }
        if (o.title.isBlank()) {
            return "title is missing";
        }
        for (int npc : List.of(o.giverNpc, o.turnInNpc)) {
            if (mgr.creature(npc) == null) {
                return "giverNpc and turnInNpc must be an NPC, and " + npc + " is none";
            }
        }
        return objectiveProblem(o);
    }

    private String objectiveProblem(QuestOverlayYaml.Overlay o) {
        for (int i = 0; i < o.reqCreatureId.length; i++) {
            if (o.reqCreatureId[i] != 0 && (mgr.creature(o.reqCreatureId[i]) == null || o.reqCreatureCount[i] < 1)) {
                return "reqCreature needs the id of an NPC and a count";
            }
            if (o.reqItemId[i] != 0 && (mgr.item(o.reqItemId[i]) == null || o.reqItemCount[i] < 1)) {
                return "reqItem needs the id of an item and a count";
            }
        }
        return o.rewItemId != 0 && (mgr.item(o.rewItemId) == null || o.rewItemCount < 1)
                ? "rewItem needs the id of an item and a count" : null;
    }

    /**
     * These instead of the ones before; none of them has a {@link #problem}.
     *
     * @return the entries of NPCs that became quest givers, or are no longer
     */
    public Set<Integer> replaceWith(List<QuestOverlayYaml.Overlay> quests) {
        Set<Integer> changed = new HashSet<>(before.keySet());
        before.forEach(mgr.creatures::put);
        before.clear();
        for (int id : loaded) {
            mgr.quests.remove(id);
            mgr.questExtras.remove(id);
            mgr.questRewSpell.remove(id);
            mgr.questBook.remove(id);
            mgr.questGivers.values().forEach(all -> all.remove((Integer) id));
            mgr.questInvolved.values().forEach(all -> all.remove((Integer) id));
        }
        loaded.clear();
        for (QuestOverlayYaml.Overlay o : quests) {
            mgr.applyQuestOverlay(o);
            loaded.add(o.id);
            asQuestGiver(o.giverNpc);
            asQuestGiver(o.turnInNpc);
        }
        changed.addAll(before.keySet());
        return changed;
    }

    private void asQuestGiver(int entry) {
        CreatureTemplate t = mgr.creature(entry);
        if ((t.npcFlags() & QUESTGIVER) == 0) {
            before.put(entry, t);
            mgr.creatures.put(entry, t.withNpcFlags(t.npcFlags() | QUESTGIVER));
        }
    }
}
