package com.WynnRunica.gui;

public record SettingsLayout(int x, int y, float scale) {
    public static final int WIDTH = 940;
    public static final int HEIGHT = 558;
    public static final int MARGIN = 16;

    public static SettingsLayout fit(int canvasWidth, int canvasHeight) {
        float scale = Math.min((canvasWidth - 2f * MARGIN) / WIDTH, (canvasHeight - 2f * MARGIN) / HEIGHT);
        scale = Math.clamp(scale, 0.25f, 1f);
        return new SettingsLayout(Math.round((canvasWidth / scale - WIDTH) / 2f),
                Math.round((canvasHeight / scale - HEIGHT) / 2f), scale);
    }

    public int right() { return x + WIDTH; }
    public int bottom() { return y + HEIGHT; }
}
