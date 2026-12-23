package com.mb.emotcraft.gui;

import com.mb.emotcraft.CrafOpsCompatHelper;
import com.mb.emotcraft.CrafOpsCompatHelper.ItemKind;
import com.mb.emotcraft.CrafOpsCompatHelper.ListItem;
import com.mb.emotcraft.EmoteCacheManager;
import com.mb.emotcraft.EmoteCacheManager.EmoteEntry;
import com.mb.emotcraft.render.PooledEmotePreviewRenderer;
import io.github.kosmx.emotes.api.events.client.ClientEmoteAPI;
import io.github.kosmx.emotes.arch.gui.EmoteMenuImpl;
import io.github.kosmx.emotes.executor.dataTypes.screen.IScreen;
import io.github.kosmx.emotes.executor.dataTypes.screen.widgets.IButton;
import io.github.kosmx.emotes.executor.dataTypes.screen.widgets.IWidget;
import io.github.kosmx.emotes.main.screen.IScreenSlave;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import net.minecraft.util.Mth;
import org.lwjgl.glfw.GLFW;

import java.util.Collections;
import java.util.List;
import java.util.UUID;

/**
 * Custom All-Emotes screen:
 * Always uses Split View layout (list/gallery left | 3D preview right, blank when nothing selected).
 * Supports Table mode (default, no hover preview) and Gallery mode, plus optional CrafOps-Compat folders.
 */
public class CustomAllEmotesScreen extends Screen implements IScreenSlave<GuiGraphics, Screen> {

    private static final int BG_80_BLACK = 0xCC000000;
    private static final int CARD_BG = 0x5518181B;
    private static final int CARD_HOVER_BG = 0x8827272A;
    private static final int CARD_SELECTED_BG = 0xAA3F3F46;
    private static final int CARD_BORDER = 0x44FFFFFF;
    private static final int CARD_SELECTED_BORDER = 0xFFFFFFFF;
    private static final int DIVIDER_COLOR = 0x88AAAAAA;
    private static final int WARNING_BG = 0xBB451A03;
    private static final int WARNING_BORDER = 0xFFF59E0B;
    private static final long DOUBLE_CLICK_MS = 240L;
    private static final int GRID_COLS = 3;

    private final Screen parent;
    private final PooledEmotePreviewRenderer gridHoverRenderer = new PooledEmotePreviewRenderer();
    private final PooledEmotePreviewRenderer splitPreviewRenderer = new PooledEmotePreviewRenderer();
    private final ScrollbarHelper scrollbar = new ScrollbarHelper();

    private EditBox searchBox;
    private ViewModeToggleButton viewModeButton;
    private Button configButton;
    private Button cancelButton;

    private List<EmoteEntry> filteredEntries = Collections.emptyList();
    private List<ListItem> displayItems = Collections.emptyList();
    private String currentFolder = "";

    private EmoteEntry selectedEntry = null;
    private ListItem hoveredItem = null;

    private float scrollOffset = 0.0f;
    private float targetScroll = 0.0f;

    private float previewYaw = 0.0f;
    private boolean draggingPreview = false;
    private double lastDragX = 0.0;

    private UUID lastClickedId = null;
    private long lastClickMs = 0L;

    public CustomAllEmotesScreen(Screen parent) {
        super(Component.literal("All Emotes"));
        this.parent = parent;
    }

    @Override
    protected void init() {
        super.init();
        EmoteCacheManager.rebuildIndexIfNeeded();
        String existingQuery = searchBox != null ? searchBox.getValue() : "";
        rebuildDisplayItems(existingQuery);

        int searchX = 16;
        int searchW = computeSearchWidth();
        searchBox = new EditBox(this.font, searchX, 14, searchW, 20, Component.literal("Search emotes..."));
        searchBox.setHint(Component.literal("Search emotes..."));
        searchBox.setValue(existingQuery);
        searchBox.setResponder(this::onSearchChanged);
        addRenderableWidget(searchBox);

        viewModeButton = new ViewModeToggleButton(searchX + searchW + 4, 14, () -> {
            gridHoverRenderer.reset();
            scrollOffset = 0.0f;
            targetScroll = 0.0f;
        });
        addRenderableWidget(viewModeButton);

        int btnW = 76;
        int btnH = 20;
        int margin = 12;
        int btnY = this.height - btnH - margin;
        cancelButton = Button.builder(Component.literal("Cancel"), btn -> onClose())
                .bounds(this.width - margin - btnW, btnY, btnW, btnH)
                .build();
        configButton = Button.builder(Component.literal("Config"), btn -> openConfigScreen())
                .bounds(this.width - margin - btnW * 2 - 6, btnY, btnW, btnH)
                .build();

        addRenderableWidget(configButton);
        addRenderableWidget(cancelButton);
    }

    private void rebuildDisplayItems(String query) {
        filteredEntries = EmoteCacheManager.filter(query);
        displayItems = CrafOpsCompatHelper.buildDisplayItems(filteredEntries, currentFolder, query);
    }

    private void onSearchChanged(String query) {
        rebuildDisplayItems(query);
        scrollOffset = 0.0f;
        targetScroll = 0.0f;
    }

    private void openConfigScreen() {
        gridHoverRenderer.reset();
        splitPreviewRenderer.reset();
        Minecraft.getInstance().setScreen(new EmoteMenuImpl(this));
    }

    @Override
    public void onClose() {
        gridHoverRenderer.reset();
        splitPreviewRenderer.reset();
        Minecraft.getInstance().setScreen(parent);
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }

    private void updateAnimations() {
        scrollOffset = Mth.lerp(0.35f, scrollOffset, targetScroll);
        if (Math.abs(scrollOffset - targetScroll) < 0.25f) {
            scrollOffset = targetScroll;
        }

        if (searchBox != null) {
            int w = computeSearchWidth();
            searchBox.setX(16);
            searchBox.setWidth(w);
            if (viewModeButton != null) {
                viewModeButton.setX(16 + w + 4);
            }
        }
    }

    private String getCountLabel() {
        int total = EmoteCacheManager.getTotalCount();
        int shown = filteredEntries.size();
        return shown == total ? (total + " Emotes") : (shown + " / " + total);
    }

    private int computeSearchWidth() {
        int countW = this.font != null ? this.font.width(getCountLabel()) + 12 : 70;
        return Math.max(96, (int) (this.width * 0.48f) - 24 - 24 - countW);
    }

    private int getGridWidth() {
        return Math.max(180, (int) (this.width * 0.48f) - 24);
    }

    private int getGridTop() {
        return EmoteCacheManager.getDiagnostics().hasIssues() ? 64 : 44;
    }

    private int getGridBottom() {
        return this.height - 42;
    }

    private int getCardGap() {
        return 8;
    }

    private int getCardWidth(int gridWidth) {
        int gap = getCardGap();
        int usableW = Math.max(120, gridWidth - ScrollbarHelper.BAR_WIDTH - 6);
        return Math.max(48, (usableW - gap * (GRID_COLS - 1)) / GRID_COLS);
    }

    private int getCardHeight(int cardWidth) {
        return Math.max(72, (int) (cardWidth * 1.15f));
    }

    private float getMaxScroll() {
        int viewH = Math.max(1, getGridBottom() - getGridTop());
        if (EmoteViewMode.isTable()) {
            int count = displayItems.size();
            int totalH = count * EmoteTableRowRenderer.ROW_HEIGHT + Math.max(0, count - 1) * EmoteTableRowRenderer.ROW_GAP;
            return Math.max(0.0f, totalH - viewH);
        }
        int gridW = getGridWidth();
        int cardW = getCardWidth(gridW);
        int cardH = getCardHeight(cardW);
        int gap = getCardGap();
        int rows = (int) Math.ceil(displayItems.size() / (double) GRID_COLS);
        int totalH = rows * cardH + Math.max(0, rows - 1) * gap;
        return Math.max(0.0f, totalH - viewH);
    }

    @Override
    public void render(GuiGraphics guiGraphics, int mouseX, int mouseY, float partialTick) {
        updateAnimations();

        // 80% black background pushed further back in Z so 3D previews never clip with it
        guiGraphics.pose().pushPose();
        guiGraphics.pose().translate(0.0f, 0.0f, -400.0f);
        guiGraphics.fill(0, 0, this.width, this.height, BG_80_BLACK);
        guiGraphics.pose().popPose();

        renderWarningBanner(guiGraphics);

        // Left side: Table or Gallery list
        renderLeftList(guiGraphics, mouseX, mouseY);

        // Vertical divider line (always shown in Split View layout)
        int dividerX = (int) (this.width * 0.50f);
        guiGraphics.fill(dividerX, 14, dividerX + 1, this.height - 14, DIVIDER_COLOR);

        // Right side: 3D Preview only when an emote is selected; otherwise blank
        if (selectedEntry != null) {
            renderSplitRightPanel(guiGraphics, dividerX);
        } else {
            splitPreviewRenderer.reset();
        }

        super.render(guiGraphics, mouseX, mouseY, partialTick);

        if (viewModeButton != null) {
            String countText = getCountLabel();
            int badgeX = viewModeButton.getX() + viewModeButton.getWidth() + 8;
            int badgeY = viewModeButton.getY() + 6;
            guiGraphics.drawString(this.font, countText, badgeX, badgeY, 0xFFD4D4D8, true);
        }
    }

    private void renderWarningBanner(GuiGraphics guiGraphics) {
        String msg = EmoteCacheManager.getDiagnostics().buildBannerMessage();
        if (msg == null) {
            return;
        }
        int bannerW = getGridWidth();
        int bannerX = 16;
        int bannerY = 40;
        int bannerH = 18;
        guiGraphics.fill(bannerX, bannerY, bannerX + bannerW, bannerY + bannerH, WARNING_BG);
        guiGraphics.renderOutline(bannerX, bannerY, bannerW, bannerH, WARNING_BORDER);
        String clipped = this.font.plainSubstrByWidth(msg, bannerW - 10);
        guiGraphics.drawString(this.font, clipped, bannerX + 5, bannerY + 5, 0xFFFDE68A, false);
    }

    private void renderLeftList(GuiGraphics guiGraphics, int mouseX, int mouseY) {
        int gridX = 16;
        int gridY = getGridTop();
        int gridW = getGridWidth();
        int gridBottom = getGridBottom();
        int gridH = Math.max(1, gridBottom - gridY);
        int contentW = Math.max(120, gridW - ScrollbarHelper.BAR_WIDTH - 6);

        float maxScroll = getMaxScroll();
        targetScroll = Mth.clamp(targetScroll, 0.0f, maxScroll);
        scrollOffset = Mth.clamp(scrollOffset, 0.0f, maxScroll);

        boolean mouseInGrid = mouseX >= gridX && mouseX <= gridX + contentW && mouseY >= gridY && mouseY <= gridBottom;
        ListItem newHovered = null;

        guiGraphics.enableScissor(gridX, gridY, gridX + contentW, gridBottom);
        try {
            if (EmoteViewMode.isTable()) {
                gridHoverRenderer.reset();
                int step = EmoteTableRowRenderer.ROW_HEIGHT + EmoteTableRowRenderer.ROW_GAP;
                int startIdx = Math.max(0, (int) Math.floor(scrollOffset / step));
                int endIdx = Math.min(displayItems.size() - 1, (int) Math.ceil((scrollOffset + gridH) / step));

                for (int i = startIdx; i <= endIdx; i++) {
                    ListItem item = displayItems.get(i);
                    int y = (int) (gridY + i * step - scrollOffset);
                    boolean isHovered = mouseInGrid && mouseX >= gridX && mouseX < gridX + contentW
                            && mouseY >= y && mouseY < y + EmoteTableRowRenderer.ROW_HEIGHT;
                    if (isHovered) {
                        newHovered = item;
                    }
                    boolean isSelected = item.kind == ItemKind.EMOTE && selectedEntry != null
                            && selectedEntry.holder.getUuid().equals(item.emote.holder.getUuid());
                    EmoteTableRowRenderer.renderRow(guiGraphics, this.font, item, gridX, y, contentW, isHovered, isSelected);
                }
            } else {
                int gap = getCardGap();
                int cardW = getCardWidth(gridW);
                int cardH = getCardHeight(cardW);
                int startRow = Math.max(0, (int) Math.floor(scrollOffset / (cardH + gap)));
                int endRow = Math.min(
                        (int) Math.ceil(displayItems.size() / (double) GRID_COLS) - 1,
                        (int) Math.ceil((scrollOffset + gridH) / (cardH + gap))
                );

                for (int row = startRow; row <= endRow; row++) {
                    for (int col = 0; col < GRID_COLS; col++) {
                        int idx = row * GRID_COLS + col;
                        if (idx >= displayItems.size()) break;

                        ListItem item = displayItems.get(idx);
                        int x = gridX + col * (cardW + gap);
                        int y = (int) (gridY + row * (cardH + gap) - scrollOffset);

                        boolean isHovered = mouseInGrid && mouseX >= x && mouseX < x + cardW && mouseY >= y && mouseY < y + cardH;
                        if (isHovered) {
                            newHovered = item;
                        }
                        if (item.kind == ItemKind.EMOTE) {
                            renderGalleryCard(guiGraphics, item.emote, x, y, cardW, cardH, gridY, gridBottom, isHovered);
                        } else {
                            EmoteTableRowRenderer.renderFolderCard(guiGraphics, this.font, item, x, y, cardW, cardH, isHovered);
                        }
                    }
                }
            }
        } finally {
            guiGraphics.disableScissor();
        }

        hoveredItem = newHovered;
        if (EmoteViewMode.isTable() || hoveredItem == null || hoveredItem.kind != ItemKind.EMOTE) {
            gridHoverRenderer.reset();
        }

        int barX = gridX + gridW - ScrollbarHelper.BAR_WIDTH;
        scrollbar.render(guiGraphics, barX, gridY, gridH, scrollOffset, maxScroll, mouseX, mouseY);

        if (displayItems.isEmpty()) {
            guiGraphics.drawCenteredString(
                    this.font,
                    "No emotes match your search",
                    gridX + gridW / 2,
                    gridY + gridH / 2 - 4,
                    0xFFA1A1AA
            );
        }
    }

    private void renderGalleryCard(
            GuiGraphics guiGraphics,
            EmoteEntry entry,
            int x,
            int y,
            int cardW,
            int cardH,
            int gridY,
            int gridBottom,
            boolean isHovered
    ) {
        boolean isSelected = selectedEntry != null && selectedEntry.holder.getUuid().equals(entry.holder.getUuid());

        int bg = isSelected ? CARD_SELECTED_BG : (isHovered ? CARD_HOVER_BG : CARD_BG);
        int border = isSelected ? CARD_SELECTED_BORDER : (entry.hasWarning() ? WARNING_BORDER : CARD_BORDER);

        guiGraphics.fill(x, y, x + cardW, y + cardH, bg);
        guiGraphics.renderOutline(x, y, cardW, cardH, border);

        int modelAreaH = Math.max(28, cardH - 28);
        int clipTop = Math.max(gridY, y + 2);
        int clipBottom = Math.min(gridBottom, y + modelAreaH);
        if (clipBottom > clipTop + 4) {
            int scale = Math.max(14, Math.min(cardW, modelAreaH) / 3);
            gridHoverRenderer.renderPreview(
                    guiGraphics,
                    entry.holder,
                    x + 2,
                    clipTop,
                    cardW - 4,
                    clipBottom - clipTop,
                    x + cardW / 2,
                    y + modelAreaH - 4,
                    scale,
                    0.0f,
                    isHovered,
                    true
            );
        }

        String nameText = this.font.plainSubstrByWidth(entry.displayName, cardW - 8);
        guiGraphics.drawCenteredString(this.font, nameText, x + cardW / 2, y + cardH - 22, 0xFFFFFFFF);

        if (!entry.author.isEmpty()) {
            String authorText = this.font.plainSubstrByWidth(entry.author, cardW - 8);
            guiGraphics.drawCenteredString(this.font, authorText, x + cardW / 2, y + cardH - 11, 0xFFA1A1AA);
        }

        if (entry.hasWarning()) {
            guiGraphics.drawString(this.font, "!", x + cardW - 8, y + 3, 0xFFF59E0B, true);
        }
    }

    private void renderSplitRightPanel(GuiGraphics guiGraphics, int dividerX) {
        int panelX = dividerX + 12;
        int panelW = this.width - panelX - 16;
        int panelTop = 16;
        int panelBottom = this.height - 42;

        if (panelW < 60) return;

        int detailsH = 74;
        int previewH = Math.max(80, (panelBottom - panelTop) - detailsH - 8);
        guiGraphics.pose().pushPose();
        guiGraphics.pose().translate(0.0f, 0.0f, -200.0f);
        guiGraphics.fill(panelX, panelTop, panelX + panelW, panelTop + previewH, 0x4409090B);
        guiGraphics.pose().popPose();
        guiGraphics.renderOutline(panelX, panelTop, panelW, previewH, 0x33FFFFFF);

        int scale = Math.max(24, Math.min(panelW, previewH) / 3);
        splitPreviewRenderer.renderPreview(
                guiGraphics,
                selectedEntry.holder,
                panelX + 2,
                panelTop + 2,
                panelW - 4,
                previewH - 4,
                panelX + panelW / 2,
                panelTop + (int) (previewH * 0.84f),
                scale,
                previewYaw,
                true,
                true
        );

        guiGraphics.drawCenteredString(this.font, "Drag to rotate", panelX + panelW / 2, panelTop + previewH - 12, 0x88D4D4D8);

        int infoY = panelTop + previewH + 8;
        String title = this.font.plainSubstrByWidth(selectedEntry.displayName, panelW - 8);
        guiGraphics.drawString(this.font, title, panelX + 4, infoY, 0xFFFFFFFF, true);

        if (!selectedEntry.author.isEmpty()) {
            String author = this.font.plainSubstrByWidth("Author: " + selectedEntry.author, panelW - 8);
            guiGraphics.drawString(this.font, author, panelX + 4, infoY + 13, 0xFFFBBF24, false);
        }

        if (!selectedEntry.description.isEmpty()) {
            String desc = this.font.plainSubstrByWidth(selectedEntry.description, panelW - 8);
            guiGraphics.drawString(this.font, desc, panelX + 4, infoY + 26, 0xFFD4D4D8, false);
        }

        if (selectedEntry.hasWarning()) {
            String warn = this.font.plainSubstrByWidth(selectedEntry.warningReason, panelW - 8);
            guiGraphics.drawString(this.font, warn, panelX + 4, infoY + 40, 0xFFF59E0B, false);
        }
    }

    @Override
    public boolean mouseClicked(double mouseX, double mouseY, int button) {
        if (super.mouseClicked(mouseX, mouseY, button)) {
            return true;
        }

        if (button == 0) {
            int gridX = 16;
            int gridY = getGridTop();
            int gridW = getGridWidth();
            int gridH = Math.max(1, getGridBottom() - gridY);
            int barX = gridX + gridW - ScrollbarHelper.BAR_WIDTH;
            Float barScroll = scrollbar.handleMouseClicked(mouseX, mouseY, button, barX, gridY, gridH, scrollOffset, getMaxScroll());
            if (barScroll != null) {
                scrollOffset = barScroll;
                targetScroll = barScroll;
                return true;
            }

            if (selectedEntry != null) {
                int dividerX = (int) (this.width * 0.50f);
                if (mouseX > dividerX + 12 && mouseY >= 16 && mouseY <= this.height - 42) {
                    draggingPreview = true;
                    lastDragX = mouseX;
                    return true;
                }
            }

            if (hoveredItem != null) {
                if (hoveredItem.kind == ItemKind.BACK || hoveredItem.kind == ItemKind.FOLDER) {
                    currentFolder = hoveredItem.folderPath;
                    rebuildDisplayItems(searchBox != null ? searchBox.getValue() : "");
                    scrollOffset = 0.0f;
                    targetScroll = 0.0f;
                    return true;
                }

                EmoteEntry entry = hoveredItem.emote;
                long now = System.currentTimeMillis();
                UUID clickedId = entry.holder.getUuid();
                if (clickedId.equals(lastClickedId) && (now - lastClickMs) <= DOUBLE_CLICK_MS) {
                    lastClickedId = null;
                    gridHoverRenderer.reset();
                    splitPreviewRenderer.reset();
                    ClientEmoteAPI.playEmote(entry.holder.getEmote());
                    Minecraft.getInstance().setScreen(null);
                    return true;
                }

                lastClickedId = clickedId;
                lastClickMs = now;
                this.selectedEntry = entry;
                return true;
            }
        }
        return false;
    }

    @Override
    public boolean mouseDragged(double mouseX, double mouseY, int button, double dragX, double dragY) {
        if (scrollbar.isDragging() && button == 0) {
            int gridH = Math.max(1, getGridBottom() - getGridTop());
            Float barScroll = scrollbar.handleMouseDragged(mouseY, gridH, getMaxScroll());
            if (barScroll != null) {
                scrollOffset = barScroll;
                targetScroll = barScroll;
                return true;
            }
        }
        if (draggingPreview && button == 0) {
            double delta = mouseX - lastDragX;
            lastDragX = mouseX;
            previewYaw += (float) (delta * 0.85);
            return true;
        }
        return super.mouseDragged(mouseX, mouseY, button, dragX, dragY);
    }

    @Override
    public boolean mouseReleased(double mouseX, double mouseY, int button) {
        if (scrollbar.handleMouseReleased(button)) {
            return true;
        }
        if (button == 0 && draggingPreview) {
            draggingPreview = false;
            return true;
        }
        return super.mouseReleased(mouseX, mouseY, button);
    }

    @Override
    public boolean mouseScrolled(double mouseX, double mouseY, double delta) {
        int gridX = 16;
        int gridW = getGridWidth();
        if (mouseX >= gridX && mouseX <= gridX + gridW && mouseY >= getGridTop() && mouseY <= getGridBottom()) {
            targetScroll = Mth.clamp(targetScroll - (float) (delta * 36.0), 0.0f, getMaxScroll());
            return true;
        }
        return super.mouseScrolled(mouseX, mouseY, delta);
    }

    @Override
    public boolean keyPressed(int keyCode, int scanCode, int modifiers) {
        if (keyCode == GLFW.GLFW_KEY_ESCAPE && selectedEntry != null) {
            selectedEntry = null;
            splitPreviewRenderer.reset();
            return true;
        }
        boolean ctrl = (modifiers & GLFW.GLFW_MOD_CONTROL) != 0;
        if (ctrl && keyCode == GLFW.GLFW_KEY_F && searchBox != null) {
            this.setFocused(searchBox);
            return true;
        }
        int viewH = Math.max(1, getGridBottom() - getGridTop());
        if (keyCode == GLFW.GLFW_KEY_PAGE_DOWN) {
            targetScroll = Mth.clamp(targetScroll + viewH * 0.85f, 0.0f, getMaxScroll());
            return true;
        }
        if (keyCode == GLFW.GLFW_KEY_PAGE_UP) {
            targetScroll = Mth.clamp(targetScroll - viewH * 0.85f, 0.0f, getMaxScroll());
            return true;
        }
        if (ctrl && keyCode == GLFW.GLFW_KEY_HOME) {
            targetScroll = 0.0f;
            return true;
        }
        if (ctrl && keyCode == GLFW.GLFW_KEY_END) {
            targetScroll = getMaxScroll();
            return true;
        }
        return super.keyPressed(keyCode, scanCode, modifiers);
    }

    // --- IScreenSlave<GuiGraphics, Screen> implementation ---

    @Override
    public Screen getScreen() {
        return this;
    }

    @Override
    public void openThisScreen() {
        Minecraft.getInstance().setScreen(this);
    }

    @Override
    public int getWidth() {
        return this.width;
    }

    @Override
    public int getHeight() {
        return this.height;
    }

    @Override
    public void setInitialFocus(IWidget widget) {}

    @Override
    public void setFocused(IWidget widget) {}

    @Override
    public void addToChildren(IWidget widget) {}

    @Override
    public void addToButtons(IButton button) {}

    @Override
    public void openParent() {
        onClose();
    }

    @Override
    public void addButtonsToChildren() {}

    @Override
    public void emotesRenderBackgroundTexture(GuiGraphics guiGraphics) {
        guiGraphics.fill(0, 0, this.width, this.height, BG_80_BLACK);
    }

    @Override
    public void renderBackground(GuiGraphics guiGraphics) {
        guiGraphics.fill(0, 0, this.width, this.height, BG_80_BLACK);
    }

    @Override
    public void openScreen(IScreen<Screen> screen) {
        if (screen != null) {
            Minecraft.getInstance().setScreen(screen.getScreen());
        }
    }
}
