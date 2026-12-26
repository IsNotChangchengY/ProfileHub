package org.profilehub.probe.mixin;

import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.TitleScreen;
import net.minecraft.network.chat.Component;
import org.profilehub.probe.ProbeScreen;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(TitleScreen.class)
abstract class TitleProbe extends Screen {
    protected TitleProbe(Component title) {
        super(title);
    }

    @Inject(method = "init", at = @At("TAIL"))
    private void mv0$init(CallbackInfo ci) {
        addRenderableWidget(Button.builder(Component.literal("MV-0 Profiles"),
                button -> ProbeScreen.open(this)).bounds(6, 6, 100, 20).build());
        System.out.println("MV0 title " + width + "x" + height);
    }
}
