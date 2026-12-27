package org.tbc.world.scripting;

import org.tbc.world.content.OwnQuests;
import org.tbc.world.content.QuestOverlayYaml;
import org.yaml.snakeyaml.Yaml;
import org.yaml.snakeyaml.error.MarkedYAMLException;
import org.yaml.snakeyaml.error.YAMLException;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.Stream;

/** The quests in the directory of the owner: every {@code *.yaml} file is one. */
final class OwnQuestFiles {
    private static final Set<String> KEYS = Set.of("kind", "id", "title", "details", "objectives", "requestText",
            "offerText", "minLevel", "questLevel", "type", "rewMoney", "rewItem", "rewSpell", "prevQuestId",
            "requiredRaces", "zoneOrSort", "giverNpc", "turnInNpc", "reqCreature", "reqItem", "scripted");

    private OwnQuestFiles() {
    }

    /** @throws ScriptFault for the first mistake, with the file */
    static List<QuestOverlayYaml.Overlay> read(Path dir, OwnQuests quests) throws IOException {
        List<QuestOverlayYaml.Overlay> out = new ArrayList<>();
        Set<Integer> ids = new HashSet<>();
        try (Stream<Path> all = Files.walk(dir)) {
            for (Path file : all.filter(p -> p.toString().endsWith(".yaml")).sorted().toList()) {
                String name = dir.relativize(file).toString().replace('\\', '/');
                QuestOverlayYaml.Overlay quest = parse(name, Files.readString(file));
                String problem = ids.add(quest.id) ? quests.problem(quest) : "another file has quest " + quest.id;
                if (problem != null) {
                    throw new ScriptFault(name + ": " + problem);
                }
                out.add(quest);
            }
        }
        return out;
    }

    private static QuestOverlayYaml.Overlay parse(String name, String text) {
        try {
            if (!(new Yaml().load(text) instanceof Map<?, ?> map)) {
                throw new ScriptFault(name + ": this is not a quest");
            }
            for (Object key : map.keySet()) {
                if (!KEYS.contains(String.valueOf(key))) {
                    throw new ScriptFault(name + ": a quest has no " + key);
                }
            }
            return QuestOverlayYaml.parse(map);
        } catch (MarkedYAMLException e) {
            throw new ScriptFault(name + ":" + (e.getProblemMark().getLine() + 1) + ": " + e.getProblem());
        } catch (YAMLException | NumberFormatException e) {
            throw new ScriptFault(name + ": " + e.getMessage());
        }
    }
}
