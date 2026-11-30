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

import java.io.ByteArrayInputStream;
import java.nio.ByteBuffer;
import java.util.UUID;

/**
 * Pooled 3D emote preview renderer.
 * Only one animated dummy player ticks at 20 TPS (for hover or selected preview),
 * while idle gallery cards use a static dummy posed at frame 0 to eliminate lag.
 */
public final class PooledEmotePreviewRenderer {

    private static final long TICK_INTERVAL_NS = 50_000_000L; // 20 TPS

    private PreviewDummyPlayer animatedDummy;
    private PreviewDummyPlayer staticDummy;
    private UUID activeEmoteId;
    private UUID staticEmoteId;
    private long lastTickTimeNs = 0L;

    public void reset() {
        if (animatedDummy != null) {
            ((IEmotePlayerEntity<?>) animatedDummy).stopEmote();
        }
        if (staticDummy != null) {
            ((IEmotePlayerEntity<?>) staticDummy).stopEmote();
        }
        activeEmoteId = null;
        staticEmoteId = null;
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
            staticDummy = new PreviewDummyPlayer(mc.level, emptyNameProfile);
            activeEmoteId = null;
            staticEmoteId = null;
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
        try {
            InventoryScreen.renderEntityInInventory(
                    guiGraphics,
                    centerX,
                    bottomY,
                    scale,
                    pose,
                    camera,
                    targetDummy
            );
        } finally {
            mc.options.hideGui = prevHideGui;
            guiGraphics.disableScissor();
        }
    }

    private PreviewDummyPlayer prepareStaticDummy(EmoteHolder holder) {
        KeyframeAnimation anim = holder.getEmote();
        UUID id = holder.getUuid();
        if (!id.equals(staticEmoteId) && anim != null) {
            staticEmoteId = id;
            IEmotePlayerEntity<?> playerEntity = (IEmotePlayerEntity<?>) staticDummy;
            int startTick = Math.max(0, Math.min(anim.beginTick, anim.endTick));
            playerEntity.playEmote(anim, startTick, true);
        }
        return staticDummy;
    }

    private static ResourceLocation resolveIcon(EmoteHolder holder) {
        if (holder == null || !(holder.getIconIdentifier() instanceof IdentifierImpl idImpl)) {
            return null;
        }
        ResourceLocation loc = idImpl.get();
        if (loc == null) {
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
                    return null;
                }
            }
        }

        if (tex == null || tex == MissingTextureAtlasSprite.getTexture()) {
            return null;
        }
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
