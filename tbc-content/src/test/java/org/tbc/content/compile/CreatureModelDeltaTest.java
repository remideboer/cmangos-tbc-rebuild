package org.tbc.content.compile;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.tbc.content.dbc.WdbcFile;
import org.tbc.content.mpq.ClientMpq;
import org.tbc.content.mpq.MpqWriter;

import java.io.IOException;
import java.nio.ByteBuffer;
import java.nio.ByteOrder;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;

/** A display of its own for a creature model, compiled against a small client; the shipped one is the Travel Pony: docs/features/travel-pony.md. */
class CreatureModelDeltaTest {
    private static final Path SHIPPED = Path.of(System.getProperty("user.dir")).resolve("../content").normalize();
    private static final String MULE = "Creature\\RidingHorse\\PackMule.m2";
    private static final String UNLOADED = "Creature\\RidingHorse\\Unloaded.m2";
    private static final String WITHOUT_LOAD = """
            kind: creaturemodel
            id: 60009
            client:
              Model:
                Source: Creature\\RidingHorse\\PackMule.m2
                Target: Creature\\RidingHorse\\Unloaded.m2
              CreatureModelData:
                CloneOf: 216
              CreatureDisplayInfo:
                CloneOf: 14551
            """;
    private static final int CREATURE_SKIN = 11;
    private static final int CRATE = 0;
    private static final int VIEW = 256;
    private static final int BATCHES = 512;

    @TempDir
    Path tmp;
    private Path content;
    private Path dbc;
    private Path data;

    @BeforeEach
    void aSmallClient() throws Exception {
        content = tmp.resolve("content");
        for (String file : List.of("bindings/tbc243/CreatureDisplayInfo.txt",
                "bindings/tbc243/CreatureModelData.txt")) {
            Files.createDirectories(content.resolve(file).getParent());
            Files.copy(SHIPPED.resolve(file), content.resolve(file));
        }
        Files.createDirectories(content.resolve("models"));
        dbc = tmp.resolve("dbc");
        WdbcFile displays = new WdbcFile(14, 56, List.of(new int[14], new int[14]), null);
        displays.records().getFirst()[0] = 14_551;
        displays.records().getFirst()[1] = 1_991;
        displays.records().getFirst()[6] = displays.internString("PackMuleSkineGray");
        int[] horse = displays.records().get(1);
        horse[0] = 2_404;
        horse[1] = 216;
        horse[4] = Float.floatToIntBits(1f);
        horse[6] = displays.internString("RidingHorseSkinBrown");
        displays.save(dbc.resolve("CreatureDisplayInfo.dbc"));
        WdbcFile models = new WdbcFile(24, 96, List.of(new int[24]), null);
        models.records().getFirst()[0] = 216;
        models.records().getFirst()[2] = models.internString("Creature\\RidingHorse\\RidingHorse.mdx");
        models.save(dbc.resolve("CreatureModelData.dbc"));
        data = Files.createDirectories(tmp.resolve("Data"));
    }

    @Test
    void theTravelPonyIsASmallBrownHorseWithItsSaddle() throws Exception {
        Files.copy(SHIPPED.resolve("models/travel-pony.yaml"), content.resolve("models/travel-pony.yaml"));

        var result = new ContentCompiler().compile(content, dbc, null, tmp.resolve("out"), "patch.MPQ");

        WdbcFile displays = WdbcFile.read(ClientMpq.read(result.mpqFile(), "DBFilesClient\\CreatureDisplayInfo.dbc"));
        int[] pony = displays.records().get(displays.findRecordIndexById(60_002));
        assertEquals("RidingHorseSkinBrown", displays.str(pony[6]));
        assertEquals(0.8f, Float.intBitsToFloat(pony[4]));
        WdbcFile models = WdbcFile.read(ClientMpq.read(result.mpqFile(), "DBFilesClient\\CreatureModelData.dbc"));
        int[] model = models.records().get(models.findRecordIndexById(pony[1]));
        assertEquals("Creature\\RidingHorse\\RidingHorse.mdx", models.str(model[2]), "a model that every client has");
        assertEquals(1.5f, Float.intBitsToFloat(model[16]), "the saddle is lower as well");
        int[] horse = displays.records().get(displays.findRecordIndexById(2_404));
        assertEquals(1f, Float.intBitsToFloat(horse[4]), "a Brown Horse keeps its size");
        assertEquals(216, horse[1]);
    }

    @Test
    void aPackAnimalKeepsItsSkinAndLosesItsLoad() throws Exception {
        packAnimal();
        archive("common.MPQ", model(CREATURE_SKIN, CRATE, CREATURE_SKIN, CRATE));

        var result = new ContentCompiler().compile(content, dbc, data, tmp.resolve("out"), "patch.MPQ");

        assertEquals(List.of(0, 2), drawn(ClientMpq.read(result.mpqFile(), UNLOADED)), "the parts with the skin, in their order");
        WdbcFile displays = WdbcFile.read(ClientMpq.read(result.mpqFile(), "DBFilesClient\\CreatureDisplayInfo.dbc"));
        int[] display = displays.records().get(displays.findRecordIndexById(60_009));
        assertEquals("PackMuleSkineGray", displays.str(display[6]));
        WdbcFile models = WdbcFile.read(ClientMpq.read(result.mpqFile(), "DBFilesClient\\CreatureModelData.dbc"));
        int[] model = models.records().get(models.findRecordIndexById(display[1]));
        assertEquals("Creature\\RidingHorse\\Unloaded.mdx", models.str(model[2]));
        assertEquals(1_991, displays.records().get(displays.findRecordIndexById(14_551))[1], "the pack mules of the world keep their load");
    }

    @Test
    void aPatchOfTheClientWinsFromTheOldestArchive() throws Exception {
        packAnimal();
        archive("common.MPQ", model(CREATURE_SKIN, CREATURE_SKIN));
        archive("patch.MPQ", model(CRATE, CREATURE_SKIN));

        var result = new ContentCompiler().compile(content, dbc, data, tmp.resolve("out"), "patch.MPQ");

        assertEquals(List.of(1), drawn(ClientMpq.read(result.mpqFile(), UNLOADED)));
    }

    @Test
    void withoutAClientTheRestOfThePatchIsStillMade() throws Exception {
        packAnimal();
        Files.createDirectories(content.resolve("spells"));
        Files.writeString(content.resolve("bindings/tbc243/Spell.txt"), "uint ID\nuint SpellToolTip0 string\n");
        Files.writeString(content.resolve("spells/x.yaml"), "kind: spell\nid: 9\nclient:\n  Spell:\n    SpellToolTip0: new\n");
        WdbcFile.fixtureTwoFields(9, "old").save(dbc.resolve("Spell.dbc"));

        var result = new ContentCompiler().compile(content, dbc, null, tmp.resolve("out"), "patch.MPQ");

        assertFalse(ClientMpq.contains(result.mpqFile(), UNLOADED));
        assertEquals(List.of("Spell.dbc"), result.dbcFiles().stream().map(f -> f.getFileName().toString()).toList(), "and no display that points at a missing model");
    }

    @Test
    void aModelWithoutASkinIsRefused() throws Exception {
        packAnimal();
        archive("common.MPQ", model(CRATE));

        var refused = assertThrows(IllegalStateException.class,
                () -> new ContentCompiler().compile(content, dbc, data, tmp.resolve("out"), "patch.MPQ"));

        assertEquals(IOException.class, refused.getCause().getClass());
    }

    private void packAnimal() throws IOException {
        Files.writeString(content.resolve("models/unloaded.yaml"), WITHOUT_LOAD);
    }

    private void archive(String name, byte[] model) throws IOException {
        Path file = tmp.resolve(name + ".m2");
        Files.write(file, model);
        MpqWriter.create(data.resolve(name), Map.of(MULE, file));
    }

    /** An M2 with one view, and one drawn part per texture type. */
    private static byte[] model(int... textureTypes) {
        ByteBuffer m2 = ByteBuffer.allocate(1024).order(ByteOrder.LITTLE_ENDIAN);
        m2.put(new byte[] {'M', 'D', '2', '0'});
        m2.putInt(76, 1).putInt(80, VIEW);
        m2.putInt(92, textureTypes.length).putInt(96, 320);
        m2.putInt(148, textureTypes.length).putInt(152, 448);
        m2.putInt(VIEW + 32, textureTypes.length).putInt(VIEW + 36, BATCHES);
        for (int i = 0; i < textureTypes.length; i++) {
            m2.putInt(320 + i * 16, textureTypes[i]);
            m2.putShort(448 + i * 2, (short) i);
            m2.putShort(BATCHES + i * 24 + 4, (short) i);
            m2.putShort(BATCHES + i * 24 + 16, (short) i);
        }
        return m2.array();
    }

    private static List<Integer> drawn(byte[] model) {
        ByteBuffer m2 = ByteBuffer.wrap(model).order(ByteOrder.LITTLE_ENDIAN);
        List<Integer> parts = new ArrayList<>();
        for (int i = 0; i < m2.getInt(VIEW + 32); i++) {
            parts.add((int) m2.getShort(BATCHES + i * 24 + 4));
        }
        return parts;
    }
}
