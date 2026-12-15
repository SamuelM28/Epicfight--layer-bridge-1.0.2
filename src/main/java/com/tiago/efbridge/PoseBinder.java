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

/**
 * Copia la pose de los huesos de Epic Fight a las partes del modelo vanilla del jugador,
 * para que las capas vanilla se dibujen exactamente como lo harian sin Epic Fight.
 *
 * Datos de Epic Fight (leidos de su codigo):
 *  - Las matrices "poses" que reciben las capas son la transformacion COMPLETA de cada hueso en el
 *    espacio del modelo (Armature.setPose usa applyOriginTransform = false). El mesh multiplica por
 *    Joint.getToOrigin() al dibujar. Para obtener "cuanto se ha movido el hueso desde el reposo":
 *        S = pose * toOrigin     (identidad en reposo)
 *  - Conversion vanilla (px, y hacia abajo) -> Epic Fight (metros, y hacia arriba):
 *        E = (-x, 24 - y, z) / 16
 *
 * Para cada parte: se mueve su pivote de reposo con S, se convierte de vuelta a vanilla, y la rotacion
 * (parte lineal de S, cambiada de base con diag(-1,-1,1)) se expresa en angulos Euler ZYX, que es el
 * orden que usa ModelPart.
 */
public final class PoseBinder {
    private static final Logger LOGGER = LogUtils.getLogger();
    private static boolean loggedOnce = false;

    private PoseBinder() {}

    private static final String HEAD = "Head";
    private static final String BODY = "Chest";
    private static final String R_ARM = "Arm_R";
    private static final String L_ARM = "Arm_L";
    private static final String R_LEG = "Thigh_R";
    private static final String L_LEG = "Thigh_L";

    /** Estado guardado de las partes para restaurarlas despues. */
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
                ModelPart p = parts[i];
                float[] v = values[i];
                p.setPos(v[0], v[1], v[2]);
                p.xRot = v[3];
                p.yRot = v[4];
                p.zRot = v[5];
            }
        }
    }

    /** Devuelve el snapshot para restaurar, o null si no se pudo (y entonces no se toco el modelo). */
    public static Snapshot bind(HumanoidModel<?> model, Armature armature, OpenMatrix4f[] poses) {
        if (armature == null || poses == null) return null;

        OpenMatrix4f head = skin(armature, HEAD, poses);
        OpenMatrix4f body = skin(armature, BODY, poses);
        OpenMatrix4f rArm = skin(armature, R_ARM, poses);
        OpenMatrix4f lArm = skin(armature, L_ARM, poses);
        OpenMatrix4f rLeg = skin(armature, R_LEG, poses);
        OpenMatrix4f lLeg = skin(armature, L_LEG, poses);
        if (head == null || body == null || rArm == null || lArm == null || rLeg == null || lLeg == null) return null;

        if (!loggedOnce && BridgeConfig.LOG_LAYERS.get()) {
            loggedOnce = true;
            LOGGER.info("[EF Layer Bridge] Diagnostico (traslacion de S en metros) Head=({}, {}, {}) Chest=({}, {}, {}) Arm_R=({}, {}, {}) Thigh_R=({}, {}, {})",
                    f(head.m30), f(head.m31), f(head.m32), f(body.m30), f(body.m31), f(body.m32),
                    f(rArm.m30), f(rArm.m31), f(rArm.m32), f(rLeg.m30), f(rLeg.m31), f(rLeg.m32));
        }

        Snapshot snapshot = new Snapshot(collectParts(model));

        bindPart(model.head, head);
        bindPart(model.body, body);
        bindPart(model.rightArm, rArm);
        bindPart(model.leftArm, lArm);
        bindPart(model.rightLeg, rLeg);
        bindPart(model.leftLeg, lLeg);

        // En PlayerModel las capas "externas" son partes aparte que copian a las principales
        model.hat.copyFrom(model.head);
        if (model instanceof PlayerModel<?> pm) {
            pm.jacket.copyFrom(pm.body);
            pm.leftSleeve.copyFrom(pm.leftArm);
            pm.rightSleeve.copyFrom(pm.rightArm);
            pm.leftPants.copyFrom(pm.leftLeg);
            pm.rightPants.copyFrom(pm.rightLeg);
        }
        return snapshot;
    }

    private static String f(float v) {
        return String.format("%.3f", v);
    }

    private static ModelPart[] collectParts(HumanoidModel<?> model) {
        if (model instanceof PlayerModel<?> pm) {
            return new ModelPart[] {pm.head, pm.hat, pm.body, pm.rightArm, pm.leftArm, pm.rightLeg, pm.leftLeg,
                    pm.jacket, pm.leftSleeve, pm.rightSleeve, pm.leftPants, pm.rightPants};
        }
        return new ModelPart[] {model.head, model.hat, model.body, model.rightArm, model.leftArm,
                model.rightLeg, model.leftLeg};
    }

    /** Matriz "cuanto se ha movido el hueso desde el reposo": pose * toOrigin. Null si falta el hueso. */
    private static OpenMatrix4f skin(Armature armature, String name, OpenMatrix4f[] poses) {
        try {
            if (!armature.hasJoint(name)) return null;
            Joint joint = armature.searchJointByName(name);
            if (joint == null || joint.getId() >= poses.length) return null;
            OpenMatrix4f pose = poses[joint.getId()];
            if (BridgeConfig.POSES_ARE_SKINNING.get()) return pose;
            OpenMatrix4f out = new OpenMatrix4f();
            OpenMatrix4f.mul(pose, joint.getToOrigin(), out);
            return out;
        } catch (RuntimeException e) {
            return null;
        }
    }

    private static void bindPart(ModelPart part, OpenMatrix4f s) {
        PartPose rest = part.getInitialPose();

        // pivote de reposo: vanilla (px) -> Epic Fight (metros)
        float ex = -rest.x / 16.0F;
        float ey = (24.0F - rest.y) / 16.0F;
        float ez = rest.z / 16.0F;

        // posicion animada S * p  (OpenMatrix4f: x' = m00*x + m10*y + m20*z + m30)
        float nx = s.m00 * ex + s.m10 * ey + s.m20 * ez + s.m30;
        float ny = s.m01 * ex + s.m11 * ey + s.m21 * ez + s.m31;
        float nz = s.m02 * ex + s.m12 * ey + s.m22 * ez + s.m32;

        // Epic Fight (metros) -> vanilla (px)
        part.setPos(-nx * 16.0F, 24.0F - ny * 16.0F, nz * 16.0F);

        // Rotacion r[fila][columna] = parte lineal de S, con cada columna normalizada (quita escala)
        float[][] r = {
                {s.m00, s.m10, s.m20},
                {s.m01, s.m11, s.m21},
                {s.m02, s.m12, s.m22}
        };
        for (int c = 0; c < 3; c++) {
            float len = (float) Math.sqrt(r[0][c] * r[0][c] + r[1][c] * r[1][c] + r[2][c] * r[2][c]);
            if (len > 1.0E-6F) {
                r[0][c] /= len;
                r[1][c] /= len;
                r[2][c] /= len;
            }
        }
        // Cambio de base con diag(-1,-1,1): se invierte el signo de los elementos con un solo indice == 2
        for (int i = 0; i < 3; i++) {
            for (int j = 0; j < 3; j++) {
                if ((i == 2) != (j == 2)) r[i][j] = -r[i][j];
            }
        }

        // Angulos Euler para R = Rz(z) * Ry(y) * Rx(x)  (orden de ModelPart)
        float y = (float) Math.asin(Math.max(-1.0F, Math.min(1.0F, -r[2][0])));
        float x, z;
        if (Math.abs(r[2][0]) < 0.99999F) {
            x = (float) Math.atan2(r[2][1], r[2][2]);
            z = (float) Math.atan2(r[1][0], r[0][0]);
        } else if (r[2][0] <= -0.99999F) {
            x = (float) Math.atan2(r[0][1], r[1][1]);
            z = 0.0F;
        } else {
            x = (float) Math.atan2(-r[0][1], r[1][1]);
            z = 0.0F;
        }
        part.xRot = x;
        part.yRot = y;
        part.zRot = z;
    }
}
