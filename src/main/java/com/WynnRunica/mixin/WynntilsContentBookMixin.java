package com.WynnRunica.mixin;

import com.WynnRunica.ContentBookTranslator;
import net.minecraft.network.chat.Component;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.ModifyArg;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

import java.util.List;

@Pseudo
@Mixin(targets = "com.wynntils.screens.activities.widgets.ContentBookWidget", remap = false)
public abstract class WynntilsContentBookMixin {
    @ModifyArg(
            method = "extractWidgetRenderState",
            at = @At(
                    value = "INVOKE",
                    target = "Lnet/minecraft/network/chat/Component;literal(Ljava/lang/String;)Lnet/minecraft/network/chat/MutableComponent;"
            ),
            index = 0,
            require = 0
    )
    private String wynnrunica$translateActivityName(String original) {
        return ContentBookTranslator.translateActivityName(original);
    }

    @Inject(method = "getTooltipLines()Ljava/util/List;", at = @At("RETURN"), cancellable = true, require = 0)
    private void wynnrunica$translateTooltip(CallbackInfoReturnable<List<Component>> cir) {
        List<Component> original = cir.getReturnValue();
        List<Component> translated = ContentBookTranslator.translateTooltipHeader(original);
        if (translated != null && translated != original) {
            cir.setReturnValue(translated);
        }
    }
}
