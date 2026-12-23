package com.mb.emotcraft.mixin;

import com.mb.emotcraft.EmoteCacheManager;
import com.mb.emotcraft.gui.ConfigBoundKeysOverlay;
import com.mb.emotcraft.gui.ConfigCornerPreviewOverlay;
import com.mb.emotcraft.gui.ConfigEmoteGalleryWidget;
import com.mb.emotcraft.gui.ViewModeToggleButton;
import io.github.kosmx.emotes.arch.gui.EmoteMenuImpl;
import io.github.kosmx.emotes.arch.gui.screen.AbstractControlledModScreen;
import io.github.kosmx.emotes.main.EmoteHolder;
import io.github.kosmx.emotes.main.screen.widget.IEmoteListWidgetHelper;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.EditBox;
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

    @Unique
    private ViewModeToggleButton mb$viewModeButton = null;

    @Unique
    private int mb$countX = 0;

    @Unique
    private int mb$countY = 0;

    protected EmoteMenuMixin(Component title, Screen parent) {
        super(title, parent);
    }

    @Override
    public void init() {
        super.init();
        mb$viewModeButton = null;
        if (this.master instanceof EmoteMenuAccessor accessor) {
            if (accessor.mb$getEmoteList() instanceof ConfigEmoteGalleryWidget gallery) {
                gallery.setOnEmoteSelected(mb$cornerPreview::show);
            }
            if (accessor.mb$getSearchBox() instanceof EditBox searchBox) {
                int listRight = searchBox.getX() + searchBox.getWidth();
                if (accessor.mb$getEmoteList() instanceof ConfigEmoteGalleryWidget gallery) {
                    listRight = gallery.getLeft() + gallery.getWidth();
                }
                int reservedForCountAndToggle = 24 + 62;
                int newSearchW = Math.max(80, (listRight - searchBox.getX()) - reservedForCountAndToggle);
                searchBox.setWidth(newSearchW);

                int btnX = searchBox.getX() + newSearchW + 4;
                int btnY = searchBox.getY();
                mb$viewModeButton = new ViewModeToggleButton(btnX, btnY, () -> {
                    if (accessor.mb$getEmoteList() instanceof ConfigEmoteGalleryWidget gallery) {
                        gallery.resetScrollAndHover();
                    }
                });
                this.addRenderableWidget(mb$viewModeButton);
                mb$countX = btnX + 24;
                mb$countY = btnY + 6;
            }
        }
    }

    @Unique
    private EmoteHolder mb$getSelectedEmote() {
        if (this.master instanceof EmoteMenuAccessor accessor) {
            IEmoteListWidgetHelper<?, ?> list = accessor.mb$getEmoteList();
            if (list != null && list.getSelectedEntry() != null) {
                return list.getSelectedEntry().getEmote();
            }
        }
        return null;
    }

    @Override
    public void render(GuiGraphics guiGraphics, int mouseX, int mouseY, float partialTick) {
        super.render(guiGraphics, mouseX, mouseY, partialTick);

        if (mb$viewModeButton != null && this.master instanceof EmoteMenuAccessor accessor) {
            int total = EmoteCacheManager.getTotalCount();
            int shown = total;
            if (accessor.mb$getEmoteList() instanceof ConfigEmoteGalleryWidget gallery) {
                shown = gallery.getFilteredCount();
            }
            String countText = (shown == total) ? (total + " Emotes") : (shown + " / " + total);
            guiGraphics.drawString(this.font, countText, mb$countX, mb$countY, 0xFFD4D4D8, true);
        }

        mb$boundKeysOverlay.render(guiGraphics, this.width, this.height, mouseX, mouseY);
        mb$cornerPreview.render(guiGraphics, this.width, this.height, mb$getSelectedEmote(), mouseX, mouseY);
    }

    @Override
    public boolean mouseClicked(double mouseX, double mouseY, int button) {
        EmoteHolder selected = mb$getSelectedEmote();
        if (mb$cornerPreview.mouseClicked(mouseX, mouseY, button, this.width, this.height, selected)) {
            return true;
        }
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
        if (mb$cornerPreview.mouseDragged(mouseX, mouseY, button)) {
            return true;
        }
        if (mb$boundKeysOverlay.mouseDragged(mouseY, button, this.width, this.height)) {
            return true;
        }
        return super.mouseDragged(mouseX, mouseY, button, dragX, dragY);
    }

    @Override
    public boolean mouseReleased(double mouseX, double mouseY, int button) {
        if (mb$cornerPreview.mouseReleased(button)) {
            return true;
        }
        if (mb$boundKeysOverlay.mouseReleased(button)) {
            return true;
        }
        return super.mouseReleased(mouseX, mouseY, button);
    }

    @Override
    public boolean keyPressed(int keyCode, int scanCode, int modifiers) {
        if (keyCode == GLFW.GLFW_KEY_ESCAPE && mb$cornerPreview.isVisible(mb$getSelectedEmote())) {
            mb$cornerPreview.hide();
            return true;
        }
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
