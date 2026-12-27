package org.profilehub.importer;

import com.google.gson.JsonParser;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.DisabledOnOs;
import org.junit.jupiter.api.condition.OS;
import org.junit.jupiter.api.io.TempDir;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.profilehub.file.ProfileFiles;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.*;
import static org.profilehub.importer.DiffStatus.*;
import static org.profilehub.importer.ImportResult.Status.*;
import static org.profilehub.importer.SkipReason.*;

/** T11/T12 与真实路径上的事务回归。临时文件不代表客户端已验证。 */
class ModAdapterTest {
    private static final String OPTIONS = "options.txt";
    private static final String SODIUM = "config/sodium-options.json";
    private static final String EXTRA = "config/sodium-extra-options.json";
    private static final String MENU = "config/modmenu.json";
    private static final String THREADS = "0.6.13+mc1.21.5";
    private static final String WATER = "0.6.3+mc1.21.5";
    private static final String SOURCE = """
            {"accessibility":{"autoJump":"false"},
             "sodium":{"performance":{"chunk_builder_threads":2,"use_entity_culling":false}},
             "sodium_extra":{"animation_settings":{"water":false,"lava":false}},
             "modmenu":{"compact_list":true,"hidden_mods":["foreign"],"update_checker":false}}
            """;
    private static final Map<String, String> ORIGINALS = Map.of(
            OPTIONS, "autoJump:true\r\nkey_key.jump:local\nresourcePacks:[]",
            SODIUM, "{\r\n \"performance\" : {\"chunk_builder_threads\" : 0,\"use_entity_culling\":true},"
                    + "\"quality\":{\"n\":12345678901234567890.00100,\"flag\":null}}\n",
            EXTRA, "{\"animation_settings\":{\"water\":true,\"lava\":true,\"local\":[1,{},null]}}",
            MENU, "{\"hidden_mods\":[\"local\",{\"compact_list\":false}],\"update_checker\":true,\"compact_list\":false}");
    private static final Map<String, String> VERSIONS = Map.of("sodium", THREADS, "sodium-extra", WATER, "modmenu", "14.0.2");
    private static final ImportEnvironment FABRIC = env("fabric", VERSIONS, 2);

    @TempDir Path temp;
    private Path game;
    private Path source;
    private ProfileFiles files;

    @BeforeEach
    void setup() throws IOException {
        game = temp.resolve("game");
        Files.createDirectories(game.resolve("config"));
        for (var entry : ORIGINALS.entrySet()) {
            Files.writeString(game.resolve(entry.getKey()), entry.getValue());
        }
        Files.writeString(game.resolve("config/profilehub_init"), "marker");
        source = Files.writeString(Files.createDirectory(temp.resolve("library")).resolve("Daily.json"), SOURCE);
        files = new ProfileFiles(source.getParent(), game);
    }

    private static ImportEnvironment env(String loader, Map<String, String> versions, int cpus) {
        return new ImportEnvironment("1.21.5", loader, versions.keySet(), 32, 32, Map.of(), versions, cpus);
    }

    private ImportPlan all(ImportEnvironment environment) {
        var preview = files.compare("Daily", environment);
        assertNull(preview.error());
        return new ImportPlan(preview, preview.differences().stream().filter(row -> row.status() == CHANGED).toList());
    }

    private ImportResult apply(ImportEnvironment environment) {
        return ImportService.apply(files, "Daily", all(environment), environment);
    }

    private void originals() throws IOException {
        for (var entry : ORIGINALS.entrySet()) {
            assertEquals(entry.getValue(), Files.readString(game.resolve(entry.getKey())));
        }
        assertEquals("marker", Files.readString(game.resolve("config/profilehub_init")));
    }

    @ParameterizedTest
    @ValueSource(strings = {"absent", "unknown", "other", "missing", "forge", "wrong-game", "modern"})
    void leavesEveryResidualOrMissingFileAloneAndImportsVanilla(String mode) throws IOException {
        var environment = switch (mode) {
            case "absent" -> env("fabric", Map.of(), 2);
            case "unknown" -> new ImportEnvironment("1.21.5", "fabric", VERSIONS.keySet(), 32, 32, Map.of());
            case "other" -> env("fabric", Map.of("sodium", "0.6.13", "sodium-extra", "0.6.3", "modmenu", "14.0.20"), 2);
            case "forge" -> env("forge", Map.of("sodium", THREADS, "sodium_extra", WATER, "modmenu", "14.0.2"), 2);
            case "modern" -> new ImportEnvironment("26.3", "fabric", VERSIONS.keySet(), 32, 32, Map.of(), VERSIONS, 2);
            case "wrong-game" -> new ImportEnvironment("1.21.6", "fabric", VERSIONS.keySet(), 32, 32, Map.of(), VERSIONS, 2);
            default -> FABRIC;
        };
        if (mode.equals("missing")) {
            for (String path : List.of(SODIUM, EXTRA, MENU)) {
                Files.delete(game.resolve(path));
            }
        }
        var rows = files.compare("Daily", environment).differences();
        for (var row : rows.subList(1, rows.size())) {
            assertEquals(UNSUPPORTED, row.status());
            if (row.path().equals(List.of("hidden_mods"))) {
                continue;
            }
            assertEquals(switch (mode) {
                case "absent" -> MOD_NOT_INSTALLED;
                case "missing" -> MISSING_MOD_FILE;
                default -> UNVERIFIED_VERSION;
            }, row.skipReason());
        }
        if (mode.equals("wrong-game")) {
            assertFalse(files.compare("Daily", environment).hasChanges());
            return;
        }
        assertEquals(Set.of(OPTIONS), apply(environment).files().keySet());
        assertTrue(Files.readString(game.resolve(OPTIONS)).startsWith("autoJump:false"));
        for (String path : List.of(SODIUM, EXTRA, MENU)) {
            if (mode.equals("missing")) {
                assertFalse(Files.exists(game.resolve(path)));
            } else {
                assertEquals(ORIGINALS.get(path), Files.readString(game.resolve(path)));
            }
        }
        assertEquals(SOURCE, Files.readString(source));
    }

    @ParameterizedTest
    @ValueSource(strings = {"fabric", "neoforge"})
    void onlyVerifiedFieldsAreManualAndRoundTripExactly(String loader) throws IOException {
        boolean fabric = loader.equals("fabric");
        var environment = fabric ? FABRIC : env(loader, Map.of("sodium", THREADS, "sodium_extra", WATER,
                "modmenu", "14.0.2"), 2);
        var rows = files.compare("Daily", environment).differences();
        assertEquals(1, rows.stream().filter(OptionDiff::defaultSelected).count());
        assertEquals(fabric ? 3 : 2, rows.stream().filter(d -> d.risk() == OptionDiff.Risk.MANUAL).count());
        var plan = all(environment);
        assertEquals(fabric ? List.of(OPTIONS, SODIUM, EXTRA, MENU) : List.of(OPTIONS, SODIUM, EXTRA), plan.targets());
        originals();
        assertFalse(Files.exists(game.resolve("profilehub")));
        var done = ImportService.apply(files, "Daily", plan, environment);
        assertEquals(SUCCESS, done.status(), done::detail);
        assertEquals(Set.copyOf(plan.targets()), done.files().keySet());
        assertEquals(ORIGINALS.get(SODIUM).replace(" : 0,", " : 2,"), Files.readString(game.resolve(SODIUM)));
        assertEquals(ORIGINALS.get(EXTRA).replace("\"water\":true", "\"water\":false"),
                Files.readString(game.resolve(EXTRA)));
        assertEquals(fabric ? ORIGINALS.get(MENU).replace(",\"compact_list\":false}",
                ",\"compact_list\":true}") : ORIGINALS.get(MENU), Files.readString(game.resolve(MENU)));
        for (String name : plan.targets()) {
            assertEquals(ORIGINALS.get(name), Files.readString(done.backup().resolve(name)));
        }
        assertEquals(SOURCE, Files.readString(source));
        assertEquals(NOT_WRITTEN, ImportService.apply(files, "Daily", plan, environment).status());
        var again = files.compare("Daily", environment);
        assertFalse(again.hasChanges());
        assertEquals(plan.size(), again.differences().stream().filter(d -> d.status() == UNCHANGED).count());
        Files.delete(source);
        var last = files.lastImport(environment);
        assertFalse(last.plan().conflict());
        assertNull(files.lastImport().plan());
        assertEquals(SUCCESS, ImportService.restore(files, last.plan(), false, environment).status());
        originals();
        assertTrue(files.pendingImport().isEmpty());
        assertTrue(files.lastImport(environment).summary().contains("已撤销"));
    }

    @Test
    void readsActualLegacyProfileAndCanChooseOneModOnly() throws IOException {
        try (var legacy = getClass().getResourceAsStream("/profile-1.0.json")) {
            Files.write(source, legacy.readAllBytes());
        }
        var comparison = files.compare("Daily", FABRIC);
        var selected = comparison.differences().stream().filter(d -> d.category().equals("sodium_extra")).toList();
        var plan = new ImportPlan(comparison, selected);
        assertEquals(List.of(EXTRA), plan.targets());
        var result = ImportService.apply(files, "Daily", plan, FABRIC);
        assertTrue(result.successful(), result::detail);
        for (String other : List.of(OPTIONS, SODIUM, MENU)) {
            assertEquals(ORIGINALS.get(other), Files.readString(game.resolve(other)));
            assertFalse(Files.exists(result.backup().resolve(other)));
        }
        assertFalse(JsonParser.parseString(Files.readString(game.resolve(EXTRA))).getAsJsonObject()
                .getAsJsonObject("animation_settings").get("water").getAsBoolean());
    }

    @Test
    void mixedHistoryUsesGlobalAllowlistAndModOnlyDoesNotNeedOptions() throws IOException {
        var first = apply(env("fabric", Map.of(), 2));
        assertTrue(first.successful());
        Files.delete(game.resolve(OPTIONS));
        Files.writeString(source, "{\"modmenu\":{\"compact_list\":true}}");
        var menu = apply(FABRIC);
        assertEquals(Set.of(MENU), menu.files().keySet());
        assertTrue(files.pendingImport().isEmpty());
        assertFalse(Files.exists(game.resolve(OPTIONS)));
        assertEquals(SUCCESS, ImportService.restore(files, files.lastImport(FABRIC).plan(), false, FABRIC).status());
        assertFalse(Files.exists(game.resolve(OPTIONS)));
        assertEquals(ORIGINALS.get(OPTIONS), Files.readString(first.backup().resolve(OPTIONS)));
        Files.writeString(game.resolve(OPTIONS), ORIGINALS.get(OPTIONS));
        Files.writeString(source, SOURCE);
        assertTrue(apply(env("fabric", Map.of(), 2)).successful());
    }

    @ParameterizedTest
    @ValueSource(strings = {"-1", "3", "2147483648", "1.0", "1e0", "\"1\"", "true", "[]", "null", "{}"})
    void rejectsWrongThreadCountsOnEitherSide(String value) throws IOException {
        String bad = "{\"performance\":{\"chunk_builder_threads\":" + value + "}}";
        Files.writeString(source, "{\"sodium\":" + bad + "}");
        assertEquals(UNSUPPORTED, files.compare("Daily", FABRIC).differences().getFirst().status());
        Files.writeString(source, SOURCE);
        Files.writeString(game.resolve(SODIUM), bad);
        assertFalse(apply(FABRIC).files().containsKey(SODIUM));
        assertEquals(bad, Files.readString(game.resolve(SODIUM)));
    }

    @ParameterizedTest
    @ValueSource(strings = {"{}", "{", "[]", "{\"animation_settings\":null}", "{\"animation_settings\":[]}",
            "{\"animation_settings\":{}}", "{\"animation_settings.water\":true}", "{\"animation_settings\":{\"water\":[]}}",
            "{\"animation_settings\":{\"water\":\"true\"}}", "{\"animation_settings\":{\"water\":1}}",
            "{\"animation_settings\":{\"water\":true,\"water\":false}}",
            "{\"animation_settings\":{\"water\":true},\"animation_settings\":{\"local\":1}}"})
    void malformedAndAmbiguousTargetsDoNotBlockOtherFiles(String json) throws IOException {
        Files.writeString(game.resolve(EXTRA), json);
        var row = files.compare("Daily", FABRIC).differences().get(3);
        assertEquals(UNSUPPORTED, row.status());
        assertNotNull(row.skipReason());
        assertEquals(Set.of(OPTIONS, SODIUM, MENU), apply(FABRIC).files().keySet());
        assertEquals(json, Files.readString(game.resolve(EXTRA)));
    }

    @Test
    void refusesStringBooleansDuplicatesAndDottedPathsFromSource() throws IOException {
        Files.writeString(source, """
                {"sodium":{"performance.chunk_builder_threads":2},
                 "sodium_extra":{"animation_settings":{"water":false},"animation_settings":{"lava":false}},
                 "modmenu":{"compact_list":"true"}}
                """);
        var preview = files.compare("Daily", FABRIC);
        assertEquals(List.of(MISSING_TARGET, DUPLICATE_SOURCE, DUPLICATE_SOURCE, TYPE_MISMATCH),
                preview.differences().stream().map(OptionDiff::skipReason).toList());
        assertFalse(preview.hasChanges());
        originals();
    }

    @Test
    void preservesEscapedKeysQuotesColonsAndForeignArraysExactly() throws IOException {
        String escaped = "{\"a:b\":[\"\\\":true\",{\"compact_list\":true},null],\"compact_\\u006cist\" :\r\nfalse }\r";
        Files.writeString(game.resolve(MENU), escaped);
        var result = apply(FABRIC);
        assertTrue(result.successful(), result::detail);
        assertEquals(escaped.replace("false }", "true }"), Files.readString(game.resolve(MENU)));
        assertEquals(SUCCESS, ImportService.restore(files, files.lastImport(FABRIC).plan(), false, FABRIC).status());
        assertEquals(escaped, Files.readString(game.resolve(MENU)));
    }

    @ParameterizedTest
    @ValueSource(strings = {"wrong-id", "unknown-base", "unknown-extra"})
    void requiresPlatformIdAndVerifiedSodiumDependency(String what) {
        var versions = new HashMap<>(VERSIONS);
        switch (what) {
            case "wrong-id" -> versions.put("sodium_extra", versions.remove("sodium-extra"));
            case "unknown-base" -> versions.put("sodium", "");
            case "unknown-extra" -> versions.put("sodium-extra", "0.6.30+mc1.21.5");
        }
        assertFalse(all(env("fabric", versions, 2)).targets().contains(EXTRA));
    }

    @Test
    void cpuLimitIsRequiredAndAutomaticCanBeSelected() throws IOException {
        var rows = files.compare("Daily", env("fabric", VERSIONS, 0)).differences();
        assertEquals(UNKNOWN_CAPABILITY, rows.get(1).skipReason());
        assertEquals(OUT_OF_RANGE, files.compare("Daily", env("fabric", VERSIONS, 1)).differences().get(1).skipReason());
        Files.writeString(game.resolve(SODIUM), ORIGINALS.get(SODIUM).replace(" : 0,", " : 2,"));
        Files.writeString(source, SOURCE.replace("threads\":2", "threads\":0"));
        assertTrue(apply(FABRIC).successful());
        assertEquals(ORIGINALS.get(SODIUM), Files.readString(game.resolve(SODIUM)));
    }

    @ParameterizedTest
    @ValueSource(strings = {"source", "target", "unselected", "version", "cpu", "missing"})
    void changingAnySnapshotInvalidatesConfirmation(String what) throws IOException {
        var plan = all(FABRIC);
        var environment = FABRIC;
        switch (what) {
            case "source" -> Files.writeString(source, SOURCE + "\n");
            case "target" -> Files.writeString(game.resolve(MENU), ORIGINALS.get(MENU) + " ");
            case "unselected" -> Files.writeString(game.resolve(EXTRA), ORIGINALS.get(EXTRA).replace("local", "unique"));
            case "version" -> environment = env("fabric", Map.of("sodium", THREADS), 2);
            case "cpu" -> environment = env("fabric", VERSIONS, 3);
            case "missing" -> Files.delete(game.resolve(EXTRA));
        }
        assertEquals(NOT_WRITTEN, ImportService.apply(files, "Daily", plan, environment).status());
        assertFalse(Files.exists(game.resolve("profilehub")));
        assertEquals(ORIGINALS.get(OPTIONS), Files.readString(game.resolve(OPTIONS)));
    }

    @ParameterizedTest
    @ValueSource(strings = {"missing", "changed", "corrupt", "version", "cpu", "platform"})
    void everyUndoTargetAndVersionIsRechecked(String mode) throws IOException {
        var done = apply(FABRIC);
        var plan = files.lastImport(FABRIC).plan();
        var env = FABRIC;
        switch (mode) {
            case "missing" -> Files.delete(game.resolve(MENU));
            case "changed" -> Files.writeString(game.resolve(MENU), "{\"compact_list\":true}");
            case "corrupt" -> Files.writeString(done.backup().resolve(EXTRA), "{}");
            case "version" -> env = env("fabric", Map.of("sodium", THREADS), 2);
            case "cpu" -> env = env("fabric", VERSIONS, 4);
            case "platform" -> env = env("neoforge", VERSIONS, 2);
        }
        assertEquals(NOT_WRITTEN, ImportService.restore(files, plan, true, env).status());
        assertTrue(Files.readString(game.resolve(OPTIONS)).startsWith("autoJump:false"));
        try (var backups = Files.list(done.backup().getParent())) {
            assertEquals(1, backups.count());
        }
    }

    @Test
    void conflictedUndoRestoresOnlyLeavesAndKeepsAlreadyRestoredFiles() throws IOException {
        var first = apply(FABRIC);
        Path menu = game.resolve(MENU);
        String edited = Files.readString(menu).replace("local", "after");
        Files.writeString(menu, edited);
        Files.writeString(game.resolve(SODIUM), ORIGINALS.get(SODIUM));
        var last = files.lastImport(FABRIC);
        assertTrue(last.plan().conflict());
        assertTrue(last.summary().contains("冲突文件：" + MENU));
        assertEquals(NOT_WRITTEN, ImportService.restore(files, last.plan(), false, FABRIC).status());
        assertEquals(edited, Files.readString(menu));
        var undo = ImportService.restore(files, files.lastImport(FABRIC).plan(), true, FABRIC);
        assertTrue(undo.successful(), undo::detail);
        assertEquals(ImportResult.FileState.ORIGINAL, undo.files().get(SODIUM));
        assertEquals(ORIGINALS.get(MENU).replace("local", "after"), Files.readString(menu));
        assertEquals(edited, Files.readString(undo.backup().resolve(MENU)));
        assertEquals(ORIGINALS.get(MENU), Files.readString(first.backup().resolve(MENU)));
        assertTrue(files.pendingImport().isEmpty());
        assertNull(files.lastImport(FABRIC).plan());
        Files.writeString(undo.backup().resolve(MENU), "{}");
        assertTrue(files.pendingImport().isPresent());
    }

    @ParameterizedTest
    @ValueSource(strings = {"apply", "undo", "rollback", "interrupted"})
    void fourthMoveAndRecoveryFailuresUseAllFourRealPaths(String fault) throws IOException {
        boolean undo = fault.equals("undo");
        if (undo) {
            assertTrue(apply(FABRIC).successful());
        }
        var plan = files.lastImport(FABRIC).plan();
        var changes = undo ? plan.changes() : all(FABRIC).changes();
        class Interruption extends Error {}
        var transaction = new ImportTransaction(game, changes, FABRIC) {
            int moved;

            @Override
            void move(Path temp, Path target) throws IOException {
                super.move(temp, target);
                moved++;
                if (moved == 2 && fault.equals("interrupted")) {
                    throw new Interruption();
                }
                if (moved == 4) {
                    if (fault.equals("rollback")) {
                        Files.writeString(game.resolve(EXTRA), "{\"external\":true}");
                    }
                    throw new IOException("fourth file");
                }
            }
        };
        if (fault.equals("interrupted")) {
            assertThrows(Interruption.class, () -> transaction.run("Daily", 4, 0, 4, () -> {}));
            String notice = files.pendingImport().orElseThrow();
            assertTrue(notice.contains(SODIUM + "：与导入后内容一致"));
            assertTrue(notice.contains(EXTRA + "：与原件一致"));
        } else {
            var result = undo ? plan.execute(transaction) : transaction.run("Daily", 4, 0, 4, () -> {});
            if (fault.equals("rollback")) {
                assertEquals(INCOMPLETE, result.status());
                assertEquals(ImportResult.FileState.CONFLICT, result.files().get(EXTRA));
                assertEquals("{\"external\":true}", Files.readString(game.resolve(EXTRA)));
            } else {
                assertEquals(ROLLED_BACK, result.status(), result::detail);
                for (var change : changes) {
                    assertEquals(change.before(), Files.readString(game.resolve(change.path())));
                }
                assertTrue(files.pendingImport().isEmpty());
                if (undo) {
                    assertNotNull(files.lastImport(FABRIC).plan());
                }
                return;
            }
        }
        var pending = files.pendingImport().orElseThrow();
        assertEquals(NOT_WRITTEN, apply(FABRIC).status());
        assertEquals(pending, files.pendingImport().orElseThrow());
    }

    @Test
    @DisabledOnOs(OS.WINDOWS)
    void linkedModDirectoryDoesNotTouchOtherInstanceOrMarker() throws IOException {
        Path other = Files.move(game.resolve("config"), temp.resolve("other"));
        Files.createSymbolicLink(game.resolve("config"), other);
        assertEquals(Set.of(OPTIONS), apply(FABRIC).files().keySet());
        for (String path : List.of(SODIUM, EXTRA, MENU)) {
            assertEquals(ORIGINALS.get(path), Files.readString(other.resolve(Path.of(path).getFileName())));
        }
        assertEquals("marker", Files.readString(other.resolve("profilehub_init")));
        assertEquals(SOURCE, Files.readString(source));
    }

    @Test
    void sharedLibraryCannotAlsoBeAModTarget() throws IOException {
        var overlap = new ProfileFiles(game.resolve("config"), game);
        Files.copy(source, game.resolve("config/Daily.json"));
        var preview = overlap.compare("Daily", FABRIC);
        var plan = new ImportPlan(preview, List.of(preview.differences().get(1)));
        assertEquals(NOT_WRITTEN, ImportService.apply(overlap, "Daily", plan, FABRIC).status());
        assertFalse(Files.exists(game.resolve("profilehub")));
        originals();
    }

    @ParameterizedTest
    @ValueSource(strings = {"config/other.json", "config/../modmenu.json", "/config/modmenu.json", "config/profilehub_init"})
    void rejectsTamperedMultiFileHistoryEvenForAVanillaOnlyFollowup(String path) throws IOException {
        Path saved = apply(FABRIC).backup();
        Path manifest = saved.resolve("manifest.json");
        String changed = Files.readString(manifest).replace(MENU, path);
        Files.writeString(manifest, changed);
        assertTrue(files.pendingImport().isPresent());
        assertNull(files.lastImport(FABRIC).plan());
        Files.writeString(game.resolve(OPTIONS), ORIGINALS.get(OPTIONS));
        assertEquals(NOT_WRITTEN, apply(env("fabric", Map.of(), 2)).status());
        assertEquals(changed, Files.readString(manifest));
        assertEquals(ORIGINALS.get(OPTIONS), Files.readString(game.resolve(OPTIONS)));
    }

    @Test
    void sharingTheSourceDoesNotShareModBackupsOrUndo() throws IOException {
        Path other = temp.resolve("second");
        Files.createDirectories(other.resolve("config"));
        var second = new ProfileFiles(source.getParent(), other);
        for (var entry : ORIGINALS.entrySet()) {
            Files.writeString(other.resolve(entry.getKey()), entry.getValue());
        }
        assertTrue(apply(FABRIC).successful());
        assertEquals(NOT_WRITTEN, ImportService.restore(second, files.lastImport(FABRIC).plan(), true, FABRIC).status());
        var preview = second.compare("Daily", FABRIC);
        var plan = new ImportPlan(preview, preview.differences().stream().filter(d -> d.status() == CHANGED).toList());
        var result = ImportService.apply(second, "Daily", plan, FABRIC);
        assertTrue(result.successful(), result::detail);
        assertEquals(SUCCESS, ImportService.restore(files, files.lastImport(FABRIC).plan(), false, FABRIC).status());
        originals();
        assertEquals(SOURCE, Files.readString(source));
        for (String path : plan.targets()) {
            assertNotEquals(ORIGINALS.get(path), Files.readString(other.resolve(path)));
            assertEquals(ORIGINALS.get(path), Files.readString(result.backup().resolve(path)));
        }
        assertNotNull(second.lastImport(FABRIC).plan());
    }
}
