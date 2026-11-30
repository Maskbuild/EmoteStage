package com.mb.emotcraft.mixin;

import io.github.kosmx.emotes.arch.gui.EmoteMenuImpl;
import io.github.kosmx.emotes.arch.gui.screen.AbstractControlledModScreen;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(AbstractControlledModScreen.class)
public abstract class AbstractControlledModScreenMixin extends Screen {

    protected AbstractControlledModScreenMixin(Component title) {
        super(title);
    }

    @Inject(method = "emotesRenderBackgroundTexture(Lnet/minecraft/client/gui/GuiGraphics;)V", at = @At("HEAD"), cancellable = true)
    private void mb$renderDark80Background(GuiGraphics guiGraphics, CallbackInfo ci) {
        if ((Object) this instanceof EmoteMenuImpl) {
            guiGraphics.fill(0, 0, this.width, this.height, 0xCC000000);
            ci.cancel();
        }
    }
}
