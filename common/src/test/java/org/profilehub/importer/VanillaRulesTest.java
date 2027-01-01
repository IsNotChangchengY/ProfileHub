package org.profilehub.importer;

import com.google.gson.JsonObject;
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
import java.util.stream.Stream;

import static java.util.stream.Collectors.counting;
import static java.util.stream.Collectors.groupingBy;
import static org.junit.jupiter.api.Assertions.*;
import static org.profilehub.importer.DiffStatus.*;
import static org.profilehub.importer.SkipReason.*;

class VanillaRulesTest {
    @TempDir Path temp;

    private static final ImportEnvironment KNOWN = new ImportEnvironment("1.21.5", "fabric", Set.of(), 32, 16,
            Map.of("lang", Set.of("en_us", "zh_cn"), "soundDevice", Set.of("A", "B"),
                    "graphicsMode", Set.of("0", "1", "2"), "guiScale", Set.of("1", "2", "3"),
                    "narrator", Set.of("0", "1", "2", "3"), "directionalAudio", Set.of("false", "true"),
                    "rawMouseInput", Set.of("false", "true"), "touchscreen", Set.of("false", "true")));

    // 独立于生产白名单和规则。每行是分类、键、两个合法端点、两个非法样例和推荐策略。
    private static final String EXAMPLES = """
            video fov -1 1 -1.01 1.01 manual
            video fovEffectScale 0 1 -0.01 1.01 manual
            video gamma 0 1 -0.01 1.01 manual
            video renderDistance 2 32 1 33 manual
            video simulationDistance 5 16 4 17 manual
            video entityDistanceScaling 0.5 5 0.49 5.01 manual
            video graphicsMode 0 2 -1 3 manual
            video ao false true 0 1 manual
            video particles 0 2 -1 3 manual
            video maxFps 10 260 9 261 manual
            video enableVsync false true False TRUE manual
            video fullscreen false true 0 1 manual
            video guiScale 0 3 -1 4 manual
            video entityShadows false true 0 1 manual
            video renderClouds "false" "true" false "fancy" manual
            video forceUnicodeFont false true 0 1 manual
            video bobView false true 0 1 manual
            video biomeBlendRadius 0 7 -1 8 manual
            video mipmapLevels 0 4 -1 5 manual
            video screenEffectScale 0 1 -0.01 1.01 manual
            video darknessEffectScale 0 1 -0.01 1.01 manual
            video darkMojangStudiosBackground false true 0 1 manual
            video hideLightningFlashes false true 0 1 manual
            video prioritizeChunkUpdates 0 2 -1 3 manual
            video showAutosaveIndicator false true 0 1 manual
            audio soundDevice A B C D manual
            audio soundCategory_master 0 1 -0.01 1.01 recommended
            audio soundCategory_music 0 1 -0.01 1.01 recommended
            audio soundCategory_record 0 1 -0.01 1.01 recommended
            audio soundCategory_weather 0 1 -0.01 1.01 recommended
            audio soundCategory_block 0 1 -0.01 1.01 recommended
            audio soundCategory_hostile 0 1 -0.01 1.01 recommended
            audio soundCategory_neutral 0 1 -0.01 1.01 recommended
            audio soundCategory_player 0 1 -0.01 1.01 recommended
            audio soundCategory_ambient 0 1 -0.01 1.01 recommended
            audio soundCategory_voice 0 1 -0.01 1.01 recommended
            audio showSubtitles false true 0 1 recommended
            audio directionalAudio false true 0 1 manual
            language lang en_us zh_cn EN_US missing recommended
            accessibility narrator 0 3 -1 4 manual
            accessibility autoJump false true 0 1 recommended
            accessibility autoSuggestions false true 0 1 manual
            accessibility chatColors false true 0 1 manual
            accessibility chatLinks false true 0 1 manual
            accessibility chatLinksPrompt false true 0 1 manual
            accessibility chatVisibility 0 2 -1 3 manual
            accessibility chatOpacity 0 1 -0.01 1.01 recommended
            accessibility chatLineSpacing 0 1 -0.01 1.01 manual
            accessibility chatHeightFocused 0 1 -0.01 1.01 manual
            accessibility chatHeightUnfocused 0 1 -0.01 1.01 manual
            accessibility chatScale 0 1 -0.01 1.01 manual
            accessibility chatWidth 0 1 -0.01 1.01 manual
            accessibility chatDelay 0 6 -0.01 6.01 manual
            accessibility textBackgroundOpacity 0 1 -0.01 1.01 manual
            accessibility backgroundForChatOnly false true 0 1 manual
            accessibility hideServerAddress false true 0 1 manual
            accessibility reducedDebugInfo false true 0 1 manual
            accessibility mouseSensitivity 0 1 -0.01 1.01 recommended
            accessibility mouseWheelSensitivity 0.01 10 0.009 10.01 manual
            accessibility discrete_mouse_scroll false true 0 1 manual
            accessibility rawMouseInput false true 0 1 manual
            accessibility invertYMouse false true 0 1 manual
            accessibility touchscreen false true 0 1 manual
            accessibility toggleCrouch false true 0 1 manual
            accessibility toggleSprint false true 0 1 manual
            accessibility highContrast false true 0 1 blocked
            accessibility glintSpeed 0 1 -0.01 1.01 manual
            accessibility glintStrength 0 1 -0.01 1.01 manual
            accessibility damageTiltStrength 0 1 -0.01 1.01 manual
            accessibility notificationDisplayTime 0.5 10 0.49 10.01 manual
            accessibility operatorItemsTab false true 0 1 manual
            """;

    static Stream<Arguments> examples() {
        return EXAMPLES.lines().map(line -> Arguments.of((Object[]) line.split(" ")));
    }

    @Test
    void coversExactlyTheLegacyCategoriesAndFifteenRecommendedKeys() {
        assertEquals(Map.of("video", 25L, "audio", 13L, "language", 1L, "accessibility", 32L),
                EXAMPLES.lines().collect(groupingBy(line -> line.split(" ")[0], counting())));
        assertEquals(71, EXAMPLES.lines().map(line -> line.split(" ")[1]).distinct().count());
        assertEquals(15, EXAMPLES.lines().filter(line -> line.endsWith(" recommended")).count());
    }

    private OptionDiff compare(String category, String key, String current, String desired,
                               ImportEnvironment environment) throws IOException {
        var root = new JsonObject();
        var fields = new JsonObject();
        fields.addProperty(key, desired);
        root.add(category, fields);
        Path profile = Files.writeString(temp.resolve("profile.json"), root.toString());
        String local = (Set.of("1.21.11", "26.1.2", "26.2", "26.3").contains(environment.minecraftVersion()) ? "graphicsPreset:\"custom\"\n" : "")
                + key + ":" + current;
        Path options = Files.writeString(temp.resolve("options.txt"), local);
        Comparison result = ProfileComparator.compare(profile, options, environment);
        assertNull(result.error());
        assertEquals(1, result.differences().size());
        var diff = result.differences().getFirst();
        assertEquals(current, diff.currentValue().getAsString());
        assertEquals(desired, diff.profileValue().getAsString());
        assertEquals(category, diff.category());
        assertEquals(List.of(key), diff.path());
        assertEquals(root.toString(), Files.readString(profile));
        assertEquals(local, Files.readString(options));
        return diff;
    }

    @ParameterizedTest(name = "{0}.{1}")
    @MethodSource("examples")
    void checksBothSidesAndRecommendations(String category, String key, String low, String high,
                                            String below, String above, String policy) throws IOException {
        checkRule(category, key, low, high, below, above, policy, KNOWN);
    }

    @ParameterizedTest(name = "1.21.x {0}.{1}")
    @MethodSource("examples")
    void targetsWithGraphicsModePreserveTheVerifiedRules(String category, String key, String low, String high,
                                              String below, String above, String policy) throws IOException {
        for (var version : List.of("1.21", "1.21.1", "1.21.2", "1.21.3", "1.21.4", "1.21.8")) {
            var env = new ImportEnvironment(version, "fabric", Set.of(), 32, 16, KNOWN.availableValues());
            checkRule(category, key, low, high, below, above, policy, env);
        }
    }

    private void checkRule(String category, String key, String low, String high, String below, String above,
                           String policy, ImportEnvironment env) throws IOException {
        var changed = compare(category, key, low, high, env);
        var same = compare(category, key, low, low, env);
        assertFalse(same.defaultSelected());
        if (policy.equals("blocked")) {
            assertEquals(PROTECTED_KEY, changed.skipReason());
            assertEquals(UNSUPPORTED, same.status());
        } else {
            assertEquals(CHANGED, changed.status());
            assertEquals(UNCHANGED, same.status());
            assertEquals(policy.equals("recommended"), changed.defaultSelected());
            assertEquals(policy.equals("recommended") ? OptionDiff.Risk.RECOMMENDED : OptionDiff.Risk.MANUAL,
                    changed.risk());
        }
        for (String invalid : List.of(below, above)) {
            var source = compare(category, key, low, invalid, env);
            var target = compare(category, key, invalid, high, env);
            assertEquals(UNSUPPORTED, source.status());
            assertEquals(UNSUPPORTED, target.status());
            assertNotNull(source.skipReason());
            assertFalse(source.defaultSelected());
            assertFalse(target.defaultSelected());
        }
    }

    @ParameterizedTest(name = "1.21.11 / 26.x {0}.{1}")
    @MethodSource("examples")
    void modernSubsetDoesNotInheritTheWholeExportTable(String category, String key, String low, String high,
                                                       String below, String above, String policy) throws IOException {
        for (var version : List.of("1.21.11", "26.1.2", "26.2", "26.3")) {
            checkPresetRule(version, category, key, low, high, below, above, policy);
        }
    }

    private void checkPresetRule(String version, String category, String key, String low, String high,
                                 String below, String above, String policy) throws IOException {
        var values = new java.util.HashMap<>(KNOWN.availableValues());
        values.put("graphicsPreset", Set.of("custom"));
        var modern = new ImportEnvironment(version, "fabric", Set.of(), 32, 16, values);
        var diff = compare(category, key, low, high, modern);
        if (!key.startsWith("soundCategory_") && !Set.of("soundDevice", "autoJump", "lang", "mouseSensitivity",
                "chatOpacity", "guiScale", "gamma", "maxFps", "renderDistance", "simulationDistance").contains(key)) {
            assertEquals(UNSUPPORTED, diff.status());
            assertEquals(policy.equals("blocked") ? PROTECTED_KEY : UNVERIFIED_VERSION, diff.skipReason());
            return;
        }
        assertEquals(CHANGED, diff.status());
        assertEquals(policy.equals("recommended"), diff.defaultSelected());
        assertEquals(UNCHANGED, compare(category, key, high, high, modern).status());
        for (String invalid : List.of(below, above)) {
            assertEquals(UNSUPPORTED, compare(category, key, high, invalid, modern).status());
            assertEquals(UNSUPPORTED, compare(category, key, invalid, low, modern).status());
        }
    }

    @Test
    void rejectsInvalidNumbersEnumsAndMultilineTextEvenWhenTheValuesMatch() throws IOException {
        for (String bad : List.of("", "NaN", "Infinity", "-Infinity", "1d", "0x1p0", "01", ".1", "0.1 ",
                "1e999", "1.00000000000000001")) {
            assertEquals(UNSUPPORTED, compare("video", "gamma", bad, bad, KNOWN).status(), bad);
        }
        for (String bad : List.of("1.0\nlang:zh_cn", "1\r", "1\n")) {
            assertEquals(INVALID_VALUE, compare("video", "gamma", "1", bad, KNOWN).skipReason());
        }
        for (String bad : List.of("2.0", "1e0", "2147483648", "+2")) {
            assertEquals(INVALID_VALUE, compare("video", "particles", "1", bad, KNOWN).skipReason());
        }
        assertEquals(INVALID_VALUE, compare("video", "maxFps", "120", "125", KNOWN).skipReason());
        assertEquals(CHANGED, compare("video", "renderClouds", "\"fast\"", "\"true\"", KNOWN).status());
        assertEquals(UNCHANGED, compare("video", "gamma", "1e-1", "0.10", KNOWN).status());
    }

    @Test
    void requiresVerifiedCapabilitiesForBothSides() throws IOException {
        var unknown = new ImportEnvironment("1.21.5", "forge", Set.of(), 0, 0, Map.of());
        for (String line : EXAMPLES.lines().toList()) {
            String[] fields = line.split(" ");
            if (KNOWN.availableValues().containsKey(fields[1]) || fields[1].endsWith("Distance")) {
                assertEquals(UNKNOWN_CAPABILITY,
                        compare(fields[0], fields[1], fields[2], fields[3], unknown).skipReason(), fields[1]);
            }
        }
        assertEquals(UNCHANGED, compare("video", "guiScale", "0", "0", unknown).status());
        assertEquals(UNAVAILABLE, compare("language", "lang", "missing", "en_us", KNOWN).skipReason());
        var unsupported = new ImportEnvironment("1.21.6", "fabric", Set.of(), 32, 32, Map.of());
        assertEquals(UNVERIFIED_VERSION, compare("video", "gamma", "1", "0", unsupported).skipReason());
    }

    @ParameterizedTest
    @ValueSource(booleans = {true, false})
    void verifiesAllSeventyOneKeysAfterSelectiveWrite(boolean recommended) throws IOException {
        var root = new JsonObject();
        var original = new StringBuilder();
        var expected = new StringBuilder();
        for (String line : EXAMPLES.lines().toList()) {
            String[] fields = line.split(" ");
            String category = fields[0], key = fields[1], low = fields[2], high = fields[3], policy = fields[6];
            if (!root.has(category)) {
                root.add(category, new JsonObject());
            }
            root.getAsJsonObject(category).addProperty(key, high);
            boolean selected = recommended ? policy.equals("recommended") : !policy.equals("blocked");
            String encoded = key.equals("soundDevice") ? "\"B\"" : high;
            original.append(key).append(':').append(low).append('\n');
            expected.append(key).append(':').append(selected ? encoded : low).append('\n');
        }
        Path game = Files.createDirectory(temp.resolve("game"));
        Files.writeString(temp.resolve("profile.json"), root.toString());
        Path options = Files.writeString(game.resolve("options.txt"), original);
        var files = new ProfileFiles(temp, game);
        var comparison = files.compare("profile", KNOWN);
        var selected = comparison.differences().stream()
                .filter(row -> recommended ? row.defaultSelected() : row.status() == CHANGED).toList();
        assertEquals(recommended ? 15 : 70, selected.size());
        var result = ImportService.apply(files, "profile", new ImportPlan(comparison, selected), KNOWN);
        assertTrue(result.successful(), result::detail);
        assertEquals(expected.toString(), Files.readString(options));
        assertEquals(original.toString(), Files.readString(result.backup().resolve("options.txt")));
    }

    @ParameterizedTest
    @ValueSource(strings = {"neoforge,forge", "forge,neoforge"})
    void reexportsSelectedSettingsAtEachHopAndUndoesOnlyTheReceiver(String middle) throws IOException {
        // 首尾分别用两个 Fabric 实例，确保最后一跳也有真实的差异。
        var loaders = ("fabric," + middle + ",fabric").split(",");
        Path library = temp.resolve("ProfileHub");
        for (int i = 0; i < loaders.length; i++) {
            Path game = Files.createDirectory(temp.resolve(loaders[i] + i));
            var files = new ProfileFiles(library, game);
            String local = "key_key.jump:key.keyboard." + (char) ('a' + i) + "\nresourcePacks:[\"file/local" + i + "\"]\n";
            var options = new StringBuilder(local);
            for (String line : EXAMPLES.lines().toList()) {
                String[] fields = line.split(" ");
                String value = switch (fields[1]) {
                    case "renderDistance" -> Integer.toString(8 + i * 2);
                    case "soundCategory_music" -> i == 0 ? "0.25" : "1.0";
                    default -> fields[2];
                };
                options.append(fields[1]).append(':').append(value).append('\n');
            }
            Path target = Files.writeString(game.resolve("options.txt"), options);
            Path marker = Files.writeString(Files.createDirectory(game.resolve("config")).resolve("profilehub_init"), loaders[i]);
            if (i == 0) {
                files.save("hop0");
                continue;
            }

            String from = "hop" + (i - 1);
            Path source = library.resolve(from + ".json");
            byte[] before = Files.readAllBytes(source);
            var env = new ImportEnvironment("1.21.5", loaders[i], Set.of(), 32, 16, KNOWN.availableValues());
            var comparison = files.compare(from, env);
            var selected = comparison.differences().stream().filter(OptionDiff::defaultSelected).toList();
            assertEquals(71, comparison.differences().size());
            assertEquals(2, comparison.differences().stream().filter(d -> d.status() == CHANGED).count());
            assertEquals(List.of("soundCategory_music"), selected.stream().map(d -> d.path().getFirst()).toList());

            var result = ImportService.apply(files, from, new ImportPlan(comparison, selected), env);
            assertTrue(result.successful(), result::detail);
            String expected = options.toString().replace("soundCategory_music:1.0", "soundCategory_music:0.25");
            assertEquals(expected, Files.readString(target));
            assertEquals(options.toString(), Files.readString(result.backup().resolve("options.txt")));
            var restarted = new ProfileFiles(library, game);
            String to = "hop" + i;
            restarted.save(to);
            var exported = restarted.load(to);
            assertEquals(71, exported.all.size());
            assertEquals(Integer.toString(8 + i * 2), exported.video.get("renderDistance"));
            assertEquals("0.25", exported.audio.get("soundCategory_music"));

            var plan = restarted.lastImport(env).plan();
            assertNotNull(plan);
            assertFalse(plan.conflict());
            var undo = ImportService.restore(restarted, plan, false, env);
            assertTrue(undo.successful(), undo::detail);
            assertEquals(expected, Files.readString(undo.backup().resolve("options.txt")));
            assertEquals(options.toString(), Files.readString(target));
            assertNull(restarted.lastImport(env).plan());
            assertEquals(loaders[i], Files.readString(marker));
            assertArrayEquals(before, Files.readAllBytes(source));
        }
    }
}
