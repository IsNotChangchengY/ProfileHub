package org.profilehub.file;

import com.google.gson.JsonParser;
import org.junit.jupiter.api.Test;
import org.profilehub.importer.ImportEnvironment;
import org.junit.jupiter.api.io.TempDir;
import org.junit.jupiter.api.condition.DisabledOnOs;
import org.junit.jupiter.api.condition.OS;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Map;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.*;

class ProfileFilesTest {
    @TempDir
    Path temp;

    @Test
    void savesAllLegacySectionsAfterRestartAndDeletesOnlyTheSelectedProfile() throws IOException {
        Path root = Files.createDirectory(temp.resolve("ProfileHub"));
        Path legacy = root.resolve("Legacy.json");
        try (var input = getClass().getResourceAsStream("/profile-1.0.json")) {
            assertNotNull(input);
            Files.copy(input, legacy);
        }
        var expected = JsonParser.parseString(Files.readString(legacy));
        Path game = Files.createDirectory(temp.resolve("game"));
        Path config = Files.createDirectory(game.resolve("config"));
        Path other = Files.writeString(config.resolve("other.json"), "{}");
        Path marker = Files.createFile(config.resolve("profilehub_init"));
        String local = "key_key.jump:key.keyboard.j\nresourcePacks:[\"vanilla\"]\n";
        Path options = Files.writeString(game.resolve("options.txt"), local + "lang:en_us\nrenderDistance:8\n");

        var files = new ProfileFiles(root, game);
        files.apply(files.load("Legacy"));
        var restarted = new ProfileFiles(root, game);
        restarted.save("Copy");
        var exported = expected.deepCopy().getAsJsonObject();
        exported.getAsJsonObject("audio").addProperty("soundDevice", "\"扬声器: USB\"");
        assertEquals(exported, JsonParser.parseString(Files.readString(root.resolve("Copy.json"))));
        assertTrue(Files.readString(options).startsWith(local));
        assertEquals("{}", Files.readString(other));
        assertTrue(Files.isRegularFile(marker));

        restarted.delete("Copy", restarted.sourceHash("Copy"));
        assertEquals(List.of("Legacy"), new ProfileFiles(root, game).listNames());
        assertEquals(expected, JsonParser.parseString(Files.readString(legacy)));
    }

    @Test
    void sharesProfilesButOnlyWritesToTheSelectedInstance() throws IOException {
        Path root = temp.resolve("ProfileHub");
        Path source = Files.createDirectory(temp.resolve("source"));
        Path target = Files.createDirectory(temp.resolve("target"));
        var from = new ProfileFiles(root, source);
        var to = new ProfileFiles(root, target);
        Path original = Files.writeString(source.resolve("options.txt"), "lang:zh_cn\nkey_key.jump:key.keyboard.j");
        Path local = Files.writeString(target.resolve("options.txt"), "lang:en_us\nkey_key.jump:key.keyboard.space");

        assertTrue(from.listNames().isEmpty());
        assertFalse(Files.exists(root));
        from.save("我的配置");
        assertEquals(List.of("我的配置"), to.listNames());
        to.apply(to.load("我的配置"));
        assertEquals("lang:zh_cn\nkey_key.jump:key.keyboard.space", Files.readString(local));
        assertEquals("lang:zh_cn\nkey_key.jump:key.keyboard.j", Files.readString(original));
        to.delete("我的配置", to.sourceHash("我的配置"));
        assertTrue(from.listNames().isEmpty());
    }

    @Test
    void listsOnlyProfilesAndRejectsMalformedJson() throws IOException {
        var files = new ProfileFiles(temp, temp);
        Files.writeString(temp.resolve("Z.json"), "{\"video\":");
        Files.writeString(temp.resolve("abc.json"), "{\"audio\":[]}");
        Files.writeString(temp.resolve("abc.txt"), "{}");
        Files.createDirectory(temp.resolve("directory.json"));

        assertEquals(List.of("abc", "Z"), files.listNames());
        assertThrows(IOException.class, () -> files.load("Z"));
        assertThrows(IOException.class, () -> files.load("abc"));
        assertThrows(IOException.class, () -> files.delete("directory", "invalid"));
        assertTrue(Files.isDirectory(temp.resolve("directory.json")));
    }

    @Test
    void missingOptionsDoesNotReplaceSavedProfile() throws IOException {
        Path saved = Files.writeString(temp.resolve("Sample.json"), "{\"language\":{\"lang\":\"zh_cn\"}}");
        var files = new ProfileFiles(temp, temp);
        var profile = files.load("Sample");
        assertThrows(IOException.class, () -> files.save("Sample"));
        assertThrows(IOException.class, () -> files.apply(profile));
        assertEquals("{\"language\":{\"lang\":\"zh_cn\"}}", Files.readString(saved));
        assertFalse(Files.exists(temp.resolve("options.txt")));
    }

    @Test
    void rejectsNamesOutsideTheProfileDirectory() throws IOException {
        var files = new ProfileFiles(Files.createDirectory(temp.resolve("ProfileHub")), temp);
        Path outside = Files.writeString(temp.resolve("outside.json"), "{}");
        Files.writeString(temp.resolve("options.txt"), "lang:zh_cn");
        for (String name : List.of("", " ", ".", "..", "../outside", "..\\outside", "C:outside",
                temp.resolve("outside").toString())) {
            assertThrows(IOException.class, () -> files.save(name));
            assertThrows(IOException.class, () -> files.load(name));
            assertThrows(IOException.class, () -> files.delete(name, "invalid"));
        }
        assertEquals("{}", Files.readString(outside));
    }

    @Test
    @DisabledOnOs(OS.WINDOWS) // Windows 创建符号链接可能需要额外权限。
    void ignoresLinksToOtherFiles() throws IOException {
        Path root = Files.createDirectory(temp.resolve("ProfileHub"));
        Path outside = Files.writeString(temp.resolve("outside.json"), "{}");
        Files.createSymbolicLink(root.resolve("example.json"), outside);
        Files.writeString(temp.resolve("options.txt"), "lang:zh_cn");
        var files = new ProfileFiles(root, temp);
        assertTrue(files.listNames().isEmpty());
        assertThrows(IOException.class, () -> files.save("example"));
        assertThrows(IOException.class, () -> files.load("example"));
        assertThrows(IOException.class, () -> files.delete("example", "invalid"));
        assertEquals("{}", Files.readString(outside));
    }

    @Test
    void deletionRequiresTheExactPreviewEvenWhenAnotherInstanceOnlyChangesWhitespace() throws IOException {
        Path game = Files.createDirectory(temp.resolve("game"));
        Files.writeString(game.resolve("options.txt"), "renderDistance:8");
        var files = new ProfileFiles(temp, game);
        var env = new ImportEnvironment("1.21.5", "forge", Set.of(), 32, 32, Map.of());
        Path shared = temp.resolve("shared.json");
        for (String content : List.of("{\"video\":{\"renderDistance\":\"12\"}}", "{", "{}")) {
            Files.writeString(shared, content);
            var preview = files.compare("shared", env);
            assertEquals(files.sourceHash("shared"), preview.sourceHash());
            Files.writeString(shared, content + " ");
            assertThrows(IOException.class, () -> files.delete("shared", preview.sourceHash()));
            assertEquals(content + " ", Files.readString(shared));
            files.delete("shared", files.compare("shared", env).sourceHash());
            assertFalse(Files.exists(shared));
        }
        var unreadable = files.compare("shared", env);
        Files.writeString(shared, "{}");
        assertThrows(IOException.class, () -> files.delete("shared", unreadable.sourceHash()));
        assertEquals("{}", Files.readString(shared));
    }

    @Test
    void libraryWritesCannotTargetInstanceSettingsOrBackupManifests() throws IOException {
        Path game = Files.createDirectory(temp.resolve("game"));
        Files.writeString(game.resolve("options.txt"), "renderDistance:8");
        for (String dir : List.of("config", "profilehub/backups/unverified")) {
            Path root = Files.createDirectories(game.resolve(dir));
            Path target = Files.writeString(root.resolve("manifest.json"), "PREPARING");
            var files = new ProfileFiles(root, game);
            String hash = new ProfileFiles(root, temp).sourceHash("manifest");
            assertThrows(IOException.class, () -> files.save("manifest"));
            assertThrows(IOException.class, () -> files.delete("manifest", hash));
            assertEquals("PREPARING", Files.readString(target));
        }
    }

    @Test
    @DisabledOnOs(OS.WINDOWS)
    void redirectedLibraryCannotWriteThroughALinkOrCreateDirectoriesBehindIt() throws IOException {
        Path game = Files.createDirectory(temp.resolve("game"));
        Files.writeString(game.resolve("options.txt"), "renderDistance:8");
        Path backup = Files.createDirectories(game.resolve("profilehub/backups/unverified"));
        Path target = Files.writeString(backup.resolve("manifest.json"), "WRITING");
        Path link = Files.createSymbolicLink(temp.resolve("ProfileHub"), backup);
        var files = new ProfileFiles(link, game);
        String hash = new ProfileFiles(backup, temp).sourceHash("manifest");
        assertThrows(IOException.class, () -> files.save("manifest"));
        assertThrows(IOException.class, () -> files.delete("manifest", hash));
        assertThrows(IOException.class, () -> new ProfileFiles(link.resolve("other"), game).save("x"));
        assertEquals("WRITING", Files.readString(target));
        assertFalse(Files.exists(backup.resolve("other")));
    }

    @Test
    @DisabledOnOs(OS.WINDOWS)
    void savingOverAHardLinkReplacesOnlyTheLibraryEntry() throws IOException {
        Path game = Files.createDirectory(temp.resolve("game"));
        Path library = Files.createDirectory(temp.resolve("ProfileHub"));
        Files.writeString(game.resolve("options.txt"), "renderDistance:8");
        Path backup = Files.writeString(game.resolve("original.json"), "PREPARING");
        Files.createLink(library.resolve("copy.json"), backup);
        var files = new ProfileFiles(library, game);
        files.save("copy");
        assertEquals("8", files.load("copy").video.get("renderDistance"));
        assertEquals("PREPARING", Files.readString(backup));
        try (var contents = Files.list(library)) {
            assertEquals(List.of(library.resolve("copy.json")), contents.toList());
        }
    }
}
