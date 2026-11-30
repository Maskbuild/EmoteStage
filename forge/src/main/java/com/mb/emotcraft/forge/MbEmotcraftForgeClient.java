package com.mb.emotcraft.forge;

import com.mb.emotcraft.MbEmotcraftClient;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.fml.ModList;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.event.lifecycle.FMLClientSetupEvent;
import net.minecraftforge.fml.javafmlmod.FMLJavaModLoadingContext;
import net.minecraftforge.fml.loading.FMLEnvironment;

@Mod(MbEmotcraftClient.MOD_ID)
public final class MbEmotcraftForgeClient {

    public MbEmotcraftForgeClient() {
        if (FMLEnvironment.dist == Dist.CLIENT) {
            FMLJavaModLoadingContext.get().getModEventBus().addListener(this::onClientSetup);
        }
    }

    private void onClientSetup(FMLClientSetupEvent event) {
        ModList modList = ModList.get();
        boolean bendy = modList.isLoaded("bendylib") || modList.isLoaded("bendy_lib");
        boolean playerAnim = modList.isLoaded("playeranimator") || modList.isLoaded("player_animator");
        MbEmotcraftClient.setDependenciesLoaded(bendy, playerAnim);
    }
}
