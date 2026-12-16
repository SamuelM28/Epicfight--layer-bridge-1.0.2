package com.tiago.efbridge;

import com.mojang.logging.LogUtils;
import net.minecraft.client.model.HumanoidModel;
import net.minecraft.client.model.PlayerModel;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.model.geom.PartPose;
import org.slf4j.Logger;
import yesman.epicfight.api.animation.Joint;
import yesman.epicfight.api.model.Armature;
import yesman.epicfight.api.utils.math.OpenMatrix4f;

/** Copia la pose de Epic Fight a las partes vanilla para renderizar sus capas. */
public final class PoseBinder {
    private static final Logger LOGGER = LogUtils.getLogger();
    private static boolean loggedOnce = false;
    private PoseBinder() {}

    private static final String HEAD = "Head", CHEST = "Chest", TORSO = "Torso";
    private static final String ARM_R = "Arm_R", FORE_R = "Hand_R", ARM_L = "Arm_L", FORE_L = "Hand_L";
    private static final String THIGH_R = "Thigh_R", SHIN_R = "Leg_R", THIGH_L = "Thigh_L", SHIN_L = "Leg_L";

    public record Options(float torso, float limb, float ox, float oy, float oz) {
        public Options {
            torso = Math.max(0.0F, Math.min(1.0F, torso));
            limb = Math.max(0.0F, Math.min(1.0F, limb));
        }
    }

    public static final class Snapshot {
        private final ModelPart[] parts;
        private final float[][] values;
        private Snapshot(ModelPart[] parts) {
            this.parts = parts;
            this.values = new float[parts.length][];
            for (int i = 0; i < parts.length; i++) {
                ModelPart p = parts[i];
                values[i] = new float[] {p.x, p.y, p.z, p.xRot, p.yRot, p.zRot};
            }
        }
        public void restore() {
            for (int i = 0; i < parts.length; i++) {
                ModelPart p = parts[i]; float[] v = values[i];
                p.setPos(v[0], v[1], v[2]); p.xRot = v[3]; p.yRot = v[4]; p.zRot = v[5];
            }
        }
    }

    public static Snapshot bind(HumanoidModel<?> model, Armature armature, OpenMatrix4f[] poses, Options o) {
        if (armature == null || poses == null) return null;
        float[] head = skin(armature, HEAD, poses, null);
        float[] chest = skin(armature, CHEST, poses, null);
        float[] torso = skin(armature, TORSO, poses, chest);
        float[] armR = skin(armature, ARM_R, poses, null);
        float[] armL = skin(armature, ARM_L, poses, null);
        float[] thighR = skin(armature, THIGH_R, poses, null);
        float[] thighL = skin(armature, THIGH_L, poses, null);
        if (head == null || chest == null || armR == null || armL == null || thighR == null || thighL == null) return null;
        float[] foreR = skin(armature, FORE_R, poses, armR);
        float[] foreL = skin(armature, FORE_L, poses, armL);
        float[] shinR = skin(armature, SHIN_R, poses, thighR);
        float[] shinL = skin(armature, SHIN_L, poses, thighL);

        if (!loggedOnce && BridgeConfig.LOG_LAYERS.get()) {
            loggedOnce = true;
            LOGGER.info("[EF Layer Bridge] Diagnostico (traslacion de S en metros) Head=({}, {}, {}) Chest=({}, {}, {}) Arm_R=({}, {}, {}) Thigh_R=({}, {}, {})",
                    f(head[12]), f(head[13]), f(head[14]), f(chest[12]), f(chest[13]), f(chest[14]),
                    f(armR[12]), f(armR[13]), f(armR[14]), f(thighR[12]), f(thighR[13]), f(thighR[14]));
        }

        Snapshot snapshot = new Snapshot(collectParts(model));
        float[] qHead = PoseMath.quat(head);
        float[] qBody = PoseMath.slerp(PoseMath.quat(chest), PoseMath.quat(torso), o.torso());
        apply(model.head, head, qHead);
        apply(model.body, chest, qBody);
        apply(model.rightArm, armR, PoseMath.slerp(PoseMath.quat(armR), PoseMath.quat(foreR), o.limb()));
        apply(model.leftArm, armL, PoseMath.slerp(PoseMath.quat(armL), PoseMath.quat(foreL), o.limb()));
        apply(model.rightLeg, thighR, PoseMath.slerp(PoseMath.quat(thighR), PoseMath.quat(shinR), o.limb()));
        apply(model.leftLeg, thighL, PoseMath.slerp(PoseMath.quat(thighL), PoseMath.quat(shinL), o.limb()));
        model.hat.copyFrom(model.head);
        if (model instanceof PlayerModel<?> pm) {
            pm.jacket.copyFrom(pm.body); pm.leftSleeve.copyFrom(pm.leftArm); pm.rightSleeve.copyFrom(pm.rightArm);
            pm.leftPants.copyFrom(pm.leftLeg); pm.rightPants.copyFrom(pm.rightLeg);
        }
        return snapshot;
    }

    private static String f(float v) { return String.format("%.3f", v); }

    private static ModelPart[] collectParts(HumanoidModel<?> model) {
        if (model instanceof PlayerModel<?> pm)
            return new ModelPart[] {pm.head, pm.hat, pm.body, pm.rightArm, pm.leftArm, pm.rightLeg, pm.leftLeg,
                    pm.jacket, pm.leftSleeve, pm.rightSleeve, pm.leftPants, pm.rightPants};
        return new ModelPart[] {model.head, model.hat, model.body, model.rightArm, model.leftArm, model.rightLeg, model.leftLeg};
    }

    private static float[] skin(Armature armature, String name, OpenMatrix4f[] poses, float[] fallback) {
        try {
            if (!armature.hasJoint(name)) return fallback;
            Joint joint = armature.searchJointByName(name);
            if (joint == null || joint.getId() >= poses.length) return fallback;
            float[] pose = toArray(poses[joint.getId()]);
            if (BridgeConfig.POSES_ARE_SKINNING.get()) return pose;
            return PoseMath.skin(pose, toArray(joint.getToOrigin()));
        } catch (RuntimeException e) { return fallback; }
    }

    private static float[] toArray(OpenMatrix4f m) {
        return new float[] {m.m00, m.m01, m.m02, 0.0F, m.m10, m.m11, m.m12, 0.0F,
                m.m20, m.m21, m.m22, 0.0F, m.m30, m.m31, m.m32, 1.0F};
    }

    private static void apply(ModelPart part, float[] sPivot, float[] qRot) {
        PartPose rest = part.getInitialPose();
        float[] o = PoseMath.partPose(new float[] {rest.x, rest.y, rest.z}, sPivot, qRot);
        part.setPos(o[0], o[1], o[2]); part.xRot = o[3]; part.yRot = o[4]; part.zRot = o[5];
    }
}
