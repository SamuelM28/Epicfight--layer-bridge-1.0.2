package com.tiago.efbridge;

import com.mojang.logging.LogUtils;
import net.minecraft.world.entity.EntityType;
import org.slf4j.Logger;
import yesman.epicfight.api.client.forgeevent.PatchedRenderersEvent;
import yesman.epicfight.client.renderer.patched.entity.PPlayerRenderer;
import yesman.epicfight.client.renderer.patched.entity.PatchedEntityRenderer;
import yesman.epicfight.client.renderer.patched.entity.PatchedLivingEntityRenderer;

import java.lang.reflect.Field;
import java.util.Map;
import java.util.Set;

public final class ClientInit {
    private static final Logger LOGGER = LogUtils.getLogger();

    private ClientInit() {}

    /** Epic Fight lanza este evento (bus del mod) cuando crea/modifica sus renderers parcheados. */
    @SuppressWarnings({"rawtypes", "unchecked"})
    public static void onModifyRenderers(PatchedRenderersEvent.Modify event) {
        PatchedEntityRenderer renderer = event.get(EntityType.PLAYER);
        if (!(renderer instanceof PPlayerRenderer playerRenderer)) {
            LOGGER.warn("[EF Layer Bridge] No se encontro el renderer de jugador de Epic Fight; addon inactivo.");
            return;
        }

        Set<Class<?>> known;
        try {
            Field f = PatchedLivingEntityRenderer.class.getDeclaredField("patchedLayers");
            f.setAccessible(true);
            known = ((Map<Class<?>, ?>) f.get(playerRenderer)).keySet();
        } catch (ReflectiveOperationException e) {
            LOGGER.error("[EF Layer Bridge] No se pudo leer patchedLayers de Epic Fight", e);
            return;
        }

        // Llamada con tipo crudo: nuestra capa es generica sobre LivingEntity
        ((PatchedLivingEntityRenderer) playerRenderer).addCustomLayer(new BridgeLayer(known));
        LOGGER.info("[EF Layer Bridge] Capa puente registrada en el renderer de jugador de Epic Fight.");
    }
}
