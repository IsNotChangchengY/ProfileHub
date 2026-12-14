package org.profilehub.file;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.junit.jupiter.api.condition.DisabledOnOs;
import org.junit.jupiter.api.condition.OS;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

class ProfileFilesTest {
    @TempDir
    Path temp;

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
        to.delete("我的配置");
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
        assertThrows(IOException.class, () -> files.delete("directory"));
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
            assertThrows(IOException.class, () -> files.delete(name));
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
        assertThrows(IOException.class, () -> files.delete("example"));
        assertEquals("{}", Files.readString(outside));
    }
}
