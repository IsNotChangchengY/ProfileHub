package org.profilehub.file;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.DisabledOnOs;
import org.junit.jupiter.api.condition.OS;
import org.junit.jupiter.api.io.TempDir;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

class ProfileFailureTest {
    @TempDir
    Path temp;

    @Test
    void rejectsEmptyOrUnusableProfilesEvenIfTheFileChangedAfterOpening() throws IOException {
        var files = new ProfileFiles(temp, temp);
        Path options = Files.writeString(temp.resolve("options.txt"), "lang:en_us");
        Path profile = Files.writeString(temp.resolve("Test.json"), "{\"language\":{\"lang\":\"zh_cn\"}}");
        assertEquals("zh_cn", files.load("Test").language.get("lang"));
        for (String invalid : List.of("", "null", "{}", "{\"audio\":{}}", "{\"video\":{\"key_key.jump\":\"a\"}}",
                "{\"language\":{\"lang\":[\"zh_cn\"]}}", "{language:{lang:zh_cn}}", "{\"video\":")) {
            Files.writeString(profile, invalid);
            assertThrows(IOException.class, () -> files.load("Test"), invalid);
            assertEquals("lang:en_us", Files.readString(options));
        }
    }

    @Test
    void malformedOptionalFileCannotSilentlyEraseASavedSection() throws IOException {
        var files = new ProfileFiles(temp, temp);
        Files.writeString(temp.resolve("options.txt"), "lang:en_us");
        Path config = Files.createDirectory(temp.resolve("config"));
        Path mod = Files.writeString(config.resolve("sodium-options.json"), "{\"quality\":true}");
        files.save("Test");
        Path saved = temp.resolve("Test.json");
        byte[] original = Files.readAllBytes(saved);
        for (String invalid : List.of("{", "[]", "null", "")) {
            Files.writeString(mod, invalid);
            assertThrows(IOException.class, () -> files.save("Test"));
            assertArrayEquals(original, Files.readAllBytes(saved));
        }
    }

    @Test
    void emptyOptionsCannotReplaceAWorkingProfile() throws IOException {
        var files = new ProfileFiles(temp, temp);
        Path options = Files.writeString(temp.resolve("options.txt"), "lang:en_us");
        files.save("Test");
        Files.writeString(options, "");
        assertThrows(IOException.class, () -> files.save("Test"));
        assertEquals("en_us", files.load("Test").language.get("lang"));
    }

    @Test
    void checksAllDestinationsBeforeChangingOptionsOrEarlierMods() throws IOException {
        var files = new ProfileFiles(temp, temp);
        Path options = Files.writeString(temp.resolve("options.txt"), "lang:en_us");
        Files.writeString(temp.resolve("Test.json"), """
                {"language":{"lang":"zh_cn"},"sodium":{"new":true},"modmenu":{"compact_list":true}}
                """);
        var profile = files.load("Test");
        Path config = Files.writeString(temp.resolve("config"), "blocked");
        assertThrows(IOException.class, () -> files.apply(profile));
        assertEquals("lang:en_us", Files.readString(options));
        Files.delete(config);
        Files.createDirectory(config);
        Path first = Files.writeString(config.resolve("sodium-options.json"), "{\"local\":true}");
        Files.createDirectory(config.resolve("modmenu.json"));
        assertThrows(IOException.class, () -> files.apply(profile));
        assertEquals("lang:en_us", Files.readString(options));
        assertEquals("{\"local\":true}", Files.readString(first));
    }

    @Test
    @DisabledOnOs(OS.WINDOWS)
    void cannotWriteThroughLinksIntoAnotherInstance() throws IOException {
        var files = new ProfileFiles(temp, temp);
        Path other = Files.writeString(temp.resolve("other.txt"), "lang:en_us");
        Path options = Files.createSymbolicLink(temp.resolve("options.txt"), other);
        Files.writeString(temp.resolve("Test.json"), "{\"language\":{\"lang\":\"zh_cn\"}}");
        assertThrows(IOException.class, () -> files.apply(files.load("Test")));
        assertEquals("lang:en_us", Files.readString(other));
        Files.delete(options);
        Files.writeString(options, "lang:en_us");
        Path config = Files.createDirectory(temp.resolve("config"));
        Files.createSymbolicLink(config.resolve("modmenu.json"), other);
        Files.writeString(temp.resolve("Test.json"), "{\"modmenu\":{\"compact_list\":true}}");
        assertThrows(IOException.class, () -> files.apply(files.load("Test")));
        assertEquals("lang:en_us", Files.readString(other));
    }
}
