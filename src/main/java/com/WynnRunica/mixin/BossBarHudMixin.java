package com.WynnRunica.mixin;

import com.WynnRunica.BossBarTranslator;
import net.minecraft.client.gui.hud.BossBarHud;
import net.minecraft.client.gui.hud.ClientBossBar;
import net.minecraft.text.Text;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Redirect;

@Mixin(BossBarHud.class)
public abstract class BossBarHudMixin {
    @Redirect(
            method = "render",
            at = @At(
                    value = "INVOKE",
                    target = "Lnet/minecraft/client/gui/hud/ClientBossBar;getName()Lnet/minecraft/text/Text;"
            ),
            require = 0
    )
    private Text wynnrunica$translateBossBarName(ClientBossBar bar) {
        return BossBarTranslator.translate(bar.getName());
    }
}
