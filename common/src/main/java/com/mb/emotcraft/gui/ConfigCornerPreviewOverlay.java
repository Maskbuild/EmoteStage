package com.mb.emotcraft.gui;

import com.mb.emotcraft.render.PooledEmotePreviewRenderer;
import io.github.kosmx.emotes.main.EmoteHolder;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;

/**
 * Centered Image-5-style 3D emote preview overlay for Emotecraft's Config Emote screen (EmoteMenuImpl).
 * Includes "Preview" title bar and [X] close button (no left/right arrow buttons).
 */
public final class ConfigCornerPreviewOverlay {

    private static final int BOX_BG = 0xCC09090B;
    private static final int HEADER_BG = 0xDD1E202B;
    private static final int BOX_BORDER = 0x99FFFFFF;
    private static final int HEADER_H = 22;

    private static final PooledEmotePreviewRenderer PREVIEW_RENDERER = new PooledEmotePreviewRenderer();

    private boolean visible = true;
    private float previewYaw = 0.0f;
    private boolean dragging = false;
    private double lastDragX = 0.0;

    public void reset() {
        PREVIEW_RENDERER.reset();
        dragging = false;
    }

    public void show() {
        this.visible = true;
    }

    public void hide() {
        this.visible = false;
        this.dragging = false;
        PREVIEW_RENDERER.reset();
    }

    public boolean isVisible(EmoteHolder selectedEmote) {
        return visible && selectedEmote != null;
    }

    public void render(GuiGraphics guiGraphics, int screenWidth, int screenHeight, EmoteHolder selectedEmote, int mouseX, int mouseY) {
        if (!isVisible(selectedEmote)) {
            PREVIEW_RENDERER.reset();
            return;
        }

        int boxW = computeBoxWidth(screenWidth);
        int boxH = computeBoxHeight(screenHeight);
        int boxX = screenWidth - boxW - 12;
        int boxY = (screenHeight - boxH) / 2;

        guiGraphics.pose().pushPose();
        guiGraphics.pose().translate(0.0f, 0.0f, 250.0f);

        // Main card background + outline
        guiGraphics.fill(boxX, boxY, boxX + boxW, boxY + boxH, BOX_BG);
        guiGraphics.renderOutline(boxX, boxY, boxW, boxH, BOX_BORDER);

        // Header bar ("Preview" + [X] close button only, no < > arrows)
        guiGraphics.fill(boxX + 1, boxY + 1, boxX + boxW - 1, boxY + HEADER_H, HEADER_BG);
        guiGraphics.fill(boxX + 1, boxY + HEADER_H, boxX + boxW - 1, boxY + HEADER_H + 1, 0x55FFFFFF);

        Font font = Minecraft.getInstance().font;
        guiGraphics.drawString(font, "Preview", boxX + 8, boxY + 7, 0xFFFFFFFF, true);

        int closeSize = 14;
        int closeX = boxX + boxW - closeSize - 5;
        int closeY = boxY + 4;
        boolean closeHovered = mouseX >= closeX && mouseX < closeX + closeSize && mouseY >= closeY && mouseY < closeY + closeSize;
        guiGraphics.fill(closeX, closeY, closeX + closeSize, closeY + closeSize, closeHovered ? 0xAA3F3F46 : 0x6618181B);
        guiGraphics.renderOutline(closeX, closeY, closeSize, closeSize, closeHovered ? 0xFFFFFFFF : 0x88AAAAAA);
        guiGraphics.drawCenteredString(font, "X", closeX + closeSize / 2, closeY + 3, 0xFFFFFFFF);

        // 3D character preview
        int bodyTop = boxY + HEADER_H + 4;
        int detailsH = 44;
        int previewH = Math.max(70, boxH - HEADER_H - detailsH - 8);
        int scale = Math.max(30, Math.min(boxW - 20, previewH - 16) / 2 - 4);
        PREVIEW_RENDERER.renderPreview(
                guiGraphics,
                selectedEmote,
                boxX + 2,
                bodyTop,
                boxW - 4,
                previewH,
                boxX + boxW / 2,
                bodyTop + previewH - 14,
                scale,
                previewYaw,
                true,
                true
        );

        // Drag hint + Name + Author + Description (Image 5 style)
        int textBaseY = bodyTop + previewH - 6;
        guiGraphics.drawCenteredString(font, "Drag to rotate", boxX + boxW / 2, textBaseY, 0x88D4D4D8);

        String name = selectedEmote.name != null ? selectedEmote.name.getString() : "";
        String clippedName = font.plainSubstrByWidth(name, boxW - 14);
        guiGraphics.drawCenteredString(font, clippedName, boxX + boxW / 2, textBaseY + 12, 0xFFFFFFFF);

        String author = selectedEmote.author != null ? selectedEmote.author.getString() : "";
        int nextY = textBaseY + 23;
        if (!author.isEmpty()) {
            String clippedAuthor = font.plainSubstrByWidth(author, boxW - 14);
            guiGraphics.drawCenteredString(font, clippedAuthor, boxX + boxW / 2, nextY, 0xFFFBBF24);
            nextY += 11;
        }

        String desc = selectedEmote.description != null ? selectedEmote.description.getString() : "";
        if (!desc.isEmpty()) {
            String clippedDesc = font.plainSubstrByWidth(desc, boxW - 14);
            guiGraphics.drawCenteredString(font, clippedDesc, boxX + boxW / 2, nextY, 0xFFA1A1AA);
        }

        guiGraphics.pose().popPose();
    }

    public boolean mouseClicked(double mouseX, double mouseY, int button, int screenWidth, int screenHeight, EmoteHolder selectedEmote) {
        if (!isVisible(selectedEmote)) {
            return false;
        }
        int boxW = computeBoxWidth(screenWidth);
        int boxH = computeBoxHeight(screenHeight);
        int boxX = screenWidth - boxW - 12;
        int boxY = (screenHeight - boxH) / 2;

        if (mouseX < boxX || mouseX > boxX + boxW || mouseY < boxY || mouseY > boxY + boxH) {
            return false;
        }

        if (button == 0) {
            int closeSize = 14;
            int closeX = boxX + boxW - closeSize - 5;
            int closeY = boxY + 4;
            if (mouseX >= closeX && mouseX < closeX + closeSize && mouseY >= closeY && mouseY < closeY + closeSize) {
                hide();
                return true;
            }
            if (mouseY > boxY + HEADER_H) {
                dragging = true;
                lastDragX = mouseX;
            }
        }
        return true;
    }

    public boolean mouseDragged(double mouseX, double mouseY, int button) {
        if (dragging && button == 0) {
            double delta = mouseX - lastDragX;
            lastDragX = mouseX;
            previewYaw += (float) (delta * 0.85);
            return true;
        }
        return false;
    }

    public boolean mouseReleased(int button) {
        if (button == 0 && dragging) {
            dragging = false;
            return true;
        }
        return false;
    }

    public static int computeBoxWidth(int screenWidth) {
        return Math.min(220, Math.max(150, (int) (screenWidth * 0.28f)));
    }

    public static int computeBoxHeight(int screenHeight) {
        return Math.min(280, Math.max(185, (int) (screenHeight * 0.56f)));
    }
}
