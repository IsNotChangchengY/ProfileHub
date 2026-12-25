package org.profilehub.client.gui;

import com.mojang.blaze3d.platform.InputConstants;
import net.minecraft.SharedConstants;
import net.minecraft.client.Minecraft;
import net.minecraft.client.OptionInstance;
import net.minecraft.client.Options;
import org.profilehub.client.ProfileHubClient;
import org.profilehub.importer.ImportEnvironment;

import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

/** 在打开预览和最终确认时采集能力，不调用选项的 set、save 或设备切换方法。 */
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
        values.put("lang", client.getLanguageManager().getLanguages().keySet());
        var devices = new HashSet<>(client.getSoundManager().getAvailableSoundDevices());
        if (!devices.isEmpty()) {
            devices.add(Options.DEFAULT_SOUND_DEVICE);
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
        var gpu = client.getGpuWarnlistManager();
        values.put("graphicsMode", gpu.hasWarnings() || gpu.isSkippingFabulous()
                ? Set.of("0", "1") : Set.of("0", "1", "2"));
        values.put("narrator", client.getNarrator().isActive() ? Set.of("0", "1", "2", "3") : Set.of("0"));
        values.put("rawMouseInput", InputConstants.isRawMouseInputSupported()
                ? Set.of("false", "true") : Set.of("false"));
        // 无法从选项开关推断触屏或当前音频设备的 HRTF 支持，保留未知状态。
        return new ImportEnvironment(SharedConstants.getCurrentVersion().getName(), loader, mods,
                upperLimit(client.options.renderDistance()), upperLimit(client.options.simulationDistance()), values,
                versions, Runtime.getRuntime().availableProcessors());
    }

    private static int upperLimit(OptionInstance<Integer> option) {
        return option.values() instanceof OptionInstance.IntRange range ? range.maxInclusive() : 0;
    }
}
