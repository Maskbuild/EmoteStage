package com.mb.emotcraft.gui;

import com.mb.emotcraft.render.PooledEmotePreviewRenderer;
import io.github.kosmx.emotes.main.EmoteHolder;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.util.Mth;

/**
 * Interactive hover preview panel for Emotecraft's Fast Choose Wheel screen (FastChosseScreen).
 * Shows a looping 3D preview of the hovered emote before clicking, with controls to close
 * or slide the panel between the left and right sides of the screen.
 */
public final class WheelHoverPreviewOverlay {

    private static final int PANEL_BG = 0xCC09090B;
    private static final int PANEL_BORDER = 0x88FFFFFF;
    private static final int HEADER_BG = 0x5518181B;
    private static final int BTN_BG = 0x6627272A;
    private static final int BTN_HOVER_BG = 0xAA3F3F46;
    private static final int CLOSE_HOVER_BG = 0xAAEF4444;
    private static final long HOVER_GRACE_MS = 350L;

    private static final PooledEmotePreviewRenderer PREVIEW_RENDERER = new PooledEmotePreviewRenderer();

    private static EmoteHolder frameHoveredEmote = null;
    private static EmoteHolder activeEmote = null;
    private static long lastWheelHoverMs = 0L;

    private static boolean closedByUser = false;
    private static boolean panelOnLeft = false;
    private static float sideProgress = 0.0f; // 0 = right, 1 = left
    private static float openProgress = 0.0f; // 0 = hidden, 1 = shown

    private static float previewYaw = 0.0f;
    private static boolean draggingPreview = false;
    private static double lastDragX = 0.0;

    private WheelHoverPreviewOverlay() {}

    public static void reset() {
        PREVIEW_RENDERER.reset();
        frameHoveredEmote = null;
        activeEmote = null;
        lastWheelHoverMs = 0L;
        closedByUser = false;
        openProgress = 0.0f;
        previewYaw = 0.0f;
        draggingPreview = false;
    }

    public static void beginFrame() {
        frameHoveredEmote = null;
    }

    public static void recordWheelHover(EmoteHolder emote) {
        if (emote != null) {
            frameHoveredEmote = emote;
        }
    }

    public static void endFrameAndRender(GuiGraphics guiGraphics, int screenWidth, int screenHeight, int mouseX, int mouseY) {
        long now = System.currentTimeMillis();

        if (frameHoveredEmote != null) {
            if (activeEmote == null || !activeEmote.getUuid().equals(frameHoveredEmote.getUuid())) {
                previewYaw = 0.0f;
            }
            activeEmote = frameHoveredEmote;
            lastWheelHoverMs = now;
        }

        int panelW = computePanelWidth(screenWidth);
        int panelH = computePanelHeight(screenHeight);
        int panelX = computePanelX(screenWidth, panelW, sideProgress);
        int panelY = (screenHeight - panelH) / 2;

        boolean mouseOverPanel = openProgress > 0.1f && activeEmote != null && !closedByUser
                && mouseX >= panelX && mouseX <= panelX + panelW
                && mouseY >= panelY && mouseY <= panelY + panelH;

        if (mouseOverPanel || draggingPreview) {
            lastWheelHoverMs = now;
        }

        boolean shouldShow = activeEmote != null && !closedByUser;

        float targetOpen = shouldShow ? 1.0f : 0.0f;
        openProgress = Mth.lerp(0.28f, openProgress, targetOpen);
        if (Math.abs(openProgress - targetOpen) < 0.02f) {
            openProgress = targetOpen;
        }

        float targetSide = panelOnLeft ? 1.0f : 0.0f;
        sideProgress = Mth.lerp(0.25f, sideProgress, targetSide);
        if (Math.abs(sideProgress - targetSide) < 0.01f) {
            sideProgress = targetSide;
        }

        Font font = Minecraft.getInstance().font;

        if (closedByUser) {
            renderReopenPill(guiGraphics, font, screenWidth, mouseX, mouseY);
            PREVIEW_RENDERER.reset();
            return;
        }

        if (openProgress <= 0.02f || activeEmote == null) {
            if (!shouldShow) {
                PREVIEW_RENDERER.reset();
            }
            return;
        }

        panelX = computePanelX(screenWidth, panelW, sideProgress);

        // Panel background pushed back in Z
        guiGraphics.pose().pushPose();
        guiGraphics.pose().translate(0.0f, 0.0f, -200.0f);
        guiGraphics.fill(panelX, panelY, panelX + panelW, panelY + panelH, PANEL_BG);
        guiGraphics.pose().popPose();
        guiGraphics.renderOutline(panelX, panelY, panelW, panelH, PANEL_BORDER);

        // Header bar (22px)
        int headerH = 22;
        guiGraphics.fill(panelX + 1, panelY + 1, panelX + panelW - 1, panelY + headerH, HEADER_BG);

        // Move Left/Right button & Close button
        int btnSize = 16;
        int btnY = panelY + 3;
        int closeX = panelX + panelW - btnSize - 4;
        int moveX = closeX - btnSize - 4;

        boolean hoverMove = mouseX >= moveX && mouseX < moveX + btnSize && mouseY >= btnY && mouseY < btnY + btnSize;
        boolean hoverClose = mouseX >= closeX && mouseX < closeX + btnSize && mouseY >= btnY && mouseY < btnY + btnSize;

        guiGraphics.fill(moveX, btnY, moveX + btnSize, btnY + btnSize, hoverMove ? BTN_HOVER_BG : BTN_BG);
        guiGraphics.renderOutline(moveX, btnY, btnSize, btnSize, 0x55FFFFFF);
        String moveLabel = panelOnLeft ? ">" : "<";
        guiGraphics.drawCenteredString(font, moveLabel, moveX + btnSize / 2, btnY + 4, 0xFFFFFFFF);

        guiGraphics.fill(closeX, btnY, closeX + btnSize, btnY + btnSize, hoverClose ? CLOSE_HOVER_BG : BTN_BG);
        guiGraphics.renderOutline(closeX, btnY, btnSize, btnSize, 0x55FFFFFF);
        guiGraphics.drawCenteredString(font, "X", closeX + btnSize / 2, btnY + 4, 0xFFFFFFFF);

        // Header title
        int titleMaxW = Math.max(24, moveX - (panelX + 6) - 4);
        String headerTitle = font.plainSubstrByWidth("Preview", titleMaxW);
        guiGraphics.drawString(font, headerTitle, panelX + 6, panelY + 7, 0xFFE4E4E7, false);

        // 3D Preview region
        int infoH = 44;
        int previewTop = panelY + headerH + 2;
        int previewH = Math.max(60, panelH - headerH - infoH - 6);
        int scale = Math.max(22, Math.min(panelW - 16, previewH - 12) / 3);

        PREVIEW_RENDERER.renderPreview(
                guiGraphics,
                activeEmote,
                panelX + 2,
                previewTop,
                panelW - 4,
                previewH,
                panelX + panelW / 2,
                previewTop + (int) (previewH * 0.84f),
                scale,
                previewYaw,
                true,
                true
        );

        guiGraphics.drawCenteredString(font, "Drag to rotate", panelX + panelW / 2, previewTop + previewH - 11, 0x88D4D4D8);

        // Emote details at bottom of panel
        int infoY = previewTop + previewH + 4;
        String name = activeEmote.name != null ? activeEmote.name.getString() : "Unknown";
        guiGraphics.drawCenteredString(font, font.plainSubstrByWidth(name, panelW - 10), panelX + panelW / 2, infoY, 0xFFFFFFFF);

        String author = activeEmote.author != null ? activeEmote.author.getString() : "";
        if (!author.isEmpty()) {
            guiGraphics.drawCenteredString(font, font.plainSubstrByWidth(author, panelW - 10), panelX + panelW / 2, infoY + 11, 0xFFFBBF24);
        }

        String desc = activeEmote.description != null ? activeEmote.description.getString() : "";
        if (!desc.isEmpty()) {
            guiGraphics.drawCenteredString(font, font.plainSubstrByWidth(desc, panelW - 10), panelX + panelW / 2, infoY + 22, 0xFFA1A1AA);
        }
    }

    private static void renderReopenPill(GuiGraphics guiGraphics, Font font, int screenWidth, int mouseX, int mouseY) {
        int pillW = 74;
        int pillH = 18;
        int pillX = panelOnLeft ? 14 : (screenWidth - pillW - 14);
        int pillY = 14;
        boolean hovered = mouseX >= pillX && mouseX <= pillX + pillW && mouseY >= pillY && mouseY <= pillY + pillH;

        guiGraphics.fill(pillX, pillY, pillX + pillW, pillY + pillH, hovered ? BTN_HOVER_BG : PANEL_BG);
        guiGraphics.renderOutline(pillX, pillY, pillW, pillH, PANEL_BORDER);
        guiGraphics.drawCenteredString(font, "Show Preview", pillX + pillW / 2, pillY + 5, 0xFFE4E4E7);
    }

    public static boolean mouseClicked(double mouseX, double mouseY, int button, int screenWidth, int screenHeight) {
        if (button != 0) {
            return false;
        }

        if (closedByUser) {
            int pillW = 74;
            int pillH = 18;
            int pillX = panelOnLeft ? 14 : (screenWidth - pillW - 14);
            int pillY = 14;
            if (mouseX >= pillX && mouseX <= pillX + pillW && mouseY >= pillY && mouseY <= pillY + pillH) {
                closedByUser = false;
                return true;
            }
            return false;
        }

        if (openProgress <= 0.1f || activeEmote == null) {
            return false;
        }

        int panelW = computePanelWidth(screenWidth);
        int panelH = computePanelHeight(screenHeight);
        int panelX = computePanelX(screenWidth, panelW, sideProgress);
        int panelY = (screenHeight - panelH) / 2;

        if (mouseX < panelX || mouseX > panelX + panelW || mouseY < panelY || mouseY > panelY + panelH) {
            return false;
        }

        int btnSize = 16;
        int btnY = panelY + 3;
        int closeX = panelX + panelW - btnSize - 4;
        int moveX = closeX - btnSize - 4;

        if (mouseX >= closeX && mouseX < closeX + btnSize && mouseY >= btnY && mouseY < btnY + btnSize) {
            closedByUser = true;
            draggingPreview = false;
            return true;
        }

        if (mouseX >= moveX && mouseX < moveX + btnSize && mouseY >= btnY && mouseY < btnY + btnSize) {
            panelOnLeft = !panelOnLeft;
            return true;
        }

        // Start dragging 3D preview
        draggingPreview = true;
        lastDragX = mouseX;
        return true;
    }

    public static boolean mouseDragged(double mouseX, double mouseY, int button) {
        if (draggingPreview && button == 0) {
            double dx = mouseX - lastDragX;
            lastDragX = mouseX;
            previewYaw += (float) (dx * 1.4);
            return true;
        }
        return false;
    }

    public static boolean mouseReleased(int button) {
        if (draggingPreview && button == 0) {
            draggingPreview = false;
            return true;
        }
        return false;
    }

    private static int computePanelWidth(int screenWidth) {
        return Math.min(185, Math.max(124, screenWidth / 4));
    }

    private static int computePanelHeight(int screenHeight) {
        return Math.min(230, Math.max(160, (int) (screenHeight * 0.56f)));
    }

    private static int computePanelX(int screenWidth, int panelW, float side) {
        int rightX = screenWidth - panelW - 14;
        int leftX = 14;
        return (int) Mth.lerp(side, rightX, leftX);
    }
}
