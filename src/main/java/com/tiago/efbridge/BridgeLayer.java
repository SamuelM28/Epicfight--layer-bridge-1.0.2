package com.tiago.efbridge;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.logging.LogUtils;
import net.minecraft.client.Minecraft;
import net.minecraft.client.model.EntityModel;
import net.minecraft.client.model.HumanoidModel;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.LivingEntityRenderer;
import net.minecraft.client.renderer.entity.layers.RenderLayer;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.world.entity.LivingEntity;
import net.minecraftforge.fml.util.ObfuscationReflectionHelper;
import org.slf4j.Logger;
import yesman.epicfight.api.client.model.Meshes;
import yesman.epicfight.api.client.model.SkinnedMesh;
import yesman.epicfight.api.utils.math.OpenMatrix4f;
import yesman.epicfight.client.renderer.patched.layer.PatchedLayer;
import yesman.epicfight.world.capabilities.entitypatch.LivingEntityPatch;

import java.lang.reflect.Field;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;

/** Puente para las capas vanilla que Epic Fight no conoce. */
@SuppressWarnings({"rawtypes", "unchecked"})
public class BridgeLayer extends PatchedLayer<LivingEntity, LivingEntityPatch<LivingEntity>,
        EntityModel<LivingEntity>, RenderLayer<LivingEntity, EntityModel<LivingEntity>>> {
    private static final Logger LOGGER = LogUtils.getLogger();
    private static final Field LAYERS_FIELD = ObfuscationReflectionHelper.findField(LivingEntityRenderer.class, "f_115291_");
    enum Mode { BIND, SKIN, DIRECT, HIDE }
    record Rule(Mode mode, PoseBinder.Options options) {}
    private static final PoseBinder.Options ZERO = new PoseBinder.Options(0, 0, 0, 0, 0);
    private static final Rule HIDDEN = new Rule(Mode.HIDE, ZERO);
    private final Set<Class<?>> epicFightKnown;
    private final Map<Class<?>, Rule> ruleCache = new ConcurrentHashMap<>();
    private final Set<Class<?>> failed = ConcurrentHashMap.newKeySet();

    public BridgeLayer(Set<Class<?>> epicFightKnown) { this.epicFightKnown = epicFightKnown; }

    @Override
    protected void renderLayer(LivingEntityPatch<LivingEntity> patch, LivingEntity entity,
                               RenderLayer<LivingEntity, EntityModel<LivingEntity>> unused,
                               PoseStack poseStack, MultiBufferSource buffer, int light, OpenMatrix4f[] poses,
                               float ageInTicks, float netHeadYaw, float headPitch, float partialTick) {
        EntityRenderer<?> renderer = Minecraft.getInstance().getEntityRenderDispatcher().getRenderer(entity);
        if (!(renderer instanceof LivingEntityRenderer<?, ?> living)) return;
        List<RenderLayer<?, ?>> layers;
        try { layers = (List<RenderLayer<?, ?>>) LAYERS_FIELD.get(living); }
        catch (IllegalAccessException e) { return; }

        for (RenderLayer<?, ?> layer : layers) {
            Class<?> cls = layer.getClass();
            if (failed.contains(cls)) continue;
            Rule rule = ruleCache.computeIfAbsent(cls, this::resolveRule);
            if (rule.mode() == Mode.HIDE) continue;
            PoseBinder.Snapshot snapshot = null;
            try {
                switch (rule.mode()) {
                    case SKIN -> renderSkin(patch, entity, (RenderLayer) layer, poseStack, buffer, light, poses,
                            netHeadYaw, headPitch, partialTick);
                    case DIRECT -> renderVanilla(entity, (RenderLayer) layer, poseStack, buffer, light,
                            netHeadYaw, headPitch, partialTick, rule.options());
                    case BIND -> {
                        if (living.getModel() instanceof HumanoidModel<?> hm)
                            snapshot = PoseBinder.bind(hm, patch.getArmature(), poses, rule.options());
                        if (snapshot != null) renderVanilla(entity, (RenderLayer) layer, poseStack, buffer, light,
                                netHeadYaw, headPitch, partialTick, rule.options());
                    }
                    default -> {}
                }
            } catch (Throwable t) {
                failed.add(cls);
                LOGGER.error("[EF Layer Bridge] Capa desactivada por error: {}", cls.getName(), t);
            } finally { if (snapshot != null) snapshot.restore(); }
        }
    }

    private void renderSkin(LivingEntityPatch<LivingEntity> patch, LivingEntity entity, RenderLayer layer,
                            PoseStack poseStack, MultiBufferSource buffer, int light, OpenMatrix4f[] poses,
                            float netHeadYaw, float headPitch, float partialTick) {
        CaptureBuffer cap = new CaptureBuffer();
        renderVanilla(entity, layer, new PoseStack(), cap, light, netHeadYaw, headPitch, partialTick, ZERO);
        if (cap.captures.isEmpty()) return;
        boolean slim = entity instanceof AbstractClientPlayer player && "slim".equals(player.getModelName());
        SkinnedMesh mesh = slim ? Meshes.ALEX.get() : Meshes.BIPED.get();
        if (mesh == null) return;
        mesh.initialize();
        for (CaptureBuffer.Capture c : cap.captures) {
            int l = c.light >= 0 ? c.light : light;
            mesh.draw(poseStack, buffer, c.type, l, c.r / 255.0F, c.g / 255.0F, c.b / 255.0F, c.a / 255.0F,
                    OverlayTexture.NO_OVERLAY, patch.getArmature(), poses);
        }
    }

    private void renderVanilla(LivingEntity entity, RenderLayer layer, PoseStack poseStack, MultiBufferSource buffer,
                               int light, float netHeadYaw, float headPitch, float partialTick, PoseBinder.Options options) {
        poseStack.pushPose();
        poseStack.scale(-1.0F, -1.0F, 1.0F);
        poseStack.translate(0.0D, -1.501D, 0.0D);
        if (options.ox() != 0.0F || options.oy() != 0.0F || options.oz() != 0.0F)
            poseStack.translate(options.ox(), options.oy(), options.oz());
        float limbSwing = entity.walkAnimation.position(partialTick);
        float limbSwingAmount = entity.walkAnimation.speed(partialTick);
        float realAge = (float) entity.tickCount + partialTick;
        try {
            layer.render(poseStack, buffer, light, entity, limbSwing, limbSwingAmount, partialTick, realAge, netHeadYaw, headPitch);
        } finally { poseStack.popPose(); }
    }

    private Rule resolveRule(Class<?> cls) {
        String name = cls.getName();
        for (String prefix : BridgeConfig.IGNORED.get())
            if (name.startsWith(prefix)) return log(name, HIDDEN, "ignorada (prefijo " + prefix + ")");
        if (epicFightKnown.contains(cls)) return log(name, HIDDEN, "ya manejada por Epic Fight");
        for (String raw : BridgeConfig.RULES.get()) {
            int eq = raw.indexOf('=');
            if (eq <= 0) continue;
            String key = raw.substring(0, eq).trim();
            if (!name.contains(key)) continue;
            Rule r = parse(raw.substring(eq + 1).trim());
            if (r != null) return log(name, r, "regla \"" + key + "\"");
        }
        Rule def = parse(BridgeConfig.DEFAULT_MODE.get());
        return log(name, def == null ? new Rule(Mode.BIND, defaultOptions()) : def, "modo por defecto");
    }

    private static PoseBinder.Options defaultOptions() {
        return new PoseBinder.Options(BridgeConfig.DEFAULT_TORSO_BLEND.get().floatValue(),
                BridgeConfig.DEFAULT_LIMB_BLEND.get().floatValue(), 0, 0, 0);
    }

    private Rule parse(String spec) {
        try {
            String[] p = spec.split(";");
            Mode mode = Mode.valueOf(p[0].trim().toUpperCase());
            PoseBinder.Options d = defaultOptions();
            float torso = d.torso(), limb = d.limb(), ox = 0, oy = 0, oz = 0;
            for (int i = 1; i < p.length; i++) {
                String[] kv = p[i].split("=");
                if (kv.length != 2) throw new IllegalArgumentException(p[i]);
                float v = Float.parseFloat(kv[1].trim());
                switch (kv[0].trim().toLowerCase()) {
                    case "torso" -> torso = v; case "limb" -> limb = v; case "ox" -> ox = v;
                    case "oy" -> oy = v; case "oz" -> oz = v;
                    default -> throw new IllegalArgumentException(kv[0]);
                }
            }
            return new Rule(mode, new PoseBinder.Options(torso, limb, ox, oy, oz));
        } catch (IllegalArgumentException e) {
            LOGGER.warn("[EF Layer Bridge] Regla invalida: '{}' (formato: modo;torso=0.5;limb=0.5;ox=0;oy=0;oz=0)", spec);
            return null;
        }
    }

    private Rule log(String name, Rule r, String why) {
        if (BridgeConfig.LOG_LAYERS.get())
            LOGGER.info("[EF Layer Bridge] {} -> {} torso={} limb={} offset=({}, {}, {}) ({})", name,
                    r.mode() == Mode.HIDE ? "hide" : r.mode(), r.options().torso(), r.options().limb(),
                    r.options().ox(), r.options().oy(), r.options().oz(), why);
        return r;
    }
}
