package com.WynnRunica;

import net.minecraft.network.chat.Style;
import net.minecraft.network.chat.FontDescription;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

public final class TooltipStyleTest {
    public static void main(String[] args) {
        for (int selected : new int[]{0xFFFFFF, 0xAAAAAA}) {
            Component source = Component.literal("§6- ").setStyle(Style.EMPTY.withColor(0xAA00AA))
                    .append(Component.literal("Most Recent").setStyle(Style.EMPTY.withColor(selected)));
            var extracted = TextEmojiUtils.extractTooltip(source);
            expect(TextEmojiUtils.extract(source).contentStyle.getColor().getValue() == 0xAA00AA,
                    "Legacy extraction used by dialogues and chat is unchanged");
            expect(extracted.contentStyle.getColor().getValue() == selected, "Caption inherits its own state");
            Component result = TextEmojiUtils.rebuild("§6- §rСначала новые", extracted.icons,
                    extracted.contentStyle);
            List<Style> styles = styles(result);
            expect(styles.getFirst().getColor().getValue() == 0xFFAA00, "Only the bullet is gold");
            expect(styles.getLast().getColor().getValue() == selected, "Selection remains dynamic");
        }
        var pixel = new FontDescription.Resource(Identifier.fromNamespaceAndPath("minecraft", "language/wynncraft"));
        for (int selected : new int[]{0xFFFFFF, 0xAAAAAA}) {
            Component currency = Component.literal("- ").setStyle(Style.EMPTY.withColor(0x55FFFF))
                    .append(Component.literal("Cash").setStyle(Style.EMPTY.withColor(selected)));
            checkSelector(currency, "§b- §rДеньги", 0x55FFFF, selected);
            for (Style base : new Style[]{Style.EMPTY, Style.EMPTY.withFont(pixel)}) {
                String code = selected == 0xFFFFFF ? "§f" : "§7";
                Component camp = Component.literal("§7").setStyle(base.withColor(0xAA00AA))
                        .append(Component.literal("- " + code + "The Fruma Foray (East)")
                                .setStyle(base.withColor(0xFFAA00)));
                checkSelector(camp, "§6- §rВылазка во Фруму (Восток)", 0xFFAA00, selected);
                if (base.getFont().equals(pixel)) {
                    expect(TextEmojiUtils.findWynncraftPixelStyle(camp).getColor().getValue() == selected,
                            "Pixel caption reads embedded selection color");
                }
            }
        }
        for (int selected : new int[]{0x55FFFF, 0x00AAAA}) {
            String code = selected == 0x55FFFF ? "§b" : "§3";
            Component party = Component.literal("§7" + code + "- Social")
                    .setStyle(Style.EMPTY.withColor(0xAA00AA));
            checkSelector(party, "- Общение", selected, selected);
        }
        Component hex = Component.literal("§#55FFFF- §#FFFFFFCash")
                .setStyle(Style.EMPTY.withColor(0xAA00AA).withBold(true));
        expect(TextEmojiUtils.extractTooltip(hex).contentStyle.getColor().getValue() == 0xFFFFFF,
                "Hex caption color is read without losing bold");
        expect(TextEmojiUtils.extractTooltip(hex).contentStyle.isBold(), "Source bold is retained");
        Component reset = Component.literal("§c- §rCash").setStyle(Style.EMPTY.withColor(0xAAAAAA));
        expect(TextEmojiUtils.extractTooltip(reset).contentStyle.getColor().getValue() == 0xAAAAAA,
                "Source reset returns to component style");
        var keybind = new FontDescription.Resource(Identifier.fromNamespaceAndPath("minecraft", "keybind"));
        Component source = Component.literal("\uDB80\uDC05").setStyle(Style.EMPTY.withFont(pixel).withColor(0xFFFFFF))
                .append(Component.literal("\uF000").setStyle(Style.EMPTY.withFont(keybind).withColor(0xFFFFFF)))
                .append(Component.literal("Left-Click to Buy").setStyle(Style.EMPTY.withFont(pixel).withColor(0x55FF55)));
        Style content = TextEmojiUtils.findWynncraftPixelStyle(source);
        expect(content.getColor().getValue() == 0x55FF55, "Padding and mouse icons cannot choose caption color");
        var extracted = TextEmojiUtils.extractTooltip(source);
        expect(extracted.icons.size() == 2, "Both source icons survive extraction");
        Component result = TextEmojiUtils.rebuild("<em><em> ЛКМ - купить", extracted.icons, content);
        List<Style> styles = styles(result);
        expect(styles.getFirst().getColor().getValue() == 0xFFFFFF, "Source icon stays white");
        expect(styles.getLast().getColor().getValue() == 0x55FF55, "Purchase caption stays green");
        Component header = Component.literal("§7").setStyle(Style.EMPTY.withColor(0xAA00AA))
                .append(Component.literal("Static Boon").setStyle(Style.EMPTY.withColor(0xFFFF55).withBold(true)));
        var title = TextEmojiUtils.extractTooltip(header);
        Component translated = TextEmojiUtils.rebuild("Статичный дар", title.icons, title.contentStyle);
        expect(styles(translated).getLast().isBold(), "Header bold survives an empty formatting prefix");
        expect(styles(translated).getLast().getColor().getValue() == 0xFFFF55, "Header keeps source yellow");
        expect(TranslationLoader.loadAll(java.nio.file.Path.of("src/main/resources")) == 0,
                "Updated translation catalogs load");
        TranslationManager.reloadGuiPatterns();
        var range = TranslationManager.findGuiLabelTranslation("21-25 Level Range", "<num><num> Диапазон Уровней");
        if (range == null || !range.source().equals("Level Range") || !range.translation().equals("Диапазон Уровней")) {
            throw new AssertionError("08.10: a label after a number range is replaced on its own: " + range);
        }
        var range2 = java.util.List.of("61", "-70");
        if (!TranslationManager.fillTemplate("Только Уровни <num>-<num>", range2).equals("Только Уровни 61-70")
                || !TranslationManager.fillTemplate("Только Уровни <num><num>", range2).equals("Только Уровни 61-70")
                || !TranslationManager.fillTemplate("§f<num>§7-§f<num>§7с", range2).equals("§f61§7-§f70§7с")
                || !TranslationManager.fillTemplate("Урон: <num>", java.util.List.of("-5")).equals("Урон: -5")) {
            throw new AssertionError("08.10: a range never gets a doubled dash, a real minus stays");
        }
        String[][] prices = {
                {"§a- 98,500² (24¼² 3²½ 4²) each", "§a- §f98,500§7² §8(24¼² 3²½ 4²) §fза штуку"},
                {"§a- 103,425² (25¼² 16²½ 1²) total", "§a- §f103,425§7² §8(25¼² 16²½ 1²) §fвсего"},
                {"§a- 262,144² (1stx) each", "§a- §f262,144§7² §8(1stx) §fза штуку"},
                {"§a- 275,251² (1stx 3.20¼²) total", "§a- §f275,251§7² §8(1stx 3.20¼²) §fвсего"},
                {"§a- 896² (14²½) each", "§a- §f896§7² §8(14²½) §fза штуку"},
                {"§a- 940² (14²½ 44²) total", "§a- §f940§7² §8(14²½ 44²) §fвсего"},
                {"§a- 13,252² ✮ 12,999² (3¼² 11²½ 7²) each", "§a- §f13,252§7² §b✮ 12,999§3² §8(3¼² 11²½ 7²) §7за штуку"},
                {"§a- 542² ✮ 532² (8²½ 20²) each (taxed)", "§a- §f542§7² §b✮ 532§3² §8(8²½ 20²) §7за штуку §f(с налогом)"},
                {"§a- 56,368² ✮ 55,328² (13¼² 32²½ 32²) total", "§a- §f56,368§7² §b✮ 55,328§3² §8(13¼² 32²½ 32²) §fвсего"},
                {"§a- 7² (7²) total (taxed)", "§a- §f7§7² §8(7²) §fвсего (с налогом)"},
                {"󏿼<em>󐀆 367² ✮ 360² (5²½ 40²) each",
                        "󏿼<em>󐀆 §#FFFFFF367§#AAAAAA² §#55FFFF✮ 360§#00AAAA² §#555555(5²½ 40²)§#FFAA00 за штуку"},
                {"󏿼<em>󐀆 945,000² ✮ 927,000² (3stx 34.32¼²) each",
                        "󏿼<em>󐀆 §#FFFFFF945,000§#AAAAAA² §#55FFFF✮ 927,000§#00AAAA² §#555555(3stx 34.32¼²)§#FFAA00 за штуку"},
        };
        String[][] classLines = {
                {"§6- Class: <em> Ninja", "§6- §7Класс: <em> §fНиндзя"},
                {"§6- Class: Ninja", "§6- §7Класс: §fНиндзя"},
                {"§7- Class: <em> Dark Wizard", "§6- §7Класс: <em> §fТёмный Маг"},
                {"§7- Time Played: 28.5 hours", "§6- §7Время игры: §f28.5 ч."},
                {"§7- Level: 120 (1.62%)", "§6- §7Уровень: §f120 §8(1.62%)"},
                {"§7<em> Right-Click to Edit", "<em> §aПКМ - Изменить"},
                {"<em>Content Progress", "<center>§7Прогресс"},
                {"<em>373 of 1290", "<center>§7373 из 1290"},
                {"§7- Location: Ahmsord", "§6- §7Место: §fАмсорд"},
        };
        for (String[] line : classLines) {
            String shown = TranslationManager.getGuiTranslation(line[0], null);
            if (!shown.equals(line[1])) throw new AssertionError("09.10: class line: " + line[0] + " -> " + shown);
        }
        String daily = TranslationManager.getTranslationInContext("Gather Crops", ObjectiveTranslator.DAILY, "objective");
        if (!"Соберите Урожай".equals(daily)) throw new AssertionError("09.10: daily objective -> " + daily);
        daily = TranslationManager.getTranslationInContext("Slay Lv. 80+ Mobs", ObjectiveTranslator.DAILY, "objective");
        if (!"Уничтожьте Монстров Ур. 80+".equals(daily)) throw new AssertionError("09.10: daily objective -> " + daily);
        daily = TranslationManager.getTranslationInContext("Open T3+ Chests", ObjectiveTranslator.DAILY, "objective");
        if (!"Откройте Сундуки T3+".equals(daily)) throw new AssertionError("09.10: daily objective -> " + daily);
        String[][] board = {
                {"Slay! Wave 1 - 3 Mobs Left!", "§6Волна 1 - осталось мобов: §f3§6!"},
                {"Defend for 35s!", "§6Обороняйтесь: §f35 с§6!"},
                {"Loot 0/1 chests!", "§6Откройте сундуки: 0/1!"},
        };
        for (String[] row : board) {
            String shown = TranslationManager.getTranslationInContext(row[0], ObjectiveTranslator.BOARD, "objective");
            if (!row[1].equals(shown)) throw new AssertionError("09.10: board line: " + row[0] + " -> " + shown);
        }
        for (String[] price : prices) {
            String shown = TranslationManager.getGuiTranslation(price[0], null);
            if (!shown.equals(price[1])) throw new AssertionError("08.10: market price line: " + price[0] + " -> " + shown);
        }
        AbilityStyleTest.run();
        checkWynntilsContentBook();
        ObjectiveColorTest.run();
        checkCatalogSelector("Preferred Currency", "Cash", 0x55FFFF, 0xAAAAAA, false, false);
        checkCatalogSelector("Preferred Currency", "Silverbull Shares", 0x55FFFF, 0xAAAAAA, false, false);
        checkCatalogSelector("Change Camp", "The Fruma Foray (East)", 0xFFAA00, 0xAAAAAA, true, false);
        checkCatalogSelector("Change Raid", "The Nameless Anomaly", 0xFFAA00, 0xAAAAAA, true, false);
        checkCatalogSelector("Party Type", "Social", 0x55FFFF, 0x00AAAA, true, true);
        checkCatalogSelector("Queue Type", "Raids", 0x55FFFF, 0x00AAAA, true, true);
        checkCatalogSelector("Server Region", "North America (NA)", 0xFFAA00, 0x555555, false, false);
        checkCatalogSelector("Sort Cosmetics", "Copies", 0xFFAA00, 0xAAAAAA, false, false);
        checkCatalogSelector("Sort Results", "Most Recent", 0xFFAA00, 0xAAAAAA, false, false);
        checkCatalogSelector("Level Filter", "Lv. 100+", 0xFFAA00, 0xAAAAAA, false, false);
        Component barSource = Component.literal("Tier I ").setStyle(Style.EMPTY.withColor(0xAAAAAA))
                .append(Component.literal(">>>>>").setStyle(Style.EMPTY.withColor(0x55FF55)))
                .append(Component.literal(">>>>>").setStyle(Style.EMPTY.withColor(0x555555)))
                .append(Component.literal(" Tier II").setStyle(Style.EMPTY.withColor(0xFF5555)))
                .append(Component.literal(" [7/14]").setStyle(Style.EMPTY.withColor(0xAAAAAA)));
        Component barTranslated = Component.literal("Уровень I >>>>>>>>>> ").setStyle(Style.EMPTY.withColor(0xAAAAAA))
                .append(Component.literal("Уровень II").setStyle(Style.EMPTY.withColor(0xFF5555)))
                .append(Component.literal(" [7/14]").setStyle(Style.EMPTY.withColor(0xAAAAAA)));
        Component barResult = TooltipNumberColors.preserve(barSource, barTranslated);
        expect(barResult.getString().equals("Уровень I >>>>>>>>>> Уровень II [7/14]"), "10.10: bar text is kept");
        expect(colorAt(barResult, 10) == 0x55FF55 && colorAt(barResult, 14) == 0x55FF55, "10.10: passed arrows are green");
        expect(colorAt(barResult, 15) == 0x555555 && colorAt(barResult, 19) == 0x555555, "10.10: remaining arrows are dark");
        expect(colorAt(barResult, 0) == 0xAAAAAA && colorAt(barResult, 21) == 0xFF5555, "10.10: words keep their colours");
        Component shortBar = Component.literal("Уровень I >>>>> Уровень II").setStyle(Style.EMPTY.withColor(0xAAAAAA));
        expect(TooltipNumberColors.preserve(barSource, shortBar) == shortBar, "10.10: different bar is left alone");

        String answer = ChoiceTranslator.findFullTranslation("I have!", "The Cursed One");
        expect("Я уже!".equals(answer), "10.10: choice stored as dialogue -> " + answer);
        answer = ChoiceTranslator.findFullTranslation("What's the main event?", "The Cursed One");
        expect("Что за главное событие?".equals(answer), "10.10: choice stored as dialogue -> " + answer);
        answer = ChoiceTranslator.findFullTranslation("Thank you, Rex.", "The Cursed One");
        expect(answer == null, "10.10: NPC line must not be used as a choice -> " + answer);

        String[][] runeLines = {
                {"Use this item to enter Raids", "§7Используйте, чтобы войти в §fРейды"},
                {"or craft a Corrupted Dungeon", "§7или создать §fКлюч Заражённого"},
                {"Key", "§fПодземелья"},
        };
        for (String rune : new String[]{"Uth", "Nii", "Az", "Tol", "Ek"}) {
            var runeScope = TranslationManager.findScopeByTitle("<em>" + rune + " Rune<em>",
                    List.of(runeLines[0][0], runeLines[1][0], runeLines[2][0]), "", "");
            for (String[] line : runeLines) {
                String shown = TranslationManager.getGuiTranslation(line[0], runeScope);
                expect(line[1].equals(shown), "09.10: " + rune + " Rune: " + line[0] + " -> " + shown);
            }
        }
        var currencyScope = TranslationManager.findScopeByTitle("Preferred Currency", List.of(), "", "");
        var defaultFont = new FontDescription.Resource(Identifier.fromNamespaceAndPath("minecraft", "default"));
        for (String action : new String[]{"Left-Click to go forward", "Right-Click to go backward"}) {
            Component actionSource = Component.literal("\uF000").setStyle(Style.EMPTY.withFont(keybind).withColor(0xFFFFFF))
                    .append(Component.literal(" " + action).setStyle(Style.EMPTY.withFont(defaultFont).withColor(0x55FF55)));
            var actionExtracted = TextEmojiUtils.extractTooltip(actionSource);
            String actionTranslation = TranslationManager.getGuiTranslation(actionExtracted.key, currencyScope);
            expect(TranslationLoader.hasCyrillic(actionTranslation), "Currency action is translated");
            Component actionResult = TextEmojiUtils.rebuild(actionTranslation, actionExtracted.icons,
                    actionExtracted.contentStyle);
            expect(styles(actionResult).getFirst().getColor().getValue() == 0xFFFFFF, "Mouse remains white");
            expect(styles(actionResult).getLast().getColor().getValue() == 0x55FF55, "Action remains green");
        }
        expect(GuiScope.recolor("§8- Classic", "§e- Classic", "§8- Классический").equals("§e- Классический"),
                "06.10: a selector row follows the state of the source");
        expect(GuiScope.recolor("§e- Hunter§3 [VIP+]", "§8- Hunter§3 [VIP+]", "§e- Охотник§3 [VIP+]")
                .equals("§8- Охотник§3 [VIP+]"), "06.10: only the changed colour moves");
        expect(GuiScope.recolor("§7- §7Camp", "§7- §fCamp", "§7- §7Лагерь").equals("§7- §fЛагерь"),
                "06.10: same colour twice is told apart by position");
        expect(GuiScope.recolor("§7- §fCamp", "§7- §7Camp", "§6- §rЛагерь").equals("§6- §rЛагерь"),
                "06.10: colours the translator set on purpose stay");
        expect(GuiScope.recolor("§7§7- Row", "§7- Row", "§7- Ряд").equals("§7- Ряд"),
                "06.10: a doubled code is not a state change");
        GuiScope reskin = new GuiScope("test", "Class Reskin", "Облик класса", List.of());
        reskin.putLine("§8- Classic", "§8- Классический", false);
        reskin.putLine("§e- Hunter§3 [VIP+]", "§e- Охотник§3 [VIP+]", false);
        expect(reskin.findTranslation("§e- Classic").equals("§e- Классический")
                && reskin.findTranslation("§8- Classic").equals("§8- Классический")
                && reskin.findTranslation("§8- Hunter§3 [VIP+]").equals("§8- Охотник§3 [VIP+]"),
                "06.10: both states of a selector resolve from one stored line");
        TextEmojiUtils.width = text -> text.getString().length() * 6;
        int[] seen = new int[2];
        int[] states = {0xFFFFFF, 0xAAAAAA};
        for (int i = 0; i < 2; i++) {
            List<Component> english = List.of(Component.literal("Most Recent").setStyle(Style.EMPTY.withColor(states[i])));
            List<Component> russian = List.of(Component.literal("Сначала Новые").setStyle(Style.EMPTY.withColor(states[i])));
            seen[i] = styles(GuiTranslator.widenColumns(english, russian).getFirst()).getLast().getColor().getValue();
        }
        expect(seen[0] == 0xFFFFFF && seen[1] == 0xAAAAAA,
                "06.10: a tooltip that changed only its colours is laid out again, not taken from the last one");
        Component duration = Component.literal("3s ").setStyle(Style.EMPTY.withColor(0xFFFFFF))
                .append(Component.literal("Duration").setStyle(Style.EMPTY.withColor(0xAAAAAA)));
        expect(!GuiTranslator.hasUniformLabelStyle(duration, "s Duration"), "Mixed unit and caption cannot share one style");
        expect(GuiTranslator.hasUniformLabelStyle(duration, "Duration"), "Uniform labels retain the aligned replacement");
        expect(!GuiTranslator.hasUniformLabelStyle(Component.literal("3§fs §7Duration"), "s Duration"),
                "Embedded colors also prevent flattening the label");
        Component emphasis = Component.empty().append(Component.literal("Main ").setStyle(Style.EMPTY.withUnderlined(true)))
                .append(Component.literal("Attack").setStyle(Style.EMPTY));
        expect(!GuiTranslator.hasUniformLabelStyle(emphasis, "Main Attack"), "ChatFormatting differences also prevent flattening");
        TextEmojiUtils.width = text -> {
            int total = 0;
            for (int point : text.getString().codePoints().toArray()) total += point >= 0xD0000 ? point - 0xD0000 : 6;
            return total;
        };
        var space = new FontDescription.Resource(Identifier.fromNamespaceAndPath("minecraft", "space"));
        Component icons = Component.empty()
                .append(Component.literal(new String(Character.toChars(0xD0000 + 2))).setStyle(Style.EMPTY.withFont(space)))
                .append(Component.literal("####################"))
                .append(Component.literal(new String(Character.toChars(0xD0000 + 2))).setStyle(Style.EMPTY.withFont(space)));
        List<Component> narrow = List.of(Component.literal("12345678901234567890 "), icons);
        List<Component> wide = List.of(Component.literal("Очень длинная переведённая строка стата"), icons);
        List<Component> placed = GuiTranslator.widenColumns(narrow, wide);
        int grown = TextEmojiUtils.width.applyAsInt(placed.get(0)) - TextEmojiUtils.width.applyAsInt(narrow.get(0));
        int moved = TextEmojiUtils.width.applyAsInt(placed.get(1)) - TextEmojiUtils.width.applyAsInt(icons);
        expect(grown > 0 && moved == grown / 2,
                "08.10: a row padded on both sides moves with the middle of the tooltip: " + grown + " " + moved);
        String lead16 = new String(Character.toChars(0xD0000 + 16));
        String kern7 = new String(Character.toChars(0xD0000 + 7));
        String kern4 = new String(Character.toChars(0xD0000 + 4));
        String gap40 = new String(Character.toChars(0xD0000 + 40));
        Style spaceStyle = Style.EMPTY.withFont(space);
        Component frameLine = Component.literal("==============================");
        Component craftLvl = Component.empty()
                .append(Component.literal(lead16).setStyle(spaceStyle))
                .append(Component.literal("18 Crafting Level"));
        Component canUse = Component.empty()
                .append(Component.literal(lead16).setStyle(spaceStyle))
                .append(Component.literal("Can be used in recipes for"));
        Component profRow = Component.empty()
                .append(Component.literal(lead16).setStyle(spaceStyle))
                .append(Component.literal("\uE010 Armouring" + kern7 + " \uE011 Alchemism" + kern4));
        Component durRow = Component.empty()
                .append(Component.literal(lead16).setStyle(spaceStyle))
                .append(Component.literal("Durability"))
                .append(Component.literal(gap40).setStyle(spaceStyle))
                .append(Component.literal("-31"));
        Component centeredBadge = Component.empty()
                .append(Component.literal(new String(Character.toChars(0xD0000 + 50))).setStyle(spaceStyle))
                .append(Component.literal("Click To Track"));
        List<Component> ingredientTip = List.of(frameLine, craftLvl, canUse, profRow, durRow, centeredBadge);
        expect(!GuiTranslator.hasPotentialCenterLead(profRow),
                "30.12: ingredient profession row with inner kerning is never treated as centered");
        expect(!GuiTranslator.isGeometricallyCentered(profRow, ingredientTip, TextEmojiUtils.width),
                "30.12: ingredient profession row stays left-aligned");
        expect(!GuiTranslator.isGeometricallyCentered(canUse, ingredientTip, TextEmojiUtils.width),
                "30.12: left-aligned header sharing tooltip margin is not centered");
        expect(GuiTranslator.isGeometricallyCentered(centeredBadge, ingredientTip, TextEmojiUtils.width),
                "30.12: genuinely centered line well inside tooltip margin stays centered");

        var profFont = new FontDescription.Resource(Identifier.fromNamespaceAndPath("minecraft", "profession"));
        var dividerFont = new FontDescription.Resource(Identifier.fromNamespaceAndPath("minecraft", "tooltip/divider"));
        var tileFont = new FontDescription.Resource(Identifier.fromNamespaceAndPath("minecraft", "chat/tile"));
        String sp2 = new String(Character.toChars(0xD0002));
        String sp1 = new String(Character.toChars(0xD0001));
        String sp5 = new String(Character.toChars(0xD0005));
        Component ingL4 = Component.empty().append(Component.literal(sp2).setStyle(spaceStyle)).append(Component.literal("18 Crafting Level"));
        Component ingL5 = Component.empty().append(Component.literal(sp2).setStyle(spaceStyle)).append(Component.literal("Can be used in recipes"));
        Component ingL6 = Component.empty().append(Component.literal(sp2).setStyle(spaceStyle))
                .append(Component.literal(sp1 + "\uE005").setStyle(Style.EMPTY.withFont(profFont)))
                .append(Component.literal(" Armouring  "))
                .append(Component.literal(sp1 + "\uE004").setStyle(Style.EMPTY.withFont(profFont)))
                .append(Component.literal(" Alchem"));
        Component ingL7 = Component.empty().append(Component.literal(sp5).setStyle(spaceStyle))
                .append(Component.literal("====================").setStyle(Style.EMPTY.withFont(dividerFont)));
        Component ingL5Ru = Component.empty().append(Component.literal(sp2).setStyle(spaceStyle)).append(Component.literal("Можно использовать в рецептах:"));
        Component ingL6Ru = Component.empty().append(Component.literal(sp2).setStyle(spaceStyle))
                .append(Component.literal(sp1 + "\uE005").setStyle(Style.EMPTY.withFont(profFont)))
                .append(Component.literal(" Бронное Дело  "))
                .append(Component.literal(sp1 + "\uE004").setStyle(Style.EMPTY.withFont(profFont)))
                .append(Component.literal(" Алхим"));
        List<Component> widenedIng = GuiTranslator.widenColumns(
                List.of(ingL4, ingL5, ingL6, ingL7),
                List.of(ingL4, ingL5Ru, ingL6Ru, ingL7));
        expect(widenedIng.get(2).getString().startsWith(sp2 + sp1 + "\uE005"),
                "31.12: ingredient profession line keeps left edge without centering shift: " + widenedIng.get(2).getString());
        expect(TextEmojiUtils.width.applyAsInt(widenedIng.get(3)) > TextEmojiUtils.width.applyAsInt(ingL7),
                "31.12: tooltip divider stays centered when tooltip widens");

        for (String[] pair : new String[][]{
                {"Pets", "Питомцы"},
                {"Crates", "Ящики"},
                {"Use Items", "Использовать Предметы"},
                {"Wardrobe", "Гардероб"}
        }) {
            Component badged = Component.literal("§7").setStyle(Style.EMPTY.withColor(0xFFFFFF))
                    .append(Component.literal(pair[0]).setStyle(Style.EMPTY.withColor(0xFFAA00).withBold(true)))
                    .append(Component.literal("\uF001").setStyle(Style.EMPTY.withFont(tileFont).withColor(0xFFFFFF)));
            Component[] split = TextEmojiUtils.splitTrailingBanner(badged);
            expect(split != null && split[1].getString().equals("\uF001"),
                    "31.12: NEW! chat/tile badge splits cleanly from " + pair[0]);
            var coreEx = TextEmojiUtils.extractTooltip(split[0]);
            String coreRu = TranslationManager.getGuiTranslation(coreEx.key);
            expect(coreRu.contains(pair[1]), "31.12: core title translates without NEW! badge: " + pair[0] + " -> " + coreRu);
        }
        Component midTile = Component.literal("\uF002").setStyle(Style.EMPTY.withFont(tileFont))
                .append(Component.literal("\uE000").setStyle(Style.EMPTY.withFont(
                        new FontDescription.Resource(Identifier.fromNamespaceAndPath("minecraft", "tooltip/page")))));
        expect(TextEmojiUtils.splitTrailingBanner(midTile) == null,
                "31.12: mid-line chat/tile pager glyph is never split as a trailing badge");
        System.out.println("Tooltip caption style checks passed");
    }

    private static List<Style> styles(Component text) {
        List<Style> result = new ArrayList<>();
        text.visitUnbounded((style, value) -> {
            if (!value.isEmpty()) result.add(style);
            return Optional.empty();
        }, Style.EMPTY);
        return result;
    }

    private static void checkSelector(Component source, String translation, int marker, int caption) {
        var extracted = TextEmojiUtils.extractTooltip(source);
        expect(extracted.contentStyle.getColor().getValue() == caption,
                "Caption inherits effective source color: " + source.getString());
        Component result = TextEmojiUtils.rebuild(translation, extracted.icons, extracted.contentStyle);
        List<Style> values = styles(result);
        expect(values.getFirst().getColor().getValue() == marker, "Marker keeps source color");
        expect(values.getLast().getColor().getValue() == caption, "Caption follows selection state");
    }

    private static void checkWynntilsContentBook() {
        var measure = TextEmojiUtils.width;
        TextEmojiUtils.width = text -> text.getString().length() * 6;
        Style space = Style.EMPTY.withFont(new FontDescription.Resource(Identifier.fromNamespaceAndPath("minecraft", "space")));
        String pad = new String(Character.toChars(0xD000E));
        List<Component> lines = List.of(
                Component.empty().append(Component.literal(pad).setStyle(space))
                        .append(Component.literal("Distance: ").setStyle(Style.EMPTY.withColor(0xAAAAAA)))
                        .append(Component.literal("Far").setStyle(Style.EMPTY.withColor(0xFF5555)))
                        .append(Component.literal(" (1000+ Blocks)").setStyle(Style.EMPTY.withColor(0x555555))),
                Component.empty().append(Component.literal(pad).setStyle(space)).append(Component.literal("Length: Long").setStyle(Style.EMPTY.withColor(0xAAAAAA))),
                Component.empty().append(Component.literal(pad).setStyle(space)).append(Component.literal("Rewards:").setStyle(Style.EMPTY.withColor(0xFF55FF))),
                Component.literal("Currently in progress").setStyle(Style.EMPTY.withColor(0x55FF55)),
                Component.literal("Leaves in the Wind Part III - Currently in progress").setStyle(Style.EMPTY.withColor(0x55FF55)),
                Component.empty().append(Component.literal("✔À").setStyle(Style.EMPTY.withColor(0x55FF55)))
                        .append(Component.literal(" Quest: ").setStyle(Style.EMPTY.withColor(0xAAAAAA)))
                        .append(Component.literal("The Cursed One").setStyle(Style.EMPTY.withColor(0xFFFFFF))),
                Component.empty().append(Component.literal(new String(Character.toChars(0xD0004))).setStyle(space))
                        .append(Component.literal("- ").setStyle(Style.EMPTY.withColor(0xFF55FF)))
                        .append(Component.literal("+24576 Emeralds").setStyle(Style.EMPTY.withColor(0xAAAAAA))),
                Component.empty().append(Component.literal(new String(Character.toChars(0xD001F))).setStyle(space))
                        .append(Component.literal("").setStyle(Style.EMPTY.withFont(new FontDescription.Resource(Identifier.fromNamespaceAndPath("minecraft", "keybind"))).withColor(0xFFFFFF)))
                        .append(Component.literal(" ").setStyle(Style.EMPTY.withColor(0xFFFFFF)))
                        .append(Component.literal("Click To Track").setStyle(Style.EMPTY.withColor(0x29CC96).withBold(true))),
                Component.empty().append(Component.literal("").setStyle(Style.EMPTY.withFont(new FontDescription.Resource(Identifier.fromNamespaceAndPath("minecraft", "keybind"))).withColor(0xFFFFFF)))
                        .append(Component.literal(" Click to view on map").setStyle(Style.EMPTY.withColor(0xFFFF55).withBold(true))),
                Component.empty().append(Component.literal("").setStyle(Style.EMPTY.withFont(new FontDescription.Resource(Identifier.fromNamespaceAndPath("minecraft", "keybind"))).withColor(0xFFFFFF)))
                        .append(Component.literal(" Click to open on the wiki").setStyle(Style.EMPTY.withColor(0xFFAA00).withBold(true))));
        List<net.minecraft.util.FormattedCharSequence> ordered = new ArrayList<>();
        for (Component line : lines) ordered.add(line.getVisualOrderText());
        List<net.minecraft.util.FormattedCharSequence> shown = GuiTranslator.translateOrdered(ordered,
                tooltip -> GuiTranslator.translatePixelTooltip(tooltip, true), null);
        for (int i = 0; i < shown.size(); i++) {
            StringBuilder plain = new StringBuilder();
            shown.get(i).accept((index, style, codePoint) -> {
                plain.appendCodePoint(codePoint);
                return true;
            });
            if (!TranslationLoader.hasCyrillic(plain.toString()))
                throw new AssertionError("17.10: Wynntils content book line stays English: " + plain);
            boolean[] bold = {false};
            shown.get(i).accept((index, style, codePoint) -> {
                if (style.isBold()) bold[0] = true;
                return true;
            });
            int[] lastColor = {-1};
            shown.get(i).accept((index, style, codePoint) -> {
                lastColor[0] = style.getColor() == null ? -1 : style.getColor().getValue();
                return true;
            });
            if (plain.toString().contains("Квест") && lastColor[0] != 0xFFFFFF)
                throw new AssertionError("17.10: quest name lost its white colour: " + Integer.toHexString(lastColor[0]));
            if (plain.toString().contains("Нажмите") && !bold[0])
                throw new AssertionError("17.10: Wynntils click line lost bold: " + plain);
        }
        TextEmojiUtils.width = measure;
    }

    private static void checkCatalogSelector(String title, String caption, int marker, int inactive,
                                             boolean embedded, boolean wholeRow) {
        for (int selected : new int[]{inactive, wholeRow ? 0x55FFFF : 0xFFFFFF, inactive}) {
            String code = selected == 0xFFFFFF ? "§f" : selected == 0x55FFFF ? "§b"
                    : selected == 0x00AAAA ? "§3" : selected == 0x555555 ? "§8" : "§7";
            int bullet = wholeRow ? selected : marker;
            Component row = embedded
                    ? Component.literal("§7").setStyle(Style.EMPTY.withColor(0xAA00AA))
                            .append(Component.literal((wholeRow ? code + "- " : "- " + code) + caption)
                                    .setStyle(Style.EMPTY.withColor(marker)))
                    : Component.literal(marker == 0xFFAA00 ? "§6- " : "- ")
                            .setStyle(Style.EMPTY.withColor(marker))
                            .append(Component.literal(caption).setStyle(Style.EMPTY.withColor(selected)));
            List<Component> translated = GuiTranslator.translatePixelTooltip(List.of(Component.literal(title), row), false);
            expect(TranslationLoader.hasCyrillic(translated.get(1).getString()), "Catalog resolves " + title);
            List<Style> actual = styles(translated.get(1));
            expect(actual.getFirst().getColor().getValue() == bullet, "Catalog marker: " + title);
            expect(actual.getLast().getColor().getValue() == selected, "Catalog selection: " + title);
        }
    }

    private static int colorAt(Component text, int index) {
        int[] position = {0};
        int[] found = {-1};
        text.visitUnbounded((style, part) -> {
            if (index >= position[0] && index < position[0] + part.length() && style.getColor() != null) {
                found[0] = style.getColor().getValue();
            }
            position[0] += part.length();
            return java.util.Optional.empty();
        }, Style.EMPTY);
        return found[0];
    }

    private static void expect(boolean condition, String reason) {
        if (!condition) throw new AssertionError(reason);
    }
}
