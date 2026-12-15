package com.WynnRunica.mixin;

import com.WynnRunica.ContentBookTranslator;
import net.minecraft.text.Text;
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
            method = "method_48579",
            at = @At(
                    value = "INVOKE",
                    target = "Lnet/minecraft/class_2561;method_43470(Ljava/lang/String;)Lnet/minecraft/class_5250;"
            ),
            index = 0,
            require = 0
    )
    private String wynnrunica$translateActivityName(String original) {
        return ContentBookTranslator.translateActivityName(original);
    }

    @Inject(method = "getTooltipLines()Ljava/util/List;", at = @At("RETURN"), cancellable = true, require = 0)
    private void wynnrunica$translateTooltip(CallbackInfoReturnable<List<Text>> cir) {
        List<Text> original = cir.getReturnValue();
        List<Text> translated = ContentBookTranslator.translateTooltipHeader(original);
        if (translated != null && translated != original) {
            cir.setReturnValue(translated);
        }
    }
}
