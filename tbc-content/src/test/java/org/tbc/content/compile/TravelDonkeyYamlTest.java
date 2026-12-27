package org.tbc.content.compile;

import org.junit.jupiter.api.Test;

import java.nio.file.Path;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** The tooltip of the client says what the server does: docs/features/travel-donkey.md. */
class TravelDonkeyYamlTest {
    private static final int BROWN_HORSE = 458;

    @Test
    void theClientKnowsTheDonkeyByItsOwnName() throws Exception {
        Path yaml = Path.of(System.getProperty("user.dir")).resolve("../content/spells/travel-donkey.yaml").normalize();
        ContentDelta delta = YamlDeltaLoader.loadFile(yaml).getFirst();
        assertEquals(60_002, delta.id());
        Map<String, Object> spell = delta.client().get("Spell");
        assertEquals(BROWN_HORSE, spell.get("CloneOf"));
        assertEquals("Travel Donkey", spell.get("SpellName0"));
        assertEquals(29, spell.get("EffectBasePoints2"), "one less than the 30% of the icon");
        assertTrue(delta.server().isEmpty(), "nothing for the world database");
    }
}
