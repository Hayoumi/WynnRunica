package com.WynnRunica;

import net.minecraft.network.chat.Style;
import net.minecraft.network.chat.Component;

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

            Component header = Component.empty()
                    .append(Component.literal("Spiteful Crossing").setStyle(Style.EMPTY.withColor(0xFFAA00)))
                    .append(Component.literal(" [Cave]").setStyle(Style.EMPTY.withColor(0xAAAAAA)));
            List<Component> tooltip = List.of(header, Component.literal("Some body line"));
            List<Component> first = ContentBookTranslator.translateTooltipHeader(java.util.Collections.unmodifiableList(tooltip));
            check("Злобный перекрёсток [Пещера]".equals(first.get(0).getString()),
                    "tooltip header mismatch: " + first.get(0).getString());
            List<Component> second = ContentBookTranslator.translateTooltipHeader(java.util.Collections.unmodifiableList(tooltip));
            check(first == second, "tooltip header must be cached even across fresh unmodifiableList wrappers");

            Component questHeader = Component.empty()
                    .append(Component.literal("A Grave Mistake").setStyle(Style.EMPTY.withColor(0x55FF55)))
                    .append(Component.literal(" [Quest]").setStyle(Style.EMPTY.withColor(0xAAAAAA)));
            List<Component> qOff = ContentBookTranslator.translateTooltipHeader(List.of(questHeader));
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

            List<Component> qOn = ContentBookTranslator.translateTooltipHeader(List.of(questHeader));
            check("Роковая ошибка [Квест]".equals(qOn.get(0).getString()),
                    "quest tooltip header (on) mismatch: " + qOn.get(0).getString());

            Component realHeader = Component.empty().withStyle(net.minecraft.ChatFormatting.WHITE)
                    .append(Component.literal("Revelations in Fall ").setStyle(Style.EMPTY.withColor(0x33B33B)))
                    .append(Component.literal("§7[Quest]"));
            Component realOut = ContentBookTranslator.translateTooltipHeader(List.of(realHeader)).get(0);
            StringBuilder dump = new StringBuilder();
            realOut.visitUnbounded((style, text) -> {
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

            String sbLine = ObjectiveTranslator.translateScoreboardLine(Component.literal("Quest: A Grave Mistake")).getString();
            check("Квест: Роковая ошибка".equals(sbLine), "scoreboard quest line mismatch: " + sbLine);

            QuestNameTranslator.setEnabledForTest(false);
            check("§c✖§7 Квест: §fThe Cursed One".equals(QuestNameTranslator.translateContentRequirement("§c✖§7 Quest: The Cursed One")),
                    "content book quest requirement keeps the English name in original mode");
            String reqEn = QuestNameTranslator.translateRequirementLine("§a✔ §7Quest Req: §fRecover the Past§7 [Lv. 25]");
            check("§a✔ §7Требуется квест: §fRecover the Past§7 [Ур. 25]".equals(reqEn),
                    "quest req (original mode) mismatch: " + reqEn);
            ContentBookTranslator.setQuestNamesRuForTest(false);

            Style bannerFont = Style.EMPTY.withFont(new net.minecraft.network.chat.FontDescription.Resource(net.minecraft.resources.Identifier.fromNamespaceAndPath("minecraft", "banner/flag")));
            Style iconFont = Style.EMPTY.withFont(new net.minecraft.network.chat.FontDescription.Resource(net.minecraft.resources.Identifier.fromNamespaceAndPath("minecraft", "common")));
            Component storeTitle = Component.empty().append(Component.literal("§7")).append(Component.literal("").setStyle(iconFont))
                    .append(Component.literal(" ")).append(Component.literal("Crates").setStyle(Style.EMPTY.withColor(0xF53291)))
                    .append(Component.literal(" ")).append(Component.literal("").setStyle(bannerFont));
            Component[] split = TextEmojiUtils.splitTrailingBanner(storeTitle);
            check(split != null && split[1].getString().endsWith(""), "discount badge must split off the store title");
            String storeKey = TextEmojiUtils.extractTooltip(split[0]).key;
            check(TranslationManager.getGuiTranslation(storeKey).contains("Ящики"), "store title without the badge must translate, key " + storeKey);
            check(TextEmojiUtils.splitTrailingBanner(Component.literal("Crates")) == null, "plain line has no badge");

            ContentBookTranslator.setQuestNamesRuForTest(true);
            QuestNameTranslator.setEnabledForTest(true);

            Component headlessHeader = Component.empty()
                    .append(Component.literal("Realm of Light III - A Headless History").setStyle(Style.EMPTY.withColor(0x55FF55)))
                    .append(Component.literal(" [Storyline Quest]").setStyle(Style.EMPTY.withColor(0xAAAAAA)));
            Component objLine1 = Component.literal("Talk to Hans in the Gelibord").setStyle(Style.EMPTY.withColor(0xAAAAAA));
            Component objLine2 = Component.empty()
                    .append(Component.literal("outskirts at ").setStyle(Style.EMPTY.withColor(0xAAAAAA)))
                    .append(Component.literal("[-1096, 42, -5384]").setStyle(Style.EMPTY.withColor(0xFFFFFF)));
            List<Component> wrappedQuestTooltip = List.of(
                    headlessHeader,
                    Component.literal("Can be started").setStyle(Style.EMPTY.withColor(0xFFFF55)),
                    Component.empty(),
                    objLine1,
                    objLine2,
                    Component.empty(),
                    Component.literal("§a✔§7 Combat Lv. Min: 50")
            );
            List<Component> translatedQuestTooltip = ContentBookTranslator.translateTooltipHeader(wrappedQuestTooltip);
            String joinedTranslated = translatedQuestTooltip.stream().map(Component::getString).reduce("", (a, b) -> a + "\n" + b);
            check(translatedQuestTooltip.get(0).getString().contains("[Сюжетный квест]"),
                    "storyline quest header must translate: " + translatedQuestTooltip.get(0).getString());
            check(joinedTranslated.contains("Поговорить с Хансом") && joinedTranslated.contains("[-1096, 42, -5384]"),
                    "wrapped quest stage objective must be stitched and translated: " + joinedTranslated);
            check(joinedTranslated.contains("Мин. Боевой Уровень: 50"),
                    "content book body metadata must translate: " + joinedTranslated);

            Component headlessPeriodHeader = Component.empty()
                    .append(Component.literal("A Headless History").setStyle(Style.EMPTY.withColor(0x55FF55)))
                    .append(Component.literal(" [Quest]").setStyle(Style.EMPTY.withColor(0xAAAAAA)));
            List<Component> noPeriodTooltip = List.of(
                    headlessPeriodHeader,
                    Component.literal("Investigate his house for clues").setStyle(Style.EMPTY.withColor(0xAAAAAA)),
                    Component.literal("as to what could have happened").setStyle(Style.EMPTY.withColor(0xAAAAAA))
            );
            List<Component> noPeriodTranslated = ContentBookTranslator.translateTooltipHeader(noPeriodTooltip);
            String noPeriodJoined = noPeriodTranslated.stream().map(Component::getString).reduce("", (a, b) -> a + " " + b);
            check(noPeriodJoined.contains("Осмотреть дом и найти зацепки"),
                    "wrapped objective without trailing period must still match: " + noPeriodJoined);

            Component eohHeader = Component.empty()
                    .append(Component.literal("Ensemble of Hope").setStyle(Style.EMPTY.withColor(0x55FF55)))
                    .append(Component.literal(" [Quest]").setStyle(Style.EMPTY.withColor(0xAAAAAA)));
            List<Component> coordWrapTooltip = List.of(
                    eohHeader,
                    Component.literal("Blossom of Blades Part II - Currently tracking").setStyle(Style.EMPTY.withColor(0x55FF55)),
                    Component.empty(),
                    Component.literal("Leave through the tunnel at").setStyle(Style.EMPTY.withColor(0xAAAAAA)),
                    Component.literal("[-1551, 129, -795].").setStyle(Style.EMPTY.withColor(0xFFFFFF))
            );
            List<Component> coordWrapTranslated = ContentBookTranslator.translateTooltipHeader(coordWrapTooltip);
            String coordWrapJoined = coordWrapTranslated.stream().map(Component::getString).reduce("", (a, b) -> a + " " + b);
            check(coordWrapJoined.contains("Уйти через туннель") && coordWrapJoined.contains("[-1551, 129, -795]"),
                    "wrapped objective with coord-only second line must translate: " + coordWrapJoined);

            Component trialHeader = Component.literal("§7Abyssal Aerobatics [Time Trial]");
            List<Component> trialTooltip = List.of(
                    trialHeader,
                    Component.literal("§7§7Deep in the Void, scavengers"),
                    Component.literal("§7hunt through debris from the")
            );
            List<Component> trialTranslated = ContentBookTranslator.translateTooltipHeader(trialTooltip);
            String trialJoined = trialTranslated.stream().map(Component::getString).reduce("", (a, b) -> a + "\n" + b);
            check(trialTranslated.get(0).getString().contains("[Гонка на время]"),
                    "time trial tag must translate: " + trialTranslated.get(0).getString());
            check(trialJoined.contains("В глубинах Бездны собиратели") && trialJoined.contains("ищут добычу среди обломков"),
                    "scoped content book tooltip lines must translate using original English header: " + trialJoined);

            Style spaceStyle = Style.EMPTY.withFont(new net.minecraft.network.chat.FontDescription.Resource(
                    net.minecraft.resources.Identifier.fromNamespaceAndPath("minecraft", "space")));
            String indent12 = new String(Character.toChars(0xD0000 + 12));
            String indent42 = new String(Character.toChars(0xD0000 + 42));
            Component cbTitle = Component.literal("Aelumia Metalmill [Cave]");
            Component cbReq = Component.literal("✔ Recommended Combat Lv: 119");
            Component cbDist = Component.empty().append(Component.literal(indent12).setStyle(spaceStyle))
                    .append(Component.literal("Distance: Near (60 Blocks)"));
            Component cbLen = Component.empty().append(Component.literal(indent12).setStyle(spaceStyle))
                    .append(Component.literal("Length: Medium (1m)"));
            Component cbDiff = Component.empty().append(Component.literal(indent12).setStyle(spaceStyle))
                    .append(Component.literal("Difficulty: Hard"));
            Component cbRew = Component.empty().append(Component.literal(indent12).setStyle(spaceStyle))
                    .append(Component.literal("Rewards:"));
            Component cbTrack = Component.empty().append(Component.literal(indent42).setStyle(spaceStyle))
                    .append(Component.literal("Click To Track"));
            List<Component> cbTooltip = List.of(cbTitle, cbReq, cbDist, cbLen, cbDiff, cbRew, cbTrack);
            java.util.function.ToIntFunction<Component> mono = c -> c.getString().length() * 6;
            check(!GuiTranslator.isGeometricallyCentered(cbDist, cbTooltip, mono),
                    "Distance line with left icon indent must NOT be centered");
            check(!GuiTranslator.isGeometricallyCentered(cbLen, cbTooltip, mono),
                    "Length line with left icon indent must NOT be centered");
            check(!GuiTranslator.isGeometricallyCentered(cbDiff, cbTooltip, mono),
                    "Difficulty line with left icon indent must NOT be centered");
            check(!GuiTranslator.isGeometricallyCentered(cbRew, cbTooltip, mono),
                    "Rewards header with left icon indent must NOT be centered");
            check(GuiTranslator.isGeometricallyCentered(cbTrack, cbTooltip, mono),
                    "Click To Track line in the middle MUST be centered");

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
