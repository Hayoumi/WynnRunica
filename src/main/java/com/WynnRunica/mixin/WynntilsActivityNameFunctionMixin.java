package com.WynnRunica.mixin;

import com.WynnRunica.Config;
import com.WynnRunica.ContentBookTranslator;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Coerce;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Pseudo
@Mixin(targets = "com.wynntils.functions.ActivityFunctions$ActivityNameFunction", remap = false)
public abstract class WynntilsActivityNameFunctionMixin {

    @Inject(
            method = "getValue(Lcom/wynntils/core/consumers/functions/arguments/FunctionArguments;)Ljava/lang/String;",
            at = @At("RETURN"),
            cancellable = true,
            require = 0
    )
    private void wynnrunica$translateActivityName(@Coerce Object args, CallbackInfoReturnable<String> cir) {
        if (!Config.isTranslationEnabled() || !Config.isEnabled("Задачи квестов")) return;

        String original = cir.getReturnValue();
        if (original == null || original.isEmpty()) return;

        String translated = ContentBookTranslator.translateActivityName(original);
        if (translated != null && !translated.equals(original)) {
            cir.setReturnValue(translated);
        }
    }
}
