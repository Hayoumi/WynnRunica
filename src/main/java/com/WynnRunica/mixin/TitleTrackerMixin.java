package com.WynnRunica.mixin;

import com.WynnRunica.*;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Hud;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.FontDescription;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.network.chat.Style;
import net.minecraft.network.chat.TextColor;
import net.minecraft.resources.Identifier;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.ModifyVariable;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import static com.WynnRunica.TextUtils.extractCleanText;

@Mixin(Hud.class)
public class TitleTrackerMixin {

    @ModifyVariable(method = "setTitle", at = @At("HEAD"), argsOnly = true)
    private Component wr$title(Component title) {
        return com.WynnRunica.GuiTranslator.translateTitle(title);
    }

    @ModifyVariable(method = "setSubtitle", at = @At("HEAD"), argsOnly = true)
    private Component wr$subtitle(Component subtitle) {
        return com.WynnRunica.GuiTranslator.translateTitle(subtitle);
    }

    @Inject(method = "extractOverlayMessage", at = @At("HEAD"))
    private void animateChoices(CallbackInfo ci) {
        ChoiceTicker.renderFrame();
    }

    private static final int MAX_WIDTH = 234;
    private static final int PORTRAIT_OFFSET = 24;
    private static final char SPECIAL_CHAR = '\uDAFF';
    private static final char ZERO_WIDTH_CHAR = '\uE000';
    private static final Style[] BODY_STYLES = new Style[5];
    private static boolean isModifying;
    private static String lastCleanKey = "";
    private static int consecutiveCount;

    static {
        for (int i = 0; i < BODY_STYLES.length; i++) {
            BODY_STYLES[i] = Style.EMPTY.withFont(new FontDescription.Resource(
                    Identifier.fromNamespaceAndPath("minecraft", "hud/dialogue/text/wynncraft/body_" + i)));
        }
    }

    @Inject(method = "setOverlayMessage", at = @At("HEAD"), cancellable = true)
    private void onSetOverlay(Component message, boolean tinted, CallbackInfo ci) {
        if (!Config.isTranslationEnabled() || isModifying || message == null) return;

        try {
            MutableComponent copy = message.copy();
            DialogueParts parts = DialogueParts.read(copy);
            boolean dialogueOverlay = parts.speakerIndex() != -1
                    || parts.hasPortrait()
                    || !parts.choices().isEmpty();
            DialogueInstantReveal.observe(message, !parts.choices().isEmpty(), dialogueOverlay);
            String key = parts.key();
            if (key.isEmpty() && dialogueOverlay) {
                key = fallbackDialogueKey(message);
            }
            if (key.isEmpty() && parts.choices().isEmpty()) {
                TranslationManager.resetTypingTranslation();
                ChoiceFrameStitcher.onDialogueChange("");
                ChoiceTicker.reset();
                return;
            }
            if (parts.choices().isEmpty()) {
                ChoiceFrameStitcher.onDialogueChange("");
                ChoiceTicker.reset();
            }

            boolean stabilized = stabilize(key);
            String playerName = Minecraft.getInstance().getUser().getName();
            String lookupKey = key.replace(playerName, "<playername>");
            QuestTracker.QuestInfo trackedQuest = QuestTracker.detect();
            String questContext = !trackedQuest.name().isEmpty()
                    ? trackedQuest.name() : TranslationManager.getCurrentQuest();
            boolean exactTranslation = questContext != null && !questContext.isBlank()
                    ? TranslationManager.hasExactTranslationInContext(lookupKey, questContext, "dialogue")
                    : TranslationManager.hasExactTranslation(lookupKey);
            if (exactTranslation) TranslationManager.observeExactDialogue(lookupKey);
            DialogueTypingMatcher.Result typing = exactTranslation ? null
                    : TranslationManager.getTypingTranslation(lookupKey, parts.speaker(), stabilized);
            if (dialogueOverlay) {
                if (exactTranslation || typing != null)
                    DialogueInstantReveal.expect(exactTranslation ? lookupKey : typing.source());
                else DialogueInstantReveal.expectFromCatalog(lookupKey);
            }
            String translation = exactTranslation
                    ? (questContext != null && !questContext.isBlank()
                        ? TranslationManager.getTranslationInContext(lookupKey, questContext, "dialogue")
                        : TranslationManager.getTranslation(lookupKey, stabilized))
                    : typing != null ? typing.visibleTranslation() : lookupKey;

            if (Config.isEnabled("Отправка строк")) {
                boolean completeDialogue = (dialogueOverlay
                        && DialogueInstantReveal.isComplete(message, !parts.choices().isEmpty()))
                        || (!dialogueOverlay && !parts.text().isEmpty() && stabilized);
                TelemetrySender.observeDialogue(lookupKey, exactTranslation ? translation : "",
                        parts.speaker(), questContext, trackedQuest.stage(), message,
                        completeDialogue);
            }
            if (stabilized) {
                String quest = questContext;
                UntranslatedLogger.logDialogue(lookupKey, parts.speaker(), false,
                        quest, message);
            }

            boolean modified = false;
            if (Config.isEnabled("Диалоги") && !translation.equals(lookupKey)) {
                String visibleTranslation = translation.replace("<playername>", playerName);
                String layoutTranslation = (typing != null ? typing.translation() : translation)
                        .replace("<playername>", playerName);
                modified = replaceBody(message, copy, parts,
                        visibleTranslation, layoutTranslation);
            }
            if (Config.isEnabled("Диалоги")) {
                modified |= replaceChoices(message, parts, playerName, stabilized);
                modified |= replaceControls(copy);
            }
            if (Config.isEnabled("Имена NPC")) {
                modified |= replaceSpeaker(copy, parts);
            }
            if (!modified) {
                if (parts.choices().isEmpty()) {
                    ChoiceTicker.reset();
                }
                return;
            }

            isModifying = true;
            try {
                ChoiceTicker.setActiveOverlay(copy);
                ((Hud) (Object) this).setOverlayMessage(copy, tinted);
            } finally {
                isModifying = false;
            }
            ci.cancel();
        } catch (Exception error) {
            isModifying = false;
            error.printStackTrace();
        }
    }

    private static boolean replaceControls(MutableComponent message) {
        boolean changed = false;
        for (int i = 0; i < message.getSiblings().size(); i++) {
            Component source = message.getSiblings().get(i);
            if (!fontId(source).equals("minecraft:hud/dialogue/text/control")) continue;
            MutableComponent replacement = Component.empty();
            boolean[] translated = {false};
            source.visitUnbounded((style, value) -> {
                String result = value.replace("to continue", "продолжить")
                        .replace("to choose option", "выбрать ответ")
                        .replace("to confirm", "подтвердить");
                translated[0] |= !result.equals(value);
                replacement.append(Component.literal(result).setStyle(style));
                return java.util.Optional.empty();
            }, Style.EMPTY);
            if (!translated[0]) continue;
            int difference = width(source) - width(replacement);
            if (difference != 0) {
                replacement.append(Component.literal(new String(Character.toChars(0xD0000 + difference)))
                        .setStyle(Style.EMPTY.withFont(new FontDescription.Resource(
                                Identifier.fromNamespaceAndPath("minecraft", "space")))));
            }
            message.getSiblings().set(i, replacement);
            changed = true;
        }
        return changed;
    }

    private static boolean replaceBody(Component original, MutableComponent copy, DialogueParts parts,
                                       String translation, String layoutTranslation) {
        if (parts.textIndices().isEmpty()) return false;

        boolean bold = parts.text().stream().allMatch(text -> text.getStyle().isBold());
        Style baseStyle = bold ? BODY_STYLES[0].withBold(true) : BODY_STYLES[0];
        TextColor color = parts.text().isEmpty() ? null
                : parts.text().getFirst().getStyle().getColor();
        if (color != null && parts.text().stream()
                .allMatch(text -> color.equals(text.getStyle().getColor()))) {
            baseStyle = baseStyle.withColor(color);
        }
        Component rebuilt = TextEmojiUtils.rebuildDialogue(
                translation, parts.icons(), baseStyle);
        int wrapWidth = parts.hasPortrait() ? MAX_WIDTH - PORTRAIT_OFFSET : MAX_WIDTH;
        Component layout = translation.equals(layoutTranslation) ? rebuilt
                : TextEmojiUtils.rebuildDialogue(layoutTranslation, parts.icons(), baseStyle);
        List<MutableComponent> lines = wrapWithStableLayout(rebuilt, layout, wrapWidth);
        if (lines.isEmpty()) return false;
        lines = mergeOverflow(lines);

        boolean singleSibling = parts.text().size() == 1;
        MutableComponent replacement = Component.literal("");
        int firstText = parts.textIndices().getFirst();
        int indent = 0;
        for (int index : parts.bodyIndices()) {
            if (index >= firstText) break;
            Component component = parts.siblings().get(index);
            String raw = component.getString();
            if (isBodyTextFont(fontId(component))
                    && extractCleanText(raw).trim().isEmpty()) {
                replacement.append(component.copy());
                if (!raw.isEmpty() && raw.chars().allMatch(character -> character == ' ')) {
                    indent += width(component);
                }
            }
        }

        String firstRaw = parts.text().getFirst().getString();
        int lead = TextEmojiUtils.dialogueLeadEnd(firstRaw);
        if (lead > 0) replacement.append(Component.literal(firstRaw.substring(0, lead)).setStyle(BODY_STYLES[0]));

        if (isCenteredHint(parts)) {
            List<MutableComponent> fullLines = new ArrayList<>();
            for (MutableComponent line : TextEmojiUtils.wrap(layout, wrapWidth)) {
                if (!line.getString().isEmpty()) fullLines.add(line);
            }
            fullLines = mergeOverflow(fullLines);
            for (int i = 0; i < lines.size(); i++) {
                MutableComponent line = moveToLine(lines.get(i), i);
                int fullWidth = width(line);
                if (i < fullLines.size()) fullWidth = width(moveToLine(fullLines.get(i), i));
                int shift = (MAX_WIDTH - 1 - fullWidth) / 2;
                compensate(replacement, shift, BODY_STYLES[i]);
                if (i + 1 < lines.size()) resetWidth(line, shift);
                replacement.append(line);
            }
        } else if (singleSibling) {
            for (int i = 0; i < lines.size(); i++) {
                MutableComponent line = moveToLine(lines.get(i), i);
                resetWidth(line, i == 0 ? indent : 0);
                replacement.append(line);
            }
            compensate(replacement,
                    width(parts.text().getFirst()) - width(replacement), BODY_STYLES[0]);

        } else {
            for (int i = 0; i < lines.size(); i++) {
                MutableComponent line = moveToLine(lines.get(i), i);
                if (i + 1 < lines.size()) resetWidth(line, i == 0 ? indent : 0);
                replacement.append(line);
            }
        }

        int first = parts.bodyIndices().getFirst();
        int originalWidth = width(original);
        copy.getSiblings().set(first, replacement);
        for (int index : parts.bodyIndices()) {
            if (index != first) copy.getSiblings().set(index, Component.literal(""));
        }
        compensate(replacement, originalWidth - width(copy), BODY_STYLES[0]);
        copy.getSiblings().set(first, replacement);
        return true;
    }

    private static boolean isCenteredHint(DialogueParts parts) {
        if (parts.speakerIndex() != -1 || parts.hasPortrait()) return false;
        return TextEmojiUtils.dialogueCentered(parts.text().getFirst().getString());
    }

    private static List<MutableComponent> wrapWithStableLayout(Component visible, Component layout, int width) {
        String visibleString = visible.getString();
        String layoutString = layout.getString();
        if (!layoutString.startsWith(visibleString)) {
            return TextEmojiUtils.wrap(visible, width);
        }

        List<MutableComponent> layoutLines = TextEmojiUtils.wrap(layout, width);
        List<MutableComponent> result = new ArrayList<>();
        int visibleEnd = visibleString.length();
        int searchFrom = 0;

        for (MutableComponent line : layoutLines) {
            String lineString = line.getString();
            if (lineString.isEmpty()) continue;
            int start = layoutString.indexOf(lineString, searchFrom);
            if (start < 0) return TextEmojiUtils.wrap(visible, width);

            int shown = Math.min(lineString.length(), Math.max(0, visibleEnd - start));
            if (shown > 0) result.add(takePrefix(line, shown));
            searchFrom = start + lineString.length();
            if (visibleEnd <= searchFrom) break;
        }

        return result.isEmpty() ? TextEmojiUtils.wrap(visible, width) : result;
    }

    private static MutableComponent takePrefix(Component source, int length) {
        MutableComponent result = Component.literal("");
        int[] remaining = {length};
        source.visitUnbounded((style, value) -> {
            if (remaining[0] <= 0) return java.util.Optional.of(true);
            int end = Math.min(value.length(), remaining[0]);
            if (end > 0 && end < value.length()
                    && Character.isHighSurrogate(value.charAt(end - 1))) {
                end--;
            }
            if (end > 0) {
                result.append(Component.literal(value.substring(0, end)).setStyle(style));
                remaining[0] -= end;
            }
            return remaining[0] <= 0
                    ? java.util.Optional.of(true) : java.util.Optional.empty();
        }, Style.EMPTY);
        return result;
    }

    private static boolean replaceChoices(Component originalMessage, DialogueParts parts,
                                          String playerName, boolean stabilized) {
        boolean modified = false;
        List<Component> siblings = parts.siblings();
        int choiceIndex = 0;
        String choiceSetKey = parts.key();
        ChoiceTicker.beginChoices(choiceSetKey);
        for (List<Integer> group : parts.choices().values()) {
            choiceIndex++;
            StringBuilder source = new StringBuilder();
            for (int index : group) {
                source.append(extractCleanText(siblings.get(index).getString()));
            }

            String original = source.toString().trim();
            if (original.isEmpty()) continue;
            ChoiceTicker.ChoiceParts choiceParts = ChoiceTicker.extractParts(siblings, group, TitleTrackerMixin::width);
            String originalKey = original.replace(playerName, "<playername>");
            QuestTracker.QuestInfo qInfo = QuestTracker.detect();
            String quest = !qInfo.name().isEmpty() ? qInfo.name() : TranslationManager.getCurrentQuest();
            if (stabilized) {
                ChoiceFrameStitcher.observe(choiceSetKey, choiceIndex, originalKey,
                        parts.speaker(), quest, qInfo.stage(), originalMessage, choiceParts.visibleWidth());
            }

            String fullRu = ChoiceTranslator.findFullTranslation(originalKey, quest);
            if (fullRu == null) continue;

            int first = group.getFirst();
            List<Component> icons = new ArrayList<>();
            for (int index : group) icons.addAll(TextEmojiUtils.extract(siblings.get(index)).icons);
            MutableComponent replacement = ChoiceTicker.getOrUpdateSlot(
                    choiceIndex, fullRu, choiceParts, first, playerName, icons);
            siblings.set(first, replacement);
            for (int i = 1; i < group.size(); i++) {
                siblings.set(group.get(i), Component.literal(""));
            }
            modified = true;
        }
        ChoiceTicker.endChoices();
        return modified;
    }

    private static boolean replaceSpeaker(MutableComponent copy, DialogueParts parts) {
        if (parts.speakerIndex() == -1 || parts.speaker().isEmpty()) return false;
        String translation = TranslationManager.npcTranslations.get(parts.speaker());
        if (translation == null) return false;

        Component originalSibling = copy.getSiblings().get(parts.speakerIndex());
        String speaker = parts.speaker();
        MutableComponent replacement = Component.literal("");
        Style spacerStyle = BODY_STYLES[0].withBold(false);
        boolean[] replaced = {false};
        originalSibling.visitUnbounded((style, value) -> {
            int at = replaced[0] ? -1 : value.indexOf(speaker);
            if (at < 0) {
                replacement.append(Component.literal(value).setStyle(style));
                return java.util.Optional.empty();
            }
            replaced[0] = true;
            Component name = Component.literal(translation).setStyle(style);
            int diff = width(Component.literal(speaker).setStyle(style)) - width(name);
            replacement.append(Component.literal(value.substring(0, at)).setStyle(style));
            compensate(replacement, diff / 2, spacerStyle);
            replacement.append(name);
            compensate(replacement, diff - diff / 2, spacerStyle);
            replacement.append(Component.literal(value.substring(at + speaker.length())).setStyle(style));
            return java.util.Optional.empty();
        }, Style.EMPTY);
        if (!replaced[0]) return false;

        copy.getSiblings().set(parts.speakerIndex(), replacement);
        return true;
    }

    private static List<MutableComponent> mergeOverflow(List<MutableComponent> source) {
        if (source.size() <= BODY_STYLES.length) return source;
        ArrayList<MutableComponent> result = new ArrayList<>(source.subList(0, BODY_STYLES.length));
        MutableComponent tail = result.getLast();
        for (int i = BODY_STYLES.length; i < source.size(); i++) {
            tail.append(Component.literal(" ").setStyle(BODY_STYLES[0])).append(source.get(i));
        }
        return result;
    }

    private static MutableComponent moveToLine(Component source, int line) {
        MutableComponent result = Component.literal("").setStyle(BODY_STYLES[line]);
        source.visitUnbounded((style, value) -> {
            result.append(Component.literal(value).setStyle(moveBodyFont(style, line)));
            return java.util.Optional.empty();
        }, Style.EMPTY);
        return result;
    }

    private static Style moveBodyFont(Style style, int line) {
        FontDescription source = style.getFont();
        if (!(source instanceof FontDescription.Resource font)) return style;
        String id = font.id().toString();
        if (!isBodyTextFont(id) && !isBodyIconFont(id)) return style;
        String path = font.id().getPath();
        return style.withFont(new FontDescription.Resource(Identifier.fromNamespaceAndPath(
                font.id().getNamespace(), path.substring(0, path.length() - 1) + line)));
    }

    private static void resetWidth(MutableComponent text, int extra) {
        compensate(text, -width(text) - extra, text.getStyle().withBold(false));
    }

    private static void compensate(MutableComponent text, int pixels, Style style) {
        if (pixels == 0) return;
        if (pixels < 0) {
            text.append(Component.literal("" + SPECIAL_CHAR
                    + (char) (ZERO_WIDTH_CHAR + pixels)).setStyle(style));
            return;
        }
        int spaces = (pixels + 3) / 4;
        int modulo = pixels % 4;
        StringBuilder value = new StringBuilder(" ".repeat(spaces));
        if (modulo != 0) {
            value.append(SPECIAL_CHAR).append((char) (ZERO_WIDTH_CHAR - (4 - modulo)));
        }
        text.append(Component.literal(value.toString()).setStyle(style));
    }

    private static int width(Component text) {
        return Minecraft.getInstance().font.width(text);
    }

    private static boolean stabilize(String key) {
        String clean = key.replace(" ", "").toLowerCase();
        if (clean.equals(lastCleanKey)) {
            consecutiveCount++;
        } else {
            lastCleanKey = clean;
            consecutiveCount = 1;
        }
        return consecutiveCount >= 5;
    }

    private static String fontId(Component text) {
        return fontId(text.getStyle());
    }

    private static String fontId(Style style) {
        FontDescription source = style.getFont();
        return source instanceof FontDescription.Resource font ? font.id().toString() : "";
    }

    private static boolean isBodyTextFont(String font) {
        return font.startsWith("minecraft:hud/dialogue/text/wynncraft/body_")
                && hasLineSuffix(font, 5);
    }

    private static boolean isBodyIconFont(String font) {
        return (font.startsWith("minecraft:hud/dialogue/text/common/body_")
                || font.startsWith("minecraft:hud/dialogue/text/merchant/body_")
                || font.startsWith("minecraft:hud/dialogue/text/currency/body_")
                || font.startsWith("minecraft:hud/dialogue/text/keybind/body_"))
                && hasLineSuffix(font, 5);
    }

    private static boolean isChoiceFont(String font) {
        return font.startsWith("minecraft:hud/dialogue/text/wynncraft/choice_")
                && hasLineSuffix(font, 4);
    }

    private static String fallbackDialogueKey(Component message) {
        StringBuilder result = new StringBuilder();
        message.visitUnbounded((style, value) -> {
            String font = fontId(style);
            boolean dialogueBody = font.startsWith("minecraft:hud/dialogue/text/")
                    && !font.contains("nameplate")
                    && !font.contains("control")
                    && !font.contains("choice_");
            String clean = dialogueBody ? extractCleanText(value).trim() : "";
            if (!clean.isEmpty()) {
                if (!result.isEmpty()) result.append(' ');
                result.append(clean);
            }
            return java.util.Optional.empty();
        }, Style.EMPTY);
        return result.toString().trim().replaceAll(" +", " ");
    }

    private static boolean hasLineSuffix(String font, int count) {
        char line = font.charAt(font.length() - 1);
        return line >= '0' && line < '0' + count;
    }

    private record DialogueParts(List<Component> siblings, List<Integer> bodyIndices,
                                 List<Integer> textIndices, List<Component> text,
                                 List<Component> icons, Map<String, List<Integer>> choices,
                                 boolean hasPortrait, String speaker, int speakerIndex) {

        private static DialogueParts read(MutableComponent message) {
            List<Component> siblings = message.getSiblings();
            List<Integer> body = new ArrayList<>();
            List<Integer> textIndices = new ArrayList<>();
            List<Component> text = new ArrayList<>();
            List<Component> icons = new ArrayList<>();
            Map<String, List<Integer>> choices = new LinkedHashMap<>();
            boolean portrait = false;
            String speaker = "";
            int speakerIndex = -1;

            for (int i = 0; i < siblings.size(); i++) {
                Component sibling = siblings.get(i);
                String font = fontId(sibling);
                portrait |= font.contains("dialogue/portrait");
                if (font.contains("dialogue/text/nameplate")) {
                    String candidate = extractCleanText(sibling.getString()).trim();
                    if (candidate.codePoints().anyMatch(Character::isLetter)
                            && candidate.length() > speaker.length()) {
                        speaker = candidate;
                        speakerIndex = i;
                    }
                }
                if (isBodyTextFont(font)) {
                    body.add(i);
                    if (!extractCleanText(sibling.getString()).trim().isEmpty()) {
                        textIndices.add(i);
                        text.add(sibling);
                        icons.addAll(TextEmojiUtils.extract(sibling).icons);
                    }
                } else if (isBodyIconFont(font)) {
                    body.add(i);
                    icons.add(sibling);
                } else if (isChoiceFont(font)
                        && !extractCleanText(sibling.getString()).trim().isEmpty()) {
                    choices.computeIfAbsent(font, ignored -> new ArrayList<>()).add(i);
                }
            }
            return new DialogueParts(siblings, body, textIndices, text, icons,
                    choices, portrait, speaker, speakerIndex);
        }

        private String key() {
            StringBuilder key = new StringBuilder();
            for (Component component : text) {
                if (!key.isEmpty()) key.append(' ');
                key.append(extractCleanText(component.getString()));
            }
            return key.toString().trim().replaceAll(" +", " ");
        }
    }
}
