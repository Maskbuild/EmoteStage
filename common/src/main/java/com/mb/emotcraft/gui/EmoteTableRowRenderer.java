package com.mb.emotcraft.gui;

import com.mb.emotcraft.CrafOpsCompatHelper.ItemKind;
import com.mb.emotcraft.CrafOpsCompatHelper.ListItem;
import com.mb.emotcraft.EmoteCacheManager.EmoteEntry;
import io.github.kosmx.emotes.arch.executor.types.IdentifierImpl;
import io.github.kosmx.emotes.executor.dataTypes.IIdentifier;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.renderer.texture.AbstractTexture;
import net.minecraft.resources.ResourceLocation;

/**
 * Shared renderer for Table-mode rows (icon/logo, name, description, author)
 * and optional CrafOps-Compat folder rows. Does not render 3D hover previews.
 */
public final class EmoteTableRowRenderer {

    public static final int ROW_HEIGHT = 40;
    public static final int ROW_GAP = 3;

    private static final int BG_NORMAL = 0x6618181B;
    private static final int BG_HOVER = 0x9927272A;
    private static final int BG_SELECTED = 0xBB3F3F46;
    private static final int BORDER_NORMAL = 0x44FFFFFF;
    private static final int BORDER_SELECTED = 0xFFFFFFFF;
    private static final int BORDER_WARNING = 0xFFF59E0B;

    private EmoteTableRowRenderer() {}

    public static void renderRow(
            GuiGraphics guiGraphics,
            Font font,
            ListItem item,
            int x,
            int y,
            int rowW,
            boolean isHovered,
            boolean isSelected
    ) {
        if (item.kind == ItemKind.BACK || item.kind == ItemKind.FOLDER) {
            int bg = isHovered ? BG_HOVER : BG_NORMAL;
            guiGraphics.fill(x, y, x + rowW, y + ROW_HEIGHT, bg);
            guiGraphics.renderOutline(x, y, rowW, ROW_HEIGHT, BORDER_NORMAL);

            // Simple pixel folder icon
            int ix = x + 6;
            int iy = y + 8;
            int folderColor = item.kind == ItemKind.BACK ? 0xFFA1A1AA : 0xFFFBBF24;
            guiGraphics.fill(ix, iy, ix + 10, iy + 3, folderColor);
            guiGraphics.fill(ix, iy + 3, ix + 24, iy + 22, folderColor);
            guiGraphics.fill(ix + 2, iy + 5, ix + 22, iy + 20, 0xFF27272A);

            int textX = x + 38;
            int textW = Math.max(20, rowW - 44);
            if (item.kind == ItemKind.BACK) {
                guiGraphics.drawString(font, ".. (Back)", textX, y + 10, 0xFFFFFFFF, true);
                guiGraphics.drawString(font, "Return to parent folder", textX, y + 22, 0xFFA1A1AA, false);
            } else {
                String name = font.plainSubstrByWidth(item.folderName, textW);
                guiGraphics.drawString(font, name, textX, y + 10, 0xFFFDE68A, true);
                String sub = item.folderEmoteCount + (item.folderEmoteCount == 1 ? " emote" : " emotes");
                guiGraphics.drawString(font, sub, textX, y + 22, 0xFFA1A1AA, false);
            }
            return;
        }

        EmoteEntry entry = item.emote;
        int bg = isSelected ? BG_SELECTED : (isHovered ? BG_HOVER : BG_NORMAL);
        int border = isSelected ? BORDER_SELECTED : (entry.hasWarning() ? BORDER_WARNING : BORDER_NORMAL);

        guiGraphics.fill(x, y, x + rowW, y + ROW_HEIGHT, bg);
        guiGraphics.renderOutline(x, y, rowW, ROW_HEIGHT, border);

        // Emote icon/logo on the left (32x32)
        int iconX = x + 4;
        int iconY = y + 4;
        int iconSize = 32;
        ResourceLocation iconLoc = resolveIcon(entry);
        if (iconLoc != null) {
            guiGraphics.blit(iconLoc, iconX, iconY, 0, 0, iconSize, iconSize, iconSize, iconSize);
        } else {
            guiGraphics.fill(iconX, iconY, iconX + iconSize, iconY + iconSize, 0x44000000);
            guiGraphics.renderOutline(iconX, iconY, iconSize, iconSize, 0x33FFFFFF);
            String initial = entry.displayName.isEmpty() ? "?" : entry.displayName.substring(0, 1).toUpperCase();
            guiGraphics.drawCenteredString(font, initial, iconX + iconSize / 2, iconY + 12, 0xFF71717A);
        }

        int textX = x + 42;
        int textW = Math.max(20, rowW - 48);

        String nameText = font.plainSubstrByWidth(entry.displayName, textW);
        guiGraphics.drawString(font, nameText, textX, y + 5, 0xFFFFFFFF, true);

        boolean hasDesc = entry.description != null && !entry.description.isEmpty();
        boolean hasAuthor = entry.author != null && !entry.author.isEmpty();

        if (hasDesc) {
            String descText = font.plainSubstrByWidth(entry.description, textW);
            guiGraphics.drawString(font, descText, textX, y + 16, 0xFFA1A1AA, false);
        }

        if (hasAuthor) {
            String authorText = font.plainSubstrByWidth(entry.author, textW);
            int authorY = hasDesc ? (y + 27) : (y + 18);
            guiGraphics.drawString(font, authorText, textX, authorY, 0xFFFBBF24, false);
        }

        if (entry.hasWarning()) {
            guiGraphics.drawString(font, "!", x + rowW - 8, y + 4, BORDER_WARNING, true);
        }
    }

    public static void renderFolderCard(
            GuiGraphics guiGraphics,
            Font font,
            ListItem item,
            int x,
            int y,
            int cardW,
            int cardH,
            boolean isHovered
    ) {
        int bg = isHovered ? BG_HOVER : BG_NORMAL;
        guiGraphics.fill(x, y, x + cardW, y + cardH, bg);
        guiGraphics.renderOutline(x, y, cardW, cardH, BORDER_NORMAL);

        int cx = x + cardW / 2;
        int cy = y + Math.max(12, (cardH - 28) / 2);
        int folderColor = item.kind == ItemKind.BACK ? 0xFFA1A1AA : 0xFFFBBF24;
        guiGraphics.fill(cx - 12, cy - 8, cx - 2, cy - 5, folderColor);
        guiGraphics.fill(cx - 12, cy - 5, cx + 12, cy + 11, folderColor);
        guiGraphics.fill(cx - 10, cy - 3, cx + 10, cy + 9, 0xFF27272A);

        if (item.kind == ItemKind.BACK) {
            guiGraphics.drawCenteredString(font, "..", cx, y + cardH - 22, 0xFFFFFFFF);
            guiGraphics.drawCenteredString(font, "Back", cx, y + cardH - 11, 0xFFA1A1AA);
        } else {
            String name = font.plainSubstrByWidth(item.folderName, cardW - 8);
            guiGraphics.drawCenteredString(font, name, cx, y + cardH - 22, 0xFFFDE68A);
            String sub = item.folderEmoteCount + " emotes";
            guiGraphics.drawCenteredString(font, sub, cx, y + cardH - 11, 0xFFA1A1AA);
        }
    }

    private static ResourceLocation resolveIcon(EmoteEntry entry) {
        if (entry == null || entry.holder == null || entry.holder.nativeIcon == null) {
            return null;
        }
        IIdentifier icon = entry.holder.getIconIdentifier();
        if (icon instanceof IdentifierImpl impl) {
            ResourceLocation loc = impl.get();
            if (loc != null) {
                AbstractTexture tex = Minecraft.getInstance().getTextureManager().getTexture(loc, null);
                if (tex != null) {
                    return loc;
                }
            }
        }
        return null;
    }
}
