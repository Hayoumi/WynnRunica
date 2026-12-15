package com.WynnRunica.mixin;

import com.WynnRunica.GuiTranslator;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.network.chat.Component;
import net.minecraft.util.FormattedCharSequence;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyVariable;

import java.util.List;

@Mixin(GuiGraphicsExtractor.class)
public abstract class TooltipRenderMixin {
    @ModifyVariable(
            method = "createTooltipComponents(Ljava/util/List;Ljava/util/Optional;)Ljava/util/List;",
            at = @At("HEAD"),
            argsOnly = true,
            ordinal = 0
    )
    private static List<Component> wynnrunica$translateCreatedTooltipComponents(List<Component> tooltip) {
        return GuiTranslator.translatePixelTooltip(tooltip);
    }

    @ModifyVariable(
            method = "setComponentTooltipForNextFrame(Lnet/minecraft/client/gui/Font;Ljava/util/List;IILnet/minecraft/resources/Identifier;)V",
            at = @At("HEAD"),
            argsOnly = true,
            ordinal = 0
    )
    private List<Component> wynnrunica$translateComponentTooltip(List<Component> tooltip) {
        return GuiTranslator.translatePixelTooltip(tooltip);
    }

    @ModifyVariable(
            method = "setTooltipForNextFrame(Lnet/minecraft/client/gui/Font;Ljava/util/List;Lnet/minecraft/client/gui/screens/inventory/tooltip/ClientTooltipPositioner;IIZ)V",
            at = @At("HEAD"),
            argsOnly = true,
            ordinal = 0
    )
    private List<FormattedCharSequence> wynnrunica$translateOrderedTooltip(List<FormattedCharSequence> tooltip) {
        return GuiTranslator.translateOrderedTooltip(tooltip);
    }

    @ModifyVariable(
            method = "setTooltipForNextFrame(Lnet/minecraft/client/gui/Font;Ljava/util/List;IILnet/minecraft/resources/Identifier;)V",
            at = @At("HEAD"),
            argsOnly = true,
            ordinal = 0
    )
    private List<? extends FormattedCharSequence> wynnrunica$translateOrderedListTooltip(List<? extends FormattedCharSequence> tooltip) {
        return GuiTranslator.translateOrderedTooltip(tooltip);
    }

    @ModifyVariable(
            method = "setTooltipForNextFrame(Lnet/minecraft/client/gui/Font;Ljava/util/List;Ljava/util/Optional;Lnet/minecraft/client/gui/screens/inventory/tooltip/ClientTooltipPositioner;IIZLnet/minecraft/resources/Identifier;I)V",
            at = @At("HEAD"),
            argsOnly = true,
            ordinal = 0
    )
    private List<FormattedCharSequence> wynnrunica$translatePositionedOrderedTooltip(List<FormattedCharSequence> tooltip) {
        return GuiTranslator.translateOrderedTooltip(tooltip);
    }
}
