package com.WynnRunica;

import java.nio.file.Path;

public final class TranslationCatalogTest {
    public static void main(String[] args) {
        int broken = TranslationLoader.loadAll(Path.of("src/main/resources"));
        check(broken == 0, "all bundled JSON files load, broken: " + broken);
        check(TranslationManager.translations.size() > 28000,
                "quest lines are loaded, got " + TranslationManager.translations.size());
        check(TranslationManager.ambiguousKeys.size() > 100 && TranslationManager.ambiguousKeys.size() < 2000,
                "lines shared by several quests, got " + TranslationManager.ambiguousKeys.size());
        check(TranslationManager.npcTranslations.size() > 1900,
                "NPC names, got " + TranslationManager.npcTranslations.size());

        String line = "<playername>, it's good to see you. Have you been well?";
        check(TranslationLoader.hasCyrillic(TranslationManager.getTranslation(line, false)), "dialogue line");
        check(TranslationManager.hasExactTranslationInContext(line, "The Cursed One", "dialogue"), "dialogue in its quest");
        check(!TranslationManager.getEntryIdInContext(line, "The Cursed One", "dialogue").isEmpty(), "dialogue entry id");

        String objective = TranslationManager.getTranslationInContext(
                "Return to the resistance camp at [-1, 2, -3].", "The Cursed One", "objective");
        check(objective != null && TranslationLoader.hasCyrillic(objective), "objective found by its number template");

        TranslationManager.reloadGuiPatterns();
        check(TranslationManager.getGuiTranslation("(5)").equals("(§f5§7)"), "GUI number template");
        check(TranslationManager.fillTemplate("<num> <pl:минута|минуты|минут>", java.util.List.of("22"))
                .equals("22 минуты"), "plural form");
        ChatMessageCatalog.loadFrom(Path.of("src/main/resources/chat/messages.json"));
        String captured = ChatMessageCatalog.translate("[NewM] has taken control of Roots of Corruption!", noColors("[NewM] has taken control of Roots of Corruption!"));
        check(captured != null && captured.contains("[NewM]") && captured.contains("Roots of Corruption")
                && TranslationLoader.hasCyrillic(captured), "bundled chat catalog loads and translates: " + captured);
        String buff = ChatMessageCatalog.translate("Hanqiru has given you 25% resistance and 8% strength.", noColors("Hanqiru has given you 25% resistance and 8% strength."));
        check(buff != null && buff.contains("Hanqiru") && buff.indexOf("25%") < buff.indexOf("8%")
                && !buff.contains("resistance"), "chat slots keep their values: " + buff);
        String raidText = "prodoed, 2Dwaffles, wudhu, and MrRightieTime finished Nest of the Grootslangs and claimed 2x Aspects, 2048x Emeralds, +10367m Guild Experience, and +330 Seasonal Rating";
        String raid = ChatMessageCatalog.translate(raidText, noColors(raidText));
        check(raid != null && raid.contains("проходят рейд") && raid.contains(" и MrRightieTime")
                && !raid.contains(" and ") && raid.contains("Nest of the Grootslangs") && raid.contains("330"),
                "24.10: a party raid line keeps every name and value and speaks of the whole party: " + raid);
        QuestNameTranslator.setEnabledForTest(false);
        String title = ServerNotificationTranslator.questTitle("§e                           §lMushroom Man");
        check(title == null || title.contains("Mushroom Man"),
                "quest names stay English when questNamesRu is off: " + title);
        QuestNameTranslator.setEnabledForTest(true);
        String ruTitle = ServerNotificationTranslator.questTitle("§e                           §lMushroom Man");
        check(ruTitle != null && ruTitle.contains("Грибной человек"),
                "quest names translate when questNamesRu is on: " + ruTitle);
        QuestNameTranslator.resetForTest();
        check(ServerNotificationTranslator.questTitle("§e§lNot A Real Quest") == null, "other bold lines are left alone");
        check(TranslationManager.statNames.size() > 200, "stat names are loaded from their own file, got " + TranslationManager.statNames.size());
        String[] fire = TranslationManager.statNames.get("Fire Defence");
        check(fire != null && fire[1] != null && !fire[0].contains("  ") && !fire[0].equals(fire[1]),
                "06.10: a stat name has its own form after a number and no stray spaces");
        var pulls = TranslationManager.findGuiLabelTranslation("- 3 Reward Pulls", null);
        var onePull = TranslationManager.findGuiLabelTranslation("- +1 Aspect Pulls", null);
        check(pulls != null && pulls.translation().equals("Пулла Награды")
                && onePull != null && onePull.translation().equals("Аспектный Пулл"),
                "07.10: a stat name after a number takes the form for that number: " + pulls + " / " + onePull);
        String npcQuest = "Random_NPC's";
        int npcLines = TranslationManager.questToKeys.get(npcQuest).size();
        String typed = "maybeyoushouldgoandseethekingbeforeheleavesforthenorthernfrontagain.";
        DialogueTypingMatcher matcher = new DialogueTypingMatcher();
        long started = System.nanoTime();
        for (int length = 1; length <= typed.length(); length++) {
            for (int frame = 0; frame < 5; frame++) {
                matcher.find(typed.substring(0, length), npcQuest, false, TranslationManager.translations,
                        TranslationManager.questTranslations, TranslationManager.questToKeys);
            }
        }
        long millis = (System.nanoTime() - started) / 1_000_000;
        System.out.println("Typing an unknown line among " + npcLines + " Random NPC lines: " + millis + " ms");
        check(millis < 3000, "06.10: typing an untranslated line must not freeze the game, took " + millis + " ms");
        DialogueTypingMatcher sewerMatcher = new DialogueTypingMatcher();
        DialogueTypingMatcher.Result sewerEarly = sewerMatcher.find(
                "ke", "The Sewers of Ragni", "Jenprest", false,
                TranslationManager.translations, TranslationManager.questTranslations, TranslationManager.questToKeys,
                TranslationManager.questSpeakerToKeys, TranslationManager.speakerToKeys, TranslationManager.speakerTranslations);
        check(sewerEarly != null && sewerEarly.translation().contains("Внутри не расслабляйся"),
                "30.12: Sewers of Ragni translates from 2 chars with speaker scoping: " + sewerEarly);
        DialogueTypingMatcher sewerSoldier = new DialogueTypingMatcher();
        DialogueTypingMatcher.Result soldierPreview = sewerSoldier.find(
                "sol", "The Sewers of Ragni", "Jenprest", false,
                TranslationManager.translations, TranslationManager.questTranslations, TranslationManager.questToKeys,
                TranslationManager.questSpeakerToKeys, TranslationManager.speakerToKeys, TranslationManager.speakerTranslations);
        check(soldierPreview != null && soldierPreview.visibleTranslation().startsWith("Сол"),
                "30.12: Soldier! lines preview shared Russian prefix from char 3: " + soldierPreview);
        DialogueTypingMatcher sewerGlobalMatcher = new DialogueTypingMatcher();
        DialogueTypingMatcher.Result sewerGlobal = sewerGlobalMatcher.find(
                "butthat'sjust", null, false,
                TranslationManager.translations, TranslationManager.questTranslations, TranslationManager.questToKeys);
        check(sewerGlobal != null && sewerGlobal.translation().contains("Но это всего лишь история!"),
                "24.12: global typing lookup also translates equivalent variants early: " + sewerGlobal);
        String jenprestLine = TranslationManager.getTranslationInContext(
                "Anyway, I've found the blockage. It's right up ahead.", "The Sewers of Ragni", "dialogue");
        check(jenprestLine != null && jenprestLine.contains("нашла"),
                "24.12: Jenprest uses female gender in The Sewers of Ragni: " + jenprestLine);
        check("§f- §7Ближайший Уровень".equals(TranslationManager.getGuiTranslation("§f- §7Closest Level")),
                "30.12: selected sort option inherits translation from unselected entry");
        check("§f- §7Наименьший Уровень".equals(TranslationManager.getGuiTranslation("§f- §7Lowest Level")),
                "30.12: selected Lowest Level translates properly");
        check("§f- §7Квест".equals(TranslationManager.getGuiTranslation("§f- §7Quest")),
                "30.12: selected filter option translates properly");
        check("§7- §8Больше Музыки для Жилья".equals(TranslationManager.getGuiTranslation("§7- §8More Housing Music")),
                "30.12: unselected housing toggle inherits translation from selected entry");
        try (var files = java.nio.file.Files.walk(Path.of("src/main/resources/gui"))) {
            for (Path file : files.filter(path -> path.toString().endsWith(".json")).toList()) {
                checkCombos(com.google.gson.JsonParser.parseString(java.nio.file.Files.readString(file)), file);
            }
        } catch (java.io.IOException error) {
            throw new AssertionError(error);
        }
        System.out.println("Translation catalog checks passed");
    }

    private static final java.util.regex.Pattern ELEMENT_LABEL = java.util.regex.Pattern.compile(
            "\\((?:§.)*(?:<em>|✦|✤)\\s*(?:§.)*\\s*(Earth|Thunder|Water|Fire|Air|Damage)(?:§.)*:\\s*(?:§.)*\\s*<num>%");

    private static void checkCombos(com.google.gson.JsonElement node, Path file) {
        if (node.isJsonArray()) {
            for (var child : node.getAsJsonArray()) checkCombos(child, file);
            return;
        }
        if (!node.isJsonObject()) return;
        var object = node.getAsJsonObject();
        if (object.has("en") && object.has("ru") && object.get("en").isJsonPrimitive() && object.get("ru").isJsonPrimitive()) {
            String en = object.get("en").getAsString();
            String ru = object.get("ru").getAsString();
            if (en.contains("Click Combo:") && !ru.isBlank()) {
                String want = en.substring(en.lastIndexOf(':') + 1).replaceAll("§.", "")
                        .replace("LEFT", "ЛКМ").replace("RIGHT", "ПКМ").replaceAll("[^ЛПКМF-]", "");
                String got = ru.substring(ru.lastIndexOf(':') + 1).replaceAll("§.", "").replaceAll("[^ЛПКМF-]", "");
                check(want.equals(got), "24.10: combo buttons differ from the original in " + file.getFileName() + ": " + en + " -> " + ru);
            }
            var element = ELEMENT_LABEL.matcher(en);
            if (element.find() && !ru.isBlank()) {
                String expected = switch (element.group(1)) {
                    case "Earth" -> "Земля";
                    case "Thunder" -> "Молния";
                    case "Water" -> "Вода";
                    case "Fire" -> "Огонь";
                    case "Air" -> "Воздух";
                    default -> "Физический";
                };
                check(ru.replaceAll("§.", "").contains(expected + ":"),
                        "24.10: damage breakdown must say " + expected + " in " + file.getFileName() + ": " + ru);
            }
        }
        for (var entry : object.entrySet()) checkCombos(entry.getValue(), file);
    }

    private static void check(boolean condition, String message) {
        if (!condition) throw new AssertionError(message);
    }

    private static String[] noColors(String message) {
        String[] codes = new String[message.length()];
        java.util.Arrays.fill(codes, "");
        return codes;
    }
}
