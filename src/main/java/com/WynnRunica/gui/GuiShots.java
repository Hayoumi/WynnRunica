package com.WynnRunica.gui;

import com.mojang.blaze3d.platform.NativeImage;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.minecraft.client.Minecraft;
import net.minecraft.client.Screenshot;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.GuiPipeline;
import net.minecraft.client.gui.screens.TitleScreen;
import net.minecraft.client.renderer.texture.ExternalTextureProvider;
import net.minecraft.client.renderer.texture.TextureResources;
import net.minecraft.resources.Identifier;

import java.io.File;
import java.io.InputStream;
import java.nio.file.Files;
import java.nio.file.Path;

public final class GuiShots {
    private static final String DIR = System.getProperty("wynnrunica.shots");
    private static final String BACKDROP = System.getProperty("wynnrunica.shots.backdrop");
    private static final String PLAN = System.getProperty("wynnrunica.shots.plan", "1920x1080x3:0:-1");
    private static Identifier backdrop;
    private static TextureResources backdropResources;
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

    public static boolean drawBackdrop(GuiGraphicsExtractor ctx, int width, int height) {
        if (backdrop == null) return false;
        float scale = Math.max(width / (float) backdropWidth, height / (float) backdropHeight);
        int w = Math.round(backdropWidth * scale);
        int h = Math.round(backdropHeight * scale);
        ctx.blit(GuiPipeline.TEXTURED, backdrop, (width - w) / 2, (height - h) / 2,
                0f, 0f, w, h, backdropWidth, backdropHeight, backdropWidth, backdropHeight);
        return true;
    }

    private static void tick(Minecraft client) {
        if (client.gui.overlay() != null) return;
        if (step < 0) {
            if (!(client.gui.screen() instanceof TitleScreen)) return;
            loadBackdrop(client);
            step = 0;
            apply(client);
            return;
        }
        wait++;
        if (wait == 50) {
            String name = steps[step].replace(':', '_') + ".png";
            Screenshot.grab(new File(DIR), name, client.gameRenderer.mainRenderTarget(), 1, message -> {});
        }
        if (wait == 52 && steps[step].endsWith(":close") && client.gui.screen() != null) client.gui.screen().onClose();
        if (wait == 58 && steps[step].endsWith(":close")) {
            System.out.println("[WynnRunica] shots after close: " + (client.gui.screen() == null ? "none" : client.gui.screen().getClass().getSimpleName()));
        }
        if (wait < 60) return;
        step++;
        if (step >= steps.length) {
            client.stop();
            return;
        }
        apply(client);
    }

    private static void apply(Minecraft client) {
        wait = 0;
        String[] parts = steps[step].split(":");
        String[] size = parts[0].split("x");
        client.getWindow().setWindowed(Integer.parseInt(size[0]), Integer.parseInt(size[1]));
        client.options.guiScale().set(Integer.parseInt(size[2]));
        client.resizeGui();
        if (screen == null || client.gui.screen() != screen) {
            screen = new GuiScreen(null);
            client.gui.setScreen(screen);
        }
        com.WynnRunica.Config.setTranslationEnabled(!steps[step].contains(":off"));
        screen.preview(Integer.parseInt(parts[1]), Integer.parseInt(parts[2]));
    }

    private static void loadBackdrop(Minecraft client) {
        if (BACKDROP == null) return;
        try (InputStream in = Files.newInputStream(Path.of(BACKDROP));
             NativeImage image = NativeImage.read(in)) {
            backdropWidth = image.getWidth();
            backdropHeight = image.getHeight();
            backdrop = Identifier.fromNamespaceAndPath("wynnrunica", "shots/backdrop");
            backdropResources = TextureResources.from2dImage(backdrop::toString, image);
            client.getTextureManager().registerProvider(backdrop, new ExternalTextureProvider(backdropResources));
        } catch (Exception e) {
            System.out.println("[WynnRunica] shots backdrop: " + e.getMessage());
        }
    }
}
