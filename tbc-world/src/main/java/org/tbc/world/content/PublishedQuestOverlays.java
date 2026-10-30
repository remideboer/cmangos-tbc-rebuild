package org.tbc.world.content;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/** Published quest YAML/YML under content/quests/published. A bad file is skipped. */
final class PublishedQuestOverlays {
    private static final Logger log = LoggerFactory.getLogger(ObjectMgr.class);

    private PublishedQuestOverlays() {
    }

    static void load(ObjectMgr mgr) {
        load(mgr, Path.of("content", "quests", "published"));
    }

    static void load(ObjectMgr mgr, Path dir) {
        if (dir == null || !Files.isDirectory(dir)) {
            return;
        }
        try (var stream = Files.list(dir)) {
            List<Path> files = stream
                    .filter(p -> {
                        String n = p.getFileName().toString().toLowerCase();
                        return Files.isRegularFile(p) && (n.endsWith(".yaml") || n.endsWith(".yml"));
                    })
                    .sorted()
                    .toList();
            for (Path file : files) {
                try {
                    mgr.applyQuestOverlay(QuestOverlayYaml.read(file));
                } catch (Exception e) {
                    log.warn("quest overlay {}: {}", file, e.getMessage());
                }
            }
        } catch (Exception e) {
            log.debug("quest overlay dir skipped: {}", e.getMessage());
        }
    }
}
