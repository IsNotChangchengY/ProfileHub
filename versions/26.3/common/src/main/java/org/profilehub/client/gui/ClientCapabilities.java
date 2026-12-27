package org.profilehub.client.gui;

import net.minecraft.SharedConstants;
import net.minecraft.client.Minecraft;
import net.minecraft.client.OptionInstance;
import org.profilehub.client.ProfileHubClient;
import org.profilehub.importer.ImportEnvironment;

import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

/** 打开预览及确认应用或撤销时采集目标能力，不调用选项的 set、save 或设备切换方法。 */
final class ClientCapabilities {
    private ClientCapabilities() {}

    static ImportEnvironment capture(Minecraft client) {
        String loader = ProfileHubClient.loader();
        var mods = new HashSet<String>();
        var versions = new HashMap<String, String>();
        String extra = loader.equals("fabric") ? "sodium-extra" : "sodium_extra";
        for (String id : List.of("sodium", extra, "modmenu")) {
            if (ProfileHubClient.isModLoaded(id)) {
                mods.add(id);
                versions.put(id, ProfileHubClient.modVersion(id));
            }
        }

        var values = new HashMap<String, Set<String>>();
        values.put("graphicsPreset", Set.of(client.options.graphicsPreset().get().getSerializedName()));
        values.put("lang", client.getLanguageManager().getLanguages().keySet());
        var devices = new HashSet<>(client.getSoundManager().getAvailableSoundDevices());
        if (!devices.isEmpty()) {
            devices.add("");
            values.put("soundDevice", devices);
        }
        var scales = new HashSet<String>();
        var window = client.getWindow();
        boolean unicode = client.isEnforceUnicode();
        int max = window.calculateScale(0, unicode);
        for (int scale = 1; scale <= max; scale++) {
            if (window.calculateScale(scale, unicode) == scale) {
                scales.add(Integer.toString(scale));
            }
        }
        values.put("guiScale", scales);
        values.put("narrator", client.getNarrator().isActive() ? Set.of("0", "1", "2", "3") : Set.of("0"));
        // 26.3 没有旧版 graphicsMode、rawMouseInput、touchscreen，不构造替代值。
        return new ImportEnvironment(SharedConstants.getCurrentVersion().name(), loader, mods,
                upperLimit(client.options.renderDistance()), upperLimit(client.options.simulationDistance()), values,
                versions, Runtime.getRuntime().availableProcessors());
    }

    private static int upperLimit(OptionInstance<Integer> option) {
        return option.values() instanceof OptionInstance.IntRange range ? range.maxInclusive() : 0;
    }
}
