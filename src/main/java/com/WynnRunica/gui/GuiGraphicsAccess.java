package com.WynnRunica.gui;

import net.minecraft.client.gui.navigation.ScreenRectangle;
import net.minecraft.client.renderer.state.gui.GuiRenderState;

public interface GuiGraphicsAccess {
    GuiRenderState wynnrunica$guiRenderState();

    ScreenRectangle wynnrunica$peekScissor();
}
