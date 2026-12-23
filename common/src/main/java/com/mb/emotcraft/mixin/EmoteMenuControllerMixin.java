package com.mb.emotcraft.mixin;

import com.mb.emotcraft.gui.ConfigEmoteGalleryWidget;
import io.github.kosmx.emotes.arch.gui.EmoteMenuImpl;
import io.github.kosmx.emotes.main.screen.widget.IEmoteListWidgetHelper;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.events.GuiEventListener;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.ModifyVariable;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(value = EmoteMenuImpl.EmoteMenuController.class, remap = false)
public abstract class EmoteMenuControllerMixin {

    @Shadow(remap = false)
    @Final
    EmoteMenuImpl this$0;

    @Inject(method = "newEmoteList(II)Lio/github/kosmx/emotes/main/screen/widget/IEmoteListWidgetHelper;", at = @At("HEAD"), cancellable = true, remap = false)
    private void mb$useFast3ColGallery(
            int boxWidth,
            int boxHeight,
            CallbackInfoReturnable<IEmoteListWidgetHelper<GuiGraphics, GuiEventListener>> cir
    ) {
        int top = 44;
        int bottom = Math.max(top + 80, this$0.height - 32);
        cir.setReturnValue(new ConfigEmoteGalleryWidget(boxWidth, boxHeight, top, bottom));
    }

    @ModifyVariable(
            method = "newFastChooseWidghet(III)Lio/github/kosmx/emotes/main/screen/EmoteMenu$FastChooseWidget;",
            at = @At("HEAD"),
            argsOnly = true,
            ordinal = 1,
            remap = false
    )
    private int mb$shiftWheelUp(int y) {
        return Math.max(48, y - 22);
    }
}
