package com.WynnRunica;

import net.minecraft.network.chat.MutableComponent;
import net.minecraft.network.chat.Style;
import net.minecraft.network.chat.Component;
import net.minecraft.ChatFormatting;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Optional;
import java.util.regex.Pattern;

public final class TooltipNumberColors {
    private static final Pattern NUMBER = Pattern.compile("[+\\-]?\\d+(?:[.,/]\\d+)*(?:[%°])?");
    private static final Pattern UNIT = Pattern.compile("\\s*(seconds?|secs?|minutes?|mins?|tiers?|blocks?|s|m|секунд(?:а|ы)?|сек\\.?|с|минут(?:а|ы)?|мин\\.?|м|ур\\.?|блок(?:ов|а)?)\\b\\.?", Pattern.CASE_INSENSITIVE | Pattern.UNICODE_CHARACTER_CLASS);

    private TooltipNumberColors() {}

    public static Component preserve(Component original, Component translated) {
        return preserve(original, translated, true);
    }

    static Component preserve(Component original, Component translated, boolean symbols) {
        translated = sameMark(original, translated);
        StyledString source = collect(original, true);
        StyledString target = collect(translated, false);
        List<Replacement> replacements = new ArrayList<>();
        if (monochromeColor(source, target, replacements)) {
            if (replacements.isEmpty()) return translated;
            return applyReplacements(translated, replacements);
        }
        leadColor(source, target, replacements);
        markRunColor(source, target, replacements);
        if (hasNumber(target.text)) numberColors(source, target, replacements);
        barColors(source, target, replacements);
        if (symbols) symbolColors(source, target, replacements);
        if (replacements.isEmpty()) return translated;
        return applyReplacements(translated, replacements);
    }

    private static Component applyReplacements(Component translated, List<Replacement> replacements) {
        replacements.sort((first, second) -> Integer.compare(first.position, second.position));
        MutableComponent result = Component.empty();
        int[] offset = {0};
        int[] cursor = {0};
        translated.visitUnbounded((style, text) -> {
            int start = 0;
            while (cursor[0] < replacements.size()
                    && replacements.get(cursor[0]).position < offset[0] + text.length()) {
                Replacement change = replacements.get(cursor[0]);
                int local = change.position - offset[0];
                if (local < start) {
                    cursor[0]++;
                    continue;
                }
                if (local > start) result.append(Component.literal(text.substring(start, local)).setStyle(style));
                int end = local + 1;
                cursor[0]++;
                while (cursor[0] < replacements.size()) {
                    Replacement next = replacements.get(cursor[0]);
                    if (next.position != offset[0] + end || next.color != change.color
                            || end == text.length()) break;
                    end++;
                    cursor[0]++;
                }
                result.append(Component.literal(text.substring(local, end)).setStyle(style.withColor(change.color)));
                start = end;
            }
            if (start < text.length()) result.append(Component.literal(text.substring(start)).setStyle(style));
            offset[0] += text.length();
            return Optional.empty();
        }, Style.EMPTY);
        return result;
    }

    private static boolean monochromeColor(StyledString source, StyledString target, List<Replacement> out) {
        int sourceColor = uniformVisibleColor(source);
        if (sourceColor != 0x555555) return false;
        for (int i = 0; i < target.text.length(); i++) {
            char c = target.text.charAt(i);
            if (Character.isWhitespace(c) || isIconChar(c)) continue;
            if (target.colors[i] != sourceColor) {
                out.add(new Replacement(i, sourceColor));
            }
        }
        return true;
    }

    private static int uniformVisibleColor(StyledString value) {
        int color = -1;
        for (int i = 0; i < value.text.length(); i++) {
            char c = value.text.charAt(i);
            if (Character.isWhitespace(c) || isIconChar(c)) continue;
            int current = value.colors[i];
            if (color < 0) color = current;
            else if (color != current) return -1;
        }
        return color;
    }

    private static boolean isIconChar(char c) {
        return Character.isSurrogate(c) || (c >= '\uE000' && c <= '\uF8FF');
    }

    private static Component sameMark(Component original, Component translated) {
        String before = original.getString();
        String after = translated.getString();
        List<Integer> from = markPositions(before);
        List<Integer> to = markPositions(after);
        if (from.isEmpty() || from.size() != to.size()) return translated;
        boolean diff = false;
        for (int i = 0; i < from.size(); i++) {
            if (before.charAt(from.get(i)) != after.charAt(to.get(i))) {
                diff = true;
                break;
            }
        }
        if (!diff) return translated;
        int[] index = {0};
        MutableComponent result = Component.empty();
        translated.visitUnbounded((style, text) -> {
            StringBuilder sb = null;
            for (int i = 0; i < text.length(); i++) {
                char c = text.charAt(i);
                if (c == '✔' || c == '✖') {
                    char expected = before.charAt(from.get(index[0]++));
                    if (expected != c) {
                        if (sb == null) sb = new StringBuilder(text);
                        sb.setCharAt(i, expected);
                    }
                }
            }
            result.append(Component.literal(sb != null ? sb.toString() : text).setStyle(style));
            return Optional.empty();
        }, Style.EMPTY);
        return result;
    }

    private static void markRunColor(StyledString source, StyledString target, List<Replacement> out) {
        List<Integer> fromList = markPositions(source.text);
        List<Integer> toList = markPositions(target.text);
        if (fromList.isEmpty() || fromList.size() != toList.size()) return;
        for (int m = 0; m < fromList.size(); m++) {
            int from = fromList.get(m);
            int to = toList.get(m);
            int expected = source.colors[from];
            int actual = target.colors[to];
            if (expected == actual) continue;
            if (sourceMarkColorsNextWord(source, from, expected)) {
                for (int i = to; i < target.text.length(); i++) {
                    char c = target.text.charAt(i);
                    if (c == '\n' || isIconChar(c)) break;
                    if (target.colors[i] != actual) break;
                    out.add(new Replacement(i, expected));
                }
            } else {
                out.add(new Replacement(to, expected));
            }
        }
    }

    private static boolean sourceMarkColorsNextWord(StyledString source, int from, int markColor) {
        for (int i = from + 1; i < source.text.length(); i++) {
            char c = source.text.charAt(i);
            if (c == '\n' || isIconChar(c)) return false;
            if (Character.isWhitespace(c)) continue;
            return source.colors[i] == markColor;
        }
        return false;
    }

    private static List<Integer> markPositions(String text) {
        List<Integer> found = new ArrayList<>();
        for (int i = 0; i < text.length(); i++) {
            char c = text.charAt(i);
            if (c == '✔' || c == '✖') found.add(i);
        }
        return found;
    }

    private static void leadColor(StyledString source, StyledString target, List<Replacement> out) {
        int from = leadAt(source.text);
        int to = leadAt(target.text);
        if (from < 0 || to < 0 || source.text.charAt(from) != target.text.charAt(to)) return;
        if (target.colors[to] != source.colors[from]) out.add(new Replacement(to, source.colors[from]));
    }

    private static int leadAt(String text) {
        for (int i = 0; i < text.length(); i++) {
            char c = text.charAt(i);
            if (Character.isWhitespace(c) || Character.isSurrogate(c) || c >= '' && c <= '') continue;
            boolean marker = "-–—>•".indexOf(c) >= 0;
            return marker && i + 1 < text.length() && Character.isWhitespace(text.charAt(i + 1)) ? i : -1;
        }
        return -1;
    }

    private static void numberColors(StyledString source, StyledString target, List<Replacement> out) {
        var before = NUMBER.matcher(source.text);
        var after = NUMBER.matcher(target.text);
        List<Replacement> found = new ArrayList<>();
        while (before.find()) {
            if (!after.find()) return;
            String bg = before.group();
            String ag = after.group();
            int bStart = before.start();
            int aStart = after.start();
            if (!bg.equals(ag)) {
                String bu = stripSign(bg);
                String au = stripSign(ag);
                if (!bu.equals(au)) return;
                bStart += bg.length() - bu.length();
                aStart += ag.length() - au.length();
                bg = bu;
                ag = au;
            }
            for (int i = 0; i < ag.length(); i++) {
                int expected = source.colors[bStart + i];
                int position = aStart + i;
                if (target.colors[position] != expected) {
                    found.add(new Replacement(position, expected));
                }
            }
            preserveUnit(source, target, before.end(), after.end(), found);
        }
        if (after.find()) return;
        out.addAll(found);
    }

    private static String stripSign(String value) {
        if (!value.isEmpty() && (value.charAt(0) == '+' || value.charAt(0) == '-')) return value.substring(1);
        return value;
    }

    private static void barColors(StyledString source, StyledString target, List<Replacement> out) {
        int from = 0;
        int start = 0;
        while (start < target.text.length()) {
            int end = runEnd(target.text, start);
            char sign = target.text.charAt(start);
            if (end - start >= 4 && !Character.isLetterOrDigit(sign) && !Character.isWhitespace(sign)) {
                int found = findRun(source.text, sign, end - start, from);
                if (found >= 0) {
                    for (int i = 0; i < end - start; i++) {
                        int expected = source.colors[found + i];
                        if (target.colors[start + i] != expected) out.add(new Replacement(start + i, expected));
                    }
                    from = found + end - start;
                }
            }
            start = end;
        }
    }

    private static void symbolColors(StyledString source, StyledString target, List<Replacement> out) {
        List<Integer> before = symbols(source.text);
        List<Integer> after = symbols(target.text);
        if (before.size() != after.size()) return;
        for (int i = 0; i < before.size(); i++) {
            if (source.text.charAt(before.get(i)) != target.text.charAt(after.get(i))) return;
        }
        boolean[] taken = new boolean[target.text.length()];
        for (Replacement change : out) taken[change.position] = true;
        for (int i = 0; i < before.size(); i++) {
            int position = after.get(i);
            int expected = source.colors[before.get(i)];
            if (!taken[position] && target.colors[position] != expected) out.add(new Replacement(position, expected));
        }
    }

    private static List<Integer> symbols(String text) {
        List<Integer> found = new ArrayList<>();
        for (int i = 0; i < text.length(); i++) {
            char c = text.charAt(i);
            boolean bracket = "()[]{}*".indexOf(c) >= 0;
            boolean sign = c > 0x7F && !Character.isLetterOrDigit(c) && !Character.isWhitespace(c);
            if (bracket || sign) found.add(i);
        }
        return found;
    }

    private static int runEnd(String text, int start) {
        int end = start + 1;
        while (end < text.length() && text.charAt(end) == text.charAt(start)) end++;
        return end;
    }

    private static int findRun(String text, char sign, int length, int from) {
        int start = from;
        while (start < text.length()) {
            int end = runEnd(text, start);
            if (text.charAt(start) == sign && end - start == length) return start;
            start = end;
        }
        return -1;
    }

    private static void preserveUnit(StyledString source, StyledString target, int sourceEnd,
                                     int targetEnd, List<Replacement> replacements) {
        var before = UNIT.matcher(source.text).region(sourceEnd, source.text.length());
        var after = UNIT.matcher(target.text).region(targetEnd, target.text.length());
        if (!before.lookingAt() || !after.lookingAt()
                || !unitKind(before.group(1)).equals(unitKind(after.group(1)))) return;
        int color = source.colors[before.start(1)];
        for (int i = before.start(1); i < before.end(1); i++) {
            if (source.colors[i] != color) return;
        }
        for (int i = after.start(1); i < after.end(); i++) {
            int expected = i >= after.end(1) && before.end() > before.end(1)
                    ? source.colors[before.end(1)] : color;
            if (target.colors[i] != expected) replacements.add(new Replacement(i, expected));
        }
    }

    private static String unitKind(String unit) {
        String value = unit.toLowerCase(Locale.ROOT).replace(".", "");
        if (value.equals("s") || value.startsWith("sec") || value.equals("с") || value.startsWith("сек")) return "seconds";
        if (value.equals("m") || value.equals("м") || value.startsWith("min") || value.startsWith("мин")) return "minutes";
        if (value.startsWith("tier") || value.equals("ур")) return "tiers";
        return "blocks";
    }

    private static boolean hasNumber(String text) {
        for (int i = 0; i < text.length(); i++) {
            if (text.charAt(i) >= '0' && text.charAt(i) <= '9') return true;
        }
        return false;
    }

    private static StyledString collect(Component value, boolean parseCodes) {
        StringBuilder text = new StringBuilder();
        int[] colors = new int[value.getString().length()];
        value.visitUnbounded((style, content) -> {
            int base = style.getColor() == null ? 0xFFFFFF : style.getColor().getValue();
            int color = base;
            for (int i = 0; i < content.length(); i++) {
                char c = content.charAt(i);
                if (parseCodes && c == '§' && i + 1 < content.length()) {
                    char code = content.charAt(i + 1);
                    if (code == '#' && i + 7 < content.length()) {
                        try {
                            color = Integer.parseInt(content.substring(i + 2, i + 8), 16);
                            i += 7;
                            continue;
                        } catch (NumberFormatException ignored) {}
                    }
                    ChatFormatting format = ChatFormatting.getByCode(code);
                    if (format != null) {
                        if (format == ChatFormatting.RESET) color = base;
                        else if (net.minecraft.network.chat.TextColor.fromLegacyFormat(format) != null) color = net.minecraft.network.chat.TextColor.fromLegacyFormat(format).getValue();
                        i++;
                        continue;
                    }
                }
                colors[text.length()] = color;
                text.append(c);
            }
            return Optional.empty();
        }, Style.EMPTY);
        return new StyledString(text.toString(), colors);
    }

    private record StyledString(String text, int[] colors) {}
    private record Replacement(int position, int color) {}
}
