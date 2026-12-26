package org.profilehub.importer;

import com.google.gson.JsonParser;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.condition.DisabledOnOs;
import org.junit.jupiter.api.condition.OS;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.profilehub.file.ProfileFiles;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Map;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.*;
import static org.profilehub.importer.ImportResult.Status.*;

class ImportServiceTest {
    private static final ImportEnvironment ENV = new ImportEnvironment("1.21.5", "fabric", Set.of(), 32, 16,
            Map.of("lang", Set.of("en_us", "zh_cn"), "soundDevice", Set.of("", "扬声器: USB")));
    private static final String SOURCE = """
            {"video":{"renderDistance":"24","enableVsync":"true"},
             "audio":{"soundCategory_music":"0.1"},"language":{"lang":"zh_cn"},
             "accessibility":{"mouseSensitivity":"0.35"},"modmenu":{"compact_list":true}}
            """;
    private static final String ORIGINAL = "lang:en_us\r\n\n# keep:空格  \r  mouseSensitivity:0.5\n"
            + "soundCategory_music:1.0\rrenderDistance:8\r\nkey_key.jump:key.keyboard.j\n"
            + "resourcePacks:[\"file/local\"]\nincompatibleResourcePacks:[]\nlastServer:localhost:25565\nmod:keep:me";

    @TempDir Path temp;
    private Path source;
    private Path game;
    private Path options;
    private ProfileFiles files;

    @BeforeEach
    void setup() throws IOException {
        source = Files.createDirectories(temp.resolve("home/ProfileHub")).resolve("日常设置.json");
        game = Files.createDirectory(temp.resolve("game"));
        options = Files.writeString(game.resolve("options.txt"), ORIGINAL);
        Files.writeString(source, SOURCE);
        files = new ProfileFiles(source.getParent(), game);
    }

    private ImportPlan plan(boolean all) {
        var preview = files.compare("日常设置", ENV);
        return new ImportPlan(preview, preview.differences().stream()
                .filter(row -> all ? row.status() == DiffStatus.CHANGED : row.defaultSelected()).toList());
    }

    private ImportResult confirm(ImportPlan plan) {
        return ImportService.apply(files, "日常设置", plan, ENV);
    }

    @ParameterizedTest
    @ValueSource(booleans = {false, true})
    void changesOnlySelectedValuesAndKeepsOriginalBytes(boolean all) throws IOException {
        Path config = Files.createDirectory(game.resolve("config"));
        Path sodium = Files.writeString(config.resolve("sodium-options.json"), "{\"local\":true}");
        Path marker = Files.writeString(config.resolve("profilehub_init"), "keep");
        var plan = plan(all);
        assertFalse(Files.exists(game.resolve("profilehub")));
        ImportResult result = confirm(plan);
        assertEquals(SUCCESS, result.status(), result::detail);
        String expected = ORIGINAL.replace("en_us", "zh_cn").replace("0.5", "0.35").replace("1.0", "0.1");
        assertEquals(all ? expected.replace("Distance:8", "Distance:24") : expected, Files.readString(options));
        assertEquals(SOURCE, Files.readString(source));
        assertEquals("{\"local\":true}", Files.readString(sodium));
        assertEquals("keep", Files.readString(marker));
        assertFalse(Files.exists(config.resolve("modmenu.json")));
        assertEquals(game.resolve("profilehub/backups"), result.backup().getParent());
        assertEquals(ORIGINAL, Files.readString(result.backup().resolve("options.txt")));
        var manifest = JsonParser.parseString(Files.readString(result.backup().resolve("manifest.json"))).getAsJsonObject();
        assertEquals("SUCCESS", manifest.get("status").getAsString());
        assertEquals("日常设置", manifest.get("profile").getAsString());
        assertEquals(all ? 4 : 3, manifest.get("selected").getAsInt());
        assertEquals(2, manifest.get("skipped").getAsInt());
        assertEquals(NOT_WRITTEN, confirm(plan).status());
        var rows = files.compare("日常设置", ENV).differences();
        assertEquals(all ? 4 : 3, rows.stream().filter(d -> d.status() == DiffStatus.UNCHANGED).count());
        assertTrue(rows.stream().noneMatch(OptionDiff::defaultSelected));
        assertTrue(files.pendingImport().isEmpty());
    }

    @Test
    void rejectsEmptySkippedForgedAndRepeatedSelections() {
        var preview = files.compare("日常设置", ENV);
        var valid = preview.differences().getFirst();
        var invalid = preview.differences().get(1);
        assertThrows(IllegalArgumentException.class, () -> new ImportPlan(preview, List.of()));
        assertThrows(IllegalArgumentException.class, () -> new ImportPlan(preview, List.of(valid, valid)));
        assertThrows(IllegalArgumentException.class, () -> new ImportPlan(preview, List.of(invalid)));
        var forged = new OptionDiff("video", invalid.path(), valid.currentValues(), invalid.profileValue(),
                DiffStatus.CHANGED, valid.risk(), null);
        assertThrows(IllegalArgumentException.class, () -> new ImportPlan(preview, List.of(forged)));
        var fake = new Comparison(List.of(forged), null, preview.snapshot(), preview.sourceHash());
        assertEquals(NOT_WRITTEN, confirm(new ImportPlan(fake, fake.differences())).status());
        assertFalse(Files.exists(game.resolve("profilehub")));
    }

    @Test
    void onlyChangesUniqueValidatedKeysEvenWhenSelectingEverything() throws IOException {
        Files.writeString(source, """
                {"language":{"lang":"zh_cn"},"video":{"renderDistance":"24","renderDistance":"16",
                "enableVsync":"true","key_key.jump":"other","resourcePacks":"[]","gamma":"5","ao":true},
                "audio":{"soundCategory_music":"0.2"},"accessibility":{"mouseSensitivity":"0.50"}}
                """);
        String before = ORIGINAL + "\nsoundCategory_music:0.9\ngamma:0.0\nao:false\n";
        Files.writeString(options, before);
        assertEquals(SUCCESS, confirm(plan(true)).status());
        assertEquals(before.replace("en_us", "zh_cn"), Files.readString(options));
    }

    @ParameterizedTest
    @ValueSource(strings = {"扬声器: USB", "\"扬声器: USB\""})
    void encodesDeviceExactlyOnce(String device) throws IOException {
        Files.writeString(options, "soundDevice:\"\"");
        Files.writeString(source, "{\"audio\":{\"soundDevice\":" + new com.google.gson.JsonPrimitive(device) + "}}");
        assertEquals(SUCCESS, confirm(plan(true)).status());
        assertEquals("soundDevice:\"扬声器: USB\"", Files.readString(options));
    }

    @ParameterizedTest
    @ValueSource(strings = {"source", "options", "mods", "capability", "name", "other"})
    void requiresAnotherPreviewEvenWhenTheSelectedRowsAreIdentical(String what) throws IOException {
        var plan = plan(false);
        var environment = ENV;
        String name = "日常设置";
        ProfileFiles instance = files;
        switch (what) {
            case "source" -> Files.writeString(source, SOURCE + " ");
            case "options" -> Files.writeString(options, ORIGINAL + "\n# changed");
            case "mods" -> environment = new ImportEnvironment("1.21.5", "fabric", Set.of("sodium"), 32, 16,
                    ENV.availableValues());
            case "capability" -> environment = new ImportEnvironment("1.21.5", "fabric", Set.of(), 31, 16,
                    ENV.availableValues());
            case "name" -> name = "../日常设置";
            case "other" -> {
                Path other = Files.createDirectory(temp.resolve("other"));
                Files.writeString(other.resolve("options.txt"), ORIGINAL);
                instance = new ProfileFiles(source.getParent(), other);
            }
        }
        assertEquals(NOT_WRITTEN, ImportService.apply(instance, name, plan, environment).status());
        assertEquals(what.equals("options") ? ORIGINAL + "\n# changed" : ORIGINAL, Files.readString(options));
        Files.writeString(source, SOURCE);
        Files.writeString(options, ORIGINAL);
        assertEquals(NOT_WRITTEN, confirm(plan).status());
        assertFalse(Files.exists(game.resolve("profilehub")));
        assertFalse(Files.exists(temp.resolve("other/profilehub")));
    }

    @ParameterizedTest
    @ValueSource(strings = {"options.txt", "profilehub", "profilehub/backups", "source"})
    @DisabledOnOs(OS.WINDOWS)
    void rejectsLinksBeforeWriting(String path) throws IOException {
        var plan = plan(false);
        Path link = path.equals("source") ? source : game.resolve(path);
        Path outside = temp.resolve("outside");
        Files.createDirectories(link.getParent());
        if (Files.exists(link)) {
            Files.move(link, outside);
        } else {
            Files.createDirectory(outside);
        }
        Files.createSymbolicLink(link, outside);
        assertEquals(NOT_WRITTEN, confirm(plan).status());
        assertEquals(ORIGINAL, Files.readString(options));
        assertEquals(SOURCE, Files.readString(source));
        if (Files.isDirectory(outside)) {
            try (var children = Files.list(outside)) {
                assertEquals(0, children.count());
            }
        }
    }

    @ParameterizedTest
    @ValueSource(strings = {"/options.txt", "../options.txt", "config/modmenu.json", "other-instance", "link"})
    @DisabledOnOs(OS.WINDOWS)
    void untrustedRecordsBlockBothImportPaths(String what) throws IOException {
        var done = confirm(plan(false));
        Path file = done.backup().resolve("manifest.json");
        String original = Files.readString(file);
        switch (what) {
            case "other-instance" -> Files.writeString(file, original.replace(ImportFiles.hash(game.toString()), "other"));
            case "link" -> {
                Path copy = Files.move(file, temp.resolve("other"));
                Files.createSymbolicLink(file, copy);
            }
            default -> Files.writeString(file, original.replace("options.txt", what));
        }
        assertTrue(files.pendingImport().isPresent());
        String before = Files.readString(options);
        assertEquals(NOT_WRITTEN, confirm(plan(true)).status());
        assertThrows(IOException.class, () -> files.apply(files.load("日常设置")));
        assertEquals(before, Files.readString(options));
        assertEquals(ORIGINAL, Files.readString(done.backup().resolve("options.txt")));
    }

    @Test
    void abortedAndCancelledPlansPreservePreviousSuccess() throws IOException {
        var done = confirm(plan(false));
        Path file = done.backup().resolve("manifest.json");
        String original = Files.readString(file);
        plan(true);
        var next = plan(true);
        Files.writeString(source, "{}");
        assertEquals(NOT_WRITTEN, confirm(next).status());
        assertEquals(original, Files.readString(file));
        assertEquals(ORIGINAL, Files.readString(done.backup().resolve("options.txt")));
        try (var folders = Files.list(done.backup().getParent())) {
            assertEquals(List.of(done.backup()), folders.toList());
        }
    }
}
