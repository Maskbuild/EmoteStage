package com.mb.emotcraft.gui;

import com.mb.emotcraft.mixin.EmoteMenuAccessor;
import com.mb.emotcraft.render.PooledEmotePreviewRenderer;
import dev.kosmx.playerAnim.core.util.Pair;
import io.github.kosmx.emotes.executor.EmoteInstance;
import io.github.kosmx.emotes.executor.dataTypes.InputKey;
import io.github.kosmx.emotes.main.EmoteHolder;
import io.github.kosmx.emotes.main.config.ClientConfig;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.util.Mth;
import org.lwjgl.glfw.GLFW;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.UUID;

/**
 * Top-right overlay on Emotecraft's Config screen (EmoteMenuImpl) listing all emotes
 * that currently have a keybind assigned. Hidden when no keys are bound; shows up to
 * 5 rows and scrolls when more than 5 emotes are bound.
 */
public final class ConfigBoundKeysOverlay {

    private static final int MAX_VISIBLE_ROWS = 5;
    private static final int HEADER_H = 15;
    private static final int ROW_H = 22;
    private static final int PANEL_BG = 0xBB09090B;
    private static final int PANEL_BORDER = 0x88FFFFFF;
    private static final int HEADER_BG = 0x6618181B;
    private static final int ROW_BG = 0x4418181B;
    private static final int ROW_ALT_BG = 0x2218181B;
    private static final int BTN_BG = 0x7727272A;
    private static final int BTN_HOVER_BG = 0xAA3F3F46;
    private static final int LISTENING_BG = 0xAA854D0E;
    private static final int RESET_HOVER_BG = 0xAAEF4444;

    private static final PooledEmotePreviewRenderer ICON_RENDERER = new PooledEmotePreviewRenderer();
    private final ScrollbarHelper scrollbar = new ScrollbarHelper();

    private float scrollOffset = 0.0f;
    private UUID listeningUuid = null;
    private List<BoundEntry> cachedEntries = new ArrayList<>();
    private int lastKeyMapSize = -1;
    private boolean cacheDirty = true;

    public static final class BoundEntry {
        public final UUID uuid;
        public final EmoteHolder holder;
        public final InputKey key;
        public final String name;
        public final String author;

        private BoundEntry(UUID uuid, EmoteHolder holder, InputKey key, String name, String author) {
            this.uuid = uuid;
            this.holder = holder;
            this.key = key;
            this.name = name;
            this.author = author;
        }
    }

    public void reset() {
        ICON_RENDERER.reset();
        listeningUuid = null;
        scrollOffset = 0.0f;
        cacheDirty = true;
        lastKeyMapSize = -1;
    }

    public boolean isListening() {
        return listeningUuid != null;
    }

    private List<BoundEntry> collectBoundEntries() {
        if (!(EmoteInstance.config instanceof ClientConfig cfg) || cfg.emoteKeyMap == null) {
            cachedEntries.clear();
            lastKeyMapSize = 0;
            cacheDirty = false;
            return cachedEntries;
        }
        int currentSize = cfg.emoteKeyMap.size();
        if (!cacheDirty && currentSize == lastKeyMapSize) {
            return cachedEntries;
        }

        List<BoundEntry> list = new ArrayList<>(currentSize);
        InputKey unknown = EmoteInstance.instance.getDefaults().getUnknownKey();
        for (Pair<UUID, InputKey> pair : cfg.emoteKeyMap) {
            if (pair == null || pair.getLeft() == null || pair.getRight() == null) {
                continue;
            }
            if (pair.getRight().equals(unknown)) {
                continue;
            }
            EmoteHolder holder = EmoteHolder.getEmoteFromUuid(pair.getLeft());
            if (holder == null) {
                continue;
            }
            String name = holder.name != null ? holder.name.getString() : "Unknown";
            String author = holder.author != null ? holder.author.getString() : "";
            list.add(new BoundEntry(pair.getLeft(), holder, pair.getRight(), name, author));
        }
        list.sort(Comparator.comparing(e -> e.name, String.CASE_INSENSITIVE_ORDER));
        cachedEntries = list;
        lastKeyMapSize = currentSize;
        cacheDirty = false;
        return cachedEntries;
    }

    private int[] computeBounds(int screenWidth, int screenHeight, int entryCount) {
        int panelW = Math.min(252, Math.max(152, (int) (screenWidth * 0.25f)));
        int panelX = screenWidth - panelW - 12;
        // Start below Emotecraft's "Set a key..." and "Reset Keys" buttons so it never overlaps on small screens
        int panelY = 74;

        int previewH = ConfigCornerPreviewOverlay.computeBoxHeight(screenHeight);
        int maxBottom = Math.max(panelY + HEADER_H + ROW_H, screenHeight - previewH - 18);
        int desiredRows = Math.min(MAX_VISIBLE_ROWS, entryCount);
        int panelH = Math.min(HEADER_H + desiredRows * ROW_H + 4, maxBottom - panelY);
        return new int[]{panelX, panelY, panelW, panelH};
    }

    private float getMaxScroll(int entryCount, int listViewH) {
        int totalH = entryCount * ROW_H;
        return Math.max(0.0f, totalH - listViewH);
    }

    public void render(GuiGraphics guiGraphics, int screenWidth, int screenHeight, int mouseX, int mouseY) {
        List<BoundEntry> entries = collectBoundEntries();
        if (entries.isEmpty()) {
            listeningUuid = null;
            scrollOffset = 0.0f;
            return;
        }

        int[] b = computeBounds(screenWidth, screenHeight, entries.size());
        int panelX = b[0];
        int panelY = b[1];
        int panelW = b[2];
        int panelH = b[3];

        int listTop = panelY + HEADER_H + 2;
        int listBottom = panelY + panelH - 2;
        int listViewH = Math.max(ROW_H, listBottom - listTop);
        float maxScroll = getMaxScroll(entries.size(), listViewH);
        scrollOffset = Mth.clamp(scrollOffset, 0.0f, maxScroll);

        boolean hasScroll = maxScroll > 0.0f;
        int contentW = hasScroll ? (panelW - ScrollbarHelper.BAR_WIDTH - 4) : (panelW - 2);

        guiGraphics.pose().pushPose();
        guiGraphics.pose().translate(0.0f, 0.0f, -200.0f);
        guiGraphics.fill(panelX, panelY, panelX + panelW, panelY + panelH, PANEL_BG);
        guiGraphics.pose().popPose();
        guiGraphics.renderOutline(panelX, panelY, panelW, panelH, PANEL_BORDER);

        Font font = Minecraft.getInstance().font;
        guiGraphics.fill(panelX + 1, panelY + 1, panelX + panelW - 1, panelY + HEADER_H, HEADER_BG);
        String header = "Bound Keys (" + entries.size() + ")";
        guiGraphics.drawString(font, header, panelX + 6, panelY + 4, 0xFFE4E4E7, false);

        int keyBtnW = Math.min(62, Math.max(44, panelW / 4));
        int resetBtnW = 34;
        int iconSize = 18;

        guiGraphics.enableScissor(panelX + 1, listTop, panelX + contentW, listBottom);
        try {
            int startIdx = Math.max(0, (int) Math.floor(scrollOffset / ROW_H));
            int endIdx = Math.min(entries.size() - 1, (int) Math.ceil((scrollOffset + listViewH) / ROW_H));

            for (int i = startIdx; i <= endIdx; i++) {
                BoundEntry entry = entries.get(i);
                int rowX = panelX + 2;
                int rowY = (int) (listTop + i * ROW_H - scrollOffset);
                int rowW = contentW - 3;

                guiGraphics.fill(rowX, rowY, rowX + rowW, rowY + ROW_H - 1, (i % 2 == 0) ? ROW_BG : ROW_ALT_BG);

                // Emote logo / icon
                int iconX = rowX + 3;
                int iconY = rowY + (ROW_H - iconSize) / 2;
                ICON_RENDERER.renderPreview(
                        guiGraphics,
                        entry.holder,
                        iconX,
                        Math.max(listTop, iconY),
                        iconSize,
                        Math.max(2, Math.min(listBottom, iconY + iconSize) - Math.max(listTop, iconY)),
                        iconX + iconSize / 2,
                        iconY + iconSize - 1,
                        10,
                        0.0f,
                        false,
                        false
                );

                // Buttons on right side of row
                int resetX = rowX + rowW - resetBtnW - 3;
                int keyX = resetX - keyBtnW - 3;
                int btnY = rowY + 3;
                int btnH = ROW_H - 7;

                boolean inListY = mouseY >= listTop && mouseY <= listBottom;
                boolean hoverKey = inListY && mouseX >= keyX && mouseX < keyX + keyBtnW && mouseY >= btnY && mouseY < btnY + btnH;
                boolean hoverReset = inListY && mouseX >= resetX && mouseX < resetX + resetBtnW && mouseY >= btnY && mouseY < btnY + btnH;
                boolean isThisListening = entry.uuid.equals(listeningUuid);

                // Keybind button
                int keyBg = isThisListening ? LISTENING_BG : (hoverKey ? BTN_HOVER_BG : BTN_BG);
                guiGraphics.fill(keyX, btnY, keyX + keyBtnW, btnY + btnH, keyBg);
                guiGraphics.renderOutline(keyX, btnY, keyBtnW, btnH, isThisListening ? 0xFFFACC15 : 0x55FFFFFF);
                String keyText = isThisListening ? "> Key <" : entry.key.getLocalizedText().getString();
                String clippedKey = font.plainSubstrByWidth(keyText, keyBtnW - 4);
                guiGraphics.drawCenteredString(font, clippedKey, keyX + keyBtnW / 2, btnY + 4, isThisListening ? 0xFFFACC15 : 0xFFFFFFFF);

                // Reset button
                guiGraphics.fill(resetX, btnY, resetX + resetBtnW, btnY + btnH, hoverReset ? RESET_HOVER_BG : BTN_BG);
                guiGraphics.renderOutline(resetX, btnY, resetBtnW, btnH, 0x55FFFFFF);
                guiGraphics.drawCenteredString(font, "Reset", resetX + resetBtnW / 2, btnY + 4, 0xFFFFFFFF);

                // Name & Author
                int textX = iconX + iconSize + 5;
                int textMaxW = Math.max(20, keyX - textX - 4);
                String clippedName = font.plainSubstrByWidth(entry.name, textMaxW);
                guiGraphics.drawString(font, clippedName, textX, rowY + 3, 0xFFFFFFFF, false);

                if (!entry.author.isEmpty()) {
                    String clippedAuthor = font.plainSubstrByWidth(entry.author, textMaxW);
                    guiGraphics.drawString(font, clippedAuthor, textX, rowY + 13, 0xFFFBBF24, false);
                }
            }
        } finally {
            guiGraphics.disableScissor();
        }

        if (hasScroll) {
            int barX = panelX + panelW - ScrollbarHelper.BAR_WIDTH - 2;
            scrollbar.render(guiGraphics, barX, listTop, listViewH, scrollOffset, maxScroll, mouseX, mouseY);
        }
    }

    public boolean mouseClicked(double mouseX, double mouseY, int button, int screenWidth, int screenHeight, Object master) {
        List<BoundEntry> entries = collectBoundEntries();
        if (listeningUuid != null && button != 0 && button != 1) {
            bindKeyToListening(EmoteInstance.instance.getDefaults().getMouseKeyFromCode(button), master);
            return true;
        }

        if (entries.isEmpty()) {
            listeningUuid = null;
            return false;
        }

        int[] b = computeBounds(screenWidth, screenHeight, entries.size());
        int panelX = b[0];
        int panelY = b[1];
        int panelW = b[2];
        int panelH = b[3];

        if (mouseX < panelX || mouseX > panelX + panelW || mouseY < panelY || mouseY > panelY + panelH) {
            listeningUuid = null;
            return false;
        }

        if (button != 0) {
            return true;
        }

        int listTop = panelY + HEADER_H + 2;
        int listBottom = panelY + panelH - 2;
        int listViewH = Math.max(ROW_H, listBottom - listTop);
        float maxScroll = getMaxScroll(entries.size(), listViewH);
        boolean hasScroll = maxScroll > 0.0f;

        if (hasScroll) {
            int barX = panelX + panelW - ScrollbarHelper.BAR_WIDTH - 2;
            Float barScroll = scrollbar.handleMouseClicked(mouseX, mouseY, button, barX, listTop, listViewH, scrollOffset, maxScroll);
            if (barScroll != null) {
                scrollOffset = barScroll;
                return true;
            }
        }

        if (mouseY < listTop || mouseY > listBottom) {
            listeningUuid = null;
            return true;
        }

        int contentW = hasScroll ? (panelW - ScrollbarHelper.BAR_WIDTH - 4) : (panelW - 2);
        int keyBtnW = Math.min(62, Math.max(44, panelW / 4));
        int resetBtnW = 34;

        int startIdx = Math.max(0, (int) Math.floor(scrollOffset / ROW_H));
        int endIdx = Math.min(entries.size() - 1, (int) Math.ceil((scrollOffset + listViewH) / ROW_H));

        for (int i = startIdx; i <= endIdx; i++) {
            BoundEntry entry = entries.get(i);
            int rowX = panelX + 2;
            int rowY = (int) (listTop + i * ROW_H - scrollOffset);
            int rowW = contentW - 3;

            int resetX = rowX + rowW - resetBtnW - 3;
            int keyX = resetX - keyBtnW - 3;
            int btnY = rowY + 3;
            int btnH = ROW_H - 7;

            if (mouseX >= resetX && mouseX < resetX + resetBtnW && mouseY >= btnY && mouseY < btnY + btnH) {
                unbindKey(entry.uuid, master);
                if (entry.uuid.equals(listeningUuid)) {
                    listeningUuid = null;
                }
                return true;
            }

            if (mouseX >= keyX && mouseX < keyX + keyBtnW && mouseY >= btnY && mouseY < btnY + btnH) {
                listeningUuid = entry.uuid.equals(listeningUuid) ? null : entry.uuid;
                return true;
            }
        }

        listeningUuid = null;
        return true;
    }

    public boolean mouseScrolled(double mouseX, double mouseY, double delta, int screenWidth, int screenHeight) {
        List<BoundEntry> entries = collectBoundEntries();
        if (entries.isEmpty()) {
            return false;
        }
        int[] b = computeBounds(screenWidth, screenHeight, entries.size());
        if (mouseX < b[0] || mouseX > b[0] + b[2] || mouseY < b[1] || mouseY > b[1] + b[3]) {
            return false;
        }
        int listViewH = Math.max(ROW_H, b[3] - HEADER_H - 4);
        float maxScroll = getMaxScroll(entries.size(), listViewH);
        if (maxScroll <= 0.0f) {
            return false;
        }
        scrollOffset = Mth.clamp(scrollOffset - (float) (delta * 16.0), 0.0f, maxScroll);
        return true;
    }

    public boolean mouseDragged(double mouseY, int button, int screenWidth, int screenHeight) {
        if (button != 0 || !scrollbar.isDragging()) {
            return false;
        }
        List<BoundEntry> entries = collectBoundEntries();
        int[] b = computeBounds(screenWidth, screenHeight, entries.size());
        int listViewH = Math.max(ROW_H, b[3] - HEADER_H - 4);
        float maxScroll = getMaxScroll(entries.size(), listViewH);
        Float next = scrollbar.handleMouseDragged(mouseY, listViewH, maxScroll);
        if (next != null) {
            scrollOffset = next;
            return true;
        }
        return false;
    }

    public boolean mouseReleased(int button) {
        return scrollbar.handleMouseReleased(button);
    }

    public boolean keyPressed(int keyCode, int scanCode, int modifiers, Object master) {
        if (listeningUuid == null) {
            return false;
        }
        if (keyCode == GLFW.GLFW_KEY_ESCAPE) {
            listeningUuid = null;
            return true;
        }
        InputKey newKey = EmoteInstance.instance.getDefaults().getKeyFromCode(keyCode, scanCode);
        bindKeyToListening(newKey, master);
        return true;
    }

    private void bindKeyToListening(InputKey key, Object master) {
        if (listeningUuid == null || key == null) {
            listeningUuid = null;
            return;
        }
        if (EmoteInstance.config instanceof ClientConfig cfg && cfg.emoteKeyMap != null) {
            cfg.emoteKeyMap.removeL(listeningUuid);
            cfg.emoteKeyMap.removeR(key);
            cfg.emoteKeyMap.put(listeningUuid, key);
            markMenuDirty(master);
        }
        listeningUuid = null;
    }

    private void unbindKey(UUID uuid, Object master) {
        if (uuid == null) {
            return;
        }
        if (EmoteInstance.config instanceof ClientConfig cfg && cfg.emoteKeyMap != null) {
            cfg.emoteKeyMap.removeL(uuid);
            markMenuDirty(master);
        }
    }

    private void markMenuDirty(Object master) {
        cacheDirty = true;
        if (master instanceof EmoteMenuAccessor accessor) {
            accessor.mb$setSave(true);
            accessor.mb$setKeyBoundEmotes(-1);
            accessor.mb$updateKeyText();
        }
    }
}
