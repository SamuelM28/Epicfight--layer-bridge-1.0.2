package com.tiago.efbridge;

import net.minecraftforge.common.ForgeConfigSpec;

import java.util.List;

public final class BridgeConfig {
    public static final ForgeConfigSpec SPEC;
    public static final ForgeConfigSpec.ConfigValue<String> DEFAULT_MODE;
    public static final ForgeConfigSpec.ConfigValue<List<? extends String>> RULES;
    public static final ForgeConfigSpec.ConfigValue<List<? extends String>> IGNORED;
    public static final ForgeConfigSpec.BooleanValue LOG_LAYERS;
    public static final ForgeConfigSpec.BooleanValue POSES_ARE_SKINNING;

    static {
        ForgeConfigSpec.Builder b = new ForgeConfigSpec.Builder();

        DEFAULT_MODE = b.comment(
                "Modo para capas que no coinciden con ninguna regla.",
                "bind   = copia la pose de Epic Fight al modelo vanilla y dibuja la capa vanilla tal cual",
                "         (sigue las animaciones, funciona con shaders, sin desplazamientos manuales)",
                "direct = dibuja la capa vanilla sin posar el modelo (solo para capas que no dependen del cuerpo)",
                "hide   = no dibujar")
                .define("defaultMode", "bind");

        RULES = b.comment(
                "Reglas: \"Texto=modo\". Texto se busca dentro del nombre completo de la clase de la capa.",
                "Gana la primera que coincida.")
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

        IGNORED = b.comment("Paquetes/clases que nunca se tocan (vanilla ya lo maneja Epic Fight o tiene compat propia).")
                .defineList("ignoredPrefixes", List.of(
                        "net.minecraft.",
                        "net.minecraftforge.",
                        "com.tiago.efbridge.",
                        "yesman.epicfight.",
                        "top.theillusivec4.curios.",
                        "dev.tr7zw.waveycapes."
                ), o -> o instanceof String);

        LOG_LAYERS = b.comment("Escribe en el log el modo elegido para cada capa y un diagnostico de la pose la primera vez.")
                .define("logLayers", true);

        POSES_ARE_SKINNING = b.comment(
                "SOLO PARA DIAGNOSTICO. Por defecto (false) se asume que las matrices de Epic Fight son la pose completa",
                "de cada hueso y se les aplica la transformacion de reposo. Pon true si las partes salen desplazadas.")
                .define("posesAreSkinning", false);

        SPEC = b.build();
    }

    private BridgeConfig() {}
}
