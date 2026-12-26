package org.profilehub.file;

import com.google.gson.JsonParser;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

class CrossInstanceTest {
    @TempDir
    Path temp;

    // 独立列出 1.0 的键，避免生产白名单缩减时测试数据跟着缩减。
    private static final String[] KEYS = """
            lang fov fovEffectScale gamma renderDistance simulationDistance entityDistanceScaling graphicsMode ao
            particles maxFps enableVsync fullscreen guiScale entityShadows renderClouds forceUnicodeFont bobView
            biomeBlendRadius mipmapLevels screenEffectScale darknessEffectScale darkMojangStudiosBackground
            hideLightningFlashes prioritizeChunkUpdates showAutosaveIndicator soundDevice soundCategory_master
            soundCategory_music soundCategory_record soundCategory_weather soundCategory_block soundCategory_hostile
            soundCategory_neutral soundCategory_player soundCategory_ambient soundCategory_voice showSubtitles
            directionalAudio narrator autoJump autoSuggestions chatColors chatLinks chatLinksPrompt chatVisibility
            chatOpacity chatLineSpacing chatHeightFocused chatHeightUnfocused chatScale chatWidth chatDelay
            textBackgroundOpacity backgroundForChatOnly hideServerAddress reducedDebugInfo mouseSensitivity
            mouseWheelSensitivity discrete_mouse_scroll rawMouseInput invertYMouse touchscreen toggleCrouch
            toggleSprint highContrast glintSpeed glintStrength damageTiltStrength notificationDisplayTime operatorItemsTab
            """.strip().split("\\s+");
    private static final List<String> MODS = List.of("sodium-options.json", "sodium-extra-options.json", "modmenu.json");

    private String local(String id) {
        return "key_key.jump:key.keyboard." + id + "\nresourcePacks:[\"file/" + id + "\"]\nincompatibleResourcePacks:[]\n";
    }

    private String settings(String id) {
        var lines = new StringBuilder();
        for (String key : KEYS) {
            // 文件层使用不同的标识值，不模拟游戏的数值范围。
            lines.append(key).append(":\"").append(id).append(": ").append(key).append("\"\n");
        }
        return lines.toString();
    }

    @ParameterizedTest
    @ValueSource(strings = {"fngf", "fgnf"})
    void transfersAllSectionsAcrossThreeIsolatedDirectories(String order) throws IOException {
        Path root = temp.resolve("ProfileHub");
        List<String> ids = List.of("f", "n", "g");
        for (String id : ids) {
            Path game = temp.resolve(id);
            Path config = Files.createDirectories(game.resolve("config"));
            Files.writeString(game.resolve("options.txt"), local(id) + settings(id));
            Files.writeString(config.resolve("profilehub_init"), id);
            Files.writeString(config.resolve("other.json"), id);
            for (String mod : MODS) {
                Files.writeString(config.resolve(mod), "{\"origin\":\"" + id + mod + "\"}");
            }
            new ProfileFiles(root, game).save(id);
        }

        for (int i = 0; i < 3; i++) {
            String from = order.substring(i, i + 1);
            String to = order.substring(i + 1, i + 2);
            Path shared = root.resolve(from + ".json");
            byte[] before = Files.readAllBytes(shared);
            Path game = temp.resolve(to);
            var files = new ProfileFiles(root, game);
            var profile = files.load(from);
            assertEquals(71, profile.all.size());
            assertEquals(List.of(25, 13, 1, 32), List.of(profile.video.size(), profile.audio.size(),
                    profile.language.size(), profile.accessibility.size()));
            files.apply(profile);
            assertEquals(local(to) + settings(from), Files.readString(game.resolve("options.txt")));
            new ProfileFiles(root, game).save("copy");
            assertArrayEquals(before, Files.readAllBytes(root.resolve("copy.json")));
            assertArrayEquals(before, Files.readAllBytes(shared));
        }
        for (String id : ids) {
            Path config = temp.resolve(id).resolve("config");
            assertEquals(id, Files.readString(config.resolve("profilehub_init")));
            assertEquals(id, Files.readString(config.resolve("other.json")));
        }
    }

    @Test
    void missingModFilesAreEmptyOnExportAndNonemptySectionsReplaceWholeFiles() throws IOException {
        var files = new ProfileFiles(temp, temp);
        Files.writeString(temp.resolve("options.txt"), "lang:en_us");
        files.save("空白 + (2)");
        var empty = files.load("空白 + (2)");
        assertTrue(empty.sodium.isEmpty() && empty.sodiumExtra.isEmpty() && empty.modmenu.isEmpty());
        Path config = Files.createDirectory(temp.resolve("config"));
        Path target = Files.writeString(config.resolve("sodium-options.json"), "{\"local\":true}");
        Files.writeString(temp.resolve("mods.json"), "{\"sodium\":{\"new\":true},\"modmenu\":{\"hidden_mods\":[]}}");
        files.apply(files.load("mods"));
        assertEquals(JsonParser.parseString("{\"new\":true}"), JsonParser.parseString(Files.readString(target)));
        assertTrue(Files.isRegularFile(config.resolve("modmenu.json")));
        assertFalse(Files.exists(config.resolve("sodium-extra-options.json")));
        files.save("空白 + (2)");
        assertTrue(files.load("空白 + (2)").sodium.has("new"));
        assertThrows(IOException.class, () -> files.delete("missing", "invalid"));
    }
}
