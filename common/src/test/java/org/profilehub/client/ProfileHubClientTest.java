package org.profilehub.client;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.nio.file.Path;
import java.util.HashSet;
import java.util.concurrent.atomic.AtomicInteger;

import static org.junit.jupiter.api.Assertions.*;

class ProfileHubClientTest {
    @Test
    void registersOnceAndKeepsTheOriginalPlatformLookup(@TempDir Path game) {
        var mods = new HashSet<String>();
        var registrations = new AtomicInteger();
        ProfileHubClient.initialize(game, "fabric", mods::contains, id -> "test", registrations::incrementAndGet);
        var profiles = ProfileHubClient.profiles();
        assertNotNull(profiles);
        assertEquals(1, registrations.get());
        assertFalse(ProfileHubClient.isModLoaded("sodium"));

        ProfileHubClient.initialize(game.resolve("other"), "forge", id -> true, id -> "", registrations::incrementAndGet);
        assertEquals("fabric", ProfileHubClient.loader());
        assertEquals(1, registrations.get());
        assertSame(profiles, ProfileHubClient.profiles());
        mods.add("sodium");
        assertTrue(ProfileHubClient.isModLoaded("sodium"));
        assertEquals("test", ProfileHubClient.modVersion("sodium"));
        assertFalse(ProfileHubClient.isModLoaded("modmenu"));
    }
}
