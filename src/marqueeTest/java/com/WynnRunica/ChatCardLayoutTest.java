package com.WynnRunica;

import net.minecraft.text.ClickEvent;
import net.minecraft.text.HoverEvent;
import net.minecraft.text.Style;
import net.minecraft.text.StyleSpriteSource;
import net.minecraft.text.Text;
import net.minecraft.util.Identifier;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

public final class ChatCardLayoutTest {
    private static final Style SPACE = Style.EMPTY.withFont(new StyleSpriteSource.Font(Identifier.of("minecraft:space")));
    private record Column(String text, int left, int width) {
        int center() { return left + width / 2; }
    }

    public static void run() {
        Style link = Style.EMPTY.withColor(0x55FFFF).withUnderline(true)
                .withClickEvent(new ClickEvent.RunCommand("/lootrun"))
                .withHoverEvent(new HoverEvent.ShowText(Text.literal("Beacon")));
        Style title = Style.EMPTY.withColor(0xFFFF55).withBold(true);
        Text original = Text.empty().append(shift(46)).append(Text.literal("Left Beacon").setStyle(title))
                .append(shift(83)).append(Text.literal("Right Beacon").setStyle(link));
        Text ru = Text.empty().append(shift(46))
                .append(Text.literal("Длинное описание левой карточки с переносом").setStyle(title))
                .append(shift(83)).append(Text.literal("Правый Маяк").setStyle(link));
        List<Column> anchors = columns(original);
        Text fixed = ChatReflow.recenter(ru, original, ChatCardLayoutTest::width);
        check(ChatReflow.hasCardColumns(original, ChatCardLayoutTest::width), "recognises server columns");
        check(fixed.getString().contains("\n"), "long text wraps inside a card");
        List<StringBuilder> words = List.of(new StringBuilder(), new StringBuilder());
        for (Column col : columns(fixed)) {
            int index = col.center() < 160 ? 0 : 1;
            check(Math.abs(col.center() - anchors.get(index).center()) <= 1, "each card keeps its centre");
            check(col.left() >= 0 && col.left() + col.width() <= 320, "cards fit inside chat");
            words.get(index).append(col.text().replace(" ", ""));
        }
        check(words.getFirst().toString().equals("Длинноеописаниелевойкарточкиспереносом"), "left text keeps its order");
        check(words.getLast().toString().equals("ПравыйМаяк"), "right text keeps its order");
        Text shortOriginal = Text.empty().append(shift(65)).append(Text.literal("Left"))
                .append(shift(128)).append(Text.literal("Right"));
        Text wideTitle = Text.empty().append(shift(65)).append(Text.literal("Ш".repeat(25)))
                .append(shift(128)).append(Text.literal("Право"));
        Text wideFixed = ChatReflow.recenter(wideTitle, shortOriginal, ChatCardLayoutTest::width);
        check(!wideFixed.getString().contains("\n"), "a wide title uses free space next to a short title without adding a row");
        List<Column> wideColumns = columns(wideFixed);
        check(wideColumns.getFirst().center() == 77 && wideColumns.getLast().center() == 232, "unequal card widths keep both centres");
        check(wideColumns.getFirst().left() + wideColumns.getFirst().width() < wideColumns.getLast().left(), "unequal card widths keep a gap");
        fixed.visit((style, value) -> {
            if (value.contains("Правый") || value.contains("Маяк")) {
                check(style.getColor().getRgb() == 0x55FFFF && style.isUnderlined(), "link colour and underline survive");
                check(link.getClickEvent().equals(style.getClickEvent()) && link.getHoverEvent().equals(style.getHoverEvent()), "link events survive");
            }
            if (value.contains("описание")) check(style.isBold() && style.getColor().getRgb() == 0xFFFF55, "title style survives wrapping");
            return Optional.empty();
        }, Style.EMPTY);
        Text side = Text.empty().append(shift(210)).append(Text.literal("Right"));
        Text sideRu = Text.empty().append(shift(210)).append(Text.literal("Справа длиннее"));
        check(columns(ChatReflow.recenter(sideRu, side, ChatCardLayoutTest::width)).getFirst().center()
                == columns(side).getFirst().center(), "a line with only the right card keeps its centre");
        Style icon = Style.EMPTY.withFont(new StyleSpriteSource.Font(Identifier.of("minecraft:common")));
        Text withIcon = Text.empty().append(shift(46)).append(Text.literal(new String(Character.toChars(0xC0001))).setStyle(icon))
                .append(Text.literal("Left Beacon"));
        Text iconRu = Text.empty().append(shift(46)).append(Text.literal(new String(Character.toChars(0xC0001))).setStyle(icon))
                .append(Text.literal("Описание"));
        check(ChatReflow.recenter(iconRu, withIcon, ChatCardLayoutTest::width).getString().contains(new String(Character.toChars(0xC0001))), "an icon is not mistaken for indentation");
        Text rewards = Text.empty().append(shift(50)).append(Text.literal("Rewards:"));
        Text points = Text.empty().append(shift(50)).append(Text.literal("- +3300 Experience Points"));
        Text pointsRu = Text.empty().append(shift(50)).append(Text.literal("- +3300 Очков Опыта"));
        Text emeralds = Text.empty().append(shift(50)).append(Text.literal("- +512 Emeralds"));
        Text emeraldsRu = Text.empty().append(shift(50)).append(Text.literal("- +512 Изумрудов"));
        ChatReflow.recenter(rewards, rewards, ChatCardLayoutTest::width);
        check(columns(ChatReflow.recenter(pointsRu, points, ChatCardLayoutTest::width)).getFirst().left() == 50
                        && columns(ChatReflow.recenter(emeraldsRu, emeralds, ChatCardLayoutTest::width)).getFirst().left() == 50,
                "08.10: reward lines that share an indent keep their left edge after translation");
        String[][] cardRows = {{"Purple Beacon", "Blue Beacon", "Фиолетовый Маяк", "Синий Маяк"},
                {"+4 Curses,End", "Choose a Boon", "+4 Проклятия, +4 Пулла", "Выберите Дар с"}};
        for (String[] row : cardRows) {
            int leftWidth = width(row[0], Style.EMPTY);
            int lead = 77 - leftWidth / 2;
            int gap = 232 - width(row[1], Style.EMPTY) / 2 - lead - leftWidth;
            Text rowEn = Text.empty().append(shift(lead)).append(Text.literal(row[0])).append(shift(gap)).append(Text.literal(row[1]));
            Text rowRu = Text.empty().append(shift(lead)).append(Text.literal(row[2])).append(shift(gap)).append(Text.literal(row[3]));
            List<Column> placed = columns(ChatReflow.recenter(rowRu, rowEn, ChatCardLayoutTest::width));
            check(placed.size() == 2 && Math.abs(placed.getLast().center() - columns(rowEn).getLast().center()) <= 1,
                    "09.10: card rows that share an indent are not a list, the right card keeps its centre: " + row[3]);
        }
        Text list = Text.literal("    - Reward");
        check(!ChatReflow.hasCardColumns(list, ChatCardLayoutTest::width), "ordinary indented lists stay outside card processing");
        check(ChatReflow.recenter(list, list, ChatCardLayoutTest::width).getString().equals(list.getString()), "ordinary list layout stays unchanged");

        Style pill = Style.EMPTY.withFont(new StyleSpriteSource.Font(Identifier.of("minecraft:banner/pill")));
        String pillGlyphs = "\ue060" + new String(Character.toChars(0xCFFFF)) + "\ue037"
                + new String(Character.toChars(0xCFFFF)) + "\ue062"
                + new String(Character.toChars(0xCFFE6)) + "\ue007\ue004"
                + new String(Character.toChars(0xD0002));
        Text pillOriginal = Text.empty()
                .append(shift(10))
                .append(Text.literal(pillGlyphs).setStyle(pill))
                .append(Text.literal(" 2.7M/4.3M (64.44%)"))
                .append(shift(30))
                .append(Text.literal("160 Raid Experience"));
        var pillExtracted = TextEmojiUtils.extract(pillOriginal);
        String pillRuKey = pillExtracted.key.replace("160 Raid Experience", "160 Опыта Рейда + Бонус");
        Text pillRebuilt = TextEmojiUtils.rebuildChat(pillRuKey, pillExtracted.icons, pillExtracted.contentStyle, pillExtracted.key);
        Text pillFixed = ChatReflow.recenter(pillRebuilt, pillOriginal, 320, ChatCardLayoutTest::width);
        List<Column> pillEnCols = columnsWithPills(pillOriginal);
        List<Column> pillRuCols = columnsWithPills(pillFixed);
        check(pillEnCols.size() == 2 && pillRuCols.size() == 2, "raid progress pill stays 2 columns after rebuildChat");
        check(pillRuCols.getFirst().left() >= 0 && pillRuCols.getLast().left() + pillRuCols.getLast().width() <= 320, "raid progress pill fits inside chat");
        check(pillRuCols.getFirst().left() + pillRuCols.getFirst().width() < pillRuCols.getLast().left(), "raid progress pill columns do not overlap");
        check(Math.abs(pillRuCols.getLast().center() - pillEnCols.getLast().center()) <= 2, "raid progress pill right column keeps its centre");

        Text negPillOriginal = Text.empty()
                .append(shift(-10))
                .append(Text.literal(pillGlyphs).setStyle(pill))
                .append(Text.literal(" 1887M/2653M (71.13%)"))
                .append(shift(14))
                .append(Text.literal("100 Raid Experience"));
        var negExtracted = TextEmojiUtils.extract(negPillOriginal);
        Text negRebuilt = TextEmojiUtils.rebuildChat(
                negExtracted.key.replace("100 Raid Experience", "100 Опыта Рейда"),
                negExtracted.icons, negExtracted.contentStyle, negExtracted.key);
        Text negFixed = ChatReflow.recenter(negRebuilt, negPillOriginal, 320, ChatCardLayoutTest::width);
        for (Column c : columnsWithPills(negFixed)) {
            check(c.left() >= 0 && c.left() + c.width() <= 320, "negative-indent pill row clamps inside [0, 320]");
        }

        Style prefix = Style.EMPTY.withFont(new StyleSpriteSource.Font(Identifier.of("minecraft:chat/prefix")));
        String barStr = new String(Character.toChars(0xCFFFC)) + "\ue001" + new String(Character.toChars(0xD0006));
        Text guildEn = Text.empty()
                .append(Text.literal(barStr).setStyle(prefix))
                .append(Text.literal(" "))
                .append(shift(54))
                .append(Text.literal("Guild Season 33 rewards Arrived!"));
        var guildExtracted = TextEmojiUtils.extract(guildEn);
        Text guildRebuilt = TextEmojiUtils.rebuildChat(
                guildExtracted.key.replace("Guild Season 33 rewards Arrived!", "Награды 33-го сезона гильдий уже прибыли!"),
                guildExtracted.icons, guildExtracted.contentStyle, guildExtracted.key);
        Text guildFixed = ChatReflow.recenter(guildRebuilt, guildEn, 320, ChatCardLayoutTest::width);
        List<Column> guildEnCols = columnsWithPills(guildEn);
        List<Column> guildRuCols = columnsWithPills(guildFixed);
        check(Math.abs(guildRuCols.getLast().center() - guildEnCols.getLast().center()) <= 2, "chat/prefix centered banner keeps its centre");

        Text wideBannerEn = Text.empty().append(shift(8)).append(Text.literal("A".repeat(50)));
        Text wideBannerRu = Text.empty().append(shift(8)).append(Text.literal("Длинное русское уведомление которое шире всей ширины чата и должно аккуратно перенестись"));
        Text wideBannerFixed = ChatReflow.recenter(wideBannerRu, wideBannerEn, 320, ChatCardLayoutTest::width);
        check(wideBannerFixed.getString().contains("\n"), "overflowing centered line wraps cleanly");
        for (Column c : columns(wideBannerFixed)) {
            check(c.left() >= 0 && c.left() + c.width() <= 320, "wrapped centered line stays inside [0, 320]");
        }

        Text threeColEn = Text.empty()
                .append(shift(30)).append(Text.literal("Alpha"))
                .append(shift(85)).append(Text.literal("Middle"))
                .append(shift(75)).append(Text.literal("Omega"));
        Text threeColRu = Text.empty()
                .append(shift(30)).append(Text.literal("Альфа"))
                .append(shift(85)).append(Text.literal("Середина"))
                .append(shift(75)).append(Text.literal("Омега"));
        List<Column> threeEnCols = columns(threeColEn);
        List<Column> threeRuCols = columns(ChatReflow.recenter(threeColRu, threeColEn, 320, ChatCardLayoutTest::width));
        check(threeRuCols.size() == 3, "3-column row stays 3 columns");
        for (int i = 0; i < 3; i++) {
            check(Math.abs(threeRuCols.get(i).center() - threeEnCols.get(i).center()) <= 1, "3-column keeps centre " + i);
            if (i > 0) check(threeRuCols.get(i - 1).left() + threeRuCols.get(i - 1).width() < threeRuCols.get(i).left(), "3-column no overlap");
        }

        Text hexEn = Text.literal("§#FFFF55" + " ".repeat(30) + "Level Up!");
        Text hexRu = Text.literal("§#FFFF55" + " ".repeat(30) + "Новый уровень!");
        Text hexFixed = ChatReflow.recenter(hexRu, hexEn, 320, ChatCardLayoutTest::width);
        check(hexFixed.getString().contains("§#FFFF55"), "leading §#RRGGBB survives recentering");

        var layouts = ChatReflow.captureLayouts(original, 320, ChatCardLayoutTest::width);
        check(layouts.size() == 1 && layouts.getFirst().get("chatWidth").getAsInt() == 320
                && layouts.getFirst().getAsJsonArray("columns").size() == 2, "captureLayouts exports column geometry");
    }

    private static List<Column> columnsWithPills(Text text) {
        List<Column> out = new ArrayList<>();
        int[] x = {0}, left = {0}, size = {0};
        boolean[] hasContent = {false};
        StringBuilder body = new StringBuilder();
        Runnable flush = () -> {
            if (!body.isEmpty()) {
                out.add(new Column(body.toString(), left[0], size[0]));
                body.setLength(0);
                size[0] = 0;
                hasContent[0] = false;
            }
        };
        text.visit((style, value) -> {
            value.codePoints().forEach(cp -> {
                if (cp == '\n') {
                    flush.run();
                    x[0] = 0;
                } else if (spacer(cp, style)) {
                    int delta = cp - 0xD0000;
                    if (!hasContent[0] || delta >= 5) {
                        flush.run();
                        x[0] += delta;
                    } else {
                        x[0] += delta;
                        size[0] += delta;
                    }
                } else {
                    if (!hasContent[0]) {
                        if (cp == ' ') {
                            x[0] += 4;
                            return;
                        }
                        left[0] = x[0];
                        hasContent[0] = true;
                    }
                    body.appendCodePoint(cp);
                    int advance = width(new String(Character.toChars(cp)), style);
                    x[0] += advance;
                    size[0] += advance;
                }
            });
            return Optional.empty();
        }, Style.EMPTY);
        flush.run();
        return out;
    }

    private static boolean spacer(int cp, Style style) {
        return cp >= 0xC0000 && cp <= 0xDFFFF && style.getFont().equals(SPACE.getFont());
    }

    private static boolean kerningFont(Style style) {
        String font = style.getFont().toString();
        return font.contains("minecraft:space") || font.contains("banner/pill") || font.contains("chat/prefix");
    }

    private static int width(String value, Style style) {
        boolean kern = kerningFont(style);
        return value.codePoints().map(cp -> (cp >= 0xC0000 && cp <= 0xDFFFF && kern) ? cp - 0xD0000 : cp == ' ' ? 4 : 6).sum();
    }

    private static Text shift(int pixels) {
        return Text.literal(new String(Character.toChars(0xD0000 + pixels))).setStyle(SPACE);
    }

    private static List<Column> columns(Text text) {
        List<Column> out = new ArrayList<>();
        int[] x = {0}, left = {0}, size = {0};
        StringBuilder body = new StringBuilder();
        Runnable flush = () -> {
            if (!body.isEmpty()) { out.add(new Column(body.toString(), left[0], size[0])); body.setLength(0); size[0] = 0; }
        };
        text.visit((style, value) -> {
            value.codePoints().forEach(cp -> {
                if (cp == '\n' || spacer(cp, style)) {
                    flush.run();
                    x[0] = cp == '\n' ? 0 : x[0] + cp - 0xD0000;
                } else {
                    if (body.isEmpty()) left[0] = x[0];
                    body.appendCodePoint(cp);
                    int advance = width(new String(Character.toChars(cp)), style);
                    x[0] += advance; size[0] += advance;
                }
            });
            return Optional.empty();
        }, Style.EMPTY);
        flush.run(); return out;
    }

    private static void check(boolean condition, String label) {
        if (!condition) throw new AssertionError(label);
    }
}
