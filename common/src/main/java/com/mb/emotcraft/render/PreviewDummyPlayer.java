package com.mb.emotcraft.render;

import com.mojang.authlib.GameProfile;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.player.PlayerModelPart;
import org.jetbrains.annotations.Nullable;

/**
 * Lightweight pooled dummy player used strictly for GUI 3D emote previews.
 */
public class PreviewDummyPlayer extends AbstractClientPlayer {

    public PreviewDummyPlayer(ClientLevel level, GameProfile profile) {
        super(level, profile);
    }

    @Override
    public boolean isSpectator() {
        return false;
    }

    @Override
    public boolean isCreative() {
        return false;
    }

    @Override
    public ResourceLocation getSkinTextureLocation() {
        LocalPlayer player = Minecraft.getInstance().player;
        return player != null ? player.getSkinTextureLocation() : super.getSkinTextureLocation();
    }

    @Override
    @Nullable
    public ResourceLocation getCloakTextureLocation() {
        LocalPlayer player = Minecraft.getInstance().player;
        return player != null ? player.getCloakTextureLocation() : null;
    }

    @Override
    public String getModelName() {
        LocalPlayer player = Minecraft.getInstance().player;
        return player != null ? player.getModelName() : super.getModelName();
    }

    @Override
    public boolean isModelPartShown(PlayerModelPart part) {
        LocalPlayer player = Minecraft.getInstance().player;
        return player != null ? player.isModelPartShown(part) : super.isModelPartShown(part);
    }

    @Override
    public boolean isInvisible() {
        return false;
    }

    @Override
    public boolean shouldShowName() {
        return false;
    }

    @Override
    public boolean hasCustomName() {
        return false;
    }

    @Override
    public boolean isCustomNameVisible() {
        return false;
    }

    @Override
    public Component getDisplayName() {
        return Component.empty();
    }

    @Override
    public Component getName() {
        return Component.empty();
    }
}
