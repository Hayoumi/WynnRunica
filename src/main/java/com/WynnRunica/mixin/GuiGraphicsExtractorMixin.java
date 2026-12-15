package com.WynnRunica.mixin;

import com.WynnRunica.gui.GuiGraphicsAccess;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.navigation.ScreenRectangle;
import net.minecraft.client.renderer.state.gui.GuiRenderState;
import org.joml.Matrix3x2fStack;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import java.util.ArrayDeque;
import java.util.Deque;

@Mixin(GuiGraphicsExtractor.class)
public abstract class GuiGraphicsExtractorMixin implements GuiGraphicsAccess {
    @Shadow
    @Final
    private GuiRenderState guiRenderState;

    @Shadow
    @Final
    private Matrix3x2fStack pose;

    @Unique
    private final Deque<ScreenRectangle> wynnrunica$scissors = new ArrayDeque<>();

    @Inject(method = "enableScissor", at = @At("HEAD"))
    private void wynnrunica$onEnableScissor(int x0, int y0, int x1, int y1, CallbackInfo ci) {
        ScreenRectangle rect = new ScreenRectangle(x0, y0, x1 - x0, y1 - y0).transformAxisAligned(pose);
        ScreenRectangle prev = wynnrunica$scissors.peekLast();
        if (prev != null) {
            ScreenRectangle inter = prev.intersection(rect);
            rect = inter != null ? inter : ScreenRectangle.empty();
        }
        wynnrunica$scissors.addLast(rect);
    }

    @Inject(method = "disableScissor", at = @At("HEAD"))
    private void wynnrunica$onDisableScissor(CallbackInfo ci) {
        if (!wynnrunica$scissors.isEmpty()) {
            wynnrunica$scissors.removeLast();
        }
    }

    @Override
    public GuiRenderState wynnrunica$guiRenderState() {
        return guiRenderState;
    }

    @Override
    public ScreenRectangle wynnrunica$peekScissor() {
        return wynnrunica$scissors.peekLast();
    }
}
