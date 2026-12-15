package com.WynnRunica.mixin;

import com.WynnRunica.Config;
import com.WynnRunica.GuiTranslationCache;
import com.WynnRunica.GuiTranslator;
import com.WynnRunica.TooltipCaptureLogger;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.ModifyVariable;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

import java.util.List;

@Mixin(Screen.class)
public abstract class TooltipCaptureMixin {
    @Unique
    private static final ThreadLocal<Boolean> wynnrunica$readingOriginal =
            ThreadLocal.withInitial(() -> false);

    @ModifyVariable(method = "getTooltipFromItem", at = @At("HEAD"), argsOnly = true)
    private static ItemStack wynnrunica$showTranslatedCopy(ItemStack stack) {
        if (wynnrunica$readingOriginal.get()) return stack;
        return GuiTranslationCache.shownFor(stack);
    }

    @Inject(method = "getTooltipFromItem", at = @At("RETURN"), cancellable = true)
    private static void wynnrunica$layoutAndCapture(Minecraft minecraft, ItemStack stack, CallbackInfoReturnable<List<Component>> callback) {
        if (wynnrunica$readingOriginal.get()) return;

        Screen currentScreen = minecraft != null ? minecraft.gui.screen() : null;
        Component title = currentScreen != null ? currentScreen.getTitle() : Component.empty();

        ItemStack original = GuiTranslationCache.originalOf(stack);
        if (original == null) {
            if (Config.isEnabled("Отправка строк")) {
                TooltipCaptureLogger.capture(stack, callback.getReturnValue(), title);
            }
            return;
        }

        List<Component> english;
        wynnrunica$readingOriginal.set(true);
        try {
            english = Screen.getTooltipFromItem(minecraft, original);
        } finally {
            wynnrunica$readingOriginal.set(false);
        }
        if (Config.isEnabled("Отправка строк")) {
            TooltipCaptureLogger.capture(original, english, callback.getReturnValue(), title);
        }
        if (english.size() == callback.getReturnValue().size()) {
            callback.setReturnValue(GuiTranslator.widenColumns(english, callback.getReturnValue()));
        }
    }
}
