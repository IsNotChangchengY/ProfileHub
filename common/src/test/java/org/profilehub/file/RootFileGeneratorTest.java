package org.profilehub.file;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;

import static org.junit.jupiter.api.Assertions.*;

class RootFileGeneratorTest {
    @Test
    void createsSharedDirectoryWithoutReplacingProfiles(@TempDir Path home) throws IOException {
        assertEquals(Path.of(System.getProperty("user.home"), "ProfileHub"), RootFileGenerator.ROOT_PATH);
        Path root = home.resolve("ProfileHub");
        RootFileGenerator.createRootDirectory(root);
        Path saved = Files.writeString(root.resolve("示例.json"), "{}");
        RootFileGenerator.createRootDirectory(root);
        assertEquals("{}", Files.readString(saved));
        assertFalse(Files.exists(root.resolve("profilehub_init")));
    }
}
