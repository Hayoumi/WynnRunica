package com.WynnRunica.mixin;

import com.WynnRunica.MapTranslator;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyArg;

@Pseudo
@Mixin(targets = "com.wynntils.services.map.pois.TerritoryPoi", remap = false)
public abstract class WynntilsTerritoryPoiMixin {
    @ModifyArg(
            method = "renderAt",
            at = @At(
                    value = "INVOKE",
                    target = "Lcom/wynntils/core/text/StyledText;fromString(Ljava/lang/String;)Lcom/wynntils/core/text/StyledText;"
            ),
            index = 0,
            require = 0
    )
    private String wynnrunica$translateTerritoryName(String original) {
        return MapTranslator.translateLabel(original);
    }
}
