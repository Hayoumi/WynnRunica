package com.WynnRunica;

import net.minecraft.network.chat.ClickEvent;
import net.minecraft.network.chat.HoverEvent;
import net.minecraft.network.chat.Style;
import net.minecraft.network.chat.FontDescription;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

public final class ChatCardLayoutTest {
    private static final Style SPACE = Style.EMPTY.withFont(new FontDescription.Resource(Identifier.parse("minecraft:space")));
    private record Column(String text, int left, int width) {
        int center() { return left + width / 2; }
    }

    public static void run() {
        Style link = Style.EMPTY.withColor(0x55FFFF).withUnderlined(true)
                .withClickEvent(new ClickEvent.RunCommand("/lootrun"))
                .withHoverEvent(new HoverEvent.ShowText(Component.literal("Beacon")));
        Style title = Style.EMPTY.withColor(0xFFFF55).withBold(true);
        Component original = Component.empty().append(shift(46)).append(Component.literal("Left Beacon").setStyle(title))
                .append(shift(83)).append(Component.literal("Right Beacon").setStyle(link));
        Component ru = Component.empty().append(shift(46))
                .append(Component.literal("Длинное описание левой карточки с переносом").setStyle(title))
                .append(shift(83)).append(Component.literal("Правый Маяк").setStyle(link));
        List<Column> anchors = columns(original);
        Component fixed = ChatReflow.recenter(ru, original, ChatCardLayoutTest::width);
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
        Component shortOriginal = Component.empty().append(shift(65)).append(Component.literal("Left"))
                .append(shift(128)).append(Component.literal("Right"));
        Component wideTitle = Component.empty().append(shift(65)).append(Component.literal("Ш".repeat(25)))
                .append(shift(128)).append(Component.literal("Право"));
        Component wideFixed = ChatReflow.recenter(wideTitle, shortOriginal, ChatCardLayoutTest::width);
        check(!wideFixed.getString().contains("\n"), "a wide title uses free space next to a short title without adding a row");
        List<Column> wideColumns = columns(wideFixed);
        check(wideColumns.getFirst().center() == 77 && wideColumns.getLast().center() == 232, "unequal card widths keep both centres");
        check(wideColumns.getFirst().left() + wideColumns.getFirst().width() < wideColumns.getLast().left(), "unequal card widths keep a gap");
        fixed.visitUnbounded((style, value) -> {
            if (value.contains("Правый") || value.contains("Маяк")) {
                check(style.getColor().getValue() == 0x55FFFF && style.isUnderlined(), "link colour and underline survive");
                check(link.getClickEvent().equals(style.getClickEvent()) && link.getHoverEvent().equals(style.getHoverEvent()), "link events survive");
            }
            if (value.contains("описание")) check(style.isBold() && style.getColor().getValue() == 0xFFFF55, "title style survives wrapping");
            return Optional.empty();
        }, Style.EMPTY);
        Component side = Component.empty().append(shift(210)).append(Component.literal("Right"));
        Component sideRu = Component.empty().append(shift(210)).append(Component.literal("Справа длиннее"));
        check(columns(ChatReflow.recenter(sideRu, side, ChatCardLayoutTest::width)).getFirst().center()
                == columns(side).getFirst().center(), "a line with only the right card keeps its centre");
        Style icon = Style.EMPTY.withFont(new FontDescription.Resource(Identifier.parse("minecraft:common")));
        Component withIcon = Component.empty().append(shift(46)).append(Component.literal(new String(Character.toChars(0xC0001))).setStyle(icon))
                .append(Component.literal("Left Beacon"));
        Component iconRu = Component.empty().append(shift(46)).append(Component.literal(new String(Character.toChars(0xC0001))).setStyle(icon))
                .append(Component.literal("Описание"));
        check(ChatReflow.recenter(iconRu, withIcon, ChatCardLayoutTest::width).getString().contains(new String(Character.toChars(0xC0001))), "an icon is not mistaken for indentation");
        Component rewards = Component.empty().append(shift(50)).append(Component.literal("Rewards:"));
        Component points = Component.empty().append(shift(50)).append(Component.literal("- +3300 Experience Points"));
        Component pointsRu = Component.empty().append(shift(50)).append(Component.literal("- +3300 Очков Опыта"));
        Component emeralds = Component.empty().append(shift(50)).append(Component.literal("- +512 Emeralds"));
        Component emeraldsRu = Component.empty().append(shift(50)).append(Component.literal("- +512 Изумрудов"));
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
            Component rowEn = Component.empty().append(shift(lead)).append(Component.literal(row[0])).append(shift(gap)).append(Component.literal(row[1]));
            Component rowRu = Component.empty().append(shift(lead)).append(Component.literal(row[2])).append(shift(gap)).append(Component.literal(row[3]));
            List<Column> placed = columns(ChatReflow.recenter(rowRu, rowEn, ChatCardLayoutTest::width));
            check(placed.size() == 2 && Math.abs(placed.getLast().center() - columns(rowEn).getLast().center()) <= 1,
                    "09.10: card rows that share an indent are not a list, the right card keeps its centre: " + row[3]);
        }
        Component list = Component.literal("    - Reward");
        check(!ChatReflow.hasCardColumns(list, ChatCardLayoutTest::width), "ordinary indented lists stay outside card processing");
        check(ChatReflow.recenter(list, list, ChatCardLayoutTest::width).getString().equals(list.getString()), "ordinary list layout stays unchanged");

        Component blizzEn = Component.empty()
                .append(shift(61)).append(Component.literal("Complete daily and weekly objectives"))
                .append(Component.literal("\n"))
                .append(shift(61)).append(Component.literal("to gain Icy Blizzard Crates for free!"));
        Component blizzRu = Component.empty()
                .append(shift(61)).append(Component.literal("Выполняйте ежедневные и еженедельные задания,"))
                .append(Component.literal("\n"))
                .append(shift(61)).append(Component.literal("чтобы получить Ледяные Ящики Метели бесплатно!"));
        Component blizzFixed = ChatReflow.recenter(blizzRu, blizzEn, 320, ChatCardLayoutTest::width);
        String[] blizzLines = blizzFixed.getString().split("\n", -1);
        check(blizzLines.length == 2, "centered Blizzard description lines must not wrap as left-aligned list: " + blizzLines.length);
        List<Column> blizzCols = columns(blizzFixed);
        check(blizzCols.size() == 2
                        && Math.abs(blizzCols.get(0).center() - 160) <= 12
                        && Math.abs(blizzCols.get(1).center() - 160) <= 12,
                "adjacent same-lead centered lines must stay centered, got " + blizzCols);

        Style pill = Style.EMPTY.withFont(new FontDescription.Resource(Identifier.parse("minecraft:banner/pill")));
        String pillGlyphs = "\ue060" + new String(Character.toChars(0xCFFFF)) + "\ue037"
                + new String(Character.toChars(0xCFFFF)) + "\ue062"
                + new String(Character.toChars(0xCFFE6)) + "\ue007\ue004"
                + new String(Character.toChars(0xD0002));
        Component pillOriginal = Component.empty()
                .append(shift(10))
                .append(Component.literal(pillGlyphs).setStyle(pill))
                .append(Component.literal(" 2.7M/4.3M (64.44%)"))
                .append(shift(30))
                .append(Component.literal("160 Raid Experience"));
        var pillExtracted = TextEmojiUtils.extract(pillOriginal);
        String pillRuKey = pillExtracted.key.replace("160 Raid Experience", "160 Опыта Рейда + Бонус");
        Component pillRebuilt = TextEmojiUtils.rebuildChat(pillRuKey, pillExtracted.icons, pillExtracted.contentStyle, pillExtracted.key);
        Component pillFixed = ChatReflow.recenter(pillRebuilt, pillOriginal, 320, ChatCardLayoutTest::width);
        List<Column> pillEnCols = columnsWithPills(pillOriginal);
        List<Column> pillRuCols = columnsWithPills(pillFixed);
        check(pillEnCols.size() == 2 && pillRuCols.size() == 2, "raid progress pill stays 2 columns after rebuildChat");
        check(pillRuCols.getFirst().left() >= 0 && pillRuCols.getLast().left() + pillRuCols.getLast().width() <= 320, "raid progress pill fits inside chat");
        check(pillRuCols.getFirst().left() + pillRuCols.getFirst().width() < pillRuCols.getLast().left(), "raid progress pill columns do not overlap");
        check(Math.abs(pillRuCols.getLast().center() - pillEnCols.getLast().center()) <= 2, "raid progress pill right column keeps its centre");

        Component negPillOriginal = Component.empty()
                .append(shift(-10))
                .append(Component.literal(pillGlyphs).setStyle(pill))
                .append(Component.literal(" 1887M/2653M (71.13%)"))
                .append(shift(14))
                .append(Component.literal("100 Raid Experience"));
        var negExtracted = TextEmojiUtils.extract(negPillOriginal);
        Component negRebuilt = TextEmojiUtils.rebuildChat(
                negExtracted.key.replace("100 Raid Experience", "100 Опыта Рейда"),
                negExtracted.icons, negExtracted.contentStyle, negExtracted.key);
        Component negFixed = ChatReflow.recenter(negRebuilt, negPillOriginal, 320, ChatCardLayoutTest::width);
        for (Column c : columnsWithPills(negFixed)) {
            check(c.left() >= 0 && c.left() + c.width() <= 320, "negative-indent pill row clamps inside [0, 320]");
        }

        Style prefix = Style.EMPTY.withFont(new FontDescription.Resource(Identifier.parse("minecraft:chat/prefix")));
        String barStr = new String(Character.toChars(0xCFFFC)) + "\ue001" + new String(Character.toChars(0xD0006));
        Component guildEn = Component.empty()
                .append(Component.literal(barStr).setStyle(prefix))
                .append(Component.literal(" "))
                .append(shift(54))
                .append(Component.literal("Guild Season 33 rewards Arrived!"));
        var guildExtracted = TextEmojiUtils.extract(guildEn);
        Component guildRebuilt = TextEmojiUtils.rebuildChat(
                guildExtracted.key.replace("Guild Season 33 rewards Arrived!", "Награды 33-го сезона гильдий уже прибыли!"),
                guildExtracted.icons, guildExtracted.contentStyle, guildExtracted.key);
        Component guildFixed = ChatReflow.recenter(guildRebuilt, guildEn, 320, ChatCardLayoutTest::width);
        List<Column> guildEnCols = columnsWithPills(guildEn);
        List<Column> guildRuCols = columnsWithPills(guildFixed);
        check(Math.abs(guildRuCols.getLast().center() - guildEnCols.getLast().center()) <= 2, "chat/prefix centered banner keeps its centre");

        Component wideBannerEn = Component.empty().append(shift(8)).append(Component.literal("A".repeat(50)));
        Component wideBannerRu = Component.empty().append(shift(8)).append(Component.literal("Длинное русское уведомление которое шире всей ширины чата и должно аккуратно перенестись"));
        Component wideBannerFixed = ChatReflow.recenter(wideBannerRu, wideBannerEn, 320, ChatCardLayoutTest::width);
        check(wideBannerFixed.getString().contains("\n"), "overflowing centered line wraps cleanly");
        for (Column c : columns(wideBannerFixed)) {
            check(c.left() >= 0 && c.left() + c.width() <= 320, "wrapped centered line stays inside [0, 320]");
        }

        Component threeColEn = Component.empty()
                .append(shift(30)).append(Component.literal("Alpha"))
                .append(shift(85)).append(Component.literal("Middle"))
                .append(shift(75)).append(Component.literal("Omega"));
        Component threeColRu = Component.empty()
                .append(shift(30)).append(Component.literal("Альфа"))
                .append(shift(85)).append(Component.literal("Середина"))
                .append(shift(75)).append(Component.literal("Омега"));
        List<Column> threeEnCols = columns(threeColEn);
        List<Column> threeRuCols = columns(ChatReflow.recenter(threeColRu, threeColEn, 320, ChatCardLayoutTest::width));
        check(threeRuCols.size() == 3, "3-column row stays 3 columns");
        for (int i = 0; i < 3; i++) {
            check(Math.abs(threeRuCols.get(i).center() - threeEnCols.get(i).center()) <= 1, "3-column keeps centre " + i);
            if (i > 0) check(threeRuCols.get(i - 1).left() + threeRuCols.get(i - 1).width() < threeRuCols.get(i).left(), "3-column no overlap");
        }

        Component hexEn = Component.literal("§#FFFF55" + " ".repeat(30) + "Level Up!");
        Component hexRu = Component.literal("§#FFFF55" + " ".repeat(30) + "Новый уровень!");
        Component hexFixed = ChatReflow.recenter(hexRu, hexEn, 320, ChatCardLayoutTest::width);
        check(hexFixed.getString().contains("§#FFFF55"), "leading §#RRGGBB survives recentering");

        var layouts = ChatReflow.captureLayouts(original, 320, ChatCardLayoutTest::width);
        check(layouts.size() == 1 && layouts.getFirst().get("chatWidth").getAsInt() == 320
                && layouts.getFirst().getAsJsonArray("columns").size() == 2, "captureLayouts exports column geometry");

        Component rewardFirstEn = Component.empty().append(shift(50)).append(Component.literal("- +6 Ability Shards"));
        Component rewardFirstRu = Component.empty().append(shift(50)).append(Component.literal("- +6 Осколков Способностей"));
        Component rewardFirstFixed = ChatReflow.recenter(rewardFirstRu, rewardFirstEn, 320, ChatCardLayoutTest::width);
        List<Column> rewardFirstCols = columns(rewardFirstFixed);
        check(rewardFirstCols.size() == 1 && rewardFirstCols.getFirst().left() == 50,
                "standalone bullet reward must keep left=50 and not be stolen by cardColumns: " + rewardFirstCols);

        Component rewardWideEn = Component.empty().append(shift(5)).append(Component.literal("- +5000 Combat Experience Points"));
        Component rewardWideRu = Component.empty().append(shift(5)).append(Component.literal("- +5000 Очков Боевого Опыта и Бонус"));
        Component rewardWideFixed = ChatReflow.recenter(rewardWideRu, rewardWideEn, 320, ChatCardLayoutTest::width);
        check(!rewardWideFixed.getString().contains("\n") && columns(rewardWideFixed).getFirst().left() == 5,
                "wide bullet reward must stay single-line left-aligned at x=5");

        Component accessRewardEn = Component.literal("§d            - §7+Access to fast travel between Ragni and Detlas");
        Component accessRewardRu = Component.literal("§d            - §7+Доступ к быстрому перемещению между Рагни и Детласом");
        ChatReflow.observe(Component.literal("§d            - §7+1 Dimachaerus"), ChatCardLayoutTest::width);
        Component accessRewardFixed = ChatReflow.recenter(accessRewardRu, accessRewardEn, 320, ChatCardLayoutTest::width);
        check(columns(accessRewardFixed).getFirst().left() == 48,
                "long space-indented bullet reward must stay at left=48, not recenter");

        Component miniEn = Component.empty().append(shift(42)).append(Component.literal("Mini-Quest - Gather Light Logs II"));
        Component miniRu = Component.empty().append(shift(42)).append(Component.literal("Мини-Квест - Собрать Светлые Брёвна II"));
        Component miniFixed = ChatReflow.recenter(miniRu, miniEn, 320, ChatCardLayoutTest::width);
        check(Math.abs(columns(miniFixed).getFirst().center() - columns(miniEn).getFirst().center()) <= 1,
                "mini-quest header centered around 125px must keep its centre");

        Component negCardEn = Component.empty().append(shift(-40)).append(Component.literal("chest, spawn 1 Flying Chest")).append(shift(37));
        Component negCardRu = Component.empty().append(shift(-40)).append(Component.literal("сундук, даёт 1 Летающий Сундук")).append(shift(37));
        Component negCardFixed = ChatReflow.recenter(negCardRu, negCardEn, 320, ChatCardLayoutTest::width);
        for (Column c : columns(negCardFixed)) {
            check(c.left() >= 0 && c.left() + c.width() <= 158, "negative-lead left card wraps inside left slot [0, 158]: " + c);
        }

        Component discEn = Component.literal("   §7The Queen claims that, prior to her arrival, Fruma was\n   §7in peace without her protection yet sites show");
        Component discRu = Component.literal("   §7Королева утверждает, что до её прихода во Фруме царил\n   §7мир без её защиты, однако эти руины говорят о другом");
        Component discFixed = ChatReflow.recenter(discRu, discEn, 320, ChatCardLayoutTest::width);
        List<Column> discCols = columns(discFixed);
        check(discCols.size() == 2 && Math.abs(discCols.get(0).center() - 150) <= 15
                        && Math.abs(discCols.get(1).center() - 150) <= 15,
                "discovery lore lines with same space indent stay centered, not list-aligned: " + discCols);

        Style gold = Style.EMPTY.withColor(0xFFAA00);
        Component qcHeaderEn = Component.literal("                         [Quest Completed]").setStyle(gold);
        Component qcHeaderRu = Component.literal("                         [Квест Завершён]").setStyle(gold);
        Component qcTitleEn = Component.literal("                         The Sewers of Ragni").setStyle(title);
        Component qcTitleRu = Component.literal("                         Канализация Рагни").setStyle(title);
        ChatReflow.recenter(qcHeaderRu, qcHeaderEn, 320, ChatCardLayoutTest::width);
        Component qcTitleFixed = ChatReflow.recenter(qcTitleRu, qcTitleEn, 320, ChatCardLayoutTest::width);
        Column qcEnCol = columnsWithPills(qcTitleEn).getFirst();
        Column qcRuCol = columnsWithPills(qcTitleFixed).getFirst();
        check(Math.abs(qcRuCol.center() - qcEnCol.center()) <= 1 && qcRuCol.left() != qcEnCol.left(),
                "30.12: centered quest banner title sharing lead with [Quest Completed] stays centered: " + qcRuCol + " vs " + qcEnCol);
    }

    private static List<Column> columnsWithPills(Component text) {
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
        text.visitUnbounded((style, value) -> {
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

    private static Component shift(int pixels) {
        return Component.literal(new String(Character.toChars(0xD0000 + pixels))).setStyle(SPACE);
    }

    private static List<Column> columns(Component text) {
        List<Column> out = new ArrayList<>();
        int[] x = {0}, left = {0}, size = {0};
        StringBuilder body = new StringBuilder();
        Runnable flush = () -> {
            if (!body.isEmpty()) { out.add(new Column(body.toString(), left[0], size[0])); body.setLength(0); size[0] = 0; }
        };
        text.visitUnbounded((style, value) -> {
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
