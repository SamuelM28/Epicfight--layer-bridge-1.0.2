package com.tiago.efbridge;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.logging.LogUtils;
import net.minecraft.client.Minecraft;
import net.minecraft.client.model.EntityModel;
import net.minecraft.client.model.HumanoidModel;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.LivingEntityRenderer;
import net.minecraft.client.renderer.entity.layers.RenderLayer;
import net.minecraft.world.entity.LivingEntity;
import net.minecraftforge.fml.util.ObfuscationReflectionHelper;
import org.slf4j.Logger;
import yesman.epicfight.api.utils.math.OpenMatrix4f;
import yesman.epicfight.client.renderer.patched.layer.PatchedLayer;
import yesman.epicfight.world.capabilities.entitypatch.LivingEntityPatch;

import java.lang.reflect.Field;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Capa "custom" de Epic Fight que recorre las capas vanilla del jugador y puentea
 * las que Epic Fight no conoce (las que no tienen PatchedLayer registrada).
 */
@SuppressWarnings({"rawtypes", "unchecked"})
public class BridgeLayer extends PatchedLayer<LivingEntity, LivingEntityPatch<LivingEntity>,
        EntityModel<LivingEntity>, RenderLayer<LivingEntity, EntityModel<LivingEntity>>> {

    private static final Logger LOGGER = LogUtils.getLogger();
    private static final Field LAYERS_FIELD = ObfuscationReflectionHelper.findField(LivingEntityRenderer.class, "f_115291_");

    enum Mode { BIND, DIRECT, HIDE }

    private static final Mode DEFAULT_FALLBACK = Mode.BIND;

    private final Set<Class<?>> epicFightKnown;
    private final Map<Class<?>, Mode> modeCache = new ConcurrentHashMap<>();
    private final Set<Class<?>> failed = ConcurrentHashMap.newKeySet();

    public BridgeLayer(Set<Class<?>> epicFightKnown) {
        this.epicFightKnown = epicFightKnown;
    }

    @Override
    protected void renderLayer(LivingEntityPatch<LivingEntity> patch, LivingEntity entity,
                               RenderLayer<LivingEntity, EntityModel<LivingEntity>> unused,
                               PoseStack poseStack, MultiBufferSource buffer, int light, OpenMatrix4f[] poses,
                               float ageInTicks, float netHeadYaw, float headPitch, float partialTick) {

        EntityRenderer<?> renderer = Minecraft.getInstance().getEntityRenderDispatcher().getRenderer(entity);
        if (!(renderer instanceof LivingEntityRenderer<?, ?> living)) return;

        List<RenderLayer<?, ?>> layers;
        try {
            layers = (List<RenderLayer<?, ?>>) LAYERS_FIELD.get(living);
        } catch (IllegalAccessException e) {
            return;
        }

        PoseBinder.Snapshot snapshot = null;
        boolean bindTried = false;

        try {
            for (RenderLayer<?, ?> layer : layers) {
                Class<?> cls = layer.getClass();
                if (failed.contains(cls)) continue;

                Mode mode = modeCache.computeIfAbsent(cls, this::resolveMode);
                if (mode == Mode.HIDE) continue;

                try {
                    if (mode == Mode.BIND) {
                        if (!bindTried) {
                            bindTried = true;
                            if (living.getModel() instanceof HumanoidModel<?> hm) {
                                snapshot = PoseBinder.bind(hm, patch.getArmature(), poses);
                            }
                        }
                        // Si no se pudo posar el modelo, mejor no dibujar que dibujar mal colocado
                        if (snapshot == null) continue;
                    }
                    renderVanilla(entity, (RenderLayer) layer, poseStack, buffer, light, netHeadYaw, headPitch, partialTick);
                } catch (Throwable t) {
                    // Una capa rota no debe tumbar el render: se desactiva y se avisa una sola vez
                    failed.add(cls);
                    LOGGER.error("[EF Layer Bridge] Capa desactivada por error: {}", cls.getName(), t);
                }
            }
        } finally {
            // Dejar el modelo vanilla compartido como estaba
            if (snapshot != null) snapshot.restore();
        }
    }

    private void renderVanilla(LivingEntity entity, RenderLayer layer, PoseStack poseStack, MultiBufferSource buffer,
                               int light, float netHeadYaw, float headPitch, float partialTick) {
        poseStack.pushPose();
        // Misma transformacion que aplica LivingEntityRenderer antes de dibujar las capas
        poseStack.scale(-1.0F, -1.0F, 1.0F);
        poseStack.translate(0.0D, -1.501D, 0.0D);

        float limbSwing = entity.walkAnimation.position(partialTick);
        float limbSwingAmount = entity.walkAnimation.speed(partialTick);
        // Epic Fight no pasa el tiempo real en este parametro; vanilla usa tickCount + partialTick.
        // Las capas animadas (energy swirl, auras) lo usan para desplazar su textura.
        float realAge = (float) entity.tickCount + partialTick;
        try {
            layer.render(poseStack, buffer, light, entity, limbSwing, limbSwingAmount, partialTick, realAge, netHeadYaw, headPitch);
        } finally {
            poseStack.popPose();
        }
    }

    // ---------- reglas ----------

    private Mode resolveMode(Class<?> cls) {
        String name = cls.getName();

        for (String prefix : BridgeConfig.IGNORED.get()) {
            if (name.startsWith(prefix)) return log(name, Mode.HIDE, "ignorada (prefijo " + prefix + ")");
        }
        if (epicFightKnown.contains(cls)) return log(name, Mode.HIDE, "ya manejada por Epic Fight");

        for (String raw : BridgeConfig.RULES.get()) {
            int eq = raw.indexOf('=');
            if (eq <= 0) continue;
            String key = raw.substring(0, eq).trim();
            if (!name.contains(key)) continue;
            Mode m = parse(raw.substring(eq + 1).trim());
            if (m != null) return log(name, m, "regla \"" + key + "\"");
        }

        Mode def = parse(BridgeConfig.DEFAULT_MODE.get());
        return log(name, def == null ? DEFAULT_FALLBACK : def, "modo por defecto");
    }

    private Mode parse(String spec) {
        try {
            return Mode.valueOf(spec.trim().toUpperCase());
        } catch (IllegalArgumentException e) {
            LOGGER.warn("[EF Layer Bridge] Modo invalido: '{}' (validos: bind, direct, hide)", spec);
            return null;
        }
    }

    private Mode log(String name, Mode m, String why) {
        if (BridgeConfig.LOG_LAYERS.get()) {
            LOGGER.info("[EF Layer Bridge] {} -> {} ({})", name, m, why);
        }
        return m;
    }
}
