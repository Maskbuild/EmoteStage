package com.mb.emotcraft.mixin;

import com.mb.emotcraft.gui.WheelHoverPreviewOverlay;
import io.github.kosmx.emotes.arch.gui.EmoteMenuImpl;
import io.github.kosmx.emotes.arch.gui.screen.AbstractControlledModScreen;
import io.github.kosmx.emotes.arch.gui.screen.ingame.FastChosseScreen;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(AbstractControlledModScreen.class)
public abstract class AbstractControlledModScreenMixin extends Screen {

    protected AbstractControlledModScreenMixin(Component title) {
        super(title);
    }

    @Inject(method = "emotesRenderBackgroundTexture(Lnet/minecraft/client/gui/GuiGraphics;)V", at = @At("HEAD"), cancellable = true)
    private void mb$renderDark80Background(GuiGraphics guiGraphics, CallbackInfo ci) {
        if ((Object) this instanceof EmoteMenuImpl) {
            guiGraphics.pose().pushPose();
            guiGraphics.pose().translate(0.0f, 0.0f, -400.0f);
            guiGraphics.fill(0, 0, this.width, this.height, 0xCC000000);
            guiGraphics.pose().popPose();
            ci.cancel();
        }
    }

    @Inject(method = "render(Lnet/minecraft/client/gui/GuiGraphics;IIF)V", at = @At("HEAD"))
    private void mb$beforeWheelRender(GuiGraphics guiGraphics, int mouseX, int mouseY, float partialTick, CallbackInfo ci) {
        if ((Object) this instanceof FastChosseScreen) {
            WheelHoverPreviewOverlay.beginFrame();
        }
    }

    @Inject(method = "render(Lnet/minecraft/client/gui/GuiGraphics;IIF)V", at = @At("RETURN"))
    private void mb$afterWheelRender(GuiGraphics guiGraphics, int mouseX, int mouseY, float partialTick, CallbackInfo ci) {
        if ((Object) this instanceof FastChosseScreen) {
            WheelHoverPreviewOverlay.endFrameAndRender(guiGraphics, this.width, this.height, mouseX, mouseY);
        }
    }

    @Inject(method = "mouseClicked(DDI)Z", at = @At("HEAD"), cancellable = true)
    private void mb$onWheelMouseClicked(double mouseX, double mouseY, int button, CallbackInfoReturnable<Boolean> cir) {
        if ((Object) this instanceof FastChosseScreen) {
            if (WheelHoverPreviewOverlay.mouseClicked(mouseX, mouseY, button, this.width, this.height)) {
                cir.setReturnValue(true);
            }
        }
    }

    @Inject(method = "removed()V", at = @At("HEAD"))
    private void mb$onWheelRemoved(CallbackInfo ci) {
        if ((Object) this instanceof FastChosseScreen) {
            WheelHoverPreviewOverlay.reset();
        }
    }

    @Override
    public boolean mouseDragged(double mouseX, double mouseY, int button, double dragX, double dragY) {
        if ((Object) this instanceof FastChosseScreen && WheelHoverPreviewOverlay.mouseDragged(mouseX, mouseY, button)) {
            return true;
        }
        return super.mouseDragged(mouseX, mouseY, button, dragX, dragY);
    }

    @Override
    public boolean mouseReleased(double mouseX, double mouseY, int button) {
        if ((Object) this instanceof FastChosseScreen && WheelHoverPreviewOverlay.mouseReleased(button)) {
            return true;
        }
        return super.mouseReleased(mouseX, mouseY, button);
    }
}
