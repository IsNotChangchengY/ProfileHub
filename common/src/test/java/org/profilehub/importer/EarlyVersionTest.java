package org.profilehub.importer;

import org.junit.jupiter.api.io.TempDir;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.ValueSource;
import org.profilehub.file.ProfileFiles;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Map;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.*;
import static org.profilehub.importer.SkipReason.*;

class EarlyVersionTest {
    @TempDir Path temp;

    private static ImportEnvironment environment(String mc, String loader) {
        var mods = Map.of("modmenu", "14.0.2", "sodium", "0.6.13+mc1.21.5",
                loader.equals("fabric") ? "sodium-extra" : "sodium_extra", "0.6.3+mc1.21.5");
        return new ImportEnvironment(mc, loader, mods.keySet(), 16, 12,
                Map.of("lang", Set.of("en_us")), mods, 4);
    }

    @ParameterizedTest
    @CsvSource({"1.21.1,3955,fabric", "1.21.1,3955,forge", "1.21.1,3955,neoforge",
            "1.21.4,4189,fabric", "1.21.4,4189,forge", "1.21.4,4189,neoforge",
            "1.21.8,4440,fabric", "1.21.8,4440,forge", "1.21.8,4440,neoforge",
            "1.21.11,4671,fabric", "1.21.11,4671,forge", "1.21.11,4671,neoforge",
            "26.1.2,4790,fabric", "26.1.2,4790,forge", "26.1.2,4790,neoforge",
            "26.2,4903,fabric", "26.2,4903,forge", "26.2,4903,neoforge",
            "26.3,5023,fabric", "26.3,5023,forge", "26.3,5023,neoforge",
            "1.21,3953,fabric", "1.21.2,4080,fabric", "1.21.3,4082,fabric"})
    void matchesClientSampleAndRejectsMismatchedData(String mc, String data, String loader) throws IOException {
        var env = environment(mc, loader);
        assertTrue(env.knownTarget());
        assertFalse(environment(mc + "-pre1", loader).knownTarget());
        assertFalse(environment(mc, "other").knownTarget());
        for (var adapter : ModAdapter.values()) {
            assertFalse(adapter.supported(env), adapter.name());
        }
        Path game = Files.createDirectory(temp.resolve("game"));
        Path options = game.resolve("options.txt");
        String directory = switch (mc) {
            case "1.21.8", "1.21.11", "26.3" -> "/recent/";
            case "26.1.2", "26.2" -> "/modern/";
            default -> "/early/";
        };
        try (var sample = getClass().getResourceAsStream(directory + mc + ".txt")) {
            Files.copy(sample, options);
        }
        var original = Files.readString(options);
        assertTrue(original.startsWith("version:" + data + "\n"));
        var files = new ProfileFiles(temp.resolve("library"), game, () -> mc);
        files.save("export");
        var exported = files.load("export");
        int count = switch (mc) {
            case "1.21.11", "26.1.2" -> 70;
            case "26.2" -> 69;
            case "26.3" -> 68;
            default -> 71;
        };
        assertEquals(count, exported.all.size());
        original.lines().skip(1).forEach(line -> {
            String[] pair = line.split(":", 2);
            assertEquals(pair[1], exported.all.get(pair[0]), pair[0]);
        });
        assertThrows(IOException.class, () -> files.apply(exported));
        var desired = original.replaceFirst("autoJump:(true|false)", "autoJump:" + original.contains("autoJump:false"));
        Files.writeString(options, desired);
        var preview = files.compare("export", env);
        assertTrue(preview.sourceVersion().isEmpty());
        assertEquals(1, preview.differences().stream().filter(OptionDiff::defaultSelected).count());
        for (String header : List.of("version:4325", "version:" + data + "\nversion:" + data, "version:unknown")) {
            Files.writeString(options, desired.replace("version:" + data, header));
            assertFalse(files.compare("export", env).hasChanges());
        }
        assertFalse(Files.exists(game.resolve("profilehub")));
    }

    @ParameterizedTest
    @ValueSource(strings = {"{\"video\":{\"gamma\":\"0.1\"}", "{\"video\":{\"gamma\":\"0.1\"}}{}",
            "{\"video\":{\"gamma\":\"0.1\"},\"x\":TRUE}", "{\"x\":\"unescaped\nnewline\"}",
            "{\"video\":{/*comment*/\"gamma\":\"0.1\"}}", "{\"video\":{\"gamma\":NaN}}"})
    void strictReadRejectsWholeDamagedSource(String text) throws IOException {
        var options = Files.writeString(temp.resolve("options.txt"), "gamma:0.5\n");
        var file = Files.writeString(temp.resolve("broken.json"), text);
        var result = ProfileComparator.compare(file, options, environment("1.21.1", "fabric"));
        assertEquals(Comparison.FileError.INVALID_PROFILE, result.error());
        assertTrue(result.differences().isEmpty());
        assertThrows(IOException.class, () -> new ProfileFiles(temp, temp).load("broken"));
        assertEquals(text, Files.readString(file));
        assertEquals("gamma:0.5\n", Files.readString(options));
    }

    @ParameterizedTest
    @ValueSource(strings = {"1.21", "1.21.2", "1.21.3"})
    void fabricOnlyTargetsCannotBeUsedOnOtherLoaders(String mc) {
        assertFalse(environment(mc, "forge").knownTarget());
        assertFalse(environment(mc, "neoforge").knownTarget());
    }

    @ParameterizedTest
    @ValueSource(strings = {"1.21", "1.21.1", "1.21.2", "1.21.3", "1.21.4", "1.21.8", "1.21.11", "26.1.2", "26.2", "26.3"})
    void duplicateAndInvalidLeavesCannotBeSelected(String mc) throws IOException {
        var options = Files.writeString(temp.resolve("options.txt"), "gamma:0.5\nautoJump:true\n");
        var file = Files.writeString(temp.resolve("bad.json"), """
                {"video":{"gamma":"0.1","gamma":"0.9"},"accessibility":{"autoJump":"TRUE"}}
                """);
        var result = ProfileComparator.compare(file, options, environment(mc, "fabric"));
        assertEquals(List.of(DUPLICATE_SOURCE, DUPLICATE_SOURCE, INVALID_VALUE),
                result.differences().stream().map(OptionDiff::skipReason).toList());
        assertThrows(IllegalArgumentException.class, () -> new ImportPlan(result, result.differences()));
    }
}
