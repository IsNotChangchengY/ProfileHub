package org.profilehub.importer;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.MethodSource;
import org.junit.jupiter.params.provider.ValueSource;
import org.profilehub.file.ProfileFiles;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeMap;
import java.util.stream.Stream;

import static org.junit.jupiter.api.Assertions.*;
import static org.profilehub.importer.ImportResult.Status.NOT_WRITTEN;
import static org.profilehub.importer.SkipReason.*;

/** 同一共享库，两个独立实例。实例升级、降级只切换运行环境，不移动或重签备份。 */
class MultiVersionTest {
    @TempDir Path temp;

    private static ImportEnvironment env(String version) {
        return new ImportEnvironment(version, "fabric", Set.of(), 16, 12, Map.of("guiScale", Set.of("1", "2"),
                "graphicsPreset", Set.of("custom")));
    }

    private static String dataVersion(String version) {
        return switch (version) {
            case "1.21" -> "3953";
            case "1.21.1" -> "3955";
            case "1.21.2" -> "4080";
            case "1.21.3" -> "4082";
            case "1.21.4" -> "4189";
            case "1.21.5" -> "4325";
            case "1.21.8" -> "4440";
            case "1.21.11" -> "4671";
            case "26.1.2" -> "4790";
            case "26.2" -> "4903";
            case "26.3" -> "5023";
            default -> throw new IllegalArgumentException(version);
        };
    }

    private Path game(String version) {
        return temp.resolve(version);
    }

    private ProfileFiles open(String version) {
        return new ProfileFiles(temp.resolve("home/ProfileHub"), game(version), () -> version);
    }

    private String create(String version, boolean sender) throws IOException {
        String specific = "version:" + dataVersion(version) + "\n" + switch (version) {
            case "26.2" -> "graphicsPreset:\"custom\"\nrawMouseInput:true\nsoundCategory_ui:0.7\n";
            case "26.3" -> "graphicsPreset:\"custom\"\nexclusiveFullscreen:true\nsoundCategory_ui:0.7\n";
            case "1.21.11", "26.1.2" -> "graphicsPreset:\"custom\"\nsoundCategory_ui:0.7\nrawMouseInput:true\ntouchscreen:false\n";
            default -> "graphicsMode:1\nrawMouseInput:true\ntouchscreen:false\n";
        };
        String original = specific + "key_key.jump:key.keyboard.j\nresourcePacks:[\"file/local\"]\n"
                + (sender ? "autoJump:true\r\nrenderDistance:12\nsoundCategory_music:0.25\n"
                          : "autoJump:false\r\nrenderDistance:8\nsoundCategory_music:1.0\n");
        Path config = Files.createDirectories(game(version).resolve("config"));
        Files.writeString(config.resolve("profilehub_init"), version);
        Files.writeString(game(version).resolve("options.txt"), original);
        return original;
    }

    private Map<Path, String> snapshot() throws IOException {
        var state = new TreeMap<Path, String>();
        try (var paths = Files.walk(temp)) {
            for (Path path : paths.toList()) {
                state.put(path, Files.isDirectory(path) ? "dir" : Files.readString(path));
            }
        }
        return state;
    }

    private ImportPlan recommended(Comparison comparison) {
        return new ImportPlan(comparison, comparison.differences().stream().filter(OptionDiff::defaultSelected).toList());
    }

    static Stream<Arguments> directions() {
        var versions = List.of("1.21", "1.21.1", "1.21.2", "1.21.3", "1.21.4", "1.21.5", "1.21.8", "1.21.11", "26.1.2", "26.2", "26.3");
        return versions.stream().flatMap(from -> versions.stream().filter(to -> !from.equals(to))
                .map(to -> Arguments.of(from, to)));
    }

    @ParameterizedTest
    @MethodSource("directions")
    void exchangeThenBlockCrossVersionRecoveryEvenAfterConflictConsent(String from, String to) throws IOException {
        var sender = open(from);
        String sent = create(from, true);
        sender.save("out");
        String before = create(to, false);
        var receiver = open(to);
        var source = snapshot();
        var preview = receiver.compare("out", env(to));
        assertTrue(preview.sourceVersion().isEmpty());
        assertEquals(2, preview.differences().stream().filter(OptionDiff::defaultSelected).count());
        assertEquals(source, snapshot());
        assertEquals(NOT_WRITTEN, ImportService.apply(receiver, "out", recommended(preview), env(from)).status());
        assertEquals(source, snapshot());

        var result = ImportService.apply(receiver, "out", recommended(preview), env(to));
        assertTrue(result.successful(), result::detail);
        String after = before.replace("autoJump:false", "autoJump:true").replace("music:1.0", "music:0.25");
        Path options = game(to).resolve("options.txt");
        assertEquals(after, Files.readString(options));
        assertEquals(before, Files.readString(result.backup().resolve("options.txt")));
        var restarted = open(to);
        restarted.save("back");
        var exported = sender.load("back").all;
        assertEquals("8", exported.get("renderDistance"));
        assertEquals("0.25", exported.get("soundCategory_music"));
        assertEquals(!Set.of("1.21.11", "26.1.2", "26.2", "26.3").contains(to), exported.containsKey("graphicsMode"));
        assertFalse(exported.containsKey("graphicsPreset"));
        var original = BackupManifest.scan(game(to), ImportService.TARGETS, null).latest();
        assertEquals(to, original.minecraftVersion());
        var stale = restarted.lastImport(env(to)).plan();
        assertNotNull(stale);
        var state = snapshot();
        for (var version : List.of(from, "26.3-pre1", "unknown")) {
            var last = restarted.lastImport(env(version));
            assertNull(last.plan());
            assertTrue(last.summary().contains(result.backup().toString()));
            assertEquals(NOT_WRITTEN, ImportService.restore(restarted, restarted.lastImport(env(to)).plan(),
                    true, env(version)).status());
        }
        assertNull(restarted.lastImport().plan());
        assertEquals(NOT_WRITTEN, ImportService.restore(restarted, stale, true).status());
        assertEquals(NOT_WRITTEN, stale.execute(new ImportTransaction(game(to), stale.changes(), env(from))).status());
        assertEquals(state, snapshot());

        Files.writeString(options, after.replaceFirst("version:[0-9]+", "version:9999"));
        assertNull(restarted.lastImport(env(to)).plan());
        assertFalse(restarted.compare("out", env(to)).hasChanges());
        Files.writeString(options, after);
        var undo = ImportService.restore(restarted, restarted.lastImport(env(to)).plan(), false, env(to));
        assertTrue(undo.successful(), undo::detail);
        assertEquals(before, Files.readString(options));
        assertEquals(after, Files.readString(undo.backup().resolve("options.txt")));
        var marker = BackupManifest.scan(game(to), ImportService.TARGETS, null).latest();
        assertEquals(to, marker.minecraftVersion());
        assertEquals(original.id(), marker.undoOf());
        assertNull(open(to).lastImport(env(to)).plan());
        assertEquals(sent, Files.readString(game(from).resolve("options.txt")));
        assertEquals(to, Files.readString(game(to).resolve("config/profilehub_init")));
        assertEquals(source.get(temp.resolve("home/ProfileHub/out.json")), Files.readString(temp.resolve("home/ProfileHub/out.json")));
    }

    @ParameterizedTest
    @ValueSource(strings = {"old", "old-pending", "pending", "old-pair", "mixed-pair"})
    void inspectOldHistoryButNeverGuessTheVersionOrConsumeAnUnfinishedRecord(String mode) throws IOException {
        create("26.3", true);
        open("26.3").save("out");
        create("1.21.5", false);
        var files = open("1.21.5");
        var env = env("1.21.5");
        var preview = files.compare("out", env);
        var result = ImportService.apply(files, "out", recommended(preview), env);
        var plan = files.lastImport(env).plan();
        Path record = result.backup().resolve("manifest.json");
        String raw = Files.readString(record);
        String suffix = ",\n  \"minecraftVersion\": \"1.21.5\"";
        assertTrue(raw.contains(suffix));
        if (mode.endsWith("pair")) {
            var undo = ImportService.restore(files, plan, false, env);
            Path marker = undo.backup().resolve("manifest.json");
            String text = Files.readString(marker);
            Files.writeString(marker, mode.equals("old-pair") ? text.replace(suffix, "") : text.replace("1.21.5", "26.3"));
        }
        if (mode.startsWith("old")) {
            raw = raw.replace(suffix, "");
        }
        if (mode.endsWith("pending")) {
            raw = raw.replace("SUCCESS", "WRITING");
        }
        Files.writeString(record, raw);
        var before = snapshot();
        for (var current : List.of(env, env("26.3"))) {
            var last = files.lastImport(current);
            assertNull(last.plan());
            if (mode.equals("old") || mode.equals("old-pair")) {
                assertTrue(files.pendingImport().isEmpty(), last::summary);
                assertTrue(last.summary().contains("未知"));
                assertTrue(last.summary().contains(mode.equals("old") ? result.backup().toString() : "已撤销"));
            } else {
                assertTrue(files.pendingImport().isPresent());
                assertThrows(IOException.class, () -> files.apply(files.load("out")));
                var next = files.compare("out", env);
                var distance = next.differences().stream().filter(d -> d.path().equals(List.of("renderDistance"))).toList();
                assertEquals(NOT_WRITTEN, ImportService.apply(files, "out", new ImportPlan(next, distance), env).status());
            }
        }
        assertEquals(NOT_WRITTEN, ImportService.restore(files, plan, true, env).status());
        assertEquals(before, snapshot());
    }

    @ParameterizedTest
    @ValueSource(strings = {"", "graphicsPreset:\"fancy\"\n", "graphicsPreset:\"fast\"\n",
            "graphicsPreset:\"custom\"\ngraphicsPreset:\"custom\"\n", "graphicsPreset:custom\n"})
    void distancesRequireCustomPresetOnDiskAndInMemory(String preset) throws IOException {
        for (var version : List.of("1.21.11", "26.1.2", "26.2", "26.3")) {
            checkDistances(version, preset);
        }
    }

    private void checkDistances(String version, String preset) throws IOException {
        create(version, false);
        Path file = game(version).resolve("options.txt");
        var source = Files.createDirectories(temp.resolve("home/ProfileHub")).resolve("test.json");
        Files.writeString(source, """
                {"video":{"renderDistance":"14","simulationDistance":"10"}}""");
        String local = "renderDistance:8\nsimulationDistance:12\n";
        var files = open(version);
        Files.writeString(file, preset + local);
        var skipped = files.compare("test", env(version));
        assertEquals(List.of(GRAPHICS_PRESET, GRAPHICS_PRESET),
                skipped.differences().stream().map(OptionDiff::skipReason).toList());
        Files.writeString(file, "graphicsPreset:\"custom\"\n" + local);
        var custom = files.compare("test", env(version));
        var plan = new ImportPlan(custom, custom.differences());
        var fancy = new ImportEnvironment(version, "fabric", Set.of(), 16, 12,
                Map.of("graphicsPreset", Set.of("fancy")));
        assertFalse(files.compare("test", fancy).hasChanges());
        assertEquals(NOT_WRITTEN, ImportService.apply(files, "test", plan, fancy).status());
        assertFalse(Files.exists(game(version).resolve("profilehub")));
    }

    @ParameterizedTest
    @ValueSource(strings = {"26.1.2", "26.2", "26.3"})
    void modernExportOmitsObsoleteKeysEvenIfPresentAndCannotUseLegacyApply(String version) throws IOException {
        create(version, false);
        var files = open(version);
        String extra = switch (version) {
            case "26.1.2" -> "";
            case "26.2" -> "touchscreen:true\n";
            default -> "rawMouseInput:true\ntouchscreen:true\n";
        };
        Files.writeString(game(version).resolve("options.txt"), "graphicsMode:2\n" + extra,
                java.nio.file.StandardOpenOption.APPEND);
        files.save("test");
        var keys = new java.util.HashSet<>(Set.of("renderDistance", "autoJump", "soundCategory_music"));
        if (!version.equals("26.3")) keys.add("rawMouseInput");
        if (version.equals("26.1.2")) keys.add("touchscreen");
        assertEquals(keys, files.load("test").all.keySet());
        var before = snapshot();
        assertThrows(IOException.class, () -> files.apply(files.load("test")));
        assertEquals(before, snapshot());
    }

    @Test
    void noGuessingFromAProfileOrFromStaleKeys() throws IOException {
        create("26.3", false);
        var library = Files.createDirectories(temp.resolve("home/ProfileHub"));
        Files.writeString(library.resolve("test.json"), """
                {"video":{"graphicsMode":"2","graphicsPreset":"1","gamma":"1","renderDistance":"17",
                          "simulationDistance":"13","guiScale":"3","maxFps":"25","hideLightningFlashes":"true"},
                 "audio":{"soundCategory_ui":"1","soundDevice":"Headset"},
                 "accessibility":{"touchscreen":"true","rawMouseInput":"true","autoJump":"true"}}""");
        Files.writeString(game("26.3").resolve("options.txt"), """
                version:5023
                graphicsMode:1
                graphicsPreset:"fancy"
                hideLightningFlashes:false
                renderDistance:8
                simulationDistance:8
                guiScale:2
                maxFps:120
                soundCategory_ui:0.5
                soundDevice:""
                rawMouseInput:false
                autoJump:false
                """);
        var files = open("26.3");
        var before = snapshot();
        for (String version : new String[]{null, "", "26.3.0", "26.2.0", "26.2", "1.21.5", "26.3-rc1"}) {
            assertFalse(files.compare("test", env(version)).hasChanges());
        }
        var preview = files.compare("test", env("26.3"));
        assertEquals(java.util.Arrays.asList(UNVERIFIED_VERSION, UNKNOWN_KEY, MISSING_TARGET, OUT_OF_RANGE,
                        OUT_OF_RANGE, UNAVAILABLE, INVALID_VALUE, UNVERIFIED_VERSION, UNKNOWN_KEY, UNKNOWN_CAPABILITY,
                        MISSING_TARGET, UNVERIFIED_VERSION, null),
                preview.differences().stream().map(OptionDiff::skipReason).toList());
        assertThrows(IllegalArgumentException.class, () -> new ImportPlan(preview, preview.differences()));
        var resized = new ImportEnvironment("26.3", "fabric", Set.of(), 16, 12, Map.of("guiScale", Set.of("1")));
        assertEquals(NOT_WRITTEN, ImportService.apply(files, "test", recommended(preview), resized).status());
        assertEquals(before, snapshot());
    }
}
