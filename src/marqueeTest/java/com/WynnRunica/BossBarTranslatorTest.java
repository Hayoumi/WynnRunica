package com.WynnRunica;

import net.minecraft.text.Text;

import java.nio.file.Path;

public final class BossBarTranslatorTest {
    public static void main(String[] args) {
        try {
            TranslationLoader.loadAll(Path.of("src/main/resources"));
            BossBarTranslator.setEnabledForTest(true, false);

            Text empty = Text.literal("   ");
            check(BossBarTranslator.translate(empty) == empty, "blank text should pass through");
            check(BossBarTranslator.translate(null) == null, "null should pass through");

            Text unknown = Text.literal("Completely Unknown Boss Bar 99999");
            Text translatedUnknown = BossBarTranslator.translate(unknown);
            check(unknown.getString().equals(translatedUnknown.getString()), "unknown boss bar must stay unchanged");

            Text mob = Text.empty().append(Text.literal("Corkus Citizen").withColor(0x55FF55))
                    .append(Text.literal("§r - §c277k§4❤"));
            String mobRu = BossBarTranslator.translate(mob).getString();
            check(mobRu.startsWith("Горожанин Коркуса") && mobRu.endsWith(" - §c277k§4❤"), "mob health bar: " + mobRu);

            net.minecraft.text.Style box = net.minecraft.text.Style.EMPTY.withFont(new net.minecraft.text.StyleSpriteSource.Font(
                    net.minecraft.util.Identifier.of("minecraft", "banner/box")));
            Text city = Text.empty().append(Text.literal("Corkus City").withColor(0xFF5555))
                    .append(Text.literal(" ").withColor(0xAA0000))
                    .append(Text.literal("").setStyle(box.withColor(0xAA0000)));
            String cityRu = BossBarTranslator.translate(city).getString();
            check(cityRu.equals("Город Коркус "), "city bar: " + cityRu);

            BossBarTranslator.setEnabledForTest(true, true);
            Text level = Text.literal("§7Lv. 57§f - §l§bRunica§f - §794% XP");
            String levelRu = BossBarTranslator.translate(level).getString();
            check(levelRu.equals("§7Ур. 57§f - §l§bRunica§f - §794% опыта"), "level bar: " + levelRu);

            BossBarTranslator.setEnabledForTest(false, false);
            Text disabled = Text.literal("Detlas");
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
