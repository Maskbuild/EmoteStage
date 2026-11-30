package com.mb.emotcraft.gui;

import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.util.Mth;

/**
 * Reusable sleek vertical scrollbar matching the dark translucent UI theme.
 */
public final class ScrollbarHelper {

    public static final int BAR_WIDTH = 6;
    private static final int TRACK_COLOR = 0x6609090B;
    private static final int THUMB_COLOR = 0xFFA1A1AA;
    private static final int THUMB_HOVER_COLOR = 0xFFE4E4E7;
    private static final int ARROW_COLOR = 0xFFD4D4D8;

    private boolean dragging = false;
    private float dragStartMouseY = 0.0f;
    private float dragStartScroll = 0.0f;

    public boolean isDragging() {
        return dragging;
    }

    public void render(
            GuiGraphics guiGraphics,
            int barX,
            int barY,
            int barHeight,
            float scrollOffset,
            float maxScroll,
            int mouseX,
            int mouseY
    ) {
        if (maxScroll <= 0.0f || barHeight < 24) {
            return;
        }

        // Track
        guiGraphics.fill(barX, barY, barX + BAR_WIDTH, barY + barHeight, TRACK_COLOR);

        // Top & bottom subtle indicators
        guiGraphics.fill(barX + 1, barY + 2, barX + BAR_WIDTH - 1, barY + 4, ARROW_COLOR);
        guiGraphics.fill(barX + 1, barY + barHeight - 4, barX + BAR_WIDTH - 1, barY + barHeight - 2, ARROW_COLOR);

        int innerTop = barY + 7;
        int innerH = Math.max(12, barHeight - 14);
        int thumbH = computeThumbHeight(innerH, maxScroll);
        int thumbY = computeThumbY(innerTop, innerH, thumbH, scrollOffset, maxScroll);

        boolean hovered = dragging || (mouseX >= barX - 2 && mouseX <= barX + BAR_WIDTH + 2
                && mouseY >= thumbY && mouseY <= thumbY + thumbH);
        int color = hovered ? THUMB_HOVER_COLOR : THUMB_COLOR;

        guiGraphics.fill(barX + 1, thumbY, barX + BAR_WIDTH - 1, thumbY + thumbH, color);
    }

    public Float handleMouseClicked(
            double mouseX,
            double mouseY,
            int button,
            int barX,
            int barY,
            int barHeight,
            float scrollOffset,
            float maxScroll
    ) {
        if (button != 0 || maxScroll <= 0.0f || barHeight < 24) {
            return null;
        }
        if (mouseX < barX - 3 || mouseX > barX + BAR_WIDTH + 3 || mouseY < barY || mouseY > barY + barHeight) {
            return null;
        }

        int innerTop = barY + 7;
        int innerH = Math.max(12, barHeight - 14);
        int thumbH = computeThumbHeight(innerH, maxScroll);
        int thumbY = computeThumbY(innerTop, innerH, thumbH, scrollOffset, maxScroll);

        dragging = true;
        if (mouseY >= thumbY && mouseY <= thumbY + thumbH) {
            dragStartMouseY = (float) mouseY;
            dragStartScroll = scrollOffset;
            return scrollOffset;
        }

        float ratio = Mth.clamp(((float) mouseY - innerTop - thumbH * 0.5f) / Math.max(1, innerH - thumbH), 0.0f, 1.0f);
        float newScroll = ratio * maxScroll;
        dragStartMouseY = (float) mouseY;
        dragStartScroll = newScroll;
        return newScroll;
    }

    public Float handleMouseDragged(double mouseY, int barHeight, float maxScroll) {
        if (!dragging || maxScroll <= 0.0f) {
            return null;
        }
        int innerH = Math.max(12, barHeight - 14);
        int thumbH = computeThumbHeight(innerH, maxScroll);
        int travel = Math.max(1, innerH - thumbH);
        float deltaY = (float) mouseY - dragStartMouseY;
        float deltaScroll = (deltaY / travel) * maxScroll;
        return Mth.clamp(dragStartScroll + deltaScroll, 0.0f, maxScroll);
    }

    public boolean handleMouseReleased(int button) {
        if (button == 0 && dragging) {
            dragging = false;
            return true;
        }
        return false;
    }

    private int computeThumbHeight(int innerH, float maxScroll) {
        float ratio = innerH / (innerH + maxScroll);
        return Mth.clamp((int) (innerH * ratio), 20, innerH);
    }

    private int computeThumbY(int innerTop, int innerH, int thumbH, float scrollOffset, float maxScroll) {
        float t = maxScroll > 0.0f ? Mth.clamp(scrollOffset / maxScroll, 0.0f, 1.0f) : 0.0f;
        return innerTop + (int) (t * Math.max(0, innerH - thumbH));
    }
}
