package org.profilehub.importer;

import com.google.gson.JsonElement;
import com.google.gson.JsonPrimitive;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.DisabledOnOs;
import org.junit.jupiter.api.condition.OS;
import org.junit.jupiter.api.io.TempDir;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.profilehub.file.ProfileFiles;

import java.io.IOException;
import java.nio.ByteBuffer;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.attribute.PosixFilePermissions;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

import static java.nio.file.LinkOption.NOFOLLOW_LINKS;
import static org.junit.jupiter.api.Assertions.*;
import static org.profilehub.importer.Comparison.FileError.*;
import static org.profilehub.importer.DiffStatus.*;
import static org.profilehub.importer.SkipReason.*;

class ProfileComparatorTest {
    private static final String PROFILE = """
            {
              "language":{"lang":"zh_cn"},
              "accessibility":{"mouseSensitivity":"0.35"},
              "modmenu":{"compact_list":true},
              "audio":{"soundCategory_music":"0.1"},
              "video":{"renderDistance":"24","enableVsync":"true"}
            }
            """;
    private static final String OPTIONS = """
            lang:en_us
            mouseSensitivity:0.5
            soundCategory_music:1.0
            renderDistance:8
            key_key.jump:key.keyboard.j
            resourcePacks:["file/local"]
            incompatibleResourcePacks:[]
            lastServer:localhost:25565
            mod:keep:me
            """;

    @TempDir Path temp;
    private Path profile;
    private Path options;
    private Path config;
    private ProfileFiles files;

    @BeforeEach
    void setup() throws IOException {
        Path root = Files.createDirectories(temp.resolve("home/ProfileHub"));
        Path game = Files.createDirectory(temp.resolve("instance"));
        profile = root.resolve("日常设置.json");
        options = game.resolve("options.txt");
        config = game.resolve("config");
        files = new ProfileFiles(root, game);
    }

    private static ImportEnvironment environment(int distance, String... mods) {
        return new ImportEnvironment("1.21.5", "fabric", Set.of(mods), distance, 16,
                Map.of("lang", Set.of("en_us", "zh_cn"), "soundDevice", Set.of("", "扬声器: USB", "虚拟 \"A\"")));
    }

    // 文件、目录（含空目录）和链接都参与比对，覆盖来源、未涉及的实例文件和异常路径。
    private Map<Path, Object> snapshot() throws IOException {
        Map<Path, Object> tree = new HashMap<>();
        try (var paths = Files.walk(temp)) {
            for (Path path : paths.toList()) {
                if (Files.isSymbolicLink(path)) {
                    tree.put(path, Files.readSymbolicLink(path));
                } else if (Files.isDirectory(path, NOFOLLOW_LINKS)) {
                    tree.put(path, "directory");
                } else {
                    tree.put(path, ByteBuffer.wrap(Files.readAllBytes(path)));
                }
            }
        }
        return tree;
    }

    private Comparison compare(ImportEnvironment environment) throws IOException {
        var before = snapshot();
        Comparison result = files.compare("日常设置", environment);
        assertEquals(before, snapshot());
        for (OptionDiff row : result.differences()) {
            assertEquals(row.status() == UNSUPPORTED, row.skipReason() != null);
            assertEquals(row.status() == UNSUPPORTED, row.risk() == OptionDiff.Risk.BLOCKED);
            if (row.status() != CHANGED) {
                assertFalse(row.defaultSelected());
            }
        }
        return result;
    }

    private List<OptionDiff> rows() throws IOException {
        var result = compare(environment(32));
        assertNull(result.error());
        return result.differences();
    }

    private static List<String> keys(List<OptionDiff> rows) {
        return rows.stream().map(row -> row.path().getLast()).toList();
    }

    @Test
    void readsOriginalSevenCategoryExportWithoutConvertingNativeModTypes() throws IOException {
        try (var sample = getClass().getResourceAsStream("/profile-1.0.json")) {
            Files.copy(sample, profile);
        }
        Files.writeString(options, OPTIONS + "enableVsync:false\nautoJump:false\nsoundDevice:\"扬声器: USB\"");
        var result = compare(environment(32));
        assertNull(result.error());
        assertTrue(result.sourceVersion().isEmpty());
        var rows = result.differences();
        assertEquals(List.of("video", "audio", "language", "accessibility", "sodium", "sodium_extra", "modmenu"),
                rows.stream().map(OptionDiff::category).distinct().toList());
        assertEquals(12, rows.size());
        assertEquals(List.of(CHANGED, CHANGED, CHANGED, UNCHANGED, CHANGED, CHANGED, UNCHANGED),
                rows.subList(0, 7).stream().map(OptionDiff::status).toList());
        assertEquals(new JsonPrimitive("扬声器: USB"), rows.get(3).profileValue());
        assertEquals(new JsonPrimitive("\"扬声器: USB\""), rows.get(3).currentValue());
        assertEquals(List.of("performance", "chunk_builder_threads"), rows.get(8).path());
        assertTrue(rows.get(8).profileValue().getAsJsonPrimitive().isNumber());
        assertEquals(new JsonPrimitive(false), rows.get(9).profileValue());
        assertTrue(rows.get(10).profileValue().isJsonArray());
        rows.get(10).profileValue().getAsJsonArray().remove(0);
        assertEquals("example", rows.get(10).profileValue().getAsJsonArray().get(0).getAsString());
        assertTrue(rows.subList(7, 12).stream().allMatch(row -> row.skipReason() == MOD_NOT_INSTALLED));
    }

    @Test
    void minimalCaseIsStableAndUsesTheActualLimit() throws IOException {
        Files.writeString(profile, PROFILE);
        Files.writeString(options, OPTIONS);
        Files.createDirectory(config);
        Files.writeString(config.resolve("sodium-options.json"), "{\"local\":true}");
        Files.writeString(config.resolve("profilehub_init"), "keep");
        var rows = rows();
        assertEquals(rows, rows());
        assertEquals(List.of("renderDistance", "enableVsync", "soundCategory_music", "lang", "mouseSensitivity",
                "compact_list"), keys(rows));
        assertEquals(List.of(CHANGED, UNSUPPORTED, CHANGED, CHANGED, CHANGED, UNSUPPORTED),
                rows.stream().map(OptionDiff::status).toList());
        assertEquals(List.of("soundCategory_music", "lang", "mouseSensitivity"),
                keys(rows.stream().filter(OptionDiff::defaultSelected).toList()));
        assertEquals(MISSING_TARGET, rows.get(1).skipReason());
        assertTrue(rows.get(1).currentValues().isEmpty());
        assertEquals(MOD_NOT_INSTALLED, rows.getLast().skipReason());
        assertEquals(OUT_OF_RANGE, compare(environment(16)).differences().getFirst().skipReason());

        // 独立构造第二份快照，不执行导入。
        Files.writeString(options, "lang:zh_cn\rmouseSensitivity:0.35\r\nsoundCategory_music:0.10\nrenderDistance:8");
        var second = rows();
        assertEquals(3, second.stream().filter(row -> row.status() == UNCHANGED).count());
        assertEquals(1, second.stream().filter(row -> row.status() == CHANGED).count());
        assertTrue(second.stream().noneMatch(OptionDiff::defaultSelected));
    }

    @Test
    void acceptsPartialProfilesAndPreservesEquivalentNumbers() throws IOException {
        Files.writeString(profile, "{\"language\":{\"lang\":\"en_us\"}}");
        Files.writeString(options, OPTIONS);
        var result = compare(environment(32));
        assertFalse(result.hasChanges());
        assertEquals(List.of("lang"), keys(result.differences()));
        assertEquals(UNCHANGED, result.differences().getFirst().status());
        Files.writeString(profile, "{\"accessibility\":{\"mouseSensitivity\":\"0.50\"}}");
        var row = rows().getFirst();
        assertEquals(UNCHANGED, row.status());
        assertEquals("0.50", row.profileValue().getAsString());
        assertEquals("0.5", row.currentValue().getAsString());
    }

    @Test
    void protectsInstanceSettingsAndRejectsUnknownOrMisplacedFields() throws IOException {
        Files.writeString(options, OPTIONS);
        Files.writeString(profile, """
                {"video":{"key_key.jump":"j","resourcePacks":"[]","incompatibleResourcePacks":"[]",
                "lastServer":"server","version":"1","Lang":"en_us","lang":"zh_cn","renderDistance":"12"},
                "other":{"anything":true}}
                """);
        var rows = rows();
        assertEquals(9, rows.size());
        assertTrue(rows.subList(0, 5).stream().allMatch(row -> row.skipReason() == PROTECTED_KEY));
        assertEquals(UNKNOWN_KEY, rows.get(5).skipReason());
        assertEquals(WRONG_CATEGORY, rows.get(6).skipReason());
        assertEquals(CHANGED, rows.get(7).status());
        assertEquals(UNKNOWN_CATEGORY, rows.get(8).skipReason());
        Files.writeString(profile, "{\"video\":{\"unknown\":\"1\"}}");
        var invalid = compare(environment(32));
        assertNull(invalid.error());
        assertFalse(invalid.hasChanges());
        assertEquals(UNKNOWN_KEY, invalid.differences().getFirst().skipReason());
    }

    @Test
    void reportsEveryConflictEvenAcrossCategoriesAndRepeatedSections() throws IOException {
        Files.writeString(options, OPTIONS + "  renderDistance:16\r\n");
        Files.writeString(profile, """
                {"video":{"lang":"en_us","renderDistance":"12"},
                 "audio":{"soundCategory_music":"0.1","soundCategory_music":0.2},
                 "language":{"lang":"zh_cn"},
                 "accessibility":{"autoJump":"true"},"accessibility":{"mouseSensitivity":"0.1"}}
                """);
        var rows = rows();
        assertEquals(7, rows.size());
        assertEquals(6, rows.stream().filter(row -> row.skipReason() == DUPLICATE_SOURCE).count());
        assertEquals(DUPLICATE_TARGET, rows.get(1).skipReason());
        assertNull(rows.get(1).currentValue());
        assertEquals(List.of("8", "16"), rows.get(1).currentValues().stream().map(JsonElement::getAsString).toList());
        assertEquals(new JsonPrimitive("0.1"), rows.get(2).profileValue());
        assertTrue(rows.get(3).profileValue().getAsJsonPrimitive().isNumber());
    }

    @Test
    void rejectsWrongJsonTypesBeforeComparingAndKeepsIndependentValidItems() throws IOException {
        Files.writeString(options, OPTIONS + "ao:false\ngamma:1\nparticles:1\nbobView:true\nchatDelay:0\n");
        Files.writeString(profile, """
                {"video":{"ao":false,"gamma":null,"particles":{},"bobView":[],"renderDistance":"12"},
                 "audio":{"soundCategory_music":0.1},"accessibility":{"chatDelay":"Infinity"}}
                """);
        var rows = rows();
        assertEquals(List.of(TYPE_MISMATCH, TYPE_MISMATCH, TYPE_MISMATCH, TYPE_MISMATCH,
                        TYPE_MISMATCH, INVALID_VALUE),
                rows.stream().filter(row -> row.status() == UNSUPPORTED).map(OptionDiff::skipReason).toList());
        assertTrue(rows.get(0).profileValue().getAsJsonPrimitive().isBoolean());
        assertTrue(rows.get(1).profileValue().isJsonNull());
        assertTrue(rows.get(2).profileValue().isJsonObject());
        assertTrue(rows.get(3).profileValue().isJsonArray());
        assertEquals(CHANGED, rows.get(4).status());
    }

    @ParameterizedTest
    @ValueSource(strings = {"", "null", "[]", "{", "{\"video\":", "{\"audio\":[]}", "{\"modmenu\":null}",
            "{language:{lang:zh_cn}}", "{\"language\":{\"lang\":\"zh_cn\"}} garbage", "{\"video\":true}",
            "{\"language\":{\"lang\":\"zh_cn\"},\"sodium\":42}", "{\"audio\":{\"soundCategory_music\":NaN}}"})
    void malformedSourceNeverYieldsPartialResults(String input) throws IOException {
        Files.writeString(profile, input);
        Files.writeString(options, OPTIONS);
        var result = compare(environment(32));
        assertEquals(INVALID_PROFILE, result.error());
        assertTrue(result.differences().isEmpty());
        assertFalse(result.hasChanges());
    }

    @Test
    void distinguishesMissingFilesAndEmptyProfilesFromInvalidFields() throws IOException {
        assertEquals(UNREADABLE_PROFILE, compare(environment(32)).error());
        for (String empty : List.of("{}", "{\"audio\":{},\"sodium\":{}}")) {
            Files.writeString(profile, empty);
            assertEquals(EMPTY_PROFILE, compare(environment(32)).error());
        }
        Files.writeString(profile, PROFILE);
        assertEquals(UNREADABLE_OPTIONS, compare(environment(32)).error());
        Files.write(options, new byte[]{(byte) 0xff});
        assertEquals(UNREADABLE_OPTIONS, compare(environment(32)).error());
        assertEquals(UNREADABLE_PROFILE, files.compare("../日常设置", environment(32)).error());
    }

    @Test
    void excessiveNestingIsAFileErrorOnlyForTheAffectedFile() throws IOException {
        String deep = "{\"value\":" + "[".repeat(1000) + "]".repeat(1000) + "}";
        Files.writeString(profile, "{\"sodium\":" + deep + "}");
        assertEquals(INVALID_PROFILE, compare(environment(32)).error());
        Files.writeString(profile, PROFILE);
        Files.writeString(options, OPTIONS);
        Files.createDirectory(config);
        Files.writeString(config.resolve("modmenu.json"), deep);
        var result = compare(environment(32, "modmenu"));
        assertTrue(result.hasChanges());
        assertEquals(INVALID_MOD_FILE, result.differences().getLast().skipReason());
    }

    @Test
    void decodesOnlyOneLayerOfDeviceNameAndRequiresKnownDevices() throws IOException {
        Files.writeString(options, "soundDevice:\"虚拟 \\\"A\\\"\"");
        Files.writeString(profile, "{\"audio\":{\"soundDevice\":\"\\\"虚拟 \\\\\\\"A\\\\\\\"\\\"\"}}");
        assertEquals(UNCHANGED, rows().getFirst().status());
        Files.writeString(profile, "{\"audio\":{\"soundDevice\":\"\"}}");
        assertEquals(CHANGED, rows().getFirst().status());
        Files.writeString(options, "soundDevice:\"\"");
        assertEquals(UNCHANGED, rows().getFirst().status());
        Files.writeString(profile, "{\"audio\":{\"soundDevice\":\"missing\"}}");
        assertEquals(UNAVAILABLE, rows().getFirst().skipReason());
        Files.writeString(profile, "{\"audio\":{\"soundDevice\":\"\\\"broken\"}}");
        assertEquals(INVALID_VALUE, rows().getFirst().skipReason());
        Files.writeString(profile, "{\"audio\":{\"soundDevice\":\"\\\"A\\\\nB\\\"\"}}");
        assertEquals(INVALID_VALUE, rows().getFirst().skipReason());
    }

    @Test
    void optionalFilesAreIsolatedAndNeverCreatedEvenWithoutOptions() throws IOException {
        Files.writeString(profile, """
                {"sodium":{"quality":{"weather":true}},"sodium_extra":{"animation_settings":{"water":false}},
                 "modmenu":{"compact_list":false}}
                """);
        var fabric = environment(32, "sodium", "sodium-extra");
        assertEquals(List.of(MISSING_MOD_FILE, MISSING_MOD_FILE, MOD_NOT_INSTALLED),
                compare(fabric).differences().stream().map(OptionDiff::skipReason).toList());
        Files.createDirectory(config);
        Files.writeString(config.resolve("modmenu.json"), "broken residual file");
        Files.writeString(config.resolve("sodium-extra-options.json"), "{\"animation_settings\":{\"water\":true}}");
        for (String invalid : List.of("", "{", "[]", "null", "{\"quality\":{}} {}")) {
            Files.writeString(config.resolve("sodium-options.json"), invalid);
            var rows = compare(fabric).differences();
            assertEquals(List.of(INVALID_MOD_FILE, UNVERIFIED_VERSION, MOD_NOT_INSTALLED),
                    rows.stream().map(OptionDiff::skipReason).toList());
            assertEquals(new JsonPrimitive(true), rows.get(1).currentValue());
            assertEquals(new JsonPrimitive(false), rows.get(1).profileValue());
        }
        var neo = new ImportEnvironment("1.21.5", "neoforge", Set.of("sodium_extra"), 0, 0, Map.of());
        assertEquals(UNVERIFIED_VERSION, compare(neo).differences().get(1).skipReason());
    }

    @Test
    void comparesModPathsBySegmentAndDoesNotEnableAnyModField() throws IOException {
        Files.writeString(options, OPTIONS);
        Files.writeString(profile, """
                {"language":{"lang":"zh_cn"},"sodium":{"a.b":true,"a":{"b":true},"missing":0,
                "nested":{"k":1},"array":[],"dup":true,"p":{"x":0},"p":{"y":1}}}
                """);
        Files.createDirectory(config);
        Files.writeString(config.resolve("sodium-options.json"), """
                {"a.b":false,"a":{"b":"true"},"nested":0,"array":[],"dup":true,"dup":false}
                """);
        var rows = compare(environment(32, "sodium")).differences();
        assertEquals(CHANGED, rows.getFirst().status());
        assertEquals(List.of("a.b"), rows.get(1).path());
        assertEquals(List.of("a", "b"), rows.get(2).path());
        assertEquals(List.of(UNVERIFIED_VERSION, TYPE_MISMATCH, MISSING_TARGET, STRUCTURE_MISMATCH,
                        STRUCTURE_MISMATCH, DUPLICATE_TARGET, DUPLICATE_SOURCE, DUPLICATE_SOURCE),
                rows.subList(1, rows.size()).stream().map(OptionDiff::skipReason).toList());
        Files.writeString(config.resolve("sodium-options.json"), "{");
        assertEquals(CHANGED, compare(environment(32, "sodium")).differences().getFirst().status());
        Files.writeString(config.resolve("sodium-options.json"), "{\"a\":{\"b\":true},\"a\":{\"c\":false}}");
        assertEquals(DUPLICATE_TARGET, compare(environment(32, "sodium")).differences().get(2).skipReason());
    }

    @Test
    @DisabledOnOs(OS.WINDOWS)
    void neverReadsLinkedModFile() throws IOException {
        Files.writeString(profile, "{\"modmenu\":{\"compact_list\":true}}");
        Files.createDirectory(config);
        Path other = Files.writeString(temp.resolve("outside.json"), "{\"compact_list\":false}");
        Files.createSymbolicLink(config.resolve("modmenu.json"), other);
        var row = compare(environment(32, "modmenu")).differences().getFirst();
        assertEquals(INVALID_MOD_FILE, row.skipReason());
        assertTrue(row.currentValues().isEmpty());
    }

    @Test
    @DisabledOnOs(OS.WINDOWS)
    void readOnlyTreeIsSufficientAndLinksAreRejected() throws IOException {
        Files.writeString(options, OPTIONS);
        Files.writeString(profile, PROFILE);
        Files.setPosixFilePermissions(profile, PosixFilePermissions.fromString("r--r-----"));
        Files.setPosixFilePermissions(options, PosixFilePermissions.fromString("r--r-----"));
        var permissions = Files.getPosixFilePermissions(config.getParent());
        try {
            Files.setPosixFilePermissions(config.getParent(), PosixFilePermissions.fromString("r-xr-x---"));
            assertEquals(6, rows().size());
            assertEquals(MISSING_MOD_FILE, compare(environment(32, "modmenu")).differences().getLast().skipReason());
        } finally {
            Files.setPosixFilePermissions(config.getParent(), permissions);
        }
        Files.createSymbolicLink(config, temp);
        assertEquals(INVALID_MOD_FILE, compare(environment(32, "modmenu")).differences().getLast().skipReason());
        Files.createSymbolicLink(options, Files.move(options, temp.resolve("other.txt")));
        assertEquals(UNREADABLE_OPTIONS, compare(environment(32)).error());
        Files.createSymbolicLink(profile, Files.move(profile, temp.resolve("other.json")));
        assertEquals(UNREADABLE_PROFILE, compare(environment(32)).error());
    }
}
