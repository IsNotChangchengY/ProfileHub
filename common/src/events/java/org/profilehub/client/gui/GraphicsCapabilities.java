package org.profilehub.client.gui;

import net.minecraft.client.Minecraft;

import java.util.Map;
import java.util.Set;

final class GraphicsCapabilities {
    private GraphicsCapabilities() {}

    static void capture(Minecraft client, Map<String, Set<String>> values) {
        values.put("graphicsPreset", Set.of(client.options.graphicsPreset().get().getSerializedName()));
    }
}
