package com.mb.emotcraft.gui;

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
 * Custom All-Emotes screen combining:
 * - Screen 2: 80% black translucent 6-column Gallery Mode with hover animations
 * - Screen 3: Smoothly animated Split View (3-column Gallery left | 3D draggable looping preview + details right)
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
    private static final long TRANSITION_MS = 240L;

    private final Screen parent;
    private final PooledEmotePreviewRenderer gridHoverRenderer = new PooledEmotePreviewRenderer();
    private final PooledEmotePreviewRenderer splitPreviewRenderer = new PooledEmotePreviewRenderer();
    private final ScrollbarHelper scrollbar = new ScrollbarHelper();

    private EditBox searchBox;
    private Button configButton;
    private Button cancelButton;

    private List<EmoteEntry> filteredEntries = Collections.emptyList();
    private EmoteEntry selectedEntry = null;
    private EmoteEntry hoveredEntry = null;

    private float scrollOffset = 0.0f;
    private float targetScroll = 0.0f;
    private float splitProgress = 0.0f;
    private float splitStart = 0.0f;
    private float splitTarget = 0.0f;
    private long splitAnimStartMs = 0L;

    private float previewYaw = 0.0f;
    private boolean draggingPreview = false;
    private double lastDragX = 0.0;

    private UUID lastClickedId = null;
    private long lastClickMs = 0L;
    private EmoteEntry pendingSelectEntry = null;
    private long pendingSelectAtMs = 0L;

    public CustomAllEmotesScreen(Screen parent) {
        super(Component.literal("All Emotes"));
        this.parent = parent;
    }

    @Override
    protected void init() {
        super.init();
        EmoteCacheManager.rebuildIndexIfNeeded();
        String existingQuery = searchBox != null ? searchBox.getValue() : "";
        filteredEntries = EmoteCacheManager.filter(existingQuery);

        int searchW = computeSearchWidth(splitProgress);
        int searchX = computeSearchX(splitProgress, searchW);
        searchBox = new EditBox(this.font, searchX, 14, searchW, 20, Component.literal("Search emotes..."));
        searchBox.setHint(Component.literal("Search emotes..."));
        searchBox.setValue(existingQuery);
        searchBox.setResponder(this::onSearchChanged);
        addRenderableWidget(searchBox);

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

    private void onSearchChanged(String query) {
        filteredEntries = EmoteCacheManager.filter(query);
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
        if (pendingSelectEntry != null && (System.currentTimeMillis() - pendingSelectAtMs) >= DOUBLE_CLICK_MS) {
            EmoteEntry toSelect = pendingSelectEntry;
            pendingSelectEntry = null;
            selectEmoteForPreview(toSelect);
        }

        if (splitProgress != splitTarget) {
            long elapsed = System.currentTimeMillis() - splitAnimStartMs;
            float t = Mth.clamp(elapsed / (float) TRANSITION_MS, 0.0f, 1.0f);
            float eased = 1.0f - (float) Math.pow(1.0f - t, 3.0);
            splitProgress = Mth.lerp(eased, splitStart, splitTarget);
            if (t >= 1.0f) {
                splitProgress = splitTarget;
            }
        }

        scrollOffset = Mth.lerp(0.35f, scrollOffset, targetScroll);
        if (Math.abs(scrollOffset - targetScroll) < 0.25f) {
            scrollOffset = targetScroll;
        }

        if (searchBox != null) {
            int w = computeSearchWidth(splitProgress);
            int x = computeSearchX(splitProgress, w);
            searchBox.setX(x);
            searchBox.setWidth(w);
        }
    }

    private String getCountLabel() {
        int total = EmoteCacheManager.getTotalCount();
        int shown = filteredEntries.size();
        return shown == total ? (total + " Emotes") : (shown + " / " + total);
    }

    private int computeSearchWidth(float progress) {
        int countW = this.font != null ? this.font.width(getCountLabel()) + 12 : 70;
        int fullW = Math.min(420, (int) (this.width * 0.60f));
        int splitW = Math.max(110, (int) (this.width * 0.48f) - 24 - countW);
        return (int) Mth.lerp(progress, fullW, splitW);
    }

    private int computeSearchX(float progress, int searchW) {
        int centerX = (this.width - searchW) / 2;
        int leftX = 16;
        return (int) Mth.lerp(progress, centerX, leftX);
    }

    private int getGridColumns() {
        return splitProgress >= 0.5f ? 3 : 6;
    }

    private int getGridWidth() {
        float maxW = this.width - 32.0f;
        float splitW = this.width * 0.48f - 24.0f;
        return Math.max(180, (int) Mth.lerp(splitProgress, maxW, splitW));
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

    private int getCardWidth(int cols, int gridWidth) {
        int gap = getCardGap();
        int usableW = Math.max(120, gridWidth - ScrollbarHelper.BAR_WIDTH - 6);
        return Math.max(48, (usableW - gap * (cols - 1)) / cols);
    }

    private int getCardHeight(int cardWidth) {
        return Math.max(72, (int) (cardWidth * 1.15f));
    }

    private float getMaxScroll() {
        int cols = getGridColumns();
        int gridW = getGridWidth();
        int cardW = getCardWidth(cols, gridW);
        int cardH = getCardHeight(cardW);
        int gap = getCardGap();
        int rows = (int) Math.ceil(filteredEntries.size() / (double) cols);
        int totalH = rows * cardH + Math.max(0, rows - 1) * gap;
        int viewH = Math.max(1, getGridBottom() - getGridTop());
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

        // Diagnostic warning banner (only shown if BendyLib / PlayerAnimator missing or broken joints)
        renderWarningBanner(guiGraphics);

        // Gallery Grid (left or full)
        renderGalleryGrid(guiGraphics, mouseX, mouseY);

        // Split View Right Panel (animated reveal)
        if (splitProgress > 0.02f && selectedEntry != null) {
            renderSplitRightPanel(guiGraphics, mouseX, mouseY);
        }

        // Render SearchBox & Bottom-Right Buttons on top
        super.render(guiGraphics, mouseX, mouseY, partialTick);

        // Emote count next to search bar (both Gallery & Split View)
        if (searchBox != null) {
            String countText = getCountLabel();
            int badgeX = searchBox.getX() + searchBox.getWidth() + 8;
            int badgeY = searchBox.getY() + 6;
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

    private void renderGalleryGrid(GuiGraphics guiGraphics, int mouseX, int mouseY) {
        int gridX = 16;
        int gridY = getGridTop();
        int gridW = getGridWidth();
        int gridBottom = getGridBottom();
        int gridH = Math.max(1, gridBottom - gridY);
        int contentW = Math.max(120, gridW - ScrollbarHelper.BAR_WIDTH - 6);

        int cols = getGridColumns();
        int gap = getCardGap();
        int cardW = getCardWidth(cols, gridW);
        int cardH = getCardHeight(cardW);

        float maxScroll = getMaxScroll();
        targetScroll = Mth.clamp(targetScroll, 0.0f, maxScroll);
        scrollOffset = Mth.clamp(scrollOffset, 0.0f, maxScroll);

        boolean mouseInGrid = mouseX >= gridX && mouseX <= gridX + contentW && mouseY >= gridY && mouseY <= gridBottom;
        EmoteEntry newHovered = null;

        guiGraphics.enableScissor(gridX, gridY, gridX + contentW, gridBottom);
        try {
            int startRow = Math.max(0, (int) Math.floor(scrollOffset / (cardH + gap)));
            int endRow = Math.min(
                    (int) Math.ceil(filteredEntries.size() / (double) cols) - 1,
                    (int) Math.ceil((scrollOffset + gridH) / (cardH + gap))
            );

            for (int row = startRow; row <= endRow; row++) {
                for (int col = 0; col < cols; col++) {
                    int idx = row * cols + col;
                    if (idx >= filteredEntries.size()) break;

                    EmoteEntry entry = filteredEntries.get(idx);
                    int x = gridX + col * (cardW + gap);
                    int y = (int) (gridY + row * (cardH + gap) - scrollOffset);

                    boolean isHovered = mouseInGrid && mouseX >= x && mouseX < x + cardW && mouseY >= y && mouseY < y + cardH;
                    if (isHovered) {
                        newHovered = entry;
                    }
                    renderGalleryCard(guiGraphics, entry, x, y, cardW, cardH, gridY, gridBottom, isHovered);
                }
            }
        } finally {
            guiGraphics.disableScissor();
        }

        hoveredEntry = newHovered;
        if (hoveredEntry == null) {
            gridHoverRenderer.reset();
        }

        int barX = gridX + gridW - ScrollbarHelper.BAR_WIDTH;
        scrollbar.render(guiGraphics, barX, gridY, gridH, scrollOffset, maxScroll, mouseX, mouseY);

        if (filteredEntries.isEmpty()) {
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

    private void renderSplitRightPanel(GuiGraphics guiGraphics, int mouseX, int mouseY) {
        int dividerX = (int) (this.width * 0.50f);
        int panelX = dividerX + 12;
        int panelW = this.width - panelX - 16;
        int panelTop = 16;
        int panelBottom = this.height - 42;

        // Vertical divider line
        int divAlpha = (int) (0x88 * splitProgress) << 24;
        guiGraphics.fill(dividerX, 14, dividerX + 1, this.height - 14, divAlpha | (DIVIDER_COLOR & 0x00FFFFFF));

        if (panelW < 60) return;

        // 3D Preview Box (upper ~62% of right panel)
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

        // Drag hint
        guiGraphics.drawCenteredString(this.font, "Drag to rotate", panelX + panelW / 2, panelTop + previewH - 12, 0x88D4D4D8);

        // Emote Details (bottom-right above buttons)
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

            // Check if dragging inside right preview panel
            if (selectedEntry != null && splitProgress >= 0.5f) {
                int dividerX = (int) (this.width * 0.50f);
                if (mouseX > dividerX + 12 && mouseY >= 16 && mouseY <= this.height - 42) {
                    draggingPreview = true;
                    lastDragX = mouseX;
                    return true;
                }
            }

            // Check card click
            if (hoveredEntry != null) {
                long now = System.currentTimeMillis();
                UUID clickedId = hoveredEntry.holder.getUuid();
                if (clickedId.equals(lastClickedId) && (now - lastClickMs) <= DOUBLE_CLICK_MS) {
                    // Double-click: play emote in-world immediately without entering Split View
                    pendingSelectEntry = null;
                    lastClickedId = null;
                    gridHoverRenderer.reset();
                    splitPreviewRenderer.reset();
                    ClientEmoteAPI.playEmote(hoveredEntry.holder.getEmote());
                    Minecraft.getInstance().setScreen(null);
                    return true;
                }

                lastClickedId = clickedId;
                lastClickMs = now;
                if (selectedEntry == null) {
                    // Wait briefly for possible double-click before starting Split View transition
                    pendingSelectEntry = hoveredEntry;
                    pendingSelectAtMs = now;
                } else {
                    // Already in Split View: switch preview immediately
                    selectEmoteForPreview(hoveredEntry);
                }
                return true;
            }
        }
        return false;
    }

    private void selectEmoteForPreview(EmoteEntry entry) {
        this.selectedEntry = entry;
        if (this.splitTarget < 1.0f) {
            this.splitStart = this.splitProgress;
            this.splitTarget = 1.0f;
            this.splitAnimStartMs = System.currentTimeMillis();
        }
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
        // ESC closes Split View back to Gallery first, or closes screen
        if (keyCode == 256 && selectedEntry != null && splitTarget > 0.5f) {
            selectedEntry = null;
            splitStart = splitProgress;
            splitTarget = 0.0f;
            splitAnimStartMs = System.currentTimeMillis();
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

    // --- IScreenSlave<GuiGraphics, Screen> implementation for Emotecraft integration ---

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
    public void setInitialFocus(IWidget widget) {
        // No-op: managed by Screen.init
    }

    @Override
    public void setFocused(IWidget widget) {
        // No-op: managed by Screen.init
    }

    @Override
    public void addToChildren(IWidget widget) {
        // No-op
    }

    @Override
    public void addToButtons(IButton button) {
        // No-op
    }

    @Override
    public void openParent() {
        onClose();
    }

    @Override
    public void addButtonsToChildren() {
        // No-op
    }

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
