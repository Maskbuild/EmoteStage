package com.mb.emotcraft.gui;

import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.Tooltip;
import net.minecraft.network.chat.Component;

/**
 * 20x20 icon button toggling between Table mode (3 horizontal bars)
 * and Gallery mode (square with vertical + horizontal center cross).
 */
public class ViewModeToggleButton extends Button {

    public ViewModeToggleButton(int x, int y, Runnable onToggle) {
        super(x, y, 20, 20, Component.empty(), btn -> {
            EmoteViewMode.toggle();
            ((ViewModeToggleButton) btn).refreshTooltip();
            if (onToggle != null) {
                onToggle.run();
            }
        }, DEFAULT_NARRATION);
        refreshTooltip();
    }

    public void refreshTooltip() {
        if (EmoteViewMode.isTable()) {
            setTooltip(Tooltip.create(Component.literal("View: Table (Click for Gallery)")));
        } else {
            setTooltip(Tooltip.create(Component.literal("View: Gallery (Click for Table)")));
        }
    }

    @Override
    public void renderWidget(GuiGraphics guiGraphics, int mouseX, int mouseY, float partialTick) {
        int x = getX();
        int y = getY();
        int w = getWidth();
        int h = getHeight();

        int bg = isHoveredOrFocused() ? 0xCC27272A : 0xAA18181B;
        int border = isHoveredOrFocused() ? 0xFFFFFFFF : 0x88AAAAAA;
        int iconColor = isHoveredOrFocused() ? 0xFFFFFFFF : 0xFFE4E4E7;

        guiGraphics.fill(x, y, x + w, y + h, bg);
        guiGraphics.renderOutline(x, y, w, h, border);

        if (EmoteViewMode.isTable()) {
            // Table icon: 3 stacked horizontal lines
            guiGraphics.fill(x + 4, y + 5, x + 16, y + 7, iconColor);
            guiGraphics.fill(x + 4, y + 9, x + 16, y + 11, iconColor);
            guiGraphics.fill(x + 4, y + 13, x + 16, y + 15, iconColor);
        } else {
            // Gallery icon: square with vertical + horizontal center lines (2x2 grid)
            guiGraphics.renderOutline(x + 4, y + 4, 12, 12, iconColor);
            guiGraphics.fill(x + 9, y + 4, x + 11, y + 16, iconColor);
            guiGraphics.fill(x + 4, y + 9, x + 16, y + 11, iconColor);
        }
    }
}
