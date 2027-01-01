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

            net.minecraft.network.chat.Style fiveFont = net.minecraft.network.chat.Style.EMPTY.withFont(
                    new net.minecraft.network.chat.FontDescription.Resource(
                            net.minecraft.resources.Identifier.fromNamespaceAndPath("minecraft", "language/five")));
            Component bomb = Component.empty()
                    .append(Component.literal("more Chest Loot from ").setStyle(fiveFont.withColor(0xA0C84B)))
                    .append(Component.literal("Annaah").setStyle(fiveFont.withColor(0xFFD750)))
                    .append(Component.literal(" [19m]").setStyle(fiveFont.withColor(0xA0C84B)));
            Component bombRu = BossBarTranslator.translate(bomb);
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
