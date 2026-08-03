package org.profilehub.mixin.client;

import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.client.gui.screen.TitleScreen;
import net.minecraft.client.gui.widget.ButtonWidget;
import net.minecraft.text.Text;
import org.profilehub.client.gui.ProfileMenu;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(TitleScreen.class)
public abstract class TitleScreenMixin extends Screen {

    private ButtonWidget profilesButton;

    protected TitleScreenMixin(Text title) {
        super(title);
    }

    @Inject(method = "init", at = @At("TAIL"))
    private void onInit(CallbackInfo ci) {
        profilesButton = this.addDrawableChild(ButtonWidget.builder(Text.literal("Profiles"), button -> {
            MinecraftClient.getInstance().setScreen(new ProfileMenu());
        }).dimensions(this.width / 2 + 104, this.height / 4 + 48 + 72 + 24 + 12, 60, 20).build());
    }

    @Inject(method = "render", at = @At("TAIL"))
    private void onRender(DrawContext context, int mouseX, int mouseY, float delta, CallbackInfo ci) {
        if (profilesButton != null && profilesButton.isHovered()) {
            context.drawTooltip(textRenderer, Text.literal("打开配置文件管理"), mouseX, mouseY);
        }
    }
}