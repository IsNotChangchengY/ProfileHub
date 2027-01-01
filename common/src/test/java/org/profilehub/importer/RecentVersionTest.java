package org.profilehub.importer;

import org.junit.jupiter.api.io.TempDir;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.profilehub.file.ProfileFiles;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Map;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.*;
import static org.profilehub.importer.SkipReason.*;

/** 新增的同名选项、模组文件或已知模组版本不能自行扩大写入范围。 */
class RecentVersionTest {
    @TempDir Path temp;

    @ParameterizedTest
    @CsvSource({"1.21.8,4440,fabric", "1.21.8,4440,forge", "1.21.8,4440,neoforge",
            "1.21.11,4671,fabric", "1.21.11,4671,forge", "1.21.11,4671,neoforge",
            "26.1.2,4790,fabric", "26.1.2,4790,forge", "26.1.2,4790,neoforge",
            "26.2,4903,fabric", "26.2,4903,forge", "26.2,4903,neoforge",
            "26.3,5023,fabric", "26.3,5023,forge", "26.3,5023,neoforge"})
    void onlySelectedVanillaLeavesChange(String mc, String version, String loader) throws IOException {
        var env = new ImportEnvironment(mc, loader, Set.of("sodium"), 16, 12, Map.of(),
                Map.of("sodium", "0.6.13+mc1.21.5"), 4);
        Path library = Files.createDirectory(temp.resolve("home"));
        Path game = Files.createDirectory(temp.resolve("game"));
        Path config = Files.createDirectory(game.resolve("config"));
        String json = """
                {"performance":{"chunk_builder_threads":0,"keep":true}}""";
        Path sodium = Files.writeString(config.resolve("sodium-options.json"), json);
        String original = "version:" + version + "\nautoJump:true\ncloudRange:128\nshowNowPlayingToast:false\n"
                + "musicFrequency:\"DEFAULT\"\nkey_key.quickActions:key.keyboard.g\n";
        if (!mc.equals("1.21.8")) {
            original += "graphicsMode:1\ngraphicsPreset:\"custom\"\nsoundCategory_ui:0.8\n";
        }
        if (mc.equals("26.2") || mc.equals("26.3")) {
            original += "touchscreen:false\n";
        }
        if (mc.equals("26.3")) {
            original += "rawMouseInput:true\n";
        }
        if (mc.startsWith("26.")) {
            original += "preferredGraphicsBackend:\"default\"\nexclusiveFullscreen:false\n";
        }
        Path options = Files.writeString(game.resolve("options.txt"), original);
        Files.writeString(library.resolve("input.json"), """
                {"video":{"cloudRange":"64"},"audio":{"musicFrequency":"OFF"},
                 "accessibility":{"showNowPlayingToast":"true","key_key.quickActions":"key.keyboard.j","autoJump":"false"},
                 "sodium":{"performance":{"chunk_builder_threads":2}}}""");
        var files = new ProfileFiles(library, game, () -> mc);
        files.save("before");
        assertEquals(Map.of("autoJump", "true"), files.load("before").all);
        var preview = files.compare("input", env);
        var changes = preview.differences().stream().filter(d -> d.status() == DiffStatus.CHANGED).toList();
        assertEquals(List.of(List.of("autoJump")), changes.stream().map(OptionDiff::path).toList());
        assertEquals(List.of(UNKNOWN_KEY, UNKNOWN_KEY, UNKNOWN_KEY, PROTECTED_KEY, UNVERIFIED_VERSION),
                preview.differences().stream().filter(d -> d.status() == DiffStatus.UNSUPPORTED)
                        .map(OptionDiff::skipReason).toList());
        assertThrows(IllegalArgumentException.class, () -> new ImportPlan(preview, preview.differences()));
        var result = ImportService.apply(files, "input", new ImportPlan(preview, changes), env);
        assertTrue(result.successful(), result::detail);
        assertEquals(original.replace("autoJump:true", "autoJump:false"), Files.readString(options));
        assertEquals(original, Files.readString(result.backup().resolve("options.txt")));
        assertFalse(Files.exists(result.backup().resolve("config")));
        assertEquals(json, Files.readString(sodium));
    }
}
