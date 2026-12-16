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
    public static final ForgeConfigSpec.DoubleValue DEFAULT_TORSO_BLEND;
    public static final ForgeConfigSpec.DoubleValue DEFAULT_LIMB_BLEND;

    static {
        ForgeConfigSpec.Builder b = new ForgeConfigSpec.Builder();

        DEFAULT_MODE = b.comment(
                "Modo para capas que no coinciden con ninguna regla.",
                "bind   = copia la pose de Epic Fight al modelo vanilla y dibuja la capa vanilla tal cual",
                "         (sigue las animaciones, funciona con shaders, sin desplazamientos manuales)",
                "skin   = para capas de piel/textura: captura el RenderType de la capa y lo dibuja sobre el mesh de",
                "         Epic Fight, que se dobla en codos, rodillas y torso (acople perfecto con el cuerpo)",
                "direct = dibuja la capa vanilla sin posar el modelo (solo para capas que no dependen del cuerpo)",
                "hide   = no dibujar")
                .define("defaultMode", "bind");

        DEFAULT_TORSO_BLEND = b.comment(
                "Espalda: Epic Fight la divide en dos huesos (Torso abajo, Chest arriba) y la pieza vanilla es rigida.",
                "0 = la pieza sigue solo a Chest (espalda alta), 1 = solo a Torso (espalda baja), 0.5 = mezcla.")
                .defineInRange("defaultTorsoBlend", 0.5D, 0.0D, 1.0D);

        DEFAULT_LIMB_BLEND = b.comment(
                "Brazos y piernas: Epic Fight los divide en dos huesos (hombro/cadera y codo/rodilla).",
                "0 = la pieza sigue solo al hueso de arriba, 1 = solo al de abajo (antebrazo/espinilla), 0.5 = mezcla.")
                .defineInRange("defaultLimbBlend", 0.5D, 0.0D, 1.0D);

        RULES = b.comment(
                "Reglas: \"Texto=modo\" o \"Texto=modo;clave=valor;...\". Texto se busca dentro del nombre completo de la clase.",
                "Gana la primera que coincida. Claves (solo modo bind/direct):",
                "  torso = 0..1 (ver defaultTorsoBlend)   limb = 0..1 (ver defaultLimbBlend)",
                "  ox, oy, oz = desplazamiento manual en bloques en el marco de la capa (oy positivo = hacia abajo)",
                "Ejemplo para subir 5 cm unas alas: \"mi.mod.WingLayer=bind;torso=0;oy=-0.05\"")
                .defineList("rules", List.of(
                        "io.redspace.ironsspellbooks.render.EnergySwirlLayer=bind;torso=0.5;limb=0.5",
                        "io.redspace.ironsspellbooks.render.EchoingStrikesHologramLayer=bind",
                        "io.redspace.ironsspellbooks.render.SpellTargetingLayer=bind",
                        "io.redspace.ironsspellbooks.render.ChargeSpellLayer=bind",
                        "io.redspace.ironsspellbooks.render.GlowingEyesLayer=skin",
                        "com.tiago.antimagic.client.renderer.DemonicSkinLayer=skin",
                        "com.tiago.antimagic.client.renderer.HornLayer=bind",
                        "com.tiago.antimagic.client.renderer.DemonicAssimilationLayer=bind;torso=0"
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
