package com.WynnRunica.gui;

import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.DrawContext;

public record UiCanvas(int width, int height, float renderScale) {
    public static UiCanvas fit() {
        var client = MinecraftClient.getInstance();
        var window = client.getWindow();
        int framebufferWidth = Math.max(1, window.getFramebufferWidth());
        int framebufferHeight = Math.max(1, window.getFramebufferHeight());
        float pixels = Math.clamp(framebufferHeight / 900f, 0.9f, 1.8f);
        int preference = client.options.getGuiScale().getValue();
        if (preference >= 4) pixels *= 1.12f;
        pixels = Math.min(pixels, Math.max(0.5f, framebufferWidth / 480f));
        float scale = pixels / Math.max(1, window.getScaleFactor());
        return new UiCanvas(Math.round(window.getScaledWidth() / scale),
                Math.round(window.getScaledHeight() / scale), scale);
    }

    public void push(DrawContext context) {
        context.getMatrices().pushMatrix();
        context.getMatrices().scale(renderScale, renderScale);
    }

    public double logical(double coordinate) { return coordinate / renderScale; }
}
