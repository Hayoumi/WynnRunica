package com.WynnRunica.mixin;

import com.WynnRunica.Config;
import com.WynnRunica.ObjectiveTranslator;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.world.scores.PlayerScoreEntry;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(PlayerScoreEntry.class)
public abstract class ScoreboardEntryMixin {

    @Inject(method = "ownerName", at = @At("RETURN"), cancellable = true)
    private void wynnrunica$translateScoreboardEntryName(CallbackInfoReturnable<Component> cir) {
        if (!Config.isTranslationEnabled() || !Config.isEnabled("Задачи квестов")) return;

        Component original = cir.getReturnValue();
        if (original == null) return;

        MutableComponent translated = ObjectiveTranslator.translateScoreboardLine(original.copy());
        if (translated != null && !translated.getString().equals(original.getString())) {
            cir.setReturnValue(translated);
        }
    }
}
