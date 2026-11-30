package com.mb.emotcraft.mixin;

import com.mb.emotcraft.gui.CustomAllEmotesScreen;
import io.github.kosmx.emotes.arch.gui.screen.ingame.FastChosseScreen;
import io.github.kosmx.emotes.main.screen.IScreenSlave;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.Screen;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(targets = "io.github.kosmx.emotes.arch.gui.screen.ingame.FastChosseScreen$FastMenuScreenLogicImpl", remap = false)
public abstract class FastChooseScreenMixin {

    @Shadow(remap = false)
    @Final
    FastChosseScreen this$0;

    @Inject(method = "newFullScreenMenu", at = @At("HEAD"), cancellable = true, remap = false)
    private void mb$openCustomAllEmotesScreen(CallbackInfoReturnable<IScreenSlave<GuiGraphics, Screen>> cir) {
        cir.setReturnValue(new CustomAllEmotesScreen(this.this$0));
    }
}
