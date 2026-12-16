package com.tiago.efbridge;

/** Matematica pura del binder, sin dependencias de Minecraft ni Epic Fight. */
public final class PoseMath {
    private PoseMath() {}

    public static float[] identity() {
        float[] m = new float[16];
        m[0] = m[5] = m[10] = m[15] = 1.0F;
        return m;
    }

    /** a * b (se aplica primero b). */
    public static float[] mul(float[] a, float[] b) {
        float[] out = new float[16];
        for (int c = 0; c < 4; c++) {
            for (int r = 0; r < 4; r++) {
                float sum = 0.0F;
                for (int k = 0; k < 4; k++) sum += a[k * 4 + r] * b[c * 4 + k];
                out[c * 4 + r] = sum;
            }
        }
        return out;
    }

    /** Cuanto se ha movido un hueso desde el reposo: pose * toOrigin. */
    public static float[] skin(float[] pose, float[] toOrigin) { return mul(pose, toOrigin); }

    public static float[] transform(float[] m, float x, float y, float z) {
        return new float[] {
                m[0] * x + m[4] * y + m[8] * z + m[12],
                m[1] * x + m[5] * y + m[9] * z + m[13],
                m[2] * x + m[6] * y + m[10] * z + m[14]
        };
    }

    public static float[] quat(float[] m) {
        float[][] r = new float[3][3];
        for (int c = 0; c < 3; c++) {
            float x = m[c * 4], y = m[c * 4 + 1], z = m[c * 4 + 2];
            float len = (float) Math.sqrt(x * x + y * y + z * z);
            if (len < 1.0E-6F) len = 1.0F;
            r[0][c] = x / len; r[1][c] = y / len; r[2][c] = z / len;
        }
        float trace = r[0][0] + r[1][1] + r[2][2];
        float qx, qy, qz, qw;
        if (trace > 0.0F) {
            float s = (float) Math.sqrt(trace + 1.0F) * 2.0F;
            qw = 0.25F * s; qx = (r[2][1] - r[1][2]) / s;
            qy = (r[0][2] - r[2][0]) / s; qz = (r[1][0] - r[0][1]) / s;
        } else if (r[0][0] > r[1][1] && r[0][0] > r[2][2]) {
            float s = (float) Math.sqrt(1.0F + r[0][0] - r[1][1] - r[2][2]) * 2.0F;
            qw = (r[2][1] - r[1][2]) / s; qx = 0.25F * s;
            qy = (r[0][1] + r[1][0]) / s; qz = (r[0][2] + r[2][0]) / s;
        } else if (r[1][1] > r[2][2]) {
            float s = (float) Math.sqrt(1.0F + r[1][1] - r[0][0] - r[2][2]) * 2.0F;
            qw = (r[0][2] - r[2][0]) / s; qx = (r[0][1] + r[1][0]) / s;
            qy = 0.25F * s; qz = (r[1][2] + r[2][1]) / s;
        } else {
            float s = (float) Math.sqrt(1.0F + r[2][2] - r[0][0] - r[1][1]) * 2.0F;
            qw = (r[1][0] - r[0][1]) / s; qx = (r[0][2] + r[2][0]) / s;
            qy = (r[1][2] + r[2][1]) / s; qz = 0.25F * s;
        }
        float n = (float) Math.sqrt(qx * qx + qy * qy + qz * qz + qw * qw);
        return new float[] {qx / n, qy / n, qz / n, qw / n};
    }

    public static float[] slerp(float[] a, float[] b, float t) {
        float dot = a[0]*b[0] + a[1]*b[1] + a[2]*b[2] + a[3]*b[3];
        float sign = 1.0F;
        if (dot < 0.0F) { dot = -dot; sign = -1.0F; }
        float wa, wb;
        if (dot > 0.9995F) { wa = 1.0F - t; wb = t; }
        else {
            float theta = (float) Math.acos(dot), sin = (float) Math.sin(theta);
            wa = (float) Math.sin((1.0F - t) * theta) / sin;
            wb = (float) Math.sin(t * theta) / sin;
        }
        float[] q = new float[4];
        for (int i = 0; i < 4; i++) q[i] = wa * a[i] + wb * sign * b[i];
        float n = (float) Math.sqrt(q[0]*q[0] + q[1]*q[1] + q[2]*q[2] + q[3]*q[3]);
        for (int i = 0; i < 4; i++) q[i] /= n;
        return q;
    }

    public static float[][] rotation(float[] q) {
        float x=q[0], y=q[1], z=q[2], w=q[3];
        return new float[][] {
                {1-2*(y*y+z*z), 2*(x*y-z*w), 2*(x*z+y*w)},
                {2*(x*y+z*w), 1-2*(x*x+z*z), 2*(y*z-x*w)},
                {2*(x*z-y*w), 2*(y*z+x*w), 1-2*(x*x+y*y)}
        };
    }

    public static float[] partPose(float[] restPx, float[] sPivot, float[] qRot) {
        float ex = -restPx[0] / 16.0F, ey = (24.0F - restPx[1]) / 16.0F, ez = restPx[2] / 16.0F;
        float[] n = transform(sPivot, ex, ey, ez);
        float[][] r = rotation(qRot);
        for (int i = 0; i < 3; i++) for (int j = 0; j < 3; j++)
            if ((i == 2) != (j == 2)) r[i][j] = -r[i][j];
        float y = (float) Math.asin(Math.max(-1.0F, Math.min(1.0F, -r[2][0])));
        float x, z;
        if (Math.abs(r[2][0]) < 0.99999F) {
            x = (float) Math.atan2(r[2][1], r[2][2]); z = (float) Math.atan2(r[1][0], r[0][0]);
        } else if (r[2][0] <= -0.99999F) {
            x = (float) Math.atan2(r[0][1], r[1][1]); z = 0.0F;
        } else {
            x = (float) Math.atan2(-r[0][1], r[1][1]); z = 0.0F;
        }
        return new float[] {-n[0]*16.0F, 24.0F-n[1]*16.0F, n[2]*16.0F, x, y, z};
    }
}
