package com.WynnRunica;

import net.minecraft.text.Style;
import net.minecraft.text.Text;

import java.nio.file.Path;
import java.util.List;

public final class ContentBookTranslatorTest {
    public static void main(String[] args) {
        try {
            TranslationLoader.loadAll(Path.of("src/main/resources"));
            TranslationManager.reloadGuiPatterns();
            ContentBookTranslator.setEnabledForTest(true);
            QuestNameTranslator.setEnabledForTest(false);

            check(QuestNameTranslator.size() >= 300,
                    "expected 300+ quest and miniquest names, got " + QuestNameTranslator.size());

            check("Lava Springs".equals(ContentBookTranslator.translateActivityName("Lava Springs")),
                    "quest Lava Springs must remain English when questNamesRu=false, got "
                            + ContentBookTranslator.translateActivityName("Lava Springs"));
            check("Flight in Distress".equals(ContentBookTranslator.translateActivityName("Flight in Distress")),
                    "quest Flight in Distress must remain English when questNamesRu=false");
            check("Slay Spiders".equals(ContentBookTranslator.translateActivityName("Slay Spiders")),
                    "miniquest must remain English when questNamesRu=false");
            check("Злобный перекрёсток".equals(ContentBookTranslator.translateActivityName("Spiteful Crossing")),
                    "cave Spiteful Crossing must translate, got " + ContentBookTranslator.translateActivityName("Spiteful Crossing"));

            Text header = Text.empty()
                    .append(Text.literal("Spiteful Crossing").setStyle(Style.EMPTY.withColor(0xFFAA00)))
                    .append(Text.literal(" [Cave]").setStyle(Style.EMPTY.withColor(0xAAAAAA)));
            List<Text> tooltip = List.of(header, Text.literal("Some body line"));
            List<Text> first = ContentBookTranslator.translateTooltipHeader(java.util.Collections.unmodifiableList(tooltip));
            check("Злобный перекрёсток [Пещера]".equals(first.get(0).getString()),
                    "tooltip header mismatch: " + first.get(0).getString());
            List<Text> second = ContentBookTranslator.translateTooltipHeader(java.util.Collections.unmodifiableList(tooltip));
            check(first == second, "tooltip header must be cached even across fresh unmodifiableList wrappers");

            Text questHeader = Text.empty()
                    .append(Text.literal("A Grave Mistake").setStyle(Style.EMPTY.withColor(0x55FF55)))
                    .append(Text.literal(" [Quest]").setStyle(Style.EMPTY.withColor(0xAAAAAA)));
            List<Text> qOff = ContentBookTranslator.translateTooltipHeader(List.of(questHeader));
            check("A Grave Mistake [Квест]".equals(qOff.get(0).getString()),
                    "quest tooltip header (off) mismatch: " + qOff.get(0).getString());

            ContentBookTranslator.setQuestNamesRuForTest(true);
            QuestNameTranslator.setEnabledForTest(true);

            check("Роковая ошибка".equals(ContentBookTranslator.translateActivityName("A Grave Mistake")),
                    "quest A Grave Mistake must translate when questNamesRu=true, got "
                            + ContentBookTranslator.translateActivityName("A Grave Mistake"));
            check("Лавовые источники".equals(ContentBookTranslator.translateActivityName("Lava Springs")),
                    "quest Lava Springs must translate when questNamesRu=true");
            check("Царство Света I - Червоточины".equals(
                    ContentBookTranslator.translateActivityName("Realm of Light I - The Worm Holes")),
                    "Realm of Light I mismatch");
            check("Охота на пауков".equals(ContentBookTranslator.translateActivityName("Slay Spiders")),
                    "miniquest Slay Spiders mismatch");
            check("Сбор еловых брёвен II".equals(ContentBookTranslator.translateActivityName("Gather Spruce Logs II")),
                    "miniquest Gather Spruce Logs II mismatch");

            List<Text> qOn = ContentBookTranslator.translateTooltipHeader(List.of(questHeader));
            check("Роковая ошибка [Квест]".equals(qOn.get(0).getString()),
                    "quest tooltip header (on) mismatch: " + qOn.get(0).getString());

            Text realHeader = Text.empty().formatted(net.minecraft.util.Formatting.WHITE)
                    .append(Text.literal("Revelations in Fall ").setStyle(Style.EMPTY.withColor(0x33B33B)))
                    .append(Text.literal("§7[Quest]"));
            Text realOut = ContentBookTranslator.translateTooltipHeader(List.of(realHeader)).get(0);
            StringBuilder dump = new StringBuilder();
            realOut.visit((style, text) -> {
                dump.append('[').append(text).append('|').append(style.getColor()).append(']');
                return java.util.Optional.empty();
            }, Style.EMPTY);
            check("Откровения осени §7[Квест]".equals(realOut.getString()), "real header text: " + realOut.getString());
            check(dump.toString().startsWith("[Откровения осени |#33B33B]"), "real header must keep the name colour: " + dump);

            String reqLine = QuestNameTranslator.translateContentRequirement("§a✔À§7 Quest: The Cursed One");
            check("§a✔À§7 Квест: §fПроклятый".equals(reqLine) || (reqLine != null && reqLine.startsWith("§a✔À§7 Квест: §f") && !reqLine.endsWith("The Cursed One")),
                    "content book quest requirement must use the Russian quest name: " + reqLine);

            String reqRu = QuestNameTranslator.translateRequirementLine("§a✔ §7Quest Req: §fRecover the Past§7 [Lv. 25]");
            check("§a✔ §7Требуется квест: §fВернуть прошлое§7 [Ур. 25]".equals(reqRu),
                    "quest req mismatch: " + reqRu);

            String bannerRu = QuestNameTranslator.translateBannerValue(
                    "New Quest Started: A Grave Mistake",
                    "§#FFAA00Новый квест: §#FFFF55A Grave Mistake");
            check("§#FFAA00Новый квест: §#FFFF55Роковая ошибка".equals(bannerRu),
                    "banner replacement mismatch: " + bannerRu);

            String sbLine = ObjectiveTranslator.translateScoreboardLine(Text.literal("Quest: A Grave Mistake")).getString();
            check("Квест: Роковая ошибка".equals(sbLine), "scoreboard quest line mismatch: " + sbLine);

            QuestNameTranslator.setEnabledForTest(false);
            check("§c✖§7 Квест: §fThe Cursed One".equals(QuestNameTranslator.translateContentRequirement("§c✖§7 Quest: The Cursed One")),
                    "content book quest requirement keeps the English name in original mode");
            String reqEn = QuestNameTranslator.translateRequirementLine("§a✔ §7Quest Req: §fRecover the Past§7 [Lv. 25]");
            check("§a✔ §7Требуется квест: §fRecover the Past§7 [Ур. 25]".equals(reqEn),
                    "quest req (original mode) mismatch: " + reqEn);
            ContentBookTranslator.setQuestNamesRuForTest(false);

            Style bannerFont = Style.EMPTY.withFont(new net.minecraft.text.StyleSpriteSource.Font(net.minecraft.util.Identifier.of("minecraft", "banner/flag")));
            Style iconFont = Style.EMPTY.withFont(new net.minecraft.text.StyleSpriteSource.Font(net.minecraft.util.Identifier.of("minecraft", "common")));
            Text storeTitle = Text.empty().append(Text.literal("§7")).append(Text.literal("").setStyle(iconFont))
                    .append(Text.literal(" ")).append(Text.literal("Crates").setStyle(Style.EMPTY.withColor(0xF53291)))
                    .append(Text.literal(" ")).append(Text.literal("").setStyle(bannerFont));
            Text[] split = TextEmojiUtils.splitTrailingBanner(storeTitle);
            check(split != null && split[1].getString().endsWith(""), "discount badge must split off the store title");
            String storeKey = TextEmojiUtils.extractTooltip(split[0]).key;
            check(TranslationManager.getGuiTranslation(storeKey).contains("Ящики"), "store title without the badge must translate, key " + storeKey);
            check(TextEmojiUtils.splitTrailingBanner(Text.literal("Crates")) == null, "plain line has no badge");

            ContentBookTranslator.setQuestNamesRuForTest(true);
            QuestNameTranslator.setEnabledForTest(true);

            Text headlessHeader = Text.empty()
                    .append(Text.literal("Realm of Light III - A Headless History").setStyle(Style.EMPTY.withColor(0x55FF55)))
                    .append(Text.literal(" [Storyline Quest]").setStyle(Style.EMPTY.withColor(0xAAAAAA)));
            Text objLine1 = Text.literal("Talk to Hans in the Gelibord").setStyle(Style.EMPTY.withColor(0xAAAAAA));
            Text objLine2 = Text.empty()
                    .append(Text.literal("outskirts at ").setStyle(Style.EMPTY.withColor(0xAAAAAA)))
                    .append(Text.literal("[-1096, 42, -5384]").setStyle(Style.EMPTY.withColor(0xFFFFFF)));
            List<Text> wrappedQuestTooltip = List.of(
                    headlessHeader,
                    Text.literal("Can be started").setStyle(Style.EMPTY.withColor(0xFFFF55)),
                    Text.empty(),
                    objLine1,
                    objLine2,
                    Text.empty(),
                    Text.literal("§a✔§7 Combat Lv. Min: 50")
            );
            List<Text> translatedQuestTooltip = ContentBookTranslator.translateTooltipHeader(wrappedQuestTooltip);
            String joinedTranslated = translatedQuestTooltip.stream().map(Text::getString).reduce("", (a, b) -> a + "\n" + b);
            check(translatedQuestTooltip.get(0).getString().contains("[Сюжетный квест]"),
                    "storyline quest header must translate: " + translatedQuestTooltip.get(0).getString());
            check(joinedTranslated.contains("Поговорить с Хансом") && joinedTranslated.contains("[-1096, 42, -5384]"),
                    "wrapped quest stage objective must be stitched and translated: " + joinedTranslated);
            check(joinedTranslated.contains("Мин. Боевой Уровень: 50"),
                    "content book body metadata must translate: " + joinedTranslated);

            Text headlessPeriodHeader = Text.empty()
                    .append(Text.literal("A Headless History").setStyle(Style.EMPTY.withColor(0x55FF55)))
                    .append(Text.literal(" [Quest]").setStyle(Style.EMPTY.withColor(0xAAAAAA)));
            List<Text> noPeriodTooltip = List.of(
                    headlessPeriodHeader,
                    Text.literal("Investigate his house for clues").setStyle(Style.EMPTY.withColor(0xAAAAAA)),
                    Text.literal("as to what could have happened").setStyle(Style.EMPTY.withColor(0xAAAAAA))
            );
            List<Text> noPeriodTranslated = ContentBookTranslator.translateTooltipHeader(noPeriodTooltip);
            String noPeriodJoined = noPeriodTranslated.stream().map(Text::getString).reduce("", (a, b) -> a + " " + b);
            check(noPeriodJoined.contains("Осмотреть дом и найти зацепки"),
                    "wrapped objective without trailing period must still match: " + noPeriodJoined);

            Text trialHeader = Text.literal("§7Abyssal Aerobatics [Time Trial]");
            List<Text> trialTooltip = List.of(
                    trialHeader,
                    Text.literal("§7§7Deep in the Void, scavengers"),
                    Text.literal("§7hunt through debris from the")
            );
            List<Text> trialTranslated = ContentBookTranslator.translateTooltipHeader(trialTooltip);
            String trialJoined = trialTranslated.stream().map(Text::getString).reduce("", (a, b) -> a + "\n" + b);
            check(trialTranslated.get(0).getString().contains("[Гонка на время]"),
                    "time trial tag must translate: " + trialTranslated.get(0).getString());
            check(trialJoined.contains("В глубинах Бездны собиратели") && trialJoined.contains("ищут добычу среди обломков"),
                    "scoped content book tooltip lines must translate using original English header: " + trialJoined);

            ContentBookTranslator.setQuestNamesRuForTest(false);
            QuestNameTranslator.setEnabledForTest(false);

            long start = System.nanoTime();
            for (int i = 0; i < 10_000; i++) {
                ContentBookTranslator.translateActivityName("Unknown Activity " + (i % 50));
            }
            long elapsedMs = (System.nanoTime() - start) / 1_000_000L;
            check(elapsedMs < 100, "10k lookups must be O(1) fast, took " + elapsedMs + "ms");

            System.out.println("ContentBookTranslatorTest: all checks passed ("
                    + QuestNameTranslator.size() + " quest names, 10k lookups in " + elapsedMs + "ms)");
        } finally {
            ContentBookTranslator.resetForTest();
            QuestNameTranslator.resetForTest();
        }
    }

    private static void check(boolean condition, String message) {
        if (!condition) throw new AssertionError(message);
    }
}
