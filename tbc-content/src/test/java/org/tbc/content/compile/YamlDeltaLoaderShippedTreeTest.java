package org.tbc.content.compile;

import org.junit.jupiter.api.Test;

import java.nio.file.Path;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** build.bat compiles the shipped content folder: runtime YAML beside the deltas must not break it. */
class YamlDeltaLoaderShippedTreeTest {

    @Test
    void loadTreeWhenShippedContentShouldReadSpellsAndSkipTesters() throws Exception {
        List<ContentDelta> deltas = YamlDeltaLoader.loadTree(Path.of("..", "content"));
        assertTrue(deltas.stream().anyMatch(d -> "spell".equals(d.kind())));
        assertFalse(deltas.stream().anyMatch(d -> d.source().contains("testers")));
        assertFalse(deltas.stream().anyMatch(d -> d.source().contains("worldsim")));
        assertFalse(deltas.stream().anyMatch(d -> d.source().contains("scripts")));
    }
}
