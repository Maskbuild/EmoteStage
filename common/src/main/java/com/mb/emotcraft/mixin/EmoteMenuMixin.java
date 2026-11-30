package com.mb.emotcraft.mixin;

import com.mb.emotcraft.gui.ConfigCornerPreviewOverlay;
import io.github.kosmx.emotes.arch.gui.EmoteMenuImpl;
import io.github.kosmx.emotes.arch.gui.screen.AbstractControlledModScreen;
import io.github.kosmx.emotes.main.EmoteHolder;
import io.github.kosmx.emotes.main.screen.widget.IEmoteListWidgetHelper;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;

@Mixin(EmoteMenuImpl.class)
public abstract class EmoteMenuMixin extends AbstractControlledModScreen {

    @Unique
    private final ConfigCornerPreviewOverlay mb$cornerPreview = new ConfigCornerPreviewOverlay();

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
    }

    @Override
    public void renderDirtBackground(GuiGraphics guiGraphics) {
        guiGraphics.fill(0, 0, this.width, this.height, 0xCC000000);
    }

    @Override
    public void removed() {
        mb$cornerPreview.reset();
        super.removed();
    }
}
