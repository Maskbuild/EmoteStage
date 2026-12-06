package com.mb.emotcraft.mixin;

import com.mb.emotcraft.gui.ConfigBoundKeysOverlay;
import com.mb.emotcraft.gui.ConfigCornerPreviewOverlay;
import com.mb.emotcraft.gui.ConfigEmoteGalleryWidget;
import io.github.kosmx.emotes.arch.gui.EmoteMenuImpl;
import io.github.kosmx.emotes.arch.gui.screen.AbstractControlledModScreen;
import io.github.kosmx.emotes.main.EmoteHolder;
import io.github.kosmx.emotes.main.screen.widget.IEmoteListWidgetHelper;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.events.GuiEventListener;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import org.lwjgl.glfw.GLFW;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;

@Mixin(EmoteMenuImpl.class)
public abstract class EmoteMenuMixin extends AbstractControlledModScreen {

    @Unique
    private final ConfigCornerPreviewOverlay mb$cornerPreview = new ConfigCornerPreviewOverlay();

    @Unique
    private final ConfigBoundKeysOverlay mb$boundKeysOverlay = new ConfigBoundKeysOverlay();

    protected EmoteMenuMixin(Component title, Screen parent) {
        super(title, parent);
    }

    @Override
    public void render(GuiGraphics guiGraphics, int mouseX, int mouseY, float partialTick) {
        super.render(guiGraphics, mouseX, mouseY, partialTick);

        EmoteHolder selected = null;
        if (this.master instanceof EmoteMenuAccessor accessor) {
            IEmoteListWidgetHelper<?, ?> list = accessor.mb$getEmoteList();
            if (list != null && list.getSelectedEntry() != null) {
                selected = list.getSelectedEntry().getEmote();
            }
        }
        mb$cornerPreview.render(guiGraphics, this.width, this.height, selected);
        mb$boundKeysOverlay.render(guiGraphics, this.width, this.height, mouseX, mouseY);
    }

    @Override
    public boolean mouseClicked(double mouseX, double mouseY, int button) {
        if (mb$boundKeysOverlay.mouseClicked(mouseX, mouseY, button, this.width, this.height, this.master)) {
            return true;
        }
        boolean handled = super.mouseClicked(mouseX, mouseY, button);
        if (handled && button == 1 && this.master instanceof EmoteMenuAccessor accessor) {
            IEmoteListWidgetHelper<?, ?> list = accessor.mb$getEmoteList();
            if (list instanceof ConfigEmoteGalleryWidget gallery && gallery.isMouseOver(mouseX, mouseY) && list.getSelectedEntry() != null) {
                accessor.mb$activateKey();
            }
        }
        return handled;
    }

    @Override
    public boolean mouseScrolled(double mouseX, double mouseY, double delta) {
        if (mb$boundKeysOverlay.mouseScrolled(mouseX, mouseY, delta, this.width, this.height)) {
            return true;
        }
        return super.mouseScrolled(mouseX, mouseY, delta);
    }

    @Override
    public boolean mouseDragged(double mouseX, double mouseY, int button, double dragX, double dragY) {
        if (mb$boundKeysOverlay.mouseDragged(mouseY, button, this.width, this.height)) {
            return true;
        }
        return super.mouseDragged(mouseX, mouseY, button, dragX, dragY);
    }

    @Override
    public boolean mouseReleased(double mouseX, double mouseY, int button) {
        if (mb$boundKeysOverlay.mouseReleased(button)) {
            return true;
        }
        return super.mouseReleased(mouseX, mouseY, button);
    }

    @Override
    public boolean keyPressed(int keyCode, int scanCode, int modifiers) {
        if (mb$boundKeysOverlay.keyPressed(keyCode, scanCode, modifiers, this.master)) {
            return true;
        }
        if (this.master instanceof EmoteMenuAccessor accessor) {
            boolean ctrl = (modifiers & GLFW.GLFW_MOD_CONTROL) != 0;
            if (ctrl && keyCode == GLFW.GLFW_KEY_F && accessor.mb$getSearchBox() != null) {
                if (accessor.mb$getSearchBox() instanceof GuiEventListener listener) {
                    this.setFocused(listener);
                    return true;
                }
            }
            if (accessor.mb$getEmoteList() instanceof ConfigEmoteGalleryWidget gallery) {
                if (keyCode == GLFW.GLFW_KEY_PAGE_DOWN) {
                    return gallery.jumpPage(1);
                }
                if (keyCode == GLFW.GLFW_KEY_PAGE_UP) {
                    return gallery.jumpPage(-1);
                }
                if (ctrl && keyCode == GLFW.GLFW_KEY_HOME) {
                    return gallery.jumpPage(0);
                }
                if (ctrl && keyCode == GLFW.GLFW_KEY_END) {
                    return gallery.jumpPage(Integer.MAX_VALUE);
                }
            }
        }
        return super.keyPressed(keyCode, scanCode, modifiers);
    }

    @Override
    public void renderDirtBackground(GuiGraphics guiGraphics) {
        guiGraphics.pose().pushPose();
        guiGraphics.pose().translate(0.0f, 0.0f, -400.0f);
        guiGraphics.fill(0, 0, this.width, this.height, 0xCC000000);
        guiGraphics.pose().popPose();
    }

    @Override
    public void removed() {
        mb$cornerPreview.reset();
        mb$boundKeysOverlay.reset();
        super.removed();
    }
}
