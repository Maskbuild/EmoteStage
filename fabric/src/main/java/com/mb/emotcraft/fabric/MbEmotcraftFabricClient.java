package com.mb.emotcraft.fabric;

import com.mb.emotcraft.MbEmotcraftClient;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.loader.api.FabricLoader;

public final class MbEmotcraftFabricClient implements ClientModInitializer {

    @Override
    public void onInitializeClient() {
        FabricLoader loader = FabricLoader.getInstance();
        boolean bendy = loader.isModLoaded("bendy-lib") || loader.isModLoaded("bendylib");
        boolean playerAnim = loader.isModLoaded("player-animator") || loader.isModLoaded("playeranimator");
        MbEmotcraftClient.setDependenciesLoaded(bendy, playerAnim);
    }
}
