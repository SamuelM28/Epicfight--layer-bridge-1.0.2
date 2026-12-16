package com.tiago.efbridge;

import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;

import java.util.ArrayList;
import java.util.List;

/** Buffer falso que captura RenderType, color y luz solicitados por una capa vanilla. */
public final class CaptureBuffer implements MultiBufferSource {
    public static final class Capture {
        public final RenderType type;
        public int r = 255, g = 255, b = 255, a = 255;
        public int light = -1;
        boolean colorSet = false;
        Capture(RenderType type) { this.type = type; }
    }

    public final List<Capture> captures = new ArrayList<>();
    private Capture current;

    private final VertexConsumer sink = new VertexConsumer() {
        @Override public VertexConsumer vertex(double x, double y, double z) { return this; }
        @Override public VertexConsumer color(int r, int g, int b, int a) {
            if (current != null && !current.colorSet) {
                current.r = r; current.g = g; current.b = b; current.a = a;
                current.colorSet = true;
            }
            return this;
        }
        @Override public VertexConsumer uv(float u, float v) { return this; }
        @Override public VertexConsumer overlayCoords(int u, int v) { return this; }
        @Override public VertexConsumer uv2(int u, int v) {
            if (current != null && current.light < 0) current.light = (u & 0xFFFF) | ((v & 0xFFFF) << 16);
            return this;
        }
        @Override public VertexConsumer normal(float x, float y, float z) { return this; }
        @Override public void endVertex() {}
        @Override public void defaultColor(int r, int g, int b, int a) {}
        @Override public void unsetDefaultColor() {}
    };

    @Override
    public VertexConsumer getBuffer(RenderType type) {
        for (Capture c : captures) {
            if (c.type.equals(type)) { current = c; return sink; }
        }
        current = new Capture(type);
        captures.add(current);
        return sink;
    }
}
