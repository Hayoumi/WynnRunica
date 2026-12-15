package com.WynnRunica.mixin;

import com.WynnRunica.MapTranslator;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyArg;

@Pseudo
@Mixin(targets = "com.wynntils.services.map.pois.LabelPoi", remap = false)
public abstract class WynntilsLabelPoiMixin {
    @ModifyArg(
            method = "renderAt",
            at = @At(
                    value = "INVOKE",
                    target = "Lcom/wynntils/core/text/StyledText;fromString(Ljava/lang/String;)Lcom/wynntils/core/text/StyledText;"
            ),
            index = 0,
            require = 0
    )
    private String wynnrunica$translateLabelText(String original) {
        return MapTranslator.translateLabel(original);
    }

    @ModifyArg(
            method = "getWidth",
            at = @At(
                    value = "INVOKE",
                    target = "Lnet/minecraft/client/gui/Font;width(Ljava/lang/String;)I"
            ),
            index = 0,
            require = 0
    )
    private String wynnrunica$translateLabelWidth(String original) {
        return MapTranslator.translateLabel(original);
    }
}
