package org.profilehub.mixin.client;

import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.client.gui.screen.TitleScreen;
import net.minecraft.client.gui.widget.ButtonWidget;
import net.minecraft.text.Text;
import org.profilehub.client.gui.ProfileMenu;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * 通过 Mixin 向 Minecraft 主标题界面注入一个 "Profiles" 按钮。
 *
 * 使用 Fabric 的 Mixin 框架，在 {@link TitleScreen} 的 init() 方法末尾
 * 注入一个自定义按钮，点击后跳转到 ProfileHub 的 {@link ProfileMenu} 主菜单。
 * 同时，在 render() 方法末尾注入鼠标悬停提示的渲染逻辑。
 *
 * 按钮位置：在标题界面右侧按钮区域的下方，与其他按钮对齐。
 */
@Mixin(TitleScreen.class)
public abstract class TitleScreenMixin extends Screen {

    /** 按钮相对于屏幕中心的 X 偏移 */
    @Unique
    private static final int BUTTON_X_OFFSET = 104;
    /** 按钮相对于屏幕高度 1/4 处的 Y 偏移 */
    @Unique
    private static final int BUTTON_Y_OFFSET = 156;
    @Unique
    private static final int BUTTON_WIDTH = 60;
    @Unique
    private static final int BUTTON_HEIGHT = 20;

    @Unique
    private ButtonWidget profilesButton;

    protected TitleScreenMixin(Text title) {
        super(title);
    }

    /**
     * 在 TitleScreen 初始化时，添加 "Profiles" 按钮。
     * 注入位置：init() 方法的末尾（TAIL）。
     */
    @Inject(method = "init", at = @At("TAIL"))
    private void onInit(CallbackInfo ci) {
        profilesButton = this.addDrawableChild(ButtonWidget.builder(Text.literal("Profiles"), button -> MinecraftClient.getInstance().setScreen(new ProfileMenu())).dimensions(this.width / 2 + BUTTON_X_OFFSET, this.height / 4 + BUTTON_Y_OFFSET, BUTTON_WIDTH, BUTTON_HEIGHT).build());
    }

    /**
     * 在 TitleScreen 渲染时，为 "Profiles" 按钮添加鼠标悬停提示。
     * 注入位置：render() 方法的末尾（TAIL）。
     */
    @Inject(method = "render", at = @At("TAIL"))
    private void onRender(DrawContext context, int mouseX, int mouseY, float delta, CallbackInfo ci) {
        if (profilesButton != null && profilesButton.isHovered()) {
            context.drawTooltip(textRenderer, Text.literal("选择同步配置文件"), mouseX, mouseY);
        }
    }
}