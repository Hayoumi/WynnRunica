package com.WynnRunica;

import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.FontDescription;
import net.minecraft.network.chat.Style;
import net.minecraft.resources.Identifier;

import java.nio.file.Path;
import java.util.List;

public final class TelemetryPipelineTest {
    public static void main(String[] args) {
        TranslationLoader.loadAll(Path.of("src/main/resources"));

        check("The Qira Hive".equals(QuestNameTranslator.toEnglish("Улей Киры")),
                "Russian quest name converts back to English");
        check("The Qira Hive".equals(QuestNameTranslator.toEnglish("Улей Киры [Ур. 80]")),
                "Level-suffixed Russian quest name converts back to English");
        check("The Secret of Fruma".equals(QuestNameTranslator.toEnglish("The Secret of Fruma")),
                "Unknown English quest name passes through unchanged");

        check("".equals(QuestTracker.sanitizeQuestName("-272, 73, -1588")),
                "Coordinate string is rejected as quest name");
        check("".equals(QuestTracker.sanitizeQuestName("[120, 64, -800]")),
                "Bracketed coordinates are rejected as quest name");
        check("".equals(QuestTracker.sanitizeQuestName("[Lv. 80]")),
                "Level tag alone is rejected as quest name");
        check("".equals(QuestTracker.sanitizeQuestName("[Ур. 80]")),
                "Russian level tag alone is rejected as quest name");
        check("The Qira Hive".equals(QuestTracker.sanitizeQuestName("Улей Киры")),
                "Russian quest name from scoreboard normalizes to English");
        check("The Secret of Fruma".equals(QuestTracker.sanitizeQuestName("The Secret of Fruma")),
                "New English quest name is preserved");

        check(TranslationManager.isKnownQuest("The Qira Hive"),
                "Existing quest is recognized as known");
        check(!TranslationManager.isKnownQuest("The Secret of Fruma"),
                "Brand new quest is recognized as unknown");

        check("".equals(TelemetrySender.questName("-272, 73, -1588 (2h 10m left)")),
                "TelemetrySender.questName rejects coordinate timer strings");
        check("The Qira Hive".equals(TelemetrySender.questName("Улей Киры")),
                "TelemetrySender.questName normalizes Russian quest names");

        Style hudHealth = Style.EMPTY.withFont(new FontDescription.Resource(Identifier.parse("minecraft:hud/health")));
        Style hudGameplay = Style.EMPTY.withFont(new FontDescription.Resource(Identifier.parse("minecraft:hud/gameplay/bar")));
        Style dialogue = Style.EMPTY.withColor(0x55FF55);
        Component mixed = Component.empty()
                .append(Component.literal("\ue001\ue002").setStyle(hudHealth))
                .append(Component.literal("\ue010").setStyle(hudGameplay))
                .append(Component.literal("Hello adventurer!").setStyle(dialogue));
        List<TelemetrySender.Segment> filtered = TelemetrySender.dialogueSegments(mixed);
        check(filtered.size() == 1 && "Hello adventurer!".equals(filtered.getFirst().text()),
                "dialogueSegments strips HUD chrome and keeps dialogue text");

        Component onlyHud = Component.literal("\ue001").setStyle(hudHealth);
        List<TelemetrySender.Segment> fallback = TelemetrySender.dialogueSegments(onlyHud);
        check(fallback.size() == 1, "dialogueSegments falls back when all segments are HUD chrome");

        Style spaceFont = Style.EMPTY.withFont(new FontDescription.Resource(Identifier.parse("minecraft:space")));
        Style keybindFont = Style.EMPTY.withFont(new FontDescription.Resource(Identifier.parse("minecraft:keybind")));
        Component trackBtn = Component.empty()
                .append(Component.literal(new String(Character.toChars(0xD001F))).setStyle(spaceFont))
                .append(Component.literal("\ue000").setStyle(keybindFont))
                .append(Component.literal(" Click To Track"));
        check(GuiTranslator.hasPotentialCenterLead(trackBtn), "Click To Track leading space is detected as potential center");
        Component smallPad = Component.empty()
                .append(Component.literal(new String(Character.toChars(0xD0002))).setStyle(spaceFont))
                .append(Component.literal("77 Crafting Level"));
        check(!GuiTranslator.hasPotentialCenterLead(smallPad), "2px stat padding is not mistaken for centered line");

        System.out.println("TelemetryPipelineTest: all checks passed");
    }

    private static void check(boolean condition, String label) {
        if (!condition) throw new AssertionError(label);
    }
}
