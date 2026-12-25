package org.tbc.world.spell;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.nio.ByteBuffer;
import java.nio.ByteOrder;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;

/** TP-SL34-377: what a beast knows comes from CreatureSpellData.dbc, else from petcreateinfo_spell. */
class PetStatsTest {
    private static final int TIGER = 681;
    private static final int IMP = 416;
    private static final int CLAW = 16827;
    private static final int GROWL = 2649;
    private static final int FIREBOLT = 3110;

    @TempDir
    Path dataDir;

    @Test
    void spellsShouldComeFromTheFileBeforeTheTable() throws Exception {
        PetStats pets = new PetStats();
        pets.bind(TIGER, 5828);
        pets.teach(TIGER, FIREBOLT);
        pets.teach(IMP, FIREBOLT);
        pets.load(dataDir);
        assertEquals(List.of(FIREBOLT), pets.spellsOf(TIGER), "no file, so the table counts");

        file(new int[] {5828, CLAW, 0, GROWL, 0, 0, 0, 0, 0});
        pets.load(dataDir);
        assertEquals(List.of(CLAW, GROWL), pets.spellsOf(TIGER));
        assertEquals(List.of(FIREBOLT), pets.spellsOf(IMP));
        assertEquals(List.of(), pets.spellsOf(1));
    }

    private void file(int[]... rows) throws Exception {
        ByteBuffer b = ByteBuffer.allocate(21 + rows.length * 36).order(ByteOrder.LITTLE_ENDIAN);
        b.put("WDBC".getBytes(StandardCharsets.US_ASCII)).putInt(rows.length).putInt(9).putInt(36).putInt(1);
        for (int[] row : rows) {
            for (int field : row) {
                b.putInt(field);
            }
        }
        Files.createDirectories(dataDir.resolve("dbc"));
        Files.write(dataDir.resolve("dbc").resolve("CreatureSpellData.dbc"), b.array());
    }
}
