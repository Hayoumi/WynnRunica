package com.WynnRunica;

import net.minecraft.core.component.DataComponents;
import net.minecraft.world.item.component.ItemLore;
import net.minecraft.world.item.ItemStack;
import net.minecraft.network.chat.Component;

import java.util.Map;
import java.util.WeakHashMap;

public class GuiTranslationCache {

    private record Shown(ItemStack copy, Component name, ItemLore lore) {}

    private static final Map<ItemStack, Shown> shown = new WeakHashMap<>();
    private static final Map<ItemStack, ItemStack> originals = new WeakHashMap<>();

    public static void clear() {
        shown.clear();
        originals.clear();
    }

    public static ItemStack shownFor(ItemStack stack) {
        if (stack == null || stack.isEmpty()) return stack;
        if (!Config.isTranslationEnabled() || !Config.isEnabled("Интерфейсы")) return stack;

        Component name = stack.get(DataComponents.CUSTOM_NAME);
        ItemLore lore = stack.get(DataComponents.LORE);
        Shown known = shown.get(stack);
        if (known != null && known.name() == name && known.lore() == lore) return known.copy();

        ItemStack copy = stack.copy();
        GuiTranslator.translateStack(copy);
        shown.put(stack, new Shown(copy, name, lore));
        originals.put(copy, stack);
        return copy;
    }

    public static ItemStack originalOf(ItemStack copy) {
        return originals.get(copy);
    }
}
