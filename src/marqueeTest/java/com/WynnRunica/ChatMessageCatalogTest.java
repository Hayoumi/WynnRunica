package com.WynnRunica;

import net.minecraft.network.chat.Style;
import net.minecraft.network.chat.Component;

import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.util.Arrays;
import java.util.List;
import java.util.function.ToIntBiFunction;

public final class ChatMessageCatalogTest {
    public static void main(String[] args) throws Exception {
        var file = Files.createTempFile("wynnrunica-chat-", ".json");
        try {
            Files.writeString(file, """
                    {"schemaVersion":2,"domain":"chat-messages","entries":[
                      {"id":"territory","lines":[
                        {"id":"line-001","en":"§b§lTerritory Captured","ru":"§b§lТерритория захвачена"},
                        {"id":"line-002","en":"","ru":""},
                        {"id":"line-003","en":"§7- Captured <territory>","ru":"§7- Захвачено <territory>"},
                        {"id":"line-004","en":"§a<num> Emeralds","ru":"§a<num> изумрудов"}]},
                      {"id":"person","lines":[
                        {"id":"line-001","en":"Hankiro captured a territory","ru":"Hankiro захватил территорию"}]},
                      {"id":"hidden","skip":true,"lines":[
                        {"id":"line-001","en":"<actor> has left the party!","ru":""}]},
                      {"id":"resistance","lines":[
                        {"id":"line-001","en":"<actor> has given you <num>% resistance.","ru":"Вы получили <num>% сопротивления от <actor>."}]},
                      {"id":"crate","lines":[
                        {"id":"line-001","en":"<actor> has gotten a <actor> from their crate! Type /store","ru":"<actor> достаёт из ящика: <actor>! Команда §#FFD750/store"}]},
                      {"id":"bomb","lines":[
                        {"id":"line-001","en":"§7<em><actor> has thrown an","ru":"§7<em><actor> бросает"}]},
                      {"id":"pulls","lines":[
                        {"id":"line-001","en":"[<num> Reward Pulls]","ru":"[<num> попыт<pl:ка|ки|ок> на награду]"}]},
                      {"id":"person-template","lines":[
                        {"id":"line-001","en":"<actor> captured a territory","ru":"<actor> захватил территорию"}]}
                    ]}
                    """, StandardCharsets.UTF_8);
            ChatMessageCatalog.loadFrom(file);
            String source = "§b                   §lTerritory Captured\n \n§7- Captured Abandoned Pass\n§a300 Emeralds";
            String output = translate(source);
            check(output.contains("Территория захвачена"), "styled heading");
            check(output.contains("Abandoned Pass"), "territory variable");
            check(output.contains("300 изумрудов"), "number variable");
            check(output.split("\\n", -1).length == 4, "message layout");
            check(translate("OtherPlayer captured a territory")
                    .equals("OtherPlayer захватил территорию"), "explicit actor slot keeps other player");
            check(translate("Hankiro captured a territory")
                    .equals("Hankiro захватил территорию"), "exact rule wins over actor template");
            check(translate("Nobody has seen this line") == null,
                    "unknown message is reported as unknown");
            check(translate("X has left the party!").equals("X has left the party!"),
                    "a hidden rule keeps the original and still counts as known");
            check(translate("Hanqiru has given you 20% resistance.")
                    .equals("Вы получили 20% сопротивления от Hanqiru."), "slots may change order in the translation");

            String crate = "Hanqiru has gotten a Fire Aura from their crate! Type /store";
            String[] crateCodes = codes(crate, "");
            paint(crateCodes, crate, "Hanqiru", "§#FFFF55");
            paint(crateCodes, crate, " has gotten a ", "§#A0C84B");
            paint(crateCodes, crate, "Fire Aura", "§#DD55FF");
            paint(crateCodes, crate, " from their crate! Type ", "§#A0C84B");
            paint(crateCodes, crate, "/store", "§#FFD750");
            check(ChatMessageCatalog.translate(crate, crateCodes).equals(
                    "§#A0C84B§#FFFF55Hanqiru§#A0C84B достаёт из ящика: §#DD55FFFire Aura§#A0C84B! Команда §#FFD750/store"),
                    "02.10: names and items keep the colours of the original, plain words take the colour of plain words");

            String bomb = "§7<em>Marzzuca_ has thrown an";
            String[] bombCodes = codes(bomb, "§#AAAAAA");
            paint(bombCodes, bomb, "Marzzuca_", "§#FFD750");
            check(ChatMessageCatalog.translate(bomb, bombCodes).equals("§7<em>§#AAAAAA§#FFD750Marzzuca_§#AAAAAA бросает"),
                    "the colour goes after the icon the line starts with");

            check(translate("[+3 Reward Pulls]").equals("[+3 попытки на награду]")
                    && translate("[+21 Reward Pulls]").equals("[+21 попытка на награду]")
                    && translate("[+5 Reward Pulls]").equals("[+5 попыток на награду]"),
                    "02.10: the word after a number takes the Russian form for that number");

            List<String> names = List.of("Hanqiru", "99os", "Al");
            check(ServerNotificationTranslator.chatSaveKey("Hanqiru set XP Seeking bonus to level 9 on Detlas", names)
                    .equals("<actor> set XP Seeking bonus to level <num> on Detlas"), "own name and numbers become slots");
            check(ServerNotificationTranslator.chatSaveKey("99os and Hanqiruu met Al", names)
                    .equals("<actor> and Hanqiruu met Al"), "only whole names of three letters or more");

            var segments = List.of(new TelemetrySender.Segment("Header\nBody", "#55ffff", "minecraft:default",
                    true, false, false, false, false, false));
            var body = ServerNotificationTranslator.splitSegments(segments, 1);
            check(body.size() == 1 && body.getFirst().text().equals("Body")
                    && body.getFirst().bold() && body.getFirst().color().equals("#55ffff"),
                    "multiline capture retains style and order");

            Style red = Style.EMPTY.withColor(0xFF5555);
            Component wrapped = Component.empty()
                    .append(Component.literal(" ").setStyle(red))
                    .append(Component.literal("Hanqiru set XP Seeking bonus to level 9 on Roots\n").setStyle(red))
                    .append(Component.literal(" ").setStyle(red))
                    .append(Component.literal("of Corruption").setStyle(red));
            ChatReflow.Parts parts = ChatReflow.split(wrapped);
            check(parts.body().getString().equals("Hanqiru set XP Seeking bonus to level 9 on Roots of Corruption"),
                    "server line wrap is glued back into one line");
            check(parts.firstPrefix().getString().equals(" ") && parts.nextPrefix().getString().equals(" "),
                    "both markers are kept apart from the text");

            Component spaced = Component.empty()
                    .append(Component.literal(" ").setStyle(red))
                    .append(Component.literal("Watch the trailers at \n").setStyle(red))
                    .append(Component.literal(" ").setStyle(red))
                    .append(Component.literal("wynn.gg/youtube").setStyle(red));
            check(ChatReflow.split(spaced).body().getString().equals("Watch the trailers at wynn.gg/youtube"),
                    "02.10: a line that ends with a space is glued with one space, not two");

            ChatReflow.Parts single =ChatReflow.split(Component.literal("You are already in this area"));
            check(single.nextPrefix() == null && single.body().getString().equals("You are already in this area"),
                    "a plain line is one paragraph without markers");
            check(ChatReflow.split(Component.literal("Territory Captured\n\n- Captured Detlas")) == null,
                    "a block without markers stays line by line");

            Component ru = Component.literal("Эта территория на перезарядке! Пожалуйста, подождите 49 секунд прежде чем атаковать.")
                    .setStyle(red);
            ToIntBiFunction<String, Style> six = (text, style) -> text.codePointCount(0, text.length()) * 6;
            String[] flowed = ChatReflow.join(parts, ru, 240, six).getString().split("\n");
            check(flowed.length >= 3 && flowed[0].startsWith(" "), "first line keeps its icon");
            check(Arrays.stream(flowed).skip(1).allMatch(line -> line.startsWith(" ")),
                    "every continuation line gets the marker");
            check(Arrays.stream(flowed).allMatch(line -> line.length() * 6 <= 240), "every line fits");
            check(String.join(" ", Arrays.stream(flowed).map(line -> line.substring(2)).toList()).equals(ru.getString()),
                    "no word is lost or split");
            check(ChatReflow.join(parts, ru, 1000, six).getString().equals(" " + ru.getString()),
                    "a translation that fits stays on one line");
            Component title = Component.literal(" ".repeat(34) + "Level Up!\n" + " ".repeat(12) + "- Reward");
            Component titleRu = Component.literal(" ".repeat(34) + "Новый уровень!\n" + " ".repeat(12) + "- Награда");
            ToIntBiFunction<String, Style> cell = (text, style) -> {
                int total = 0;
                for (int i = 0; i < text.length(); ) {
                    int codePoint = text.codePointAt(i);
                    i += Character.charCount(codePoint);
                    if (codePoint >= 0xC0000 && codePoint <= 0xDFFFF) total += codePoint - 0xD0000;
                    else total += codePoint == ' ' ? 4 : 6;
                }
                return total;
            };
            String[] centered = ChatReflow.recenter(titleRu, title, cell).getString().split("\n");
            check(cell.applyAsInt(centered[0], Style.EMPTY) - cell.applyAsInt("Новый уровень!", Style.EMPTY) / 2
                    == 136 + cell.applyAsInt("Level Up!", Style.EMPTY) / 2,
                    "02.10: a centred line keeps its middle when the translation is longer");
            check(centered[1].equals(" ".repeat(12) + "- Награда"), "an indented list line is not moved");
            ChatCardLayoutTest.run();
            checkPlaytestChatCatalog();
            System.out.println("Independent chat catalog checks passed");
        } finally {
            Files.deleteIfExists(file);
        }
    }

    private static void checkPlaytestChatCatalog() {
        TranslationLoader.loadAll(java.nio.file.Path.of("src/main/resources"));
        ChatMessageCatalog.loadFrom(java.nio.file.Path.of("src/main/resources/chat/messages.json"));

        Component malticCoast = Component.literal("           §7Area Discovered: §fMaltic Coast§d (+50 XP)");
        var mcEx = TextEmojiUtils.extract(malticCoast);
        String mcRu = ChatMessageCatalog.translate(mcEx.key, ServerNotificationTranslator.colorCodes(mcEx.styles));
        check(mcRu != null && mcRu.contains("Область открыта:") && mcRu.contains("Побережье Малтика") && mcRu.contains("+50 опыта"),
                "30.12: Area Discovered Maltic Coast -> " + mcRu);

        Component maltic = Component.literal("              §6Area Discovered: §eMaltic§d (+80 XP)");
        var mEx = TextEmojiUtils.extract(maltic);
        String mRu = ChatMessageCatalog.translate(mEx.key, ServerNotificationTranslator.colorCodes(mEx.styles));
        check(mRu != null && mRu.contains("Область открыта:") && mRu.contains("Малтик") && mRu.contains("+80 опыта"),
                "30.12: Area Discovered Maltic -> " + mRu);

        var spriteFont = new net.minecraft.network.chat.FontDescription.Resource(
                net.minecraft.resources.Identifier.fromNamespaceAndPath("minecraft", "tooltip/attribute/sprite"));
        var spaceFont = new net.minecraft.network.chat.FontDescription.Resource(
                net.minecraft.resources.Identifier.fromNamespaceAndPath("minecraft", "space"));
        Component cave = Component.empty()
                .append(Component.literal(" \n§2                       [Cave Completed]\n§e                     §lTidepool Terrace\n \n§d           - Rewards:\n§d           - §7+13 Experience Points\n§d           - §7+1 "))
                .append(Component.literal("\uE008").setStyle(Style.EMPTY.withFont(spriteFont).withColor(0xFFFFFF)))
                .append(Component.literal(new String(Character.toChars(0xD0002))).setStyle(Style.EMPTY.withFont(spaceFont).withColor(0xFFFFFF)))
                .append(Component.literal("Shark Tooth").setStyle(Style.EMPTY.withColor(0xFFFF55)))
                .append(Component.literal("\n"));
        var caveEx = TextEmojiUtils.extract(cave);
        String caveRu = ChatMessageCatalog.translate(caveEx.key, ServerNotificationTranslator.colorCodes(caveEx.styles));
        check(caveRu != null && caveRu.contains("[Пещера Пройдена]")
                        && caveRu.contains("Терраса Приливных Заводей")
                        && caveRu.contains("- Награды:")
                        && caveRu.contains("+13 Очков Опыта")
                        && caveRu.contains("Shark Tooth"),
                "30.12: 8-line Cave Completed translates banner/cave/rewards and keeps item name -> " + caveRu);
        Component caveRebuilt = TextEmojiUtils.rebuildChat(caveRu, caveEx.icons, Style.EMPTY, caveEx.key);
        check(caveRebuilt.getString().contains("\uE008") && caveRebuilt.getString().contains("Shark Tooth"),
                "30.12: Cave Completed preserves reward icon and item name: " + caveRebuilt.getString());
        boolean[] sharkYellow = {false};
        caveRebuilt.visitUnbounded((st, val) -> {
            if (val.contains("Shark Tooth") && st.getColor() != null && (st.getColor().getValue() & 0xFFFFFF) == 0xFFFF55) {
                sharkYellow[0] = true;
            }
            return java.util.Optional.empty();
        }, Style.EMPTY);
        check(sharkYellow[0], "30.12: Untouched reward item keeps its original yellow color");

        Style linkStyle = Style.EMPTY.withColor(0x5198FC).withUnderlined(true)
                .withClickEvent(new net.minecraft.network.chat.ClickEvent.OpenUrl(java.net.URI.create("https://wynncraft.com/store")));
        Component festival = Component.empty()
                .append(Component.literal(" ").setStyle(Style.EMPTY.withColor(0xA0AEC0)))
                .append(Component.literal("Festival of the Blizzard:").setStyle(Style.EMPTY.withColor(0x43CCE8).withBold(true)))
                .append(Component.literal(" Purchase Blizzard Crates on\n").setStyle(Style.EMPTY.withColor(0xABE0EB)))
                .append(Component.literal(" ").setStyle(Style.EMPTY.withColor(0xA0AEC0)))
                .append(Component.literal("our store at ").setStyle(Style.EMPTY.withColor(0xABE0EB)))
                .append(Component.literal("wynncraft.com/store!").setStyle(linkStyle))
                .append(Component.literal(" The festival closes its\n").setStyle(Style.EMPTY.withColor(0xABE0EB)))
                .append(Component.literal(" ").setStyle(Style.EMPTY.withColor(0xA0AEC0)))
                .append(Component.literal("doors in 5 days.").setStyle(Style.EMPTY.withColor(0x43CCE8)));
        ChatReflow.Parts fParts = ChatReflow.split(festival);
        check(fParts != null, "30.12: Festival announcement splits cleanly");
        var fEx = TextEmojiUtils.extract(fParts.body());
        String fRu = ChatMessageCatalog.translate(fEx.key, ServerNotificationTranslator.colorCodes(fEx.styles));
        check(fRu != null && fRu.contains("Фестиваль Метели:") && fRu.contains("Ящики Метели") && fRu.contains("5 дней"),
                "30.12: Festival crates announcement translates -> " + fRu);
        Component fRebuilt = TextEmojiUtils.rebuildChat(fRu, fEx.icons, Style.EMPTY, fEx.key);
        Component fLinked = ServerNotificationTranslator.restoreLinks(fRebuilt, fParts.body());
        check(fLinked != null, "30.12: Festival announcement preserves store URL click event");

        String fDaily = translate("Festival of the Blizzard: Complete daily and weekly objectives to gain Blizzard Crates for free! The festival closes its doors in 5 days.");
        check(fDaily != null && fDaily.contains("ежедневные и еженедельные задания") && fDaily.contains("5 дней"),
                "30.12: Festival daily objectives announcement translates -> " + fDaily);

        String scribing = translate("§4[!] Congratulations to YoundOldMan for reaching level 100 in Ⓔ Scribing!");
        check(scribing != null && scribing.contains("Поздравляем") && scribing.contains("YoundOldMan") && scribing.contains("Ⓔ Писарство"),
                "30.12: Profession level congratulations translates -> " + scribing);
        String combat = translate("§4[!] Congratulations to Oberlon for reaching combat level 120!");
        check(combat != null && combat.contains("Поздравляем") && combat.contains("Oberlon") && combat.contains("120-го боевого уровня"),
                "30.12: Combat level congratulations translates -> " + combat);

        String storeThank = translate("§7<em>Thank you for your purchase!");
        check(storeThank != null && storeThank.contains("Спасибо за покупку!") && !storeThank.contains("Поблагодарить"),
                "31.12: Store purchase thank you must not match bomb Thank <actor> -> " + storeThank);
        String bombThank = translate("§7<em>Thank Shiiu");
        check(bombThank != null && bombThank.contains("Поблагодарить Shiiu"),
                "31.12: Bomb Thank <actor> still matches real player name -> " + bombThank);
        String unknownThank = translate("§7<em>Thank you for something completely new!");
        check(unknownThank == null,
                "31.12: Thank <actor> must not swallow arbitrary English phrases -> " + unknownThank);
        String supportLine = translate("§7<em>Your continuous support is what keeps Wynncraft alive");
        check(supportLine != null && supportLine.contains("помогает Wynncraft жить") && !supportLine.contains("поддержка поддерживает"),
                "31.12: Store support line has no tautology -> " + supportLine);
    }

    private static String translate(String message) {
        return ChatMessageCatalog.translate(message, codes(message, ""));
    }

    private static String[] codes(String message, String code) {
        String[] codes = new String[message.length()];
        Arrays.fill(codes, code);
        return codes;
    }

    private static void paint(String[] codes, String message, String part, String code) {
        int start = message.indexOf(part);
        Arrays.fill(codes, start, start + part.length(), code);
    }

    private static void check(boolean condition, String label) {
        if (!condition) throw new AssertionError(label);
    }
}
