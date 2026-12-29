package org.profilehub.forge;

import net.minecraft.client.Minecraft;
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
                    id -> ModList.get().getModContainerById(id)
                            .map(mod -> mod.getModInfo().getVersion().toString()).orElse(""), Client::register);
        }
    }

    // 仅在客户端加载包含 Minecraft 引用的事件处理类。
    private static final class Client {
        static void register() {
            TickEvent.ClientTickEvent.Post.BUS.addListener((TickEvent.ClientTickEvent.Post event) ->
                    ProfileHubClient.onEndTick(Minecraft.getInstance()));
        }
    }
}
