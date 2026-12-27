package org.tbc.world.content;

import java.util.List;
import java.util.Map;

/** Applies published quest YAML overlays onto ObjectMgr catalogs. */
final class QuestOverlayApplier {
    private final Map<Integer, QuestTemplate> quests;
    private final Map<Integer, List<Integer>> questGivers;
    private final Map<Integer, List<Integer>> questInvolved;
    private final Map<Integer, Integer> questRewSpell;
    private final Map<Integer, CreatureTemplate> creatures;
    private final List<Spawn> spawns;
    private final QuestBook book;
    private final Map<Integer, QuestExtras> extras;

    QuestOverlayApplier(Map<Integer, QuestTemplate> quests,
                        Map<Integer, List<Integer>> questGivers,
                        Map<Integer, List<Integer>> questInvolved,
                        Map<Integer, Integer> questRewSpell,
                        Map<Integer, CreatureTemplate> creatures,
                        List<Spawn> spawns,
                        QuestBook book,
                        Map<Integer, QuestExtras> extras) {
        this.quests = quests;
        this.questGivers = questGivers;
        this.questInvolved = questInvolved;
        this.questRewSpell = questRewSpell;
        this.creatures = creatures;
        this.spawns = spawns;
        this.book = book;
        this.extras = extras;
    }

    void apply(QuestOverlayYaml.Overlay o) {
        if (o == null || o.id <= 0) {
            return;
        }
        book.remove(o.id);
        quests.put(o.id, new QuestTemplate(
                o.id, o.title, o.minLevel, o.type, o.rewMoney, o.details, o.objectives,
                o.reqCreatureId[0], o.reqCreatureCount[0], o.reqItemId[0], o.reqItemCount[0],
                o.questLevel, 0, o.rewItemId, o.rewItemCount, 0, 0, 0, 0,
                o.reqCreatureId[1], o.reqCreatureCount[1],
                o.reqCreatureId[2], o.reqCreatureCount[2],
                o.reqCreatureId[3], o.reqCreatureCount[3],
                o.reqItemId[1], o.reqItemCount[1], o.reqItemId[2], o.reqItemCount[2],
                o.reqItemId[3], o.reqItemCount[3], o.prevQuestId, o.requiredRaces, o.zoneOrSort, 0, 0));
        if (!o.requestText.isEmpty() || !o.offerText.isEmpty()) {
            QuestPage plain = QuestPage.of(quests.get(o.id));
            book.put(o.id, new QuestPage(plain.rewards(), QuestPage.Words.NONE.with(o.requestText, o.offerText),
                    plain.terms()));
        }
        if (o.scripted) {
            extras.put(o.id, QuestExtras.explore());
        }
        if (o.giverNpc != 0) {
            ObjectMgr.addQuestRelation(questGivers, o.giverNpc, o.id);
        }
        if (o.turnInNpc != 0) {
            ObjectMgr.addQuestRelation(questInvolved, o.turnInNpc, o.id);
        }
        if (o.rewSpell != 0) {
            questRewSpell.put(o.id, o.rewSpell);
        }
        for (QuestOverlayYaml.CreatureOverlay c : o.creatures) {
            creatures.put(c.entry(), new CreatureTemplate(c.entry(), c.name(), c.display(), c.faction(),
                    100, 1, c.npcFlags(), "", "", 0));
        }
        for (QuestOverlayYaml.SpawnOverlay s : o.spawns) {
            boolean present = false;
            for (Spawn existing : spawns) {
                if (existing.guid() == s.guid()) {
                    present = true;
                    break;
                }
            }
            if (!present) {
                spawns.add(new Spawn(s.guid(), s.entry(), s.map(), s.x(), s.y(), s.z(), s.o(),
                        0f, s.movementType()));
            }
        }
    }
}
