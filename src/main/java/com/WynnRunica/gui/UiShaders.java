package com.WynnRunica.gui;

import com.mojang.blaze3d.pipeline.RenderPipeline;
import com.mojang.blaze3d.vertex.VertexFormat;
import net.minecraft.client.gl.RenderPipelines;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.ScreenRect;
import net.minecraft.client.gui.render.state.SimpleGuiElementRenderState;
import net.minecraft.client.render.VertexConsumer;
import net.minecraft.client.render.VertexFormats;
import net.minecraft.client.texture.TextureSetup;
import net.minecraft.util.Identifier;
import org.joml.Matrix3x2f;
import org.joml.Matrix3x2fc;

public final class UiShaders {
    public static final RenderPipeline SDF_RECT = RenderPipelines.register(
            RenderPipeline.builder(RenderPipelines.GUI_SNIPPET)
                    .withLocation(Identifier.of("wynnrunica", "pipeline/sdf_rect"))
                    .withVertexShader(Identifier.of("wynnrunica", "core/sdf_rect"))
                    .withFragmentShader(Identifier.of("wynnrunica", "core/sdf_rect"))
                    .withVertexFormat(VertexFormats.POSITION_COLOR_TEXTURE_OVERLAY_LIGHT_NORMAL, VertexFormat.DrawMode.QUADS)
                    .build()
    );

    private static final float FILL = 0f;
    private static final float STROKE = 2f / 8f;
    private static final float GLOW = 4f / 8f;
    private static final float LIGHT = 6f / 8f;

    private UiShaders() {}

    public static void init() {
        SDF_RECT.getLocation();
    }

    public static void fillRounded(DrawContext ctx, float x, float y, float w, float h, float radius, int color) {
        fillRoundedGradient(ctx, x, y, w, h, radius, color, color);
    }

    public static void fillRoundedGradient(DrawContext ctx, float x, float y, float w, float h, float radius,
                                           int topColor, int bottomColor) {
        submit(ctx, x, y, w, h, radius, 0f, 1f, FILL, 0f, 0f, topColor, bottomColor);
    }

    public static void strokeRounded(DrawContext ctx, float x, float y, float w, float h, float radius,
                                     float thickness, int color) {
        strokeRoundedGradient(ctx, x, y, w, h, radius, thickness, color, color);
    }

    public static void strokeRoundedGradient(DrawContext ctx, float x, float y, float w, float h, float radius,
                                             float thickness, int topColor, int bottomColor) {
        submit(ctx, x, y, w, h, radius, thickness, 1f, STROKE, 0f, 0f, topColor, bottomColor);
    }

    public static void shadow(DrawContext ctx, float x, float y, float w, float h, float radius,
                              float spread, int color) {
        if (spread <= 0f) return;
        submit(ctx, x, y, w, h, radius, spread, spread, GLOW, 0f, 0f, color, color);
    }

    public static void light(DrawContext ctx, float x, float y, float w, float h, float radius,
                             float centerX, float centerY, float reach, int color) {
        float fx = Math.clamp((centerX - x - w * 0.5f) / (w * 0.5f), -1f, 1f);
        float fy = Math.clamp((centerY - y - h * 0.5f) / (h * 0.5f), -1f, 1f);
        submit(ctx, x, y, w, h, radius, reach, 1f, LIGHT, fx, fy, color, color);
    }

    public static void circle(DrawContext ctx, float cx, float cy, float radius, int color) {
        fillRounded(ctx, cx - radius, cy - radius, radius * 2f, radius * 2f, radius, color);
    }

    public static int withAlpha(int color, int alpha) {
        int a = Math.max(0, Math.min(255, alpha));
        return (a << 24) | (color & 0x00FFFFFF);
    }

    public static int scaleAlpha(int color, float factor) {
        int a = Math.round(((color >>> 24) & 0xFF) * Math.max(0f, Math.min(1f, factor)));
        return (a << 24) | (color & 0x00FFFFFF);
    }

    public static int lerpColor(int a, int b, float t) {
        float k = Math.max(0f, Math.min(1f, t));
        int aa = (a >>> 24) & 0xFF;
        int ar = (a >>> 16) & 0xFF;
        int ag = (a >>> 8) & 0xFF;
        int ab = a & 0xFF;
        int ba = (b >>> 24) & 0xFF;
        int br = (b >>> 16) & 0xFF;
        int bg = (b >>> 8) & 0xFF;
        int bb = b & 0xFF;
        int oa = Math.round(aa + (ba - aa) * k);
        int or = Math.round(ar + (br - ar) * k);
        int og = Math.round(ag + (bg - ag) * k);
        int ob = Math.round(ab + (bb - ab) * k);
        return (oa << 24) | (or << 16) | (og << 8) | ob;
    }

    private static void submit(DrawContext ctx, float x, float y, float w, float h, float radius,
                               float param, float pad, float mode, float nx, float ny, int topColor, int bottomColor) {
        if (w <= 0f || h <= 0f || ((topColor >>> 24) == 0 && (bottomColor >>> 24) == 0)) return;
        Matrix3x2f pose = new Matrix3x2f(ctx.getMatrices());
        ScreenRect scissor = ctx.scissorStack.peekLast();
        float qx0 = x - pad;
        float qy0 = y - pad;
        float qx1 = x + w + pad;
        float qy1 = y + h + pad;
        int bx0 = (int) Math.floor(qx0);
        int by0 = (int) Math.floor(qy0);
        int bw = Math.max(1, (int) Math.ceil(qx1) - bx0);
        int bh = Math.max(1, (int) Math.ceil(qy1) - by0);
        ScreenRect bounds = new ScreenRect(bx0, by0, bw, bh).transformEachVertex(pose);
        if (scissor != null) {
            bounds = scissor.intersection(bounds);
            if (bounds == null) return;
        }
        float halfW = w * 0.5f;
        float halfH = h * 0.5f;
        float clampedR = Math.max(0f, Math.min(radius, Math.min(halfW, halfH)));
        ctx.state.goUpLayer();
        ctx.state.addSimpleElement(new SdfRectRenderState(
                pose, scissor, bounds, qx0, qy0, qx1, qy1,
                halfW, halfH, pad, clampedR, param, mode, nx, ny, topColor, bottomColor
        ));
        ctx.state.goUpLayer();
    }

    private record SdfRectRenderState(
            Matrix3x2fc pose,
            ScreenRect scissorArea,
            ScreenRect bounds,
            float qx0,
            float qy0,
            float qx1,
            float qy1,
            float halfW,
            float halfH,
            float pad,
            float radius,
            float param,
            float mode,
            float nx,
            float ny,
            int topColor,
            int bottomColor
    ) implements SimpleGuiElementRenderState {
        @Override
        public RenderPipeline pipeline() {
            return SDF_RECT;
        }

        @Override
        public TextureSetup textureSetup() {
            return TextureSetup.empty();
        }

        @Override
        public void setupVertices(VertexConsumer vc) {
            int oW = clampShort(Math.round(halfW * 16f));
            int oH = clampShort(Math.round(halfH * 16f));
            int lR = clampShort(Math.round(radius * 16f));
            int lP = clampShort(Math.round(param * 16f));
            float uvX = halfW + pad;
            float uvY = halfH + pad;
            vc.vertex(pose, qx0, qy0).color(topColor).texture(-uvX, -uvY).overlay(oW, oH).light(lR, lP).normal(mode, nx, ny);
            vc.vertex(pose, qx0, qy1).color(bottomColor).texture(-uvX, uvY).overlay(oW, oH).light(lR, lP).normal(mode, nx, ny);
            vc.vertex(pose, qx1, qy1).color(bottomColor).texture(uvX, uvY).overlay(oW, oH).light(lR, lP).normal(mode, nx, ny);
            vc.vertex(pose, qx1, qy0).color(topColor).texture(uvX, -uvY).overlay(oW, oH).light(lR, lP).normal(mode, nx, ny);
        }

        private static int clampShort(int value) {
            return Math.max(0, Math.min(32767, value));
        }
    }
}
