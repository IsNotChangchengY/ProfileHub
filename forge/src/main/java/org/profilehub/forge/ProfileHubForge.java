package org.profilehub.forge;

import net.minecraft.client.Minecraft;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.fml.ModList;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.loading.FMLEnvironment;
import net.minecraftforge.fml.loading.FMLPaths;
import org.profilehub.client.ProfileHubClient;

@Mod(ProfileHubClient.MOD_ID)
public final class ProfileHubForge {
    public ProfileHubForge() {
        if (FMLEnvironment.dist.isClient()) {
            ProfileHubClient.initialize(FMLPaths.GAMEDIR.get(), "forge", ModList.get()::isLoaded,
                    id -> "", Client::register); // Forge 1.21.5 无已验证的可选组合。
        }
    }

    // 仅在客户端加载包含 Minecraft 引用的事件处理类。
    private static final class Client {
        static void register() {
            MinecraftForge.EVENT_BUS.addListener((TickEvent.ClientTickEvent.Post event) ->
                    ProfileHubClient.onEndTick(Minecraft.getInstance()));
        }
    }
}
