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
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.world.entity.LivingEntity;
import net.minecraftforge.fml.util.ObfuscationReflectionHelper;
import org.slf4j.Logger;
import yesman.epicfight.api.asset.AssetAccessor;
import yesman.epicfight.api.client.model.MeshPart;
import yesman.epicfight.api.client.model.Meshes;
import yesman.epicfight.api.client.model.SkinnedMesh;
import yesman.epicfight.api.utils.math.OpenMatrix4f;
import yesman.epicfight.api.utils.math.Vec3f;
import yesman.epicfight.client.renderer.patched.entity.PPlayerRenderer;
import yesman.epicfight.client.world.capabilites.entitypatch.player.AbstractClientPlayerPatch;
import yesman.epicfight.client.renderer.patched.layer.PatchedLayer;
import yesman.epicfight.client.renderer.patched.layer.RenderOriginalModelLayer;
import yesman.epicfight.world.capabilities.entitypatch.LivingEntityPatch;
import java.lang.reflect.Field;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;

@SuppressWarnings({"rawtypes","unchecked"})
public class BridgeLayer extends PatchedLayer<LivingEntity,LivingEntityPatch<LivingEntity>,EntityModel<LivingEntity>,RenderLayer<LivingEntity,EntityModel<LivingEntity>>> {
    private static final Logger LOGGER=LogUtils.getLogger();
    private static final Field LAYERS_FIELD=ObfuscationReflectionHelper.findField(LivingEntityRenderer.class,"f_115291_");
    enum Mode{BIND,OVERLAY,OVERLAY_SKIN,JOINT,DIRECT,HIDE}
    record Rule(Mode mode,RenderOriginalModelLayer jointLayer){}
    private final PPlayerRenderer playerRenderer;
    private final Set<Class<?>> epicFightKnown;
    private final Map<Class<?>,Rule> ruleCache=new ConcurrentHashMap<>();
    private final Set<Class<?>> failed=ConcurrentHashMap.newKeySet();
    private static final Rule NONE=new Rule(Mode.HIDE,null);
    public BridgeLayer(PPlayerRenderer renderer,Set<Class<?>> known){playerRenderer=renderer;epicFightKnown=known;}

    @Override protected void renderLayer(LivingEntityPatch<LivingEntity> patch,LivingEntity entity,RenderLayer<LivingEntity,EntityModel<LivingEntity>> unused,PoseStack poseStack,MultiBufferSource buffer,int light,OpenMatrix4f[] poses,float ageInTicks,float netHeadYaw,float headPitch,float partialTick){
        EntityRenderer<?> renderer=Minecraft.getInstance().getEntityRenderDispatcher().getRenderer(entity);
        if(!(renderer instanceof LivingEntityRenderer<?,?> living))return;
        List<RenderLayer<?,?>> layers;
        try{layers=(List<RenderLayer<?,?>>)LAYERS_FIELD.get(living);}catch(IllegalAccessException e){return;}
        PoseBinder.Snapshot snapshot=null;boolean bindTried=false;
        try{
            for(RenderLayer<?,?> layer:layers){
                Class<?> cls=layer.getClass();if(failed.contains(cls))continue;
                Rule rule=ruleCache.computeIfAbsent(cls,this::resolveRule);if(rule.mode()==Mode.HIDE)continue;
                try{
                    switch(rule.mode()){
                        case BIND->{
                            if(!bindTried){bindTried=true;if(living.getModel() instanceof HumanoidModel<?> hm)snapshot=PoseBinder.bind(hm,patch.getArmature(),poses);}
                            if(snapshot!=null)renderDirect(entity,(RenderLayer)layer,poseStack,buffer,light,ageInTicks,netHeadYaw,headPitch,partialTick);
                        }
                        case OVERLAY->renderOverlay(patch,(RenderLayer)layer,poseStack,buffer,light,poses,ageInTicks,netHeadYaw,headPitch,partialTick,entity,false);
                        case OVERLAY_SKIN->renderOverlay(patch,(RenderLayer)layer,poseStack,buffer,light,poses,ageInTicks,netHeadYaw,headPitch,partialTick,entity,true);
                        case DIRECT->renderDirect(entity,(RenderLayer)layer,poseStack,buffer,light,ageInTicks,netHeadYaw,headPitch,partialTick);
                        case JOINT->rule.jointLayer().renderLayer(entity,patch,(RenderLayer)layer,poseStack,buffer,light,poses,ageInTicks,netHeadYaw,headPitch,partialTick);
                        default->{}
                    }
                }catch(Throwable t){failed.add(cls);LOGGER.error("[EF Layer Bridge] Capa desactivada por error: {}",cls.getName(),t);}
            }
        }finally{if(snapshot!=null)snapshot.restore();}
    }
    private void renderOverlay(LivingEntityPatch<LivingEntity> patch,RenderLayer layer,PoseStack poseStack,MultiBufferSource buffer,int light,OpenMatrix4f[] poses,float ageInTicks,float netHeadYaw,float headPitch,float partialTick,LivingEntity entity,boolean useSkinMesh){
        CaptureBuffer cap=new CaptureBuffer();
        callVanilla(layer,new PoseStack(),cap,light,entity,ageInTicks,netHeadYaw,headPitch,partialTick);
        if(cap.captures.isEmpty())return;
        List<SkinnedMesh> meshes=new ArrayList<>();
        if(useSkinMesh){
            if(!(entity instanceof net.minecraft.client.player.AbstractClientPlayer))return;
            AbstractClientPlayerPatch playerPatch=(AbstractClientPlayerPatch)(Object)patch;
            Object m=((AssetAccessor)((PPlayerRenderer)playerRenderer).getMeshProvider(playerPatch)).get();
            if(m instanceof SkinnedMesh sm)meshes.add(sm);
        }
        else{meshes.add(Meshes.HELMET.get());meshes.add(Meshes.CHESTPLATE.get());meshes.add(Meshes.LEGGINS.get());meshes.add(Meshes.BOOTS.get());}
        for(SkinnedMesh mesh:meshes){
            if(mesh==null)continue;mesh.initialize();
            List<MeshPart> parts=new ArrayList<>();List<Boolean> wasHidden=new ArrayList<>();
            if(!useSkinMesh)for(Object o:mesh.getAllParts())if(o instanceof MeshPart mp){parts.add(mp);wasHidden.add(mp.isHidden());mp.setHidden(false);}
            try{for(CaptureBuffer.Capture c:cap.captures){int l=c.light>=0?c.light:light;mesh.draw(poseStack,buffer,c.type,l,c.r/255.0F,c.g/255.0F,c.b/255.0F,c.a/255.0F,OverlayTexture.NO_OVERLAY,patch.getArmature(),poses);}}
            finally{for(int i=0;i<parts.size();i++)parts.get(i).setHidden(wasHidden.get(i));}
        }
    }
    private void renderDirect(LivingEntity entity,RenderLayer layer,PoseStack poseStack,MultiBufferSource buffer,int light,float ageInTicks,float netHeadYaw,float headPitch,float partialTick){
        poseStack.pushPose();poseStack.scale(-1.0F,-1.0F,1.0F);poseStack.translate(0.0D,-1.501D,0.0D);
        callVanilla(layer,poseStack,buffer,light,entity,ageInTicks,netHeadYaw,headPitch,partialTick);poseStack.popPose();
    }
    private static void callVanilla(RenderLayer layer,PoseStack ps,MultiBufferSource buf,int light,LivingEntity e,float ageInTicks,float netHeadYaw,float headPitch,float partialTick){
        float limbSwing=e.walkAnimation.position(partialTick),limbSwingAmount=e.walkAnimation.speed(partialTick);
        float realAge=(float)e.tickCount+partialTick;
        layer.render(ps,buf,light,e,limbSwing,limbSwingAmount,partialTick,realAge,netHeadYaw,headPitch);
    }
    private Rule resolveRule(Class<?> cls){
        String name=cls.getName();
        for(String prefix:BridgeConfig.IGNORED.get())if(name.startsWith(prefix))return log(name,NONE,"ignorada (prefijo "+prefix+")");
        if(epicFightKnown.contains(cls))return log(name,NONE,"ya manejada por Epic Fight");
        for(String raw:BridgeConfig.RULES.get()){int eq=raw.indexOf('=');if(eq<=0)continue;String key=raw.substring(0,eq).trim();if(!name.contains(key))continue;Rule r=parse(raw.substring(eq+1).trim());if(r!=null)return log(name,r,"regla \""+key+"\"");}
        Rule def=parse(BridgeConfig.DEFAULT_MODE.get());return log(name,def==null?NONE:def,"modo por defecto");
    }
    private Rule parse(String spec){
        try{String[] p=spec.split(";");Mode mode=Mode.valueOf(p[0].trim().toUpperCase().replace('-','_'));if(mode!=Mode.JOINT)return new Rule(mode,null);
            String joint=p.length>1?p[1].trim():"Chest";float[] v=new float[6];for(int i=0;i<6;i++)v[i]=p.length>2+i?Float.parseFloat(p[2+i].trim()):0F;
            return new Rule(mode,new RenderOriginalModelLayer(joint,new Vec3f(v[0],v[1],v[2]),new Vec3f(v[3],v[4],v[5])));
        }catch(Exception e){LOGGER.warn("[EF Layer Bridge] Regla invalida: '{}'",spec);return null;}
    }
    private Rule log(String name,Rule r,String why){if(BridgeConfig.LOG_LAYERS.get())LOGGER.info("[EF Layer Bridge] {} -> {} ({})",name,r.mode()==Mode.HIDE?"ninguno/hide":r.mode(),why);return r;}
}
