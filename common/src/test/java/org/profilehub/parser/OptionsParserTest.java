package org.profilehub.parser;

import com.google.gson.JsonParser;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;

class OptionsParserTest {
    @TempDir
    Path temp;

    // 由 legacy-fabric 的 OptionsParser 从模拟实例导出，独立于当前写入器。
    private Path legacyProfile() throws IOException {
        Path profile = temp.resolve("旧配置.json");
        try (var input = getClass().getResourceAsStream("/profile-1.0.json")) {
            assertNotNull(input);
            Files.copy(input, profile);
        }
        return profile;
    }

    @Test
    void roundTripsLegacyJsonWithAllSevenSections() throws IOException {
        Path original = legacyProfile();
        var profile = OptionsParser.loadFromJson(original);
        assertEquals(Map.of("renderDistance", "12", "enableVsync", "true"), profile.video);
        assertEquals(Map.of("soundCategory_music", "0.1", "soundDevice", "扬声器: USB"), profile.audio);
        assertEquals(Map.of("lang", "zh_cn"), profile.language);
        assertEquals(Map.of("mouseSensitivity", "0.35", "autoJump", "false"), profile.accessibility);
        assertEquals(7, profile.all.size());

        Path saved = temp.resolve("另存.json");
        OptionsParser.saveToJson(profile, saved);
        assertEquals(JsonParser.parseString(Files.readString(original)), JsonParser.parseString(Files.readString(saved)));
        assertSameSettings(profile, OptionsParser.loadFromJson(saved));
    }

    @Test
    void exportsOnlyWhitelistedSettingsAndSplitsAtFirstColon() throws IOException {
        Path options = Files.writeString(temp.resolve("options.txt"), """
                # 本地设置
                version:4325
                renderDistance:12
                soundDevice:扬声器: USB
                lang:zh_cn
                autoJump:false
                key_key.jump:key.keyboard.j
                resourcePacks:["vanilla","file/source.zip"]
                incompatibleResourcePacks:[]
                lastServer:localhost:25565
                mod:unknown
                无分隔符
                """);
        var parsed = OptionsParser.parse(options);
        assertEquals(Map.of("renderDistance", "12"), parsed.video);
        assertEquals(Map.of("soundDevice", "扬声器: USB"), parsed.audio);
        assertEquals(Map.of("lang", "zh_cn"), parsed.language);
        assertEquals(Map.of("autoJump", "false"), parsed.accessibility);
        assertEquals(4, parsed.all.size());
        Path saved = temp.resolve("export.json");
        OptionsParser.saveToJson(parsed, saved);
        assertSameSettings(parsed, OptionsParser.loadFromJson(saved));
    }

    @Test
    void appliesLegacyProfileToAnotherInstanceAndPreservesLocalLines() throws IOException {
        var profile = OptionsParser.loadFromJson(legacyProfile());
        Path instance = Files.createDirectory(temp.resolve("target"));
        Path config = Files.createDirectory(instance.resolve("config"));
        Path options = Files.write(instance.resolve("options.txt"), List.of(
                "# 本地设置", "renderDistance:8", "lang:en_us", "key_key.jump:key.keyboard.space",
                "resourcePacks:[\"vanilla\",\"file/pack.zip\"]", "incompatibleResourcePacks:[]",
                "", "  mod:keep:me  ", "无分隔符", "lastServer:localhost:25565"));

        OptionsParser.applyToOptions(profile, options);

        assertEquals(List.of(
                "# 本地设置", "renderDistance:12", "lang:zh_cn", "key_key.jump:key.keyboard.space",
                "resourcePacks:[\"vanilla\",\"file/pack.zip\"]", "incompatibleResourcePacks:[]",
                "", "  mod:keep:me  ", "无分隔符", "lastServer:localhost:25565",
                "enableVsync:true", "soundCategory_music:0.1", "soundDevice:\"扬声器: USB\"",
                "mouseSensitivity:0.35", "autoJump:false"), Files.readAllLines(options));
        assertEquals(profile.sodium, JsonParser.parseString(Files.readString(config.resolve("sodium-options.json"))));
        assertEquals(profile.sodiumExtra, JsonParser.parseString(Files.readString(config.resolve("sodium-extra-options.json"))));
        assertEquals(profile.modmenu, JsonParser.parseString(Files.readString(config.resolve("modmenu.json"))));
        String device = OptionsParser.parse(options).audio.get("soundDevice");
        assertEquals(profile.audio.get("soundDevice"), JsonParser.parseString(device).getAsString());
    }

    @Test
    void encodesLegacySoundDeviceOnceAndPreservesAlreadyQuotedValues() throws IOException {
        Path options = Files.writeString(temp.resolve("options.txt"), "soundDevice:\"\"\n");
        var profile = OptionsParser.parse(options);
        for (String device : List.of("", "USB: \"Headset\" \\ Out", "扬声器: USB")) {
            profile.all.put("soundDevice", device);
            OptionsParser.applyToOptions(profile, options);
            String encoded = OptionsParser.parse(options).audio.get("soundDevice");
            assertEquals(device, JsonParser.parseString(encoded).getAsString());
            OptionsParser.applyToOptions(OptionsParser.parse(options), options);
            assertEquals(encoded, OptionsParser.parse(options).audio.get("soundDevice"));
        }
    }

    @Test
    void omittedCategoriesLeaveOtherSettingsAndModFilesAlone() throws IOException {
        Path sample = Files.writeString(temp.resolve("Sample.json"), """
                {"video":{"renderDistance":"12"},"language":{"lang":"zh_cn"}}
                """);
        Path config = Files.createDirectory(temp.resolve("config"));
        String local = "{ \"quality\": { \"local\": true } }";
        Path sodium = Files.writeString(config.resolve("sodium-options.json"), local);
        Path options = Files.write(temp.resolve("options.txt"), List.of("lang:en_us", "renderDistance:8", "guiScale:2"));
        var profile = OptionsParser.loadFromJson(sample);

        OptionsParser.applyToOptions(profile, options);

        assertEquals(List.of("lang:zh_cn", "renderDistance:12", "guiScale:2"), Files.readAllLines(options));
        assertEquals(local, Files.readString(sodium));
        assertFalse(Files.exists(config.resolve("sodium-extra-options.json")));
        assertFalse(Files.exists(config.resolve("modmenu.json")));
    }

    @Test
    void editedProfilesCannotReplaceOrAppendLocalOptions() throws IOException {
        Path profile = Files.writeString(temp.resolve("edited.json"), """
                {
                  "language": {"lang":"zh_cn", "key_key.jump":"key.keyboard.j"},
                  "video": {"resourcePacks":"[]", "incompatibleResourcePacks":"[]",
                            "lastServer":"other", "custom":"overwritten", "unknown":"new"}
                }
                """);
        String local = """
                key_key.jump:key.keyboard.space
                resourcePacks:["file/local.zip"]
                incompatibleResourcePacks:["file/old.zip"]
                lastServer:localhost:25565
                custom:keep
                """;
        Path options = Files.writeString(temp.resolve("options.txt"), local + "lang:en_us\n");

        OptionsParser.applyToOptions(OptionsParser.loadFromJson(profile), options);

        assertEquals(local + "lang:zh_cn\n", Files.readString(options));
    }

    @Test
    void multilineValuesFailBeforeAnyChanges() throws IOException {
        Path profile = Files.writeString(temp.resolve("edited.json"), """
                {"language":{"lang":"zh_cn"},"audio":{"soundDevice":"USB\\nkey_key.jump:key.keyboard.j"}}
                """);
        String original = "lang:en_us\nsoundDevice:\n";
        Path options = Files.writeString(temp.resolve("options.txt"), original);
        var parsed = OptionsParser.loadFromJson(profile);

        assertThrows(IOException.class, () -> OptionsParser.applyToOptions(parsed, options));
        assertEquals(original, Files.readString(options));
    }

    @Test
    void preservesMixedLineEndingsAndMissingFinalNewlineWhenAppending() throws IOException {
        Path sample = Files.writeString(temp.resolve("Sample.json"), """
                {"video":{"renderDistance":"12"},"language":{"lang":"zh_cn"}}
                """);
        String local = "# 首行\r\n\r\nkey_key.jump:key.keyboard.space\n  local:value  \r";
        Path options = Files.writeString(temp.resolve("options.txt"), local + "lang:en_us");
        var profile = OptionsParser.loadFromJson(sample);

        OptionsParser.applyToOptions(profile, options);
        OptionsParser.applyToOptions(profile, options);

        assertEquals(local + "lang:zh_cn\r\nrenderDistance:12", Files.readString(options));
    }

    @Test
    void missingOptionsYieldsEmptyExportAndFailsBeforeModWrites() throws IOException {
        Path options = temp.resolve("options.txt");
        Path config = Files.createDirectory(temp.resolve("config"));
        assertTrue(OptionsParser.parse(options).all.isEmpty());
        var profile = OptionsParser.loadFromJson(legacyProfile());
        assertThrows(IOException.class, () -> OptionsParser.applyToOptions(profile, options));
        assertFalse(Files.exists(options));
        assertFalse(Files.exists(config.resolve("sodium-options.json")));
    }

    private static void assertSameSettings(OptionsParser.Result expected, OptionsParser.Result actual) {
        assertEquals(expected.all, actual.all);
        assertEquals(expected.video, actual.video);
        assertEquals(expected.audio, actual.audio);
        assertEquals(expected.language, actual.language);
        assertEquals(expected.accessibility, actual.accessibility);
        assertEquals(expected.sodium, actual.sodium);
        assertEquals(expected.sodiumExtra, actual.sodiumExtra);
        assertEquals(expected.modmenu, actual.modmenu);
    }
}
