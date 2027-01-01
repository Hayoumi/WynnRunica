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

            net.minecraft.text.Style fiveFont = net.minecraft.text.Style.EMPTY.withFont(
                    new net.minecraft.text.StyleSpriteSource.Font(
                            net.minecraft.util.Identifier.of("minecraft", "language/five")));
            Text bomb = Text.empty()
                    .append(Text.literal("more Chest Loot from ").setStyle(fiveFont.withColor(0xA0C84B)))
                    .append(Text.literal("Annaah").setStyle(fiveFont.withColor(0xFFD750)))
                    .append(Text.literal(" [19m]").setStyle(fiveFont.withColor(0xA0C84B)));
            Text bombRu = BossBarTranslator.translate(bomb);
            check(bombRu.getString().equals("больше лута из сундуков от Annaah [19м]"), "bomb bar: " + bombRu.getString());
            boolean hasCyrillicFont = bombRu.getSiblings().stream().anyMatch(
                    c -> c.getString().contains("больше") && c.getStyle().getFont().toString().contains("wynncraft_cyrillic"));
            check(hasCyrillicFont, "bomb bar Cyrillic must use wynncraft_cyrillic font");

            String deathRu = DeathMessageTranslator.translate("Runica was bashed into paste by Zombie");
            check(deathRu != null && deathRu.startsWith("Runica превращается в лепёшку (") && deathRu.endsWith(")"), "death template: " + deathRu);
            String deathJoke = DeathMessageTranslator.translate("<em>Runica killed Betrayer-- oops, other way around, sorry");
            check(deathJoke != null && deathJoke.startsWith("<em>Runica победил ") && deathJoke.contains("ой, наоборот, извините"), "death joke: " + deathJoke);
            check(DeathMessageTranslator.translate("Just a normal sentence.") == null, "non-death line must return null");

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
