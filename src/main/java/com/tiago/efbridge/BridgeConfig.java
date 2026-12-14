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
                .define("defaultMode", "overlay");
        RULES = b.comment("Reglas: Texto=modo. Gana la primera coincidencia.")
                .defineList("rules", List.of(
                        "io.redspace.ironsspellbooks.render.EnergySwirlLayer=overlay-skin",
                        "io.redspace.ironsspellbooks.render.EchoingStrikesHologramLayer=overlay-skin",
                        "io.redspace.ironsspellbooks.render.SpellTargetingLayer=overlay-skin",
                        "io.redspace.ironsspellbooks.render.ChargeSpellLayer=overlay-skin",
                        "io.redspace.ironsspellbooks.render.GlowingEyesLayer=joint;Head",
                        "com.tiago.antimagic.client.renderer.DemonicSkinLayer=overlay-skin",
                        "com.tiago.antimagic.client.renderer.HornLayer=joint;Head",
                        "com.tiago.antimagic.client.renderer.DemonicAssimilationLayer=overlay-skin"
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
