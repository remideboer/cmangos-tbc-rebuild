package org.tbc.content.compile;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.tbc.content.dbc.DbcBinding;
import org.tbc.content.dbc.WdbcFile;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** D-91: what the window of a class trainer shows, by the rule of the 8606 client (Wow.exe 004e2690, 006ffc80). */
class TrainerWindowTest {
    private static final Path CONTENT = Path.of(System.getProperty("user.dir")).resolve("../content").normalize();
    private static final List<String> DBCS = List.of("Spell", "SkillLineAbility", "SkillRaceClassInfo");
    private static final List<Integer> CLASSES = List.of(1, 2, 3, 4, 5, 7, 8, 9, 11);
    private static final int BLOCK = 107;
    private static final int WAR_CASTER = 60001;
    private static final int SHIELD_LINE = 433;
    /** Warrior, paladin and shaman: who has the skill line Shield in the client of 2.4.3. */
    private static final int SHIELD_CLASSES = 1 | 2 | 64;
    private static final int ALL_RACES = 2047;

    @TempDir
    Path tmp;
    private Path content;
    private Path base;

    @BeforeEach
    void stockClient() throws Exception {
        content = tmp.resolve("content");
        base = tmp.resolve("dbc");
        Files.createDirectories(content.resolve("bindings/tbc243"));
        Files.createDirectories(content.resolve("spells"));
        Files.createDirectories(base);
        for (String dbc : DBCS) {
            copy("bindings/tbc243/" + dbc + ".txt");
        }
        copy("classes/free-equipment-skill-mask.yaml");
        table("Spell", row("Spell", BLOCK));
        table("SkillLineAbility", row("SkillLineAbility", 5006, SHIELD_LINE, 9116, 0, SHIELD_CLASSES));
        table("SkillRaceClassInfo", row("SkillRaceClassInfo", 246, SHIELD_LINE, ALL_RACES, SHIELD_CLASSES));
    }

    /** TP-SL34-1150: mage, warlock, priest and druid see War Caster; for the other classes the client has no row. */
    @Test
    void theFourCastersSeeWarCaster() throws Exception {
        copy("spells/war-caster.yaml");
        assertEquals(List.of(5, 8, 9, 11), whoSees(WAR_CASTER));
    }

    /** TP-SL34-1151: the rule of this test hides a spell without a row, as the client did before. */
    @Test
    void aSpellWithoutARowIsHidden() throws Exception {
        spell("");
        assertEquals(List.of(), whoSees(WAR_CASTER));
    }

    /** TP-SL34-1152: a field that does not exist, or an id that is taken, stops the build. */
    @Test
    void aMistakeInTheRowStopsTheBuild() throws Exception {
        spell("  SkillLineAbility:\n    SkilLine: 433\n");
        assertTrue(assertThrows(IllegalArgumentException.class, this::compile).getMessage().contains("SkilLine"));
        spell("  SkillLineAbility:\n    SkillLine: 433\n");
        table("SkillLineAbility", row("SkillLineAbility", WAR_CASTER, SHIELD_LINE, 9116));
        assertTrue(assertThrows(IllegalArgumentException.class, this::compile).getMessage().contains("taken"));
        spell("  SkillLine:\n    ID: 1\n");
        assertThrows(IllegalArgumentException.class, this::compile);
    }

    private void spell(String skillLine) throws Exception {
        Files.writeString(content.resolve("spells/war-caster.yaml"),
                "kind: spell\nid: 60001\nclient:\n  Spell:\n    CloneOf: 107\n" + skillLine);
    }

    private List<Integer> whoSees(int spell) throws Exception {
        Path out = compile();
        List<int[]> abilities = WdbcFile.load(out.resolve("dbc/SkillLineAbility.dbc")).records();
        List<int[]> lines = WdbcFile.load(out.resolve("dbc/SkillRaceClassInfo.dbc")).records();
        return CLASSES.stream().filter(clazz -> abilities.stream().anyMatch(a -> a[2] == spell && isFor(a[4], clazz)
                && lines.stream().anyMatch(l -> l[1] == a[1] && isFor(l[3], clazz)))).toList();
    }

    /** No class in the mask means every class. */
    private static boolean isFor(int mask, int clazz) {
        return mask == 0 || (mask & 1 << clazz - 1) != 0;
    }

    private Path compile() throws Exception {
        Path out = tmp.resolve("out");
        new ContentCompiler().compile(content, base, out, "patch-tbc-custom.MPQ");
        return out;
    }

    private void copy(String file) throws Exception {
        Files.createDirectories(content.resolve(file).getParent());
        Files.copy(CONTENT.resolve(file), content.resolve(file));
    }

    private int[] row(String dbc, int... first) throws Exception {
        int fields = DbcBinding.load(CONTENT.resolve("bindings/tbc243/" + dbc + ".txt")).fieldCount();
        return Arrays.copyOf(first, fields);
    }

    private void table(String dbc, int[] row) throws Exception {
        List<int[]> rows = new ArrayList<>();
        rows.add(row);
        new WdbcFile(row.length, row.length * 4, rows, new byte[]{0}).save(base.resolve(dbc + ".dbc"));
    }
}
