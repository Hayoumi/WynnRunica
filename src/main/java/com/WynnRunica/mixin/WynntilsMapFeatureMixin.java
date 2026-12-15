package com.WynnRunica.mixin;

import com.WynnRunica.MapTranslator;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyArg;

@Pseudo
@Mixin(targets = "com.wynntils.services.mapdata.MapFeatureRenderer", remap = false)
public abstract class WynntilsMapFeatureMixin {
    @ModifyArg(
            method = "renderMapLocation",
            at = @At(
                    value = "INVOKE",
                    target = "Lcom/wynntils/core/text/StyledText;fromString(Ljava/lang/String;)Lcom/wynntils/core/text/StyledText;"
            ),
            index = 0,
            require = 0
    )
    private static String wynnrunica$translateLocationLabel(String original) {
        return MapTranslator.translateLabel(original);
    }

    @ModifyArg(
            method = "renderMapArea",
            at = @At(
                    value = "INVOKE",
                    target = "Lcom/wynntils/core/text/StyledText;fromString(Ljava/lang/String;)Lcom/wynntils/core/text/StyledText;"
            ),
            index = 0,
            require = 0
    )
    private static String wynnrunica$translateAreaLabel(String original) {
        return MapTranslator.translateLabel(original);
    }
}
