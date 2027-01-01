package com.WynnRunica;

import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.network.chat.Style;
import net.minecraft.network.chat.TextColor;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.WeakHashMap;
import java.util.concurrent.ConcurrentHashMap;
import java.util.function.BooleanSupplier;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

public final class ContentBookTranslator {
    private static final Map<String, String> NAME_CACHE = new ConcurrentHashMap<>();
    private static final Map<Component, Component> HEADER_CACHE = new WeakHashMap<>();
    private static Component lastTooltipFirst;
    private static int lastTooltipSize;
    private static List<Component> lastTooltipResult;
    private static final Pattern LEVEL_SUFFIX = Pattern.compile("^(.*?)(\\s*\\[Lv\\.\\s*\\d+])$");
    private static final Pattern HEADER_TAG = Pattern.compile("^(.*?)(\\s*\\[([^\\]]+)])$");
    private static final Pattern COLOR_CODES = Pattern.compile("§(?:#[0-9a-fA-F]{6}|.)");
    private static final Pattern STAGE_PREFIX = Pattern.compile("^(?i)Stage\\s+(\\d+)\\s*[:\\-]\\s*(.+)$");
    private static final Pattern TO_START_PREFIX = Pattern.compile("^(?i)To\\s+Start:\\s*(.+)$");
    private static final Pattern COORD_LINE = Pattern.compile("^\\[?\\s*-?\\d+\\s*,\\s*-?\\d+(?:\\s*,\\s*-?\\d+)?\\s*\\]?\\.?$");
    private static final Map<String, String> ACTIVITY_TAGS = buildTags();

    private static volatile Set<String> questNamesLower;
    private static volatile Map<String, String> questKeyLookup;
    private static volatile BooleanSupplier enabledCheck =
            () -> Config.isTranslationEnabled() && Config.isEnabled("Задачи квестов");
    private static volatile BooleanSupplier questNamesRuCheck = Config::isQuestNamesRu;

    private ContentBookTranslator() {}

    private static Map<String, String> buildTags() {
        Map<String, String> map = new HashMap<>();
        map.put("quest", "Квест");
        map.put("storyline quest", "Сюжетный квест");
        map.put("mini-quest", "Мини-квест");
        map.put("cave", "Пещера");
        map.put("dungeon", "Подземелье");
        map.put("raid", "Рейд");
        map.put("boss altar", "Алтарь босса");
        map.put("world event", "Мировое событие");
        map.put("time trial", "Гонка на время");
        map.put("world discovery", "Открытие мира");
        map.put("secret discovery", "Тайное открытие");
        map.put("territorial discovery", "Открытие территории");
        return map;
    }

    public static void clear() {
        NAME_CACHE.clear();
        HEADER_CACHE.clear();
        lastTooltipFirst = null;
        lastTooltipSize = 0;
        lastTooltipResult = null;
        questNamesLower = null;
        questKeyLookup = null;
    }

    public static String translateActivityName(String original) {
        if (original == null || original.isBlank()) return original;
        if (!enabledCheck.getAsBoolean()) return original;

        String cached = NAME_CACHE.get(original);
        if (cached != null) return cached;

        String result = computeName(original);
        NAME_CACHE.put(original, result);
        return result;
    }

    public static List<Component> translateTooltipHeader(List<Component> tooltip) {
        if (tooltip == null || tooltip.isEmpty()) return tooltip;
        if (!enabledCheck.getAsBoolean()) return tooltip;

        Component first = tooltip.get(0);
        if (first == lastTooltipFirst && tooltip.size() == lastTooltipSize && lastTooltipResult != null) {
            return lastTooltipResult;
        }

        String englishActivityName = extractActivityName(first);

        Component translatedFirst = HEADER_CACHE.get(first);
        if (translatedFirst == null) {
            translatedFirst = translateHeaderLine(first);
            HEADER_CACHE.put(first, translatedFirst);
        }

        List<Component> bodyResult = tooltip;
        if (tooltip.size() > 1 && englishActivityName != null) {
            bodyResult = translateBody(tooltip, first, englishActivityName);
        }

        List<Component> result;
        if (translatedFirst == first && bodyResult == tooltip) {
            result = tooltip;
        } else {
            result = new ArrayList<>(bodyResult.size());
            result.add(translatedFirst);
            for (int i = 1; i < bodyResult.size(); i++) {
                result.add(bodyResult.get(i));
            }
        }
        lastTooltipFirst = first;
        lastTooltipSize = tooltip.size();
        lastTooltipResult = result;
        return result;
    }

    static String extractActivityName(Component line) {
        if (line == null) return null;
        String full = line.getString();
        if (full == null || full.isBlank()) return null;
        Matcher matcher = HEADER_TAG.matcher(full);
        if (!matcher.matches()) return null;
        String baseName = COLOR_CODES.matcher(matcher.group(1)).replaceAll("").trim();
        return baseName.isEmpty() ? null : baseName;
    }

    private static List<Component> translateBody(List<Component> tooltip, Component rawHeader,
                                                 String englishActivityName) {
        String rawTitleKey = TextEmojiUtils.extract(rawHeader).key;
        List<String> loreKeys = new ArrayList<>(tooltip.size() - 1);
        for (int i = 1; i < tooltip.size(); i++) {
            loreKeys.add(TextEmojiUtils.extract(tooltip.get(i)).key);
        }
        GuiScope scope = TranslationManager.findScopeByTitle(rawTitleKey, loreKeys, "", "");

        List<Component> lines = new ArrayList<>(tooltip);
        List<Component> origTooltip = new ArrayList<>(tooltip);
        origTooltip.set(0, rawHeader);
        java.util.IdentityHashMap<Component, Component> autoCenterOriginals = new java.util.IdentityHashMap<>();
        boolean changed = false;

        for (int i = 1; i < lines.size(); i++) {
            Component line = lines.get(i);
            var ex = TextEmojiUtils.extractTooltip(line);
            if (ex.key.isBlank() || TranslationLoader.hasCyrillic(ex.key)) continue;
            if (TextEmojiUtils.findWynncraftPixelStyle(line) != null) continue;

            String translated = ex.key.contains("Quest Req:")
                    ? QuestNameTranslator.translateRequirementLine(ex.key)
                    : ex.key;
            if (translated.equals(ex.key)) {
                translated = TranslationManager.getGuiTranslation(ex.key, scope);
            }
            if (!translated.equals(ex.key)) {
                Style style = ex.contentStyle != null && ex.contentStyle != Style.EMPTY
                        ? ex.contentStyle
                        : Style.EMPTY;
                translated = translated.replace("§*", TextEmojiUtils.accentCode(line));
                Component rebuilt = TooltipNumberColors.preserve(line,
                        TextEmojiUtils.rebuild(translated, ex.icons, style));
                if (GuiTranslator.hasPotentialCenterLead(line)) {
                    autoCenterOriginals.put(rebuilt, line);
                }
                lines.set(i, rebuilt);
                changed = true;
            }
        }

        List<Component> withObjectives = translateObjectiveParagraphs(lines, 1, englishActivityName);
        if (withObjectives != lines) {
            lines = withObjectives;
            changed = true;
        }
        if (!autoCenterOriginals.isEmpty()) {
            net.minecraft.client.Minecraft mc = net.minecraft.client.Minecraft.getInstance();
            if (mc != null && mc.font != null) {
                java.util.function.ToIntFunction<Component> measurer = mc.font::width;
                List<Integer> resolvedCentered = new ArrayList<>();
                for (int i = 1; i < lines.size(); i++) {
                    Component orig = autoCenterOriginals.get(lines.get(i));
                    if (orig != null && GuiTranslator.isGeometricallyCentered(orig, origTooltip, measurer)) {
                        resolvedCentered.add(i);
                    }
                }
                if (!resolvedCentered.isEmpty()) {
                    int tooltipWidth = 0;
                    for (int i = 0; i < lines.size(); i++) {
                        tooltipWidth = Math.max(tooltipWidth, resolvedCentered.contains(i)
                                ? GuiTranslator.measureContentWidth(lines.get(i), measurer)
                                : GuiTranslator.measureFullLineWidth(lines.get(i), measurer));
                    }
                    for (int idx : resolvedCentered) {
                        lines.set(idx, GuiTranslator.recenterTooltipLine(lines.get(idx), tooltipWidth, mc.font));
                    }
                }
            }
        }
        return changed ? lines : tooltip;
    }

    static List<Component> translateObjectiveParagraphs(List<Component> lines, int startIndex,
                                                        String englishActivityName) {
        if (lines == null || startIndex >= lines.size()) return lines;
        String questName = resolveQuestName(englishActivityName);
        if (questName == null) return lines;

        List<Component> out = null;
        int i = startIndex;
        while (i < lines.size()) {
            if (!isObjectiveCandidate(lines.get(i))) {
                if (out != null) out.add(lines.get(i));
                i++;
                continue;
            }
            int pStart = i;
            while (i < lines.size() && i - pStart < 6 && isObjectiveCandidate(lines.get(i))) {
                i++;
            }
            int pEnd = i;
            List<Component> replaced = translateParagraphRange(lines, pStart, pEnd, questName);
            if (replaced != null) {
                if (out == null) {
                    out = new ArrayList<>(lines.size() + 2);
                    for (int k = 0; k < pStart; k++) out.add(lines.get(k));
                }
                out.addAll(replaced);
            } else if (out != null) {
                for (int k = pStart; k < pEnd; k++) out.add(lines.get(k));
            }
        }
        return out != null ? out : lines;
    }

    private static List<Component> translateParagraphRange(List<Component> lines, int pStart, int pEnd,
                                                           String questName) {
        List<Component> whole = tryTranslateSpan(lines, pStart, pEnd, questName);
        if (whole != null) return whole;
        if (pEnd - pStart <= 1) return null;

        for (int len = pEnd - pStart - 1; len >= 1; len--) {
            for (int a = pStart; a + len <= pEnd; a++) {
                List<Component> sub = tryTranslateSpan(lines, a, a + len, questName);
                if (sub == null) continue;
                List<Component> combined = new ArrayList<>();
                for (int k = pStart; k < a; k++) combined.add(lines.get(k));
                combined.addAll(sub);
                if (a + len < pEnd) {
                    List<Component> tail = translateParagraphRange(lines, a + len, pEnd, questName);
                    if (tail != null) combined.addAll(tail);
                    else for (int k = a + len; k < pEnd; k++) combined.add(lines.get(k));
                }
                return combined;
            }
        }
        return null;
    }

    private static List<Component> tryTranslateSpan(List<Component> lines, int start, int end, String questName) {
        StringBuilder plain = new StringBuilder();
        StringBuilder coded = new StringBuilder();
        int maxLineLen = 0;
        Style baseStyle = null;

        for (int i = start; i < end; i++) {
            Component line = lines.get(i);
            String clean = stripCodes(line.getString()).trim();
            if (clean.isEmpty()) return null;
            maxLineLen = Math.max(maxLineLen, clean.length());
            if (!plain.isEmpty()) {
                plain.append(' ');
                coded.append(' ');
            }
            plain.append(clean);
            coded.append(toLegacyString(line));
            if (baseStyle == null) {
                var ex = TextEmojiUtils.extractTooltip(line);
                baseStyle = ex.contentStyle != null && ex.contentStyle != Style.EMPTY
                        ? ex.contentStyle
                        : Style.EMPTY.withColor(ChatFormatting.GRAY);
            }
        }

        String joined = plain.toString().replaceAll(" +", " ").trim();
        if (joined.length() < 4) return null;

        String translated = lookupObjective(joined, questName);
        if (translated == null || translated.equals(joined)) return null;

        String colored = ObjectiveTranslator.bracketColors(coded.toString(), translated);
        int wrapCols = Math.max(28, Math.min(44, maxLineLen + 2));
        List<String> wrapped = wrapColored(colored, wrapCols);
        Style fallbackStyle = baseStyle != null ? baseStyle : Style.EMPTY.withColor(ChatFormatting.GRAY);
        List<Component> built = new ArrayList<>(wrapped.size());
        for (String lineStr : wrapped) {
            built.add(TextEmojiUtils.rebuild(lineStr, List.of(), fallbackStyle));
        }
        return built;
    }

    static String lookupObjective(String joined, String questName) {
        String direct = lookupRawObjective(joined, questName);
        if (direct != null) return direct;

        Matcher toStart = TO_START_PREFIX.matcher(joined);
        if (toStart.matches()) {
            String rest = lookupRawObjective(toStart.group(1).trim(), questName);
            if (rest != null) return "Чтобы начать: " + rest;
        }

        Matcher stage = STAGE_PREFIX.matcher(joined);
        if (stage.matches()) {
            String rest = lookupRawObjective(stage.group(2).trim(), questName);
            if (rest != null) return "Этап " + stage.group(1) + ": " + rest;
        }
        return null;
    }

    private static String lookupRawObjective(String text, String questName) {
        if (text == null || text.isBlank()) return null;
        String hit = TranslationManager.getTranslationInContext(text, questName, "objective");
        if (hit != null) return hit;

        if (text.endsWith(".")) {
            hit = TranslationManager.getTranslationInContext(text.substring(0, text.length() - 1).trim(), questName, "objective");
        } else {
            hit = TranslationManager.getTranslationInContext(text + ".", questName, "objective");
        }
        return hit;
    }

    private static boolean isObjectiveCandidate(Component line) {
        if (line == null) return false;
        var ex = TextEmojiUtils.extract(line);
        if (!ex.icons.isEmpty()) return false;
        String clean = stripCodes(line.getString()).trim();
        if (clean.isEmpty() || TranslationLoader.hasCyrillic(clean)) return false;
        boolean hasLetter = clean.codePoints().anyMatch(Character::isLetter);
        if (!hasLetter && !COORD_LINE.matcher(clean).matches()) return false;

        char first = clean.charAt(0);
        if (first == '-' || first == '✔' || first == '✖' || first == '•' || first == '★' || first == '⭑') {
            return false;
        }
        String lower = clean.toLowerCase(Locale.ROOT);
        if (lower.startsWith("status:") || lower.startsWith("length:") || lower.startsWith("difficulty:")
                || lower.startsWith("rewards:") || lower.startsWith("requirements:")
                || lower.startsWith("combat lv") || lower.startsWith("quest:")
                || lower.startsWith("cave:") || lower.startsWith("dungeon:")
                || lower.startsWith("left-click") || lower.startsWith("right-click")
                || lower.startsWith("middle-click") || lower.equals("completed")
                || lower.equals("can be started") || lower.equals("cannot be started")
                || lower.equals("currently tracking") || lower.equals("can be discovered")
                || lower.equals("cannot be discovered")
                || lower.endsWith("- can be started") || lower.endsWith("- cannot be started")
                || lower.endsWith("- currently tracking") || lower.endsWith("- completed")
                || lower.endsWith("- can be discovered") || lower.endsWith("- cannot be discovered")) {
            return false;
        }
        return true;
    }

    private static List<String> wrapColored(String text, int maxCols) {
        List<String> result = new ArrayList<>();
        String[] words = text.split(" ");
        StringBuilder current = new StringBuilder();
        int visibleLen = 0;
        String activeColor = "";

        for (String word : words) {
            if (word.isEmpty()) continue;
            int wordLen = stripCodes(word).length();
            if (visibleLen > 0 && visibleLen + 1 + wordLen > maxCols) {
                result.add(current.toString());
                current.setLength(0);
                current.append(activeColor);
                visibleLen = 0;
            }
            if (visibleLen > 0) {
                current.append(' ');
                visibleLen++;
            }
            current.append(word);
            visibleLen += wordLen;
            activeColor = updateActiveColor(activeColor, word);
        }
        if (!current.isEmpty()) {
            result.add(current.toString());
        }
        return result.isEmpty() ? List.of(text) : result;
    }

    private static String updateActiveColor(String current, String chunk) {
        String active = current;
        for (int i = 0; i + 1 < chunk.length(); i++) {
            if (chunk.charAt(i) != '§') continue;
            char next = chunk.charAt(i + 1);
            if (next == '#' && i + 7 < chunk.length()) {
                active = chunk.substring(i, i + 8);
                i += 7;
            } else {
                char lower = Character.toLowerCase(next);
                if (lower == 'r') active = "";
                else if (Character.digit(lower, 16) >= 0) active = chunk.substring(i, i + 2);
                else active += chunk.substring(i, i + 2);
                i++;
            }
        }
        return active;
    }

    private static String toLegacyString(Component line) {
        StringBuilder sb = new StringBuilder();
        line.visitUnbounded((style, value) -> {
            if (value.isEmpty()) return Optional.empty();
            if (style.getColor() != null) {
                String code = legacyCodeFor(style.getColor());
                sb.append(code);
            }
            sb.append(value);
            return Optional.empty();
        }, Style.EMPTY);
        return sb.toString();
    }

    private static String legacyCodeFor(TextColor color) {
        int rgb = color.getValue() & 0xFFFFFF;
        for (ChatFormatting fmt : ChatFormatting.values()) {
            TextColor legacy = TextColor.fromLegacyFormat(fmt);
            if (legacy != null && (legacy.getValue() & 0xFFFFFF) == rgb) {
                return fmt.toString();
            }
        }
        return String.format("§#%06X", rgb);
    }

    private static String stripCodes(String value) {
        return value == null ? "" : COLOR_CODES.matcher(value).replaceAll("");
    }

    static String resolveQuestName(String baseName) {
        if (baseName == null || baseName.isBlank()) return null;
        String trimmed = baseName.trim();
        if (TranslationManager.questTranslationsByKind.containsKey(trimmed)) {
            return trimmed;
        }
        Map<String, String> lookup = getQuestKeyLookup();
        String direct = lookup.get(trimmed.toLowerCase(Locale.ROOT));
        if (direct != null) return direct;

        int dash = trimmed.indexOf(" - ");
        if (dash >= 0 && dash + 3 < trimmed.length()) {
            String suffix = trimmed.substring(dash + 3).trim();
            if (TranslationManager.questTranslationsByKind.containsKey(suffix)) {
                return suffix;
            }
            String suffixHit = lookup.get(suffix.toLowerCase(Locale.ROOT));
            if (suffixHit != null) return suffixHit;
        }
        return null;
    }

    private static Map<String, String> getQuestKeyLookup() {
        Map<String, String> map = questKeyLookup;
        if (map == null) {
            map = new HashMap<>();
            for (String quest : TranslationManager.questTranslationsByKind.keySet()) {
                map.put(quest.trim().toLowerCase(Locale.ROOT), quest);
            }
            questKeyLookup = map;
        }
        return map;
    }

    static Component translateHeaderLine(Component line) {
        if (line == null) return null;
        String full = line.getString();
        if (full == null || full.isBlank()) return line;
        Matcher matcher = HEADER_TAG.matcher(full);
        if (!matcher.matches()) return line;

        String baseName = matcher.group(1).trim();
        String tag = matcher.group(3).trim();
        String tagLower = tag.toLowerCase(Locale.ROOT);
        String ruTag = ACTIVITY_TAGS.get(tagLower);

        boolean isQuestTag = tagLower.contains("quest");
        String ruName;
        if (isQuestTag) {
            if (questNamesRuCheck.getAsBoolean()) {
                String qHit = QuestNameTranslator.lookupDirect(baseName);
                ruName = qHit != null ? qHit : translateNonQuestName(baseName);
            } else {
                ruName = baseName;
            }
        } else {
            ruName = translateNonQuestName(baseName);
        }
        boolean nameChanged = !ruName.equals(baseName);
        boolean tagChanged = ruTag != null && !ruTag.equals(tag);
        if (!nameChanged && !tagChanged) return line;

        String finalTag = ruTag != null ? ruTag : tag;
        String cleanBase = baseName.replaceAll("§(?:#[0-9a-fA-F]{6}|.)", "").trim();
        Component replaced = nameChanged ? replaceInSegment(line, cleanBase, ruName) : line;
        if (tagChanged) replaced = replaceInSegment(replaced, "[" + tag + "]", "[" + finalTag + "]");
        if (replaced != line && replaced.getString().contains(nameChanged ? ruName : finalTag)) return replaced;
        Style[] bounds = styleBounds(line);
        if (bounds[0] != null && bounds[1] != null && !bounds[0].equals(bounds[1])) {
            MutableComponent rebuilt = Component.empty();
            rebuilt.append(Component.literal(ruName).setStyle(bounds[0]));
            rebuilt.append(Component.literal(" [" + finalTag + "]").setStyle(bounds[1]));
            return rebuilt;
        }
        Style singleStyle = bounds[0] != null ? bounds[0] : line.getStyle();
        return Component.literal(ruName + " [" + finalTag + "]").setStyle(singleStyle);
    }

    private static Component replaceInSegment(Component line, String from, String to) {
        boolean[] done = {false};
        MutableComponent copy = copyReplacing(line, from, to, done);
        return done[0] ? copy : line;
    }

    private static MutableComponent copyReplacing(Component node, String from, String to, boolean[] done) {
        MutableComponent out;
        String value = node.getContents() instanceof net.minecraft.network.chat.contents.PlainTextContents plain ? plain.text() : null;
        int at = value == null || done[0] ? -1 : value.indexOf(from);
        if (at >= 0) {
            out = Component.literal(value.substring(0, at) + to + value.substring(at + from.length())).setStyle(node.getStyle());
            done[0] = true;
        } else {
            out = node.plainCopy().setStyle(node.getStyle());
        }
        for (Component sibling : node.getSiblings()) out.append(copyReplacing(sibling, from, to, done));
        return out;
    }

    private static Style[] styleBounds(Component line) {
        Style[] bounds = new Style[2];
        line.visitUnbounded((style, text) -> {
            if (!text.isBlank()) {
                if (bounds[0] == null) bounds[0] = style;
                bounds[1] = style;
            }
            return Optional.empty();
        }, Style.EMPTY);
        return bounds;
    }

    private static String computeName(String original) {
        if (QuestNameTranslator.isKnown(original) || isKnownQuest(original)) {
            if (!questNamesRuCheck.getAsBoolean()) return original;
            String qHit = QuestNameTranslator.lookupDirect(original);
            return qHit != null ? qHit : translateNonQuestName(original);
        }
        return translateNonQuestName(original);
    }

    private static String translateNonQuestName(String original) {
        String mapHit = MapTranslator.lookupDirect(original);
        if (mapHit != null) return mapHit;

        Matcher matcher = LEVEL_SUFFIX.matcher(original);
        if (matcher.matches()) {
            String base = MapTranslator.lookupDirect(matcher.group(1).trim());
            if (base != null) {
                return base + matcher.group(2).replace("Lv.", "Ур.");
            }
        }
        return original;
    }

    private static boolean isKnownQuest(String name) {
        Set<String> set = questNamesLower;
        if (set == null) {
            set = new HashSet<>();
            for (String quest : TranslationManager.questIds.keySet()) {
                set.add(quest.trim().toLowerCase(Locale.ROOT));
            }
            questNamesLower = set;
        }
        return set.contains(name.trim().toLowerCase(Locale.ROOT));
    }

    static void setEnabledForTest(boolean enabled) {
        enabledCheck = () -> enabled;
        questNamesRuCheck = () -> false;
        clear();
    }

    static void setQuestNamesRuForTest(boolean enabled) {
        questNamesRuCheck = () -> enabled;
        clear();
    }

    static void resetForTest() {
        enabledCheck = () -> Config.isTranslationEnabled() && Config.isEnabled("Задачи квестов");
        questNamesRuCheck = Config::isQuestNamesRu;
        clear();
    }
}
