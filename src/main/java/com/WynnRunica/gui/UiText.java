package com.WynnRunica.gui;

import com.mojang.blaze3d.platform.NativeImage;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.renderpearl.api.textures.FilterMode;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.GuiPipeline;
import net.minecraft.client.renderer.texture.ExternalTextureProvider;
import net.minecraft.client.renderer.texture.TextureResources;
import net.minecraft.resources.Identifier;

import java.awt.Color;
import java.awt.Font;
import java.awt.Graphics2D;
import java.awt.Rectangle;
import java.awt.RenderingHints;
import java.awt.font.FontRenderContext;
import java.awt.image.BufferedImage;
import java.io.InputStream;
import java.util.Iterator;
import java.util.LinkedHashMap;
import java.util.Map;

public final class UiText {
    public enum Kind {
        TITLE(24f, 2, -0.029f),
        STAT(18f, 2, -0.017f),
        BRAND(17f, 2, -0.012f),
        HEAD(16f, 2, -0.019f),
        LABEL(14.5f, 1, 0f),
        BUTTON(13.5f, 1, 0f),
        BODY(13.5f, 0, 0f),
        TIP_HEAD(13.5f, 2, 0f),
        TIP(13f, 0, 0f),
        SMALL(12.5f, 0, 0f),
        SMALL_MEDIUM(12.5f, 1, 0f),
        KEY(12f, 1, 0f);

        final float size;
        final int weight;
        final float tracking;

        Kind(float size, int weight, float tracking) {
            this.size = size;
            this.weight = weight;
            this.tracking = tracking;
        }
    }

    private static final int PAD = 3;
    private static final int MAX_RUNS = 256;
    private static final long MAX_BYTES = 16L * 1024 * 1024;
    private static final long RETIRE_NS = 2_000_000_000L;
    private static final FontRenderContext FRC = new FontRenderContext(null, true, false);

    private static final Map<Key, Measure> MEASURES = new LinkedHashMap<>(512, 0.75f, true) {
        @Override
        protected boolean removeEldestEntry(Map.Entry<Key, Measure> eldest) {
            return size() > 512;
        }
    };
    private static final Map<Key, Run> RUNS = new LinkedHashMap<>(MAX_RUNS, 0.75f, true);

    private static Font[] faces;
    private static long totalBytes;
    private static long nextId;

    private record Key(String text, int kindOrdinal, int densityFixed) {}
    private record Measure(int width, int height, int bearingX, int bearingY) {}

    private static final class Run {
        final Identifier id;
        final TextureResources resources;
        final int width;
        final int height;
        final long bytes;
        long lastUsed;

        Run(Identifier id, TextureResources resources, int width, int height, long bytes, long now) {
            this.id = id;
            this.resources = resources;
            this.width = width;
            this.height = height;
            this.bytes = bytes;
            this.lastUsed = now;
        }
    }

    private UiText() {}

    public static float physicalScale(GuiGraphicsExtractor ctx) {
        var m = ctx.pose();
        float sx = (float) Math.hypot(m.m00(), m.m01());
        return sx * Math.max(1, Minecraft.getInstance().getWindow().getGuiScale());
    }

    public static int width(GuiGraphicsExtractor ctx, String text, Kind kind) {
        if (text == null || text.isEmpty()) return 0;
        float d = physicalScale(ctx);
        Measure m = measure(new Key(text, kind.ordinal(), densityKey(d)));
        return (int) Math.ceil(m.width / d);
    }

    public static String fit(GuiGraphicsExtractor ctx, String text, Kind kind, int maxWidth) {
        if (text == null || text.isEmpty() || maxWidth <= 8) return "";
        float d = physicalScale(ctx);
        int limit = Math.round(maxWidth * d);
        int dk = densityKey(d);
        if (measure(new Key(text, kind.ordinal(), dk)).width <= limit) return text;
        int end = text.length();
        while (end > 0 && measure(new Key(text.substring(0, end) + "...", kind.ordinal(), dk)).width > limit) {
            end--;
        }
        return end == 0 ? "" : text.substring(0, end).stripTrailing() + "...";
    }

    public static void drawBox(GuiGraphicsExtractor ctx, String text, Kind kind, int x, int y, int w, int h,
                               int align, int argb) {
        drawBoxRef(ctx, text, kind, kind, x, y, w, h, align, argb);
    }

    public static void drawBoxRef(GuiGraphicsExtractor ctx, String text, Kind kind, Kind refKind,
                                  int x, int y, int w, int h, int align, int argb) {
        if (text == null || text.isEmpty() || (argb >>> 24) == 0) return;
        float density = physicalScale(ctx);
        int dk = densityKey(density);
        Key key = new Key(text, kind.ordinal(), dk);
        Measure m = measure(key);
        if (m.width <= 0 || m.height <= 0) return;

        long now = System.nanoTime();
        Run run = RUNS.get(key);
        if (run == null) {
            int tw = m.width + PAD * 2;
            int th = m.height + PAD * 2;
            long needed = (long) tw * th * 4L;
            evictIfNeeded(needed, now);
            if (tw > 4096 || th > 1024) return;
            run = rasterize(key, m, tw, th, needed, now);
            RUNS.put(key, run);
            totalBytes += needed;
        }
        run.lastUsed = now;

        int px = Math.round(x * density);
        int py = Math.round(y * density);
        int bw = Math.round(w * density);
        int bh = Math.round(h * density);

        if (align == 0) {
            px += (bw - m.width) / 2;
        } else if (align > 0) {
            px += bw - m.width;
        }

        if (h > 0) {
            Measure cap = measure(new Key("H", refKind.ordinal(), dk));
            py += (bh - cap.height) / 2 + m.bearingY - cap.bearingY;
        }

        blitPixels(ctx, run.id, px - PAD, py - PAD, run.width, run.height, density, argb);
    }

    public static void drawTrimmedBox(GuiGraphicsExtractor ctx, String text, Kind kind, int x, int y, int w, int h, int argb) {
        String fitted = fit(ctx, text, kind, w);
        drawBox(ctx, fitted, kind, x, y, w, h, -1, argb);
    }

    private static void blitPixels(GuiGraphicsExtractor ctx, Identifier id, int x, int y, int w, int h,
                                   float density, int argb) {
        var matrices = ctx.pose();
        matrices.pushMatrix();
        matrices.scale(1f / density, 1f / density);
        try {
            ctx.blit(GuiPipeline.TEXTURED, id, x, y, 0f, 0f, w, h, w, h, w, h, argb);
        } finally {
            matrices.popMatrix();
        }
    }

    private static void evictIfNeeded(long needed, long now) {
        Iterator<Map.Entry<Key, Run>> it = RUNS.entrySet().iterator();
        while ((RUNS.size() >= MAX_RUNS || totalBytes + needed > MAX_BYTES) && it.hasNext()) {
            Run candidate = it.next().getValue();
            if (now - candidate.lastUsed < RETIRE_NS) continue;
            Minecraft.getInstance().getTextureManager().release(candidate.id);
            candidate.resources.close();
            totalBytes -= candidate.bytes;
            it.remove();
        }
    }

    private static Run rasterize(Key key, Measure m, int w, int h, long bytes, long now) {
        BufferedImage img = new BufferedImage(w, h, BufferedImage.TYPE_INT_ARGB);
        Graphics2D g2 = img.createGraphics();
        g2.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING, RenderingHints.VALUE_TEXT_ANTIALIAS_ON);
        g2.setRenderingHint(RenderingHints.KEY_FRACTIONALMETRICS, RenderingHints.VALUE_FRACTIONALMETRICS_OFF);
        g2.setFont(sized(key));
        g2.setColor(Color.WHITE);
        g2.drawString(key.text, PAD - m.bearingX, PAD - m.bearingY);
        g2.dispose();

        Identifier id = Identifier.fromNamespaceAndPath("wynnrunica", "ui_text/" + nextId++);
        TextureResources resources;
        try (NativeImage pixels = new NativeImage(w, h, false)) {
            for (int iy = 0; iy < h; iy++) {
                for (int ix = 0; ix < w; ix++) {
                    pixels.setPixel(ix, iy, img.getRGB(ix, iy) | 0x00FFFFFF);
                }
            }
            resources = TextureResources.from2dImage(
                    id::toString,
                    pixels,
                    RenderSystem.getSamplerCache().getClampToEdge(FilterMode.LINEAR)
            );
        }
        Minecraft.getInstance().getTextureManager().registerProvider(id, new ExternalTextureProvider(resources));
        return new Run(id, resources, w, h, bytes, now);
    }

    private static int densityKey(float density) {
        return Math.max(1, Math.round(density * 1024f));
    }

    private static Font sized(Key key) {
        Kind kind = Kind.values()[key.kindOrdinal];
        Font font = face(kind.weight).deriveFont(kind.size * key.densityFixed / 1024f);
        if (kind.tracking == 0f) return font;
        return font.deriveFont(java.util.Map.of(java.awt.font.TextAttribute.TRACKING, kind.tracking));
    }

    private static Measure measure(Key key) {
        return MEASURES.computeIfAbsent(key, k -> {
            Rectangle r = sized(k).createGlyphVector(FRC, k.text).getPixelBounds(FRC, 0f, 0f);
            return new Measure(Math.max(0, r.width), Math.max(0, r.height), r.x, r.y);
        });
    }

    private static Font face(int weight) {
        if (faces == null) {
            faces = new Font[] {
                    loadFont("onest_regular.ttf"),
                    loadFont("onest_medium.ttf"),
                    loadFont("onest_semibold.ttf")
            };
        }
        return faces[Math.max(0, Math.min(faces.length - 1, weight))];
    }

    private static Font loadFont(String file) {
        try (InputStream in = UiText.class.getResourceAsStream("/assets/wynnrunica/font/" + file)) {
            if (in == null) throw new IllegalStateException("Missing UI font " + file);
            return Font.createFont(Font.TRUETYPE_FONT, in);
        } catch (Exception e) {
            throw new IllegalStateException("Cannot load UI font " + file, e);
        }
    }
}
