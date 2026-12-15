package com.WynnRunica.mixin;

import com.WynnRunica.GuiTranslationCache;
import net.minecraft.client.multiplayer.ClientPacketListener;
import net.minecraft.network.protocol.game.ClientboundContainerSetContentPacket;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(ClientPacketListener.class)
public class GuiTranslationMixin {

    @Inject(method = "handleContainerContent", at = @At("TAIL"))
    private void onInventory(ClientboundContainerSetContentPacket packet, CallbackInfo ci) {
        GuiTranslationCache.clear();
    }
}
