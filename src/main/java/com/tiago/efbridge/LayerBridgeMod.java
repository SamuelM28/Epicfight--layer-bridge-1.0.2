package com.tiago.efbridge;

import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.fml.DistExecutor;
import net.minecraftforge.fml.ModLoadingContext;
import net.minecraftforge.fml.config.ModConfig;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.javafmlmod.FMLJavaModLoadingContext;
import net.minecraftforge.fml.IExtensionPoint;
import net.minecraftforge.network.NetworkConstants;

@Mod(LayerBridgeMod.MODID)
public class LayerBridgeMod {
    public static final String MODID = "epicfight_layer_bridge";

    public LayerBridgeMod() {
        // Mod solo de cliente: el servidor no lo necesita
        ModLoadingContext.get().registerExtensionPoint(IExtensionPoint.DisplayTest.class,
                () -> new IExtensionPoint.DisplayTest(() -> NetworkConstants.IGNORESERVERONLY, (a, b) -> true));

        DistExecutor.unsafeRunWhenOn(Dist.CLIENT, () -> () -> {
            ModLoadingContext.get().registerConfig(ModConfig.Type.CLIENT, BridgeConfig.SPEC, "epicfight_layer_bridge-client-1.2.toml");
            FMLJavaModLoadingContext.get().getModEventBus().addListener(ClientInit::onModifyRenderers);
        });
    }
}
