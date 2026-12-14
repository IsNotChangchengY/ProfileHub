package org.profilehub.client;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;

import static org.junit.jupiter.api.Assertions.*;

class FirstRunGuideTest {
    @TempDir
    Path game;

    private static void expectNoGuide(FirstRunGuide guide, boolean ready, int ticks) {
        for (int i = 0; i < ticks; i++) {
            guide.tick(ready, () -> fail("Unexpected guide"));
        }
    }

    private static void showOnce(Path instance) {
        var guide = new FirstRunGuide(instance);
        Path marker = instance.resolve("config/profilehub_init");
        expectNoGuide(guide, true, 39);
        guide.tick(true, () -> {
            assertFalse(Files.exists(marker));
            return true;
        });
        assertTrue(Files.isRegularFile(marker));
        expectNoGuide(guide, true, 80);
    }

    @Test
    void requiresConsecutiveReadyTicksAndDoesNotMarkDuringLoading() {
        var guide = new FirstRunGuide(game);
        expectNoGuide(guide, false, 200);
        expectNoGuide(guide, true, 39);
        expectNoGuide(guide, false, 1);
        expectNoGuide(guide, true, 39);
        assertFalse(Files.exists(game.resolve("config")));

        guide.tick(true, () -> true);
        assertTrue(Files.isRegularFile(game.resolve("config/profilehub_init")));
        expectNoGuide(guide, false, 1);
        expectNoGuide(guide, true, 80);
    }

    @Test
    void remembersSkipAcrossLaunchesButNotAcrossInstances() throws IOException {
        Path first = Files.createDirectory(game.resolve("A"));
        Path second = Files.createDirectory(game.resolve("B"));
        showOnce(first);
        assertEquals(0, Files.size(first.resolve("config/profilehub_init")));
        assertFalse(Files.exists(second.resolve("config")));
        expectNoGuide(new FirstRunGuide(first), true, 80);
        showOnce(second);
        expectNoGuide(new FirstRunGuide(second), true, 80);
    }

    @Test
    void respectsExistingMarkerWithoutRewritingIt() throws IOException {
        Path config = Files.createDirectory(game.resolve("config"));
        Path marker = Files.writeString(config.resolve("profilehub_init"), "legacy");
        expectNoGuide(new FirstRunGuide(game), true, 80);
        assertEquals("legacy", Files.readString(marker));
    }

    @Test
    void interceptedScreenDoesNotConsumeNextLaunch() {
        var guide = new FirstRunGuide(game);
        expectNoGuide(guide, true, 39);
        guide.tick(true, () -> false);
        expectNoGuide(guide, true, 80);
        assertFalse(Files.exists(game.resolve("config")));
        showOnce(game);
    }

    @Test
    void failedMarkerWriteDoesNotRepeatUntilNextLaunch() throws IOException {
        Path blocked = Files.writeString(game.resolve("config"), "keep");
        var guide = new FirstRunGuide(game);
        expectNoGuide(guide, true, 39);
        boolean[] opened = {false};
        guide.tick(true, () -> opened[0] = true);
        assertTrue(opened[0]);
        assertEquals("keep", Files.readString(blocked));
        Files.delete(blocked);
        expectNoGuide(guide, true, 80);
        showOnce(game);
    }
}
