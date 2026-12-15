package com.WynnRunica;

import com.WynnRunica.gui.SettingsLayout;

public final class SettingsLayoutTest {
    public static void main(String[] args) {
        for (int[] size : new int[][] {{480, 320}, {640, 360}, {949, 533}, {1280, 720}, {1428, 803}, {1600, 900}}) {
            SettingsLayout layout = SettingsLayout.fit(size[0], size[1]);
            float s = layout.scale();
            require(s > 0f && s <= 1f, "scale in range");
            require(layout.x() * s >= SettingsLayout.MARGIN - 1, "left margin " + size[0]);
            require(layout.y() * s >= SettingsLayout.MARGIN - 1, "top margin " + size[1]);
            require(layout.right() * s <= size[0] - SettingsLayout.MARGIN + 1, "right edge " + size[0]);
            require(layout.bottom() * s <= size[1] - SettingsLayout.MARGIN + 1, "bottom edge " + size[1]);
            require(Math.abs(size[0] / s - SettingsLayout.WIDTH - 2 * layout.x()) <= 1, "centred horizontally");
            require(Math.abs(size[1] / s - SettingsLayout.HEIGHT - 2 * layout.y()) <= 1, "centred vertically");
        }
        require(SettingsLayout.fit(1600, 900).scale() == 1f, "full size on 1080p");
        require(SettingsLayout.fit(1428, 803).scale() == 1f, "full size on 1440p with large GUI");
        require(SettingsLayout.fit(640, 360).scale() < 1f, "small screen shrinks the window");
        System.out.println("Settings layout checks passed");
    }

    private static void require(boolean condition, String message) {
        if (!condition) throw new AssertionError(message);
    }
}
