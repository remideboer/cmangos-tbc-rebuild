package org.tbc.world;

import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.file.DirectoryStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.stream.Stream;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Source-scan architecture gate for the modular refactoring
 * ({@code tbc-server/docs/maintainability-refactoring-plan.md}).
 *
 * <p>Hard rules fail on any violation. Ratchets pin the current size of a hotspot; a refactor
 * cycle that shrinks a hotspot must lower the constant to the new value. Never raise a ratchet.
 * Sizes count code only ({@link JavaSource#codeLines}): documentation is not growth.
 */
class ArchitectureRulesTest {
    /**
     * Ratchets — lower only. Baseline measured 2026-10-07; frozen at the measured values after
     * plan phase 6 (see {@code tbc-server/docs/architecture.md}).
     */
    static final int WORLD_SESSION_MAX_LINES = 385;
    static final int WORLD_SESSION_MAX_CASE_LABELS = 0;
    static final int LATER_OPCODES_MAX_LINES = 0;
    static final int WORLD_MAX_LINES = 353;
    static final int WORLD_MAX_SESSION_REFS = 6;
    static final int OBJECT_MGR_MAX_LINES = 368;
    static final int SPELL_ENGINE_MAX_LINES = 474;
    /** Content is a facade over QuestGiver/Gossip/Vendor/Banker; new NPC behavior goes into those, not here. */
    static final int CONTENT_MAX_LINES = 372;
    /** Table SQL lives in persist/{Inventory,QuestStatus,Aura,Spell}Persist; CharacterStore orchestrates save/load. */
    static final int CHARACTER_STORE_MAX_LINES = 488;
    /** Lines in entity/spell/combat/content/map that name {@code org.tbc.world.session.}. */
    static final int DOMAIN_SESSION_DEPENDENCIES_MAX = 19;
    /**
     * Raw {@code objectMgr.items.get(...)} map reads and {@code objectMgr.spawns} list touches outside
     * ObjectMgr and its seeds/loaders; consumers go through the content/catalog interfaces.
     */
    static final int RAW_CATALOG_MAP_READS_MAX = 0;
    private static final int LARGE_CLASS_LINES = 100;
    static final int LARGE_CLASSES_WITHOUT_HEADER_MAX = 0;

    /** Take names off; never put one on. */
    private static final List<String> SQL_STILL_OUTSIDE = List.of(
            "ai/DbScriptStore.java", "ai/EventAiStore.java", "ai/WaypointStore.java", "content/CreatureAddons.java",
            "content/CreatureElements.java", "content/CreatureLinks.java", "content/LevelStats.java",
            "content/ObjectMgr.java", "content/ObjectMgrLoad.java", "content/PetNames.java",
            "content/RandomProperties.java", "dbscript/DbScriptData.java", "events/EventTables.java",
            "events/GameEventMgr.java", "map/GraveyardManager.java", "session/QueryHandler.java",
            "world/Accounts.java", "world/RealmStatus.java", "world/World.java");

    private static final Path MAIN = mainRoot();

    private static Path mainRoot() {
        Path p = Path.of("src", "main", "java", "org", "tbc", "world");
        if (!Files.isDirectory(p)) {
            p = Path.of("tbc-world").resolve(p);
        }
        assertTrue(Files.isDirectory(p), "tbc-world main sources not found from " + Path.of("").toAbsolutePath());
        return p;
    }

    @Test
    void productionWhenImportingTestDoublesShouldHaveNone() {
        List<String> hits = linesMatching(MAIN, l -> l.startsWith("import org.tbc.bdd"));
        assertEquals(List.of(), hits, "production code must not import tbc-tests types");
    }

    @Test
    void nettyWhenImportedOutsideTransportShouldHaveNone() {
        List<String> hits = linesMatching(MAIN, l -> l.startsWith("import io.netty")).stream()
                .filter(h -> !h.contains("/net/") && !h.contains("WorldMain.java"))
                .toList();
        assertEquals(List.of(), hits, "io.netty is transport-only (net/ and WorldMain)");
    }

    /**
     * docs/adr/0003-sql-behind-a-data-layer.md. The data layer is {@code persist}, {@code gamedata} and the loaders of
     * {@code content}. The start of the server opens the databases and hands them out.
     */
    @Test
    void sqlOutsideTheDataLayerShouldOnlyBeWhereItStillWas() {
        List<String> hits = filesMatching(l -> l.contains("java.sql") || l.contains("import org.tbc.common.DbPool")).stream()
                .filter(f -> !f.matches("(persist|gamedata)/.*|content/\\w+Loader\\.java|WorldMain\\.java|world/WorldBootstrap\\.java"))
                .toList();
        assertEquals(SQL_STILL_OUTSIDE, hits, "SQL belongs in the data layer; a class that is cleaned up leaves the list");
    }

    /** docs/adr/0004-one-reader-for-spell-template.md */
    @Test
    void spellTemplateShouldBeReadByOneClass() {
        assertEquals(List.of("gamedata/SpellTemplateReader.java"), filesMatching(l -> l.matches("(?i).*\"[^\"]*\\b(from|join) spell_template\\b.*")));
    }

    /** docs/adr/0005-own-tables-in-numbered-sql-files.md */
    @Test
    void tablesShouldOnlyBeMadeByTheNumberedFiles() {
        assertEquals(List.of("persist/OwnTables.java"),
                filesMatching(l -> l.matches("(?i).*\\b(create|alter|drop) (table|trigger|index)\\b.*") && !l.trim().matches("[*/].*")));
    }

    /** docs/features/lua-scripts.md: another script language must be able to take its place. */
    @Test
    void scriptEngineShouldBeKnownInOnePackageOnly() {
        List<String> hits = linesMatching(MAIN, l -> l.contains("org.luava.")).stream()
                .filter(h -> !h.contains("/scripting/lua/"))
                .toList();
        assertEquals(List.of(), hits);
    }

    /** Whoever tells EventAI directly forgets the scripts. */
    @Test
    void npcEventsShouldGoThroughNpcEvents() {
        List<String> hits = linesMatching(MAIN, l -> l.matches(".*eventAi\\.on(Aggro|Kill|Death|Evade|Emote|SpellHit)\\(.*"))
                .stream().filter(h -> !h.contains("/ai/")).toList();
        assertEquals(List.of(), hits);
    }

    @Test
    void domainWhenDependingOnSessionShouldNotGrow() {
        int count = 0;
        for (String dir : List.of("entity", "spell", "combat", "content", "map")) {
            count += linesMatching(MAIN.resolve(dir), l -> l.contains("org.tbc.world.session.")).size();
        }
        ratchet("domain → session dependencies", count, DOMAIN_SESSION_DEPENDENCIES_MAX);
    }

    @Test
    void worldSessionShouldNotGrow() {
        List<String> lines = code("session/WorldSession.java");
        ratchet("WorldSession lines", lines.size(), WORLD_SESSION_MAX_LINES);
        long cases = lines.stream().filter(l -> l.contains("case Opcodes.")).count();
        ratchet("WorldSession case labels", (int) cases, WORLD_SESSION_MAX_CASE_LABELS);
    }

    @Test
    void laterOpcodesShouldNotGrow() {
        Path p = MAIN.resolve("session/LaterOpcodes.java");
        int lines = Files.exists(p) ? read(p).size() : 0;
        ratchet("LaterOpcodes lines", lines, LATER_OPCODES_MAX_LINES);
    }

    @Test
    void worldShouldNotGrow() {
        List<String> lines = code("world/World.java");
        ratchet("World lines", lines.size(), WORLD_MAX_LINES);
        int refs = 0;
        for (String l : lines) {
            refs += occurrences(l, ".session");
        }
        ratchet("World .session references", refs, WORLD_MAX_SESSION_REFS);
    }

    @Test
    void objectMgrShouldNotGrow() {
        ratchet("ObjectMgr lines", code("content/ObjectMgr.java").size(), OBJECT_MGR_MAX_LINES);
    }

    @Test
    void rawCatalogMapReadsShouldNotGrow() {
        java.util.regex.Pattern raw = java.util.regex.Pattern.compile(
                "\\b(objectMgr|mgr)\\.((items|creatures|quests|gameObjects)\\.(get|containsKey|getOrDefault)\\(|(spawns|goSpawns)\\b)");
        List<String> hits = linesMatching(MAIN, l -> raw.matcher(l).find()).stream()
                .filter(h -> !h.contains("/content/ObjectMgr.java")
                        && !h.matches(".*/content/\\w+(Seed|Loader)\\.java: .*"))
                .toList();
        ratchet("raw catalog map reads", hits.size(), RAW_CATALOG_MAP_READS_MAX);
    }

    @Test
    void contentFacadeShouldNotGrow() {
        ratchet("Content lines", code("content/Content.java").size(), CONTENT_MAX_LINES);
    }

    @Test
    void characterStoreShouldNotGrow() {
        ratchet("CharacterStore lines", code("persist/CharacterStore.java").size(),
                CHARACTER_STORE_MAX_LINES);
    }

    @Test
    void spellEngineShouldNotGrow() {
        ratchet("SpellEngine lines", code("spell/SpellEngine.java").size(), SPELL_ENGINE_MAX_LINES);
    }

    /** .cursor/rules/class-docs.mdc. This sees whether there is a header, not whether it says anything. */
    @Test
    void largeClassWithoutHeaderShouldNotAppear() {
        List<String> hits = new ArrayList<>();
        Path reactor = MAIN.toAbsolutePath();
        while (!reactor.endsWith("tbc-world")) {
            reactor = reactor.getParent();
        }
        try (DirectoryStream<Path> modules = Files.newDirectoryStream(reactor.getParent(), "tbc-*")) {
            for (Path module : modules) {
                hits.addAll(largeClassesWithoutHeader(module.resolve(Path.of("src", "main", "java"))));
            }
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
        ratchet("classes of more than " + LARGE_CLASS_LINES + " code lines without a header " + hits, hits.size(),
                LARGE_CLASSES_WITHOUT_HEADER_MAX);
    }

    private static List<String> largeClassesWithoutHeader(Path root) throws IOException {
        if (!Files.isDirectory(root)) {
            return List.of();
        }
        try (Stream<Path> files = Files.walk(root)) {
            return files.filter(f -> f.toString().endsWith(".java"))
                    .filter(f -> JavaSource.codeLines(read(f)).size() > LARGE_CLASS_LINES)
                    .filter(f -> !JavaSource.typeHasJavadoc(read(f)))
                    .map(f -> f.getFileName().toString())
                    .toList();
        }
    }

    private static void ratchet(String what, int measured, int max) {
        assertTrue(measured <= max, what + " = " + measured + " exceeds ratchet " + max
                + " (move code into a collaborator, also for a small fix; never raise the constant)");
    }

    private static int occurrences(String line, String needle) {
        int n = 0;
        for (int i = line.indexOf(needle); i >= 0; i = line.indexOf(needle, i + needle.length())) {
            n++;
        }
        return n;
    }

    private static List<String> code(String file) {
        return JavaSource.codeLines(read(MAIN.resolve(file)));
    }

    private static List<String> read(Path p) {
        try {
            return Files.readAllLines(p);
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }

    /** Paths under the package of the world, sorted. */
    private static List<String> filesMatching(java.util.function.Predicate<String> line) {
        try (Stream<Path> files = Files.walk(MAIN)) {
            return files.filter(f -> f.toString().endsWith(".java") && read(f).stream().anyMatch(line))
                    .map(f -> MAIN.relativize(f).toString().replace('\\', '/')).sorted().toList();
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }

    private static List<String> linesMatching(Path root, java.util.function.Predicate<String> match) {
        if (!Files.isDirectory(root)) {
            return List.of();
        }
        try (Stream<Path> files = Files.walk(root)) {
            return files.filter(f -> f.toString().endsWith(".java"))
                    .flatMap(f -> read(f).stream().filter(match)
                            .map(l -> f.toString().replace('\\', '/') + ": " + l.trim()))
                    .toList();
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }
}
