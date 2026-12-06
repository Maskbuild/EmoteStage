package com.mb.emotcraft.render;

import com.mojang.authlib.GameProfile;
import com.mojang.blaze3d.systems.RenderSystem;
import dev.kosmx.playerAnim.api.IPlayer;
import dev.kosmx.playerAnim.core.data.KeyframeAnimation;
import io.github.kosmx.emotes.api.proxy.AbstractNetworkInstance;
import io.github.kosmx.emotes.arch.executor.types.IdentifierImpl;
import io.github.kosmx.emotes.executor.emotePlayer.IEmotePlayerEntity;
import io.github.kosmx.emotes.main.EmoteHolder;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.inventory.InventoryScreen;
import net.minecraft.client.renderer.texture.AbstractTexture;
import net.minecraft.client.renderer.texture.MissingTextureAtlasSprite;
import net.minecraft.resources.ResourceLocation;
import org.joml.Quaternionf;
import org.lwjgl.opengl.GL11;

import java.io.ByteArrayInputStream;
import java.nio.ByteBuffer;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

/**
 * Pooled 3D emote preview renderer.
 * Only one animated dummy player ticks at 20 TPS (for hover or selected preview),
 * while idle gallery cards use cached PNG icons or an LRU pool of static posed dummies to eliminate lag.
 */
public final class PooledEmotePreviewRenderer {

    private static final long TICK_INTERVAL_NS = 50_000_000L; // 20 TPS
    private static final int MAX_STATIC_DUMMIES = 24;

    private PreviewDummyPlayer animatedDummy;
    private UUID activeEmoteId;
    private long lastTickTimeNs = 0L;

    private final Map<UUID, PreviewDummyPlayer> staticDummyPool = new LinkedHashMap<>(32, 0.75f, true) {
        @Override
        protected boolean removeEldestEntry(Map.Entry<UUID, PreviewDummyPlayer> eldest) {
            return size() > MAX_STATIC_DUMMIES;
        }
    };
    private final Map<UUID, ResourceLocation> iconCache = new HashMap<>();
    private final Set<UUID> missingIconCache = new HashSet<>();

    public void reset() {
        if (animatedDummy != null) {
            ((IEmotePlayerEntity<?>) animatedDummy).stopEmote();
        }
        for (PreviewDummyPlayer dummy : staticDummyPool.values()) {
            ((IEmotePlayerEntity<?>) dummy).stopEmote();
        }
        staticDummyPool.clear();
        iconCache.clear();
        missingIconCache.clear();
        activeEmoteId = null;
        lastTickTimeNs = 0L;
    }

    private boolean ensureDummies() {
        Minecraft mc = Minecraft.getInstance();
        if (mc.level == null || mc.player == null) {
            return false;
        }
        if (animatedDummy == null || animatedDummy.level() != mc.level) {
            GameProfile emptyNameProfile = new GameProfile(mc.player.getUUID(), "");
            animatedDummy = new PreviewDummyPlayer(mc.level, emptyNameProfile);
            staticDummyPool.clear();
            activeEmoteId = null;
        }
        return true;
    }

    /**
     * Advances the active animated preview at 20 TPS and loops if requested.
     */
    public void tickActive(EmoteHolder holder, boolean loop) {
        if (holder == null || holder.getEmote() == null || !ensureDummies()) {
            return;
        }

        IEmotePlayerEntity<?> playerEntity = (IEmotePlayerEntity<?>) animatedDummy;
        UUID id = holder.getUuid();

        if (!id.equals(activeEmoteId)) {
            activeEmoteId = id;
            playerEntity.playEmote(holder.getEmote(), 0, true);
            lastTickTimeNs = System.nanoTime();
            return;
        }

        long now = System.nanoTime();
        if (lastTickTimeNs == 0L) {
            lastTickTimeNs = now;
            return;
        }

        long elapsed = now - lastTickTimeNs;
        int ticksToAdvance = (int) Math.min(4, elapsed / TICK_INTERVAL_NS);
        if (ticksToAdvance > 0) {
            lastTickTimeNs += ticksToAdvance * TICK_INTERVAL_NS;
            for (int i = 0; i < ticksToAdvance; i++) {
                if (!playerEntity.isPlayingEmote()) {
                    if (loop) {
                        playerEntity.playEmote(holder.getEmote(), 0, true);
                    } else {
                        break;
                    }
                } else {
                    animatedDummy.tickCount++;
                    ((IPlayer) animatedDummy).getAnimationStack().tick();
                    playerEntity.emoteTick();
                }
            }
        }
    }

    /**
     * Renders an emote preview inside the given scissor bounds.
     */
    public void renderPreview(
            GuiGraphics guiGraphics,
            EmoteHolder holder,
            int clipX,
            int clipY,
            int clipWidth,
            int clipHeight,
            int centerX,
            int bottomY,
            int scale,
            float yawDegrees,
            boolean animate,
            boolean loop
    ) {
        if (holder == null || clipWidth <= 2 || clipHeight <= 2) {
            return;
        }

        // Idle gallery cards: show custom PNG icon if available (fast & matches Emotecraft's icon pack)
        if (!animate) {
            ResourceLocation loc = resolveIcon(holder);
            if (loc != null) {
                int iconSize = Math.max(16, Math.min(clipWidth - 6, clipHeight - 4));
                int iconX = centerX - iconSize / 2;
                int iconY = clipY + Math.max(0, (clipHeight - iconSize) / 2);
                guiGraphics.enableScissor(clipX, clipY, clipX + clipWidth, clipY + clipHeight);
                try {
                    RenderSystem.enableBlend();
                    guiGraphics.blit(loc, iconX, iconY, 0, 0, iconSize, iconSize, iconSize, iconSize);
                } finally {
                    guiGraphics.disableScissor();
                }
                return;
            }
            if (clipWidth <= 24 && clipHeight <= 24) {
                String label = holder.name != null ? holder.name.getString().trim() : "?";
                String badge = label.isEmpty() ? "?" : label.substring(0, Math.min(2, label.length())).toUpperCase();
                guiGraphics.fill(clipX, clipY, clipX + clipWidth, clipY + clipHeight, 0x6627272A);
                guiGraphics.renderOutline(clipX, clipY, clipWidth, clipHeight, 0x44FFFFFF);
                guiGraphics.drawCenteredString(Minecraft.getInstance().font, badge, centerX, clipY + Math.max(1, (clipHeight - 8) / 2), 0xFFE4E4E7);
                return;
            }
        }

        if (!ensureDummies()) {
            renderFallbackIcon(guiGraphics, holder, centerX, bottomY - scale, scale);
            return;
        }

        PreviewDummyPlayer targetDummy;
        if (animate) {
            tickActive(holder, loop);
            targetDummy = animatedDummy;
        } else {
            targetDummy = prepareStaticDummy(holder);
        }

        targetDummy.yBodyRot = 180.0f + yawDegrees;
        targetDummy.setYRot(180.0f + yawDegrees);
        targetDummy.yHeadRot = 180.0f + yawDegrees;
        targetDummy.yHeadRotO = 180.0f + yawDegrees;
        targetDummy.setXRot(0.0f);

        Quaternionf pose = new Quaternionf().rotateZ((float) Math.PI);
        Quaternionf camera = new Quaternionf().rotateX((float) Math.toRadians(10.0));
        pose.mul(camera);

        guiGraphics.enableScissor(clipX, clipY, clipX + clipWidth, clipY + clipHeight);
        Minecraft mc = Minecraft.getInstance();
        boolean prevHideGui = mc.options.hideGui;
        mc.options.hideGui = true;
        guiGraphics.pose().pushPose();
        // Push entity well forward in Z so large scales/animations never clip into the background plane
        guiGraphics.pose().translate(0.0f, 0.0f, Math.max(120.0f, scale * 1.5f));
        try {
            // Clear depth inside scissor so world/background depth cannot overlap with the 3D emote
            RenderSystem.clear(GL11.GL_DEPTH_BUFFER_BIT, Minecraft.ON_OSX);
            InventoryScreen.renderEntityInInventory(
                    guiGraphics,
                    centerX,
                    bottomY,
                    scale,
                    pose,
                    camera,
                    targetDummy
            );
            // Clear depth inside scissor after rendering so foreground text/hints (e.g. "Drag to rotate") stay on top
            RenderSystem.clear(GL11.GL_DEPTH_BUFFER_BIT, Minecraft.ON_OSX);
        } finally {
            guiGraphics.pose().popPose();
            mc.options.hideGui = prevHideGui;
            guiGraphics.disableScissor();
        }
    }

    private PreviewDummyPlayer prepareStaticDummy(EmoteHolder holder) {
        UUID id = holder.getUuid();
        PreviewDummyPlayer cached = staticDummyPool.get(id);
        if (cached != null) {
            return cached;
        }
        Minecraft mc = Minecraft.getInstance();
        GameProfile emptyNameProfile = new GameProfile(mc.player.getUUID(), "");
        PreviewDummyPlayer dummy = new PreviewDummyPlayer(mc.level, emptyNameProfile);
        KeyframeAnimation anim = holder.getEmote();
        if (anim != null) {
            IEmotePlayerEntity<?> playerEntity = (IEmotePlayerEntity<?>) dummy;
            int startTick = Math.max(0, Math.min(anim.beginTick, anim.endTick));
            playerEntity.playEmote(anim, startTick, true);
        }
        staticDummyPool.put(id, dummy);
        return dummy;
    }

    private ResourceLocation resolveIcon(EmoteHolder holder) {
        if (holder == null) {
            return null;
        }
        UUID id = holder.getUuid();
        ResourceLocation cached = iconCache.get(id);
        if (cached != null) {
            return cached;
        }
        if (missingIconCache.contains(id)) {
            return null;
        }
        if (!(holder.getIconIdentifier() instanceof IdentifierImpl idImpl)) {
            missingIconCache.add(id);
            return null;
        }
        ResourceLocation loc = idImpl.get();
        if (loc == null) {
            missingIconCache.add(id);
            return null;
        }

        Minecraft mc = Minecraft.getInstance();
        AbstractTexture tex = mc.getTextureManager().getTexture(loc, null);
        if (tex == null || tex == MissingTextureAtlasSprite.getTexture()) {
            // Attempt to re-register from cached iconData (e.g. after resource reload)
            KeyframeAnimation anim = holder.getEmote();
            if (anim != null && anim.extraData != null && anim.extraData.get("iconData") instanceof ByteBuffer buf) {
                try {
                    byte[] bytes = AbstractNetworkInstance.safeGetBytesFromBuffer(buf.duplicate());
                    if (bytes != null && bytes.length > 0) {
                        holder.assignIcon(new ByteArrayInputStream(bytes));
                        if (holder.getIconIdentifier() instanceof IdentifierImpl newId) {
                            loc = newId.get();
                            tex = loc != null ? mc.getTextureManager().getTexture(loc, null) : null;
                        }
                    }
                } catch (Exception ignored) {
                    missingIconCache.add(id);
                    return null;
                }
            }
        }

        if (tex == null || tex == MissingTextureAtlasSprite.getTexture()) {
            missingIconCache.add(id);
            return null;
        }
        iconCache.put(id, loc);
        return loc;
    }

    private void renderFallbackIcon(GuiGraphics guiGraphics, EmoteHolder holder, int cx, int cy, int size) {
        ResourceLocation loc = resolveIcon(holder);
        if (loc != null) {
            int half = Math.max(12, size / 2);
            RenderSystem.enableBlend();
            guiGraphics.blit(loc, cx - half, cy - half, 0, 0, half * 2, half * 2, half * 2, half * 2);
        }
    }
}
