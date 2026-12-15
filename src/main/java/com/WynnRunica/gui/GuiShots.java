package com.WynnRunica.gui;

import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.screen.TitleScreen;
import net.minecraft.client.texture.NativeImage;
import net.minecraft.client.texture.NativeImageBackedTexture;
import net.minecraft.client.util.ScreenshotRecorder;
import net.minecraft.util.Identifier;

import java.io.File;
import java.io.InputStream;
import java.nio.file.Files;
import java.nio.file.Path;

public final class GuiShots {
    private static final String DIR = System.getProperty("wynnrunica.shots");
    private static final String BACKDROP = System.getProperty("wynnrunica.shots.backdrop");
    private static final String PLAN = System.getProperty("wynnrunica.shots.plan", "1920x1080x3:0:-1");
    private static Identifier backdrop;
    private static int backdropWidth;
    private static int backdropHeight;
    private static String[] steps;
    private static int step = -1;
    private static int wait;
    private static GuiScreen screen;

    private GuiShots() {}

    public static boolean active() { return DIR != null; }

    public static void init() {
        if (DIR == null) return;
        steps = PLAN.split(",");
        ClientTickEvents.END_CLIENT_TICK.register(GuiShots::tick);
    }

    public static boolean drawBackdrop(net.minecraft.client.gui.DrawContext ctx, int width, int height) {
        if (backdrop == null) return false;
        float scale = Math.max(width / (float) backdropWidth, height / (float) backdropHeight);
        int w = Math.round(backdropWidth * scale);
        int h = Math.round(backdropHeight * scale);
        ctx.drawTexture(net.minecraft.client.gl.RenderPipelines.GUI_TEXTURED, backdrop, (width - w) / 2, (height - h) / 2,
                0f, 0f, w, h, backdropWidth, backdropHeight, backdropWidth, backdropHeight);
        return true;
    }

    private static void tick(MinecraftClient client) {
        if (client.getOverlay() != null) return;
        if (step < 0) {
            if (!(client.currentScreen instanceof TitleScreen)) return;
            loadBackdrop(client);
            step = 0;
            apply(client);
            return;
        }
        wait++;
        if (wait == 50) {
            String name = steps[step].replace(':', '_') + ".png";
            ScreenshotRecorder.saveScreenshot(new File(DIR), name, client.getFramebuffer(), 1, message -> {});
        }
        if (wait == 52 && steps[step].endsWith(":close") && client.currentScreen != null) client.currentScreen.close();
        if (wait == 58 && steps[step].endsWith(":close")) {
            System.out.println("[WynnRunica] shots after close: " + (client.currentScreen == null ? "none" : client.currentScreen.getClass().getSimpleName()));
        }
        if (wait < 60) return;
        step++;
        if (step >= steps.length) {
            client.scheduleStop();
            return;
        }
        apply(client);
    }

    private static void apply(MinecraftClient client) {
        wait = 0;
        String[] parts = steps[step].split(":");
        String[] size = parts[0].split("x");
        client.getWindow().setWindowedSize(Integer.parseInt(size[0]), Integer.parseInt(size[1]));
        client.options.getGuiScale().setValue(Integer.parseInt(size[2]));
        client.onResolutionChanged();
        if (screen == null || client.currentScreen != screen) {
            screen = new GuiScreen(null);
            client.setScreen(screen);
        }
        com.WynnRunica.Config.setTranslationEnabled(!steps[step].contains(":off"));
        screen.preview(Integer.parseInt(parts[1]), Integer.parseInt(parts[2]));
    }

    private static void loadBackdrop(MinecraftClient client) {
        if (BACKDROP == null) return;
        try (InputStream in = Files.newInputStream(Path.of(BACKDROP))) {
            NativeImage image = NativeImage.read(in);
            backdropWidth = image.getWidth();
            backdropHeight = image.getHeight();
            backdrop = Identifier.of("wynnrunica", "shots/backdrop");
            client.getTextureManager().registerTexture(backdrop, new NativeImageBackedTexture(backdrop::toString, image));
        } catch (Exception e) {
            System.out.println("[WynnRunica] shots backdrop: " + e.getMessage());
        }
    }
}
