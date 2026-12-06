package com.mb.emotcraft.mixin;

import com.mb.emotcraft.gui.WheelHoverPreviewOverlay;
import io.github.kosmx.emotes.main.screen.widget.IChooseWheel;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(targets = "io.github.kosmx.emotes.main.screen.ingame.FastMenuScreenLogic$FastMenuWidget", remap = false)
public abstract class FastMenuWidgetMixin {

    @Inject(method = "doHoverPart", at = @At("RETURN"), remap = false)
    private void mb$recordHoveredWheelEmote(IChooseWheel.IChooseElement part, CallbackInfoReturnable<Boolean> cir) {
        if (part != null && part.hasEmote()) {
            WheelHoverPreviewOverlay.recordWheelHover(part.getEmote());
        }
    }
}
