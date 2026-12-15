package com.WynnRunica.mixin;

import net.minecraft.client.gui.Hud;
import net.minecraft.network.chat.Component;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

@Mixin(Hud.class)
public interface InGameHudAccessor {

    @Accessor("overlayMessageString")
    Component getOverlayMessage();

    @Accessor("overlayMessageString")
    void setOverlayMessage(Component message);

    @Accessor("overlayMessageTime")
    int getOverlayRemaining();

    @Accessor("overlayMessageTime")
    void setOverlayRemaining(int overlayRemaining);
}
