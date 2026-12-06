package com.mb.emotcraft.gui;

import com.mb.emotcraft.render.PooledEmotePreviewRenderer;
import io.github.kosmx.emotes.main.EmoteHolder;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;

/**
 * Right-side looping 3D emote preview overlay for Emotecraft's Config Emote screen (EmoteMenuImpl).
 */
public final class ConfigCornerPreviewOverlay {

    private static final int BOX_BG = 0xAA09090B;
    private static final int BOX_BORDER = 0x88FFFFFF;

    private static final PooledEmotePreviewRenderer PREVIEW_RENDERER = new PooledEmotePreviewRenderer();

    public void reset() {
        PREVIEW_RENDERER.reset();
    }

    public void render(GuiGraphics guiGraphics, int screenWidth, int screenHeight, EmoteHolder selectedEmote) {
        if (selectedEmote == null) {
            PREVIEW_RENDERER.reset();
            return;
        }

        int boxW = computeBoxWidth(screenWidth);
        int boxH = computeBoxHeight(screenHeight);
        int boxX = screenWidth - boxW - 12;
        int boxY = screenHeight - boxH - 12;

        guiGraphics.pose().pushPose();
        guiGraphics.pose().translate(0.0f, 0.0f, -200.0f);
        guiGraphics.fill(boxX, boxY, boxX + boxW, boxY + boxH, BOX_BG);
        guiGraphics.pose().popPose();
        guiGraphics.renderOutline(boxX, boxY, boxW, boxH, BOX_BORDER);

        int scale = Math.max(28, Math.min(boxW - 14, boxH - 32) / 2 - 4);
        PREVIEW_RENDERER.renderPreview(
                guiGraphics,
                selectedEmote,
                boxX + 2,
                boxY + 2,
                boxW - 4,
                boxH - 26,
                boxX + boxW / 2,
                boxY + boxH - 30,
                scale,
                0.0f,
                true,
                true
        );

        Font font = Minecraft.getInstance().font;
        String name = selectedEmote.name != null ? selectedEmote.name.getString() : "";
        String clipped = font.plainSubstrByWidth(name, boxW - 10);
        guiGraphics.drawCenteredString(font, clipped, boxX + boxW / 2, boxY + boxH - 20, 0xFFFFFFFF);

        String author = selectedEmote.author != null ? selectedEmote.author.getString() : "";
        if (!author.isEmpty()) {
            String clippedAuthor = font.plainSubstrByWidth(author, boxW - 10);
            guiGraphics.drawCenteredString(font, clippedAuthor, boxX + boxW / 2, boxY + boxH - 10, 0xFFFBBF24);
        }
    }

    public static int computeBoxWidth(int screenWidth) {
        return Math.min(185, Math.max(120, (int) (screenWidth * 0.22f)));
    }

    public static int computeBoxHeight(int screenHeight) {
        return Math.min(220, Math.max(145, (int) (screenHeight * 0.43f)));
    }
}
