package org.profilehub.mixin.client;

import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.TitleScreen;
import net.minecraft.network.chat.Component;
import org.profilehub.client.GameApi;
import org.profilehub.client.gui.ProfileMenu;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(TitleScreen.class)
public abstract class TitleScreenMixin extends Screen {
    @Unique
    private Button profilehub$profiles;

    protected TitleScreenMixin(Component title) {
        super(title);
    }

    @Inject(method = "init", at = @At("TAIL"))
    private void profilehub$onInit(CallbackInfo ci) {
        // 窗口较矮时移到第一排右侧，避开底部版权文字。
        int x = width / 2 + 104;
        int y = height / 4 + 156;
        if (y + 20 > height - 14) {
            y = height / 4 + 48;
        }
        profilehub$profiles = addRenderableWidget(Button.builder(Component.literal("Profiles"),
                button -> minecraft.setScreen(new ProfileMenu(this)))
                .bounds(x, y, Math.min(60, width - x - 4), 20).build());
    }

    @Inject(method = "render", at = @At("TAIL"))
    private void profilehub$onRender(GuiGraphics graphics, int mouseX, int mouseY, float delta, CallbackInfo ci) {
        if (profilehub$profiles != null && profilehub$profiles.isHovered()) {
            GameApi.tooltip(graphics, font, Component.literal("保存或加载个人配置"), mouseX, mouseY);
        }
    }
}
