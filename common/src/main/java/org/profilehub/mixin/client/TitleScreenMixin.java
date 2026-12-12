package org.profilehub.mixin.client;

import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.TitleScreen;
import org.profilehub.client.ProfileHubClient;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** P1 验证标题界面注入与客户端映射。P3 在这里接入菜单和悬停提示。 */
@Mixin(TitleScreen.class)
public abstract class TitleScreenMixin {
    @Unique
    private boolean profilehub$firstFrame;

    @Inject(method = "init", at = @At("TAIL"))
    private void profilehub$onInit(CallbackInfo ci) {
        profilehub$firstFrame = true;
    }

    @Inject(method = "render", at = @At("TAIL"))
    private void profilehub$onRender(GuiGraphics graphics, int mouseX, int mouseY, float delta, CallbackInfo ci) {
        if (profilehub$firstFrame) {
            profilehub$firstFrame = false;
            ProfileHubClient.onTitleScreenReady(graphics.guiWidth());
        }
    }
}
