package com.tiago.efbridge;

import net.minecraftforge.common.ForgeConfigSpec;
import java.util.List;

public final class BridgeConfig {
    public static final ForgeConfigSpec SPEC;
    public static final ForgeConfigSpec.ConfigValue<String> DEFAULT_MODE;
    public static final ForgeConfigSpec.ConfigValue<List<? extends String>> RULES;
    public static final ForgeConfigSpec.ConfigValue<List<? extends String>> IGNORED;
    public static final ForgeConfigSpec.BooleanValue LOG_LAYERS;
    static {
        ForgeConfigSpec.Builder b = new ForgeConfigSpec.Builder();
        DEFAULT_MODE = b.comment("Modo para capas desconocidas: bind, overlay, overlay-skin, joint, direct, hide.")
                .define("defaultMode", "bind");
        RULES = b.comment("Reglas: Texto=modo. Gana la primera coincidencia.")
                .defineList("rules", List.of(
                        "io.redspace.ironsspellbooks.render.EnergySwirlLayer=bind",
                        "io.redspace.ironsspellbooks.render.EchoingStrikesHologramLayer=bind",
                        "io.redspace.ironsspellbooks.render.SpellTargetingLayer=bind",
                        "io.redspace.ironsspellbooks.render.ChargeSpellLayer=bind",
                        "io.redspace.ironsspellbooks.render.GlowingEyesLayer=bind",
                        "com.tiago.antimagic.client.renderer.DemonicSkinLayer=bind",
                        "com.tiago.antimagic.client.renderer.HornLayer=bind",
                        "com.tiago.antimagic.client.renderer.DemonicAssimilationLayer=bind"
                ), o -> o instanceof String);
        IGNORED = b.comment("Paquetes/clases que nunca se tocan.")
                .defineList("ignoredPrefixes", List.of("net.minecraft.", "net.minecraftforge.",
                        "com.tiago.efbridge.", "yesman.epicfight.", "top.theillusivec4.curios.",
                        "dev.tr7zw.waveycapes."), o -> o instanceof String);
        LOG_LAYERS = b.comment("Escribe en el log el modo elegido para cada capa.")
                .define("logLayers", true);
        SPEC = b.build();
    }
    private BridgeConfig() {}
}
