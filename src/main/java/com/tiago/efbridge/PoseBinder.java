package com.tiago.efbridge;

import net.minecraft.client.model.HumanoidModel;
import net.minecraft.client.model.PlayerModel;
import net.minecraft.client.model.geom.ModelPart;
import org.joml.Matrix3f;
import org.joml.Vector3f;
import yesman.epicfight.api.animation.Joint;
import yesman.epicfight.api.model.Armature;
import yesman.epicfight.api.utils.math.OpenMatrix4f;

public final class PoseBinder {
    private PoseBinder(){}
    private static final String HEAD="Head", BODY="Chest", R_ARM="Arm_R", L_ARM="Arm_L", R_LEG="Thigh_R", L_LEG="Thigh_L";
    public static final class Snapshot {
        private final ModelPart[] parts; private final float[][] values;
        private Snapshot(ModelPart[] parts){
            this.parts=parts;values=new float[parts.length][];
            for(int i=0;i<parts.length;i++){ModelPart p=parts[i];values[i]=new float[]{p.x,p.y,p.z,p.xRot,p.yRot,p.zRot};}
        }
        public void restore(){for(int i=0;i<parts.length;i++){ModelPart p=parts[i];float[] v=values[i];p.setPos(v[0],v[1],v[2]);p.xRot=v[3];p.yRot=v[4];p.zRot=v[5];}}
    }
    public static Snapshot bind(HumanoidModel<?> model,Armature armature,OpenMatrix4f[] poses){
        if(armature==null||poses==null)return null;
        int head=jointId(armature,HEAD),body=jointId(armature,BODY),ra=jointId(armature,R_ARM),la=jointId(armature,L_ARM),rl=jointId(armature,R_LEG),ll=jointId(armature,L_LEG);
        if(head<0||body<0||ra<0||la<0||rl<0||ll<0)return null;
        int max=Math.max(Math.max(Math.max(head,body),Math.max(ra,la)),Math.max(rl,ll));if(poses.length<=max)return null;
        ModelPart[] all=collectParts(model);Snapshot snap=new Snapshot(all);
        bindPart(model.head,armature.searchJointByName(HEAD),poses[head]);
        bindPart(model.body,armature.searchJointByName(BODY),poses[body]);
        bindPart(model.rightArm,armature.searchJointByName(R_ARM),poses[ra]);
        bindPart(model.leftArm,armature.searchJointByName(L_ARM),poses[la]);
        bindPart(model.rightLeg,armature.searchJointByName(R_LEG),poses[rl]);
        bindPart(model.leftLeg,armature.searchJointByName(L_LEG),poses[ll]);
        model.hat.copyFrom(model.head);
        if(model instanceof PlayerModel<?> pm){pm.jacket.copyFrom(pm.body);pm.leftSleeve.copyFrom(pm.leftArm);pm.rightSleeve.copyFrom(pm.rightArm);pm.leftPants.copyFrom(pm.leftLeg);pm.rightPants.copyFrom(pm.rightLeg);}
        return snap;
    }
    private static ModelPart[] collectParts(HumanoidModel<?> m){
        if(m instanceof PlayerModel<?> p)return new ModelPart[]{p.head,p.hat,p.body,p.rightArm,p.leftArm,p.rightLeg,p.leftLeg,p.jacket,p.leftSleeve,p.rightSleeve,p.leftPants,p.rightPants};
        return new ModelPart[]{m.head,m.hat,m.body,m.rightArm,m.leftArm,m.rightLeg,m.leftLeg};
    }
    private static int jointId(Armature a,String n){try{if(!a.hasJoint(n))return -1;Joint j=a.searchJointByName(n);return j==null?-1:j.getId();}catch(RuntimeException e){return -1;}}
    private static void bindPart(ModelPart part,Joint joint,OpenMatrix4f skinning){
        if(joint==null||skinning==null)return;
        OpenMatrix4f bindGlobal=OpenMatrix4f.invert(joint.getToOrigin(),new OpenMatrix4f());if(bindGlobal==null)return;
        OpenMatrix4f animated=OpenMatrix4f.mul(skinning,bindGlobal,new OpenMatrix4f());if(animated==null)return;
        part.setPos(-animated.m30*16.0F,24.0F-animated.m31*16.0F,animated.m32*16.0F);
        OpenMatrix4f rotation=animated.removeScale();
        Matrix3f r=new Matrix3f(rotation.m00,rotation.m01,rotation.m02,rotation.m10,rotation.m11,rotation.m12,rotation.m20,rotation.m21,rotation.m22);
        Matrix3f v=new Matrix3f(r.m00,r.m01,-r.m02,r.m10,r.m11,-r.m12,-r.m20,-r.m21,r.m22);
        Vector3f euler=new Vector3f();v.getEulerAnglesZYX(euler);part.xRot=euler.x;part.yRot=euler.y;part.zRot=euler.z;
    }
}
