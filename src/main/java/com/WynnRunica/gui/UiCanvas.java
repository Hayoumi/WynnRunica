package com.WynnRunica.gui;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;

public record UiCanvas(int width, int height, float renderScale) {
    public static UiCanvas fit() {
        var client = Minecraft.getInstance();
        var window = client.getWindow();
        int framebufferWidth = Math.max(1, window.getWidth());
        int framebufferHeight = Math.max(1, window.getHeight());
        float pixels = Math.clamp(framebufferHeight / 900f, 0.9f, 1.8f);
        int preference = client.options.guiScale().get();
        if (preference >= 4) pixels *= 1.12f;
        pixels = Math.min(pixels, Math.max(0.5f, framebufferWidth / 480f));
        float scale = pixels / Math.max(1, window.getGuiScale());
        return new UiCanvas(Math.round(window.getGuiScaledWidth() / scale),
                Math.round(window.getGuiScaledHeight() / scale), scale);
    }

    public void push(GuiGraphicsExtractor context) {
        context.pose().pushMatrix();
        context.pose().scale(renderScale, renderScale);
    }

    public double logical(double coordinate) { return coordinate / renderScale; }
}
