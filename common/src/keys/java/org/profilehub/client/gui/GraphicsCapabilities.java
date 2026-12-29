package org.profilehub.client.gui;

import net.minecraft.client.Minecraft;

import java.util.Map;
import java.util.Set;

final class GraphicsCapabilities {
    private GraphicsCapabilities() {}

    static void capture(Minecraft client, Map<String, Set<String>> values) {
        var gpu = client.getGpuWarnlistManager();
        values.put("graphicsMode", gpu.hasWarnings() || gpu.isSkippingFabulous()
                ? Set.of("0", "1") : Set.of("0", "1", "2"));
    }
}
