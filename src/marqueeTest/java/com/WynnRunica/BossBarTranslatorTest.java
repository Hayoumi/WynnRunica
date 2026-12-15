package com.WynnRunica;

import net.minecraft.network.chat.Component;

import java.nio.file.Path;

public final class BossBarTranslatorTest {
    public static void main(String[] args) {
        try {
            TranslationLoader.loadAll(Path.of("src/main/resources"));
            BossBarTranslator.setEnabledForTest(true, false);

            Component empty = Component.literal("   ");
            check(BossBarTranslator.translate(empty) == empty, "blank text should pass through");
            check(BossBarTranslator.translate(null) == null, "null should pass through");

            Component unknown = Component.literal("Completely Unknown Boss Bar 99999");
            Component translatedUnknown = BossBarTranslator.translate(unknown);
            check(unknown.getString().equals(translatedUnknown.getString()), "unknown boss bar must stay unchanged");

            Component mob = Component.empty().append(Component.literal("Corkus Citizen").withColor(0x55FF55))
                    .append(Component.literal("§r - §c277k§4❤"));
            String mobRu = BossBarTranslator.translate(mob).getString();
            check(mobRu.startsWith("Горожанин Коркуса") && mobRu.endsWith(" - §c277k§4❤"), "mob health bar: " + mobRu);

            net.minecraft.network.chat.Style box = net.minecraft.network.chat.Style.EMPTY.withFont(new net.minecraft.network.chat.FontDescription.Resource(
                    net.minecraft.resources.Identifier.fromNamespaceAndPath("minecraft", "banner/box")));
            Component city = Component.empty().append(Component.literal("Corkus City").withColor(0xFF5555))
                    .append(Component.literal(" ").withColor(0xAA0000))
                    .append(Component.literal("").setStyle(box.withColor(0xAA0000)));
            String cityRu = BossBarTranslator.translate(city).getString();
            check(cityRu.equals("Город Коркус "), "city bar: " + cityRu);

            BossBarTranslator.setEnabledForTest(true, true);
            Component level = Component.literal("§7Lv. 57§f - §l§bRunica§f - §794% XP");
            String levelRu = BossBarTranslator.translate(level).getString();
            check(levelRu.equals("§7Ур. 57§f - §l§bRunica§f - §794% опыта"), "level bar: " + levelRu);

            BossBarTranslator.setEnabledForTest(false, false);
            Component disabled = Component.literal("Detlas");
            check(BossBarTranslator.translate(disabled) == disabled, "disabled translation must return same instance");
            System.out.println("BossBarTranslatorTest: all checks passed");
        } finally {
            BossBarTranslator.resetForTest();
        }
    }

    private static void check(boolean condition, String message) {
        if (!condition) throw new AssertionError(message);
    }
}
