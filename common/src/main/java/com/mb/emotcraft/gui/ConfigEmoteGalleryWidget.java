package com.mb.emotcraft.gui;

import com.mb.emotcraft.EmoteCacheManager;
import com.mb.emotcraft.EmoteCacheManager.EmoteEntry;
import com.mb.emotcraft.render.PooledEmotePreviewRenderer;
import io.github.kosmx.emotes.arch.gui.screen.IDrawableImpl;
import io.github.kosmx.emotes.main.EmoteHolder;
import io.github.kosmx.emotes.main.screen.widget.IEmoteListWidgetHelper;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Renderable;
import net.minecraft.client.gui.components.events.GuiEventListener;
import net.minecraft.client.gui.narration.NarratableEntry;
import net.minecraft.client.gui.narration.NarrationElementOutput;
import net.minecraft.util.Mth;

import java.util.Collections;
import java.util.List;
import java.util.function.Supplier;

/**
 * Fast, 3-column Gallery widget replacing Emotecraft's laggy 1-column ObjectSelectionList
 * on the Config Emote screen (EmoteMenuImpl).
 */
public class ConfigEmoteGalleryWidget implements
        IEmoteListWidgetHelper<GuiGraphics, GuiEventListener>,
        IDrawableImpl,
        Renderable,
        GuiEventListener,
        NarratableEntry {

    private static final int COLS = 3;
    private static final int GAP = 6;
    private static final int CARD_BG = 0x6618181B;
    private static final int CARD_HOVER_BG = 0x9927272A;
    private static final int CARD_SELECTED_BG = 0xBB3F3F46;
    private static final int CARD_BORDER = 0x44FFFFFF;
    private static final int CARD_SELECTED_BORDER = 0xFFFFFFFF;

    private static final PooledEmotePreviewRenderer HOVER_RENDERER = new PooledEmotePreviewRenderer();

    private final ScrollbarHelper scrollbar = new ScrollbarHelper();

    private int left = 12;
    private final int top;
    private final int width;
    private final int bottom;

    private List<EmoteEntry> filteredEntries = Collections.emptyList();
    private EmoteEntry selectedEntry = null;
    private EmoteEntry hoveredEntry = null;
    private boolean focused = false;
    private float scrollOffset = 0.0f;

    public ConfigEmoteGalleryWidget(int boxWidth, int boxHeight, int top, int bottom) {
        this.width = Math.max(160, boxWidth);
        this.top = top;
        this.bottom = bottom;
        EmoteCacheManager.rebuildIndexIfNeeded();
        this.filteredEntries = EmoteCacheManager.filter("");
    }

    @Override
    public GuiEventListener get() {
        return this;
    }

    @Override
    public void emotesSetLeftPos(int left) {
        this.left = left;
    }

    @Override
    public void setEmotes(Iterable<EmoteHolder> emotes, boolean showEmpty) {
        EmoteCacheManager.rebuildIndexIfNeeded();
        this.filteredEntries = EmoteCacheManager.filter("");
        this.scrollOffset = 0.0f;
    }

    @Override
    public void filter(Supplier<String> querySupplier) {
        String query = querySupplier != null ? querySupplier.get() : "";
        this.filteredEntries = EmoteCacheManager.filter(query);
        this.scrollOffset = Mth.clamp(this.scrollOffset, 0.0f, getMaxScroll());
    }

    @Override
    public IEmoteEntry<GuiGraphics> getSelectedEntry() {
        if (selectedEntry == null) {
            return null;
        }
        return new SelectedEntryAdapter(selectedEntry.holder);
    }

    private static final class SelectedEntryAdapter implements IEmoteEntry<GuiGraphics>, IDrawableImpl {
        private final EmoteHolder holder;

        private SelectedEntryAdapter(EmoteHolder holder) {
            this.holder = holder;
        }

        @Override
        public EmoteHolder getEmote() {
            return holder;
        }
    }

    @Override
    public void render(GuiGraphics guiGraphics, int mouseX, int mouseY, float partialTick) {
        renderThis(guiGraphics, mouseX, mouseY, partialTick);
    }

    @Override
    public void renderThis(GuiGraphics guiGraphics, int mouseX, int mouseY, float partialTick) {
        int viewH = Math.max(1, bottom - top);
        int contentW = Math.max(120, width - ScrollbarHelper.BAR_WIDTH - 6);
        int cardW = Math.max(42, (contentW - GAP * (COLS - 1)) / COLS);
        int cardH = Math.max(66, (int) (cardW * 1.12f));

        float maxScroll = getMaxScroll(cardH);
        scrollOffset = Mth.clamp(scrollOffset, 0.0f, maxScroll);

        // Subtle dark container background (80% black)
        guiGraphics.fill(left, top, left + width, bottom, 0x88000000);

        boolean mouseInGrid = mouseX >= left && mouseX <= left + contentW && mouseY >= top && mouseY <= bottom;
        EmoteEntry newHovered = null;
        Font font = Minecraft.getInstance().font;

        guiGraphics.enableScissor(left, top, left + contentW, bottom);
        try {
            int totalRows = (int) Math.ceil(filteredEntries.size() / (double) COLS);
            int startRow = Math.max(0, (int) Math.floor(scrollOffset / (cardH + GAP)));
            int endRow = Math.min(totalRows - 1, (int) Math.ceil((scrollOffset + viewH) / (cardH + GAP)));

            for (int row = startRow; row <= endRow; row++) {
                for (int col = 0; col < COLS; col++) {
                    int idx = row * COLS + col;
                    if (idx >= filteredEntries.size()) break;

                    EmoteEntry entry = filteredEntries.get(idx);
                    int x = left + col * (cardW + GAP);
                    int y = (int) (top + row * (cardH + GAP) - scrollOffset);

                    boolean isHovered = mouseInGrid && mouseX >= x && mouseX < x + cardW && mouseY >= y && mouseY < y + cardH;
                    if (isHovered) {
                        newHovered = entry;
                    }
                    boolean isSelected = selectedEntry != null && selectedEntry.holder.getUuid().equals(entry.holder.getUuid());

                    int bg = isSelected ? CARD_SELECTED_BG : (isHovered ? CARD_HOVER_BG : CARD_BG);
                    int border = isSelected ? CARD_SELECTED_BORDER : CARD_BORDER;

                    guiGraphics.fill(x, y, x + cardW, y + cardH, bg);
                    guiGraphics.renderOutline(x, y, cardW, cardH, border);

                    int modelAreaH = Math.max(26, cardH - 24);
                    int clipTop = Math.max(top, y + 2);
                    int clipBottom = Math.min(bottom, y + modelAreaH);
                    if (clipBottom > clipTop + 4) {
                        int scale = Math.max(13, Math.min(cardW, modelAreaH) / 3);
                        HOVER_RENDERER.renderPreview(
                                guiGraphics,
                                entry.holder,
                                x + 2,
                                clipTop,
                                cardW - 4,
                                clipBottom - clipTop,
                                x + cardW / 2,
                                y + modelAreaH - 3,
                                scale,
                                0.0f,
                                isHovered && !scrollbar.isDragging(),
                                true
                        );
                    }

                    String nameText = font.plainSubstrByWidth(entry.displayName, cardW - 6);
                    guiGraphics.drawCenteredString(font, nameText, x + cardW / 2, y + cardH - 20, 0xFFFFFFFF);

                    if (!entry.author.isEmpty()) {
                        String authorText = font.plainSubstrByWidth(entry.author, cardW - 6);
                        guiGraphics.drawCenteredString(font, authorText, x + cardW / 2, y + cardH - 10, 0xFFA1A1AA);
                    }
                }
            }
        } finally {
            guiGraphics.disableScissor();
        }

        hoveredEntry = newHovered;
        if (hoveredEntry == null) {
            HOVER_RENDERER.reset();
        }

        int barX = left + width - ScrollbarHelper.BAR_WIDTH - 2;
        scrollbar.render(guiGraphics, barX, top, viewH, scrollOffset, maxScroll, mouseX, mouseY);
    }

    private int getCardWidth() {
        int contentW = Math.max(120, width - ScrollbarHelper.BAR_WIDTH - 6);
        return Math.max(42, (contentW - GAP * (COLS - 1)) / COLS);
    }

    private int getCardHeight() {
        return Math.max(66, (int) (getCardWidth() * 1.12f));
    }

    private float getMaxScroll() {
        return getMaxScroll(getCardHeight());
    }

    private float getMaxScroll(int cardH) {
        int rows = (int) Math.ceil(filteredEntries.size() / (double) COLS);
        int totalH = rows * cardH + Math.max(0, rows - 1) * GAP;
        int viewH = Math.max(1, bottom - top);
        return Math.max(0.0f, totalH - viewH);
    }

    @Override
    public boolean mouseClicked(double mouseX, double mouseY, int button) {
        int viewH = Math.max(1, bottom - top);
        int barX = left + width - ScrollbarHelper.BAR_WIDTH - 2;
        float maxScroll = getMaxScroll();

        Float barScroll = scrollbar.handleMouseClicked(mouseX, mouseY, button, barX, top, viewH, scrollOffset, maxScroll);
        if (barScroll != null) {
            scrollOffset = barScroll;
            return true;
        }

        if ((button == 0 || button == 1) && mouseX >= left && mouseX <= left + width && mouseY >= top && mouseY <= bottom) {
            if (hoveredEntry != null) {
                selectedEntry = hoveredEntry;
                return true;
            }
        }
        return false;
    }

    public boolean jumpPage(int direction) {
        int viewH = Math.max(1, bottom - top);
        float maxScroll = getMaxScroll();
        if (direction == 0) {
            scrollOffset = 0.0f;
            return true;
        }
        if (direction == Integer.MAX_VALUE) {
            scrollOffset = maxScroll;
            return true;
        }
        scrollOffset = Mth.clamp(scrollOffset + direction * (viewH * 0.85f), 0.0f, maxScroll);
        return true;
    }

    @Override
    public boolean mouseDragged(double mouseX, double mouseY, int button, double dragX, double dragY) {
        int viewH = Math.max(1, bottom - top);
        Float barScroll = scrollbar.handleMouseDragged(mouseY, viewH, getMaxScroll());
        if (barScroll != null) {
            scrollOffset = barScroll;
            return true;
        }
        return false;
    }

    @Override
    public boolean mouseReleased(double mouseX, double mouseY, int button) {
        return scrollbar.handleMouseReleased(button);
    }

    @Override
    public boolean isMouseOver(double mouseX, double mouseY) {
        return mouseX >= left && mouseX <= left + width && mouseY >= top && mouseY <= bottom;
    }

    @Override
    public boolean mouseScrolled(double mouseX, double mouseY, double delta) {
        if (mouseX >= left && mouseX <= left + width && mouseY >= top && mouseY <= bottom) {
            scrollOffset = Mth.clamp(scrollOffset - (float) (delta * 32.0), 0.0f, getMaxScroll());
            return true;
        }
        return false;
    }

    @Override
    public boolean emotes_mouseClicked(double mouseX, double mouseY, int button) {
        return mouseClicked(mouseX, mouseY, button);
    }

    @Override
    public boolean emotes_mouseScrolled(double mouseX, double mouseY, double delta) {
        return mouseScrolled(mouseX, mouseY, delta);
    }

    @Override
    public void setFocused(boolean focused) {
        this.focused = focused;
    }

    @Override
    public boolean isFocused() {
        return focused;
    }

    @Override
    public NarrationPriority narrationPriority() {
        return NarrationPriority.NONE;
    }

    @Override
    public void updateNarration(NarrationElementOutput output) {
        // No-op
    }
}
