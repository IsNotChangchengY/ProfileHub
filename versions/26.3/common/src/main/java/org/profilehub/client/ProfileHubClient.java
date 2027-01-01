package org.profilehub.client;

import net.minecraft.SharedConstants;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.TitleScreen;
import org.profilehub.client.gui.InitScreen;
import org.profilehub.client.gui.PreviewTextScreen;
import org.profilehub.file.ProfileFiles;
import org.profilehub.file.RootFileGenerator;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.nio.file.Path;
import java.util.function.Function;
import java.util.function.Predicate;

/** 三个加载器共用的客户端初始化入口。 */
public final class ProfileHubClient {
    public static final String MOD_ID = "profilehub";
    private static final Logger LOGGER = LoggerFactory.getLogger(MOD_ID);
    private static ProfileFiles profiles;
    private static FirstRunGuide guide;
    private static Predicate<String> modLookup;
    private static Function<String, String> versionLookup;
    private static String loader;
    private static boolean checkedImports;

    private ProfileHubClient() {}

    /** 每个客户端只接入一次平台事件，重复调用也不会重置正在计时的引导。 */
    public static synchronized void initialize(Path gameDirectory, String platform, Predicate<String> isModLoaded,
                                               Function<String, String> version, Runnable registerEndTick) {
        if (profiles != null) {
            return;
        }
        profiles = new ProfileFiles(RootFileGenerator.ROOT_PATH, gameDirectory,
                () -> SharedConstants.getCurrentVersion().name());
        guide = new FirstRunGuide(gameDirectory);
        modLookup = isModLoaded;
        versionLookup = version;
        loader = platform;
        registerEndTick.run();
        LOGGER.info("ProfileHub client initialized");
    }

    /** 按当前加载器的模组 ID 查询，不根据配置文件是否存在推断安装状态。 */
    public static boolean isModLoaded(String modId) {
        return modLookup.test(modId);
    }

    /** 保留加载器返回的完整版本（含构建后缀）。查询失败时仍按已安装但版本未知处理。 */
    public static String modVersion(String modId) {
        try {
            return versionLookup.apply(modId);
        } catch (RuntimeException e) {
            return "";
        }
    }

    public static String loader() {
        return loader;
    }

    public static ProfileFiles profiles() {
        return profiles;
    }

    /** 由平台在客户端 tick 结束时调用，等待启动流程和资源加载都结束。 */
    public static void onEndTick(Minecraft client) {
        boolean titleReady = GameApi.current(client) instanceof TitleScreen && client.level == null
                && client.isGameLoadFinished() && !GameApi.hasOverlay(client);
        if (titleReady && !checkedImports) {
            checkedImports = true;
            var pending = profiles.pendingImport();
            if (pending.isPresent()) {
                GameApi.show(client, new PreviewTextScreen(GameApi.current(client), "请检查上次导入", pending.get()));
                return;
            }
        }
        guide.tick(titleReady, () -> {
            var screen = new InitScreen(GameApi.current(client));
            GameApi.show(client, screen);
            return GameApi.current(client) == screen;
        });
    }
}
