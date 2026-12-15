package com.WynnRunica;

import net.minecraft.client.Minecraft;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.network.chat.contents.PlainTextContents;
import net.minecraft.network.chat.Style;
import net.minecraft.network.chat.FontDescription;
import net.minecraft.network.chat.FormattedText;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.TextColor;
import net.minecraft.ChatFormatting;
import net.minecraft.resources.Identifier;

import java.util.ArrayList;
import java.util.List;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

public class TextEmojiUtils {

    private static final FontDescription.Resource WYNNCRAFT_CYRILLIC_FONT =
            new FontDescription.Resource(Identifier.fromNamespaceAndPath("wynnrunica", "language/wynncraft_cyrillic"));
    private static final Pattern TRAILING_NUMBER = Pattern.compile("(?:§(?:#[0-9a-fA-F]{6}|.))*[+\\-]?\\d[\\d.,/]*(?:§(?:#[0-9a-fA-F]{6}|.))*\\s*$");
    private static final FontDescription.Resource SPACE_FONT =
            new FontDescription.Resource(Identifier.fromNamespaceAndPath("minecraft", "space"));

    static java.util.function.ToIntFunction<Component> width =
            text -> Minecraft.getInstance().font.width(text);

    public static class Extracted {
        public final String key;
        public final List<Component> icons;
        public final Style contentStyle;
        public final List<Style> styles;
        Extracted(String key, List<Component> icons, Style contentStyle, List<Style> styles) {
            this.key = key;
            this.icons = icons;
            this.contentStyle = contentStyle;
            this.styles = styles;
        }
    }

    public static Extracted extract(Component source) {
        StringBuilder sb = new StringBuilder();
        List<Component> icons = new ArrayList<>();
        Style[] contentStyle = new Style[]{Style.EMPTY};
        List<Style> styles = new ArrayList<>();
        walk(source, Style.EMPTY, sb, icons, contentStyle, styles);
        return new Extracted(sb.toString(), icons, contentStyle[0], styles);
    }

    public static Extracted extractTooltip(Component source) {
        Extracted extracted = extract(source);
        Style contentStyle = source.visitUnbounded((style, value) -> isIconFont(style)
                ? java.util.Optional.<Style>empty()
                : java.util.Optional.ofNullable(firstLetterStyle(value, style)), Style.EMPTY)
                .orElse(extracted.contentStyle);
        return new Extracted(extracted.key, extracted.icons, contentStyle, extracted.styles);
    }

    public static Style findWynncraftPixelStyle(Component source) {
        Style content = findWynncraftPixelStyle(source, Style.EMPTY, true);
        return content != null ? content : findWynncraftPixelStyle(source, Style.EMPTY, false);
    }

    private static Style findWynncraftPixelStyle(Component node, Style parentStyle, boolean lettersOnly) {
        Style merged = node.getStyle().applyTo(parentStyle);
        if (isWynncraftPixelFont(merged)) {
            Style content = node.getContents().visitUnbounded(text ->
                    java.util.Optional.ofNullable(firstLetterStyle(text, merged))).orElse(null);
            if (content != null) return content;
            if (!lettersOnly) return merged;
        }

        for (Component child : node.getSiblings()) {
            Style found = findWynncraftPixelStyle(child, merged, lettersOnly);
            if (found != null)
                return found;
        }
        return null;
    }

    private static Style firstLetterStyle(String value, Style base) {
        Style current = base;
        for (int i = 0; i < value.length(); i++) {
            if (value.charAt(i) == '§' && i + 1 < value.length()) {
                char code = value.charAt(++i);
                if (code == '#' && i + 6 < value.length()) {
                    try {
                        current = current.withColor(Integer.parseInt(value.substring(i + 1, i + 7), 16));
                        i += 6;
                    } catch (NumberFormatException ignored) {}
                } else {
                    ChatFormatting format = ChatFormatting.getByCode(code);
                    if (format == ChatFormatting.RESET) current = base;
                    else if (format != null && TextColor.fromLegacyFormat(format) != null)
                        current = current.withColor(TextColor.fromLegacyFormat(format));
                    else if (format == ChatFormatting.BOLD) current = current.withBold(true);
                    else if (format == ChatFormatting.ITALIC) current = current.withItalic(true);
                    else if (format == ChatFormatting.UNDERLINE) current = current.withUnderlined(true);
                    else if (format == ChatFormatting.STRIKETHROUGH) current = current.withStrikethrough(true);
                    else if (format == ChatFormatting.OBFUSCATED) current = current.withObfuscated(true);
                }
            } else if (Character.isLetter(value.codePointAt(i))) {
                return current;
            }
        }
        return null;
    }

    public static Component[] splitTrailingBanner(Component line) {
        List<String> parts = new ArrayList<>();
        List<Style> styles = new ArrayList<>();
        line.visitUnbounded((style, value) -> {
            if (!value.isEmpty()) {
                parts.add(value);
                styles.add(style);
            }
            return java.util.Optional.empty();
        }, Style.EMPTY);
        int cut = parts.size();
        boolean banner = false;
        while (cut > 0) {
            Style style = styles.get(cut - 1);
            boolean isBanner = style.getFont() instanceof FontDescription.Resource font && font.id().getPath().startsWith("banner/");
            if (!isBanner && !parts.get(cut - 1).isBlank()) break;
            banner |= isBanner;
            cut--;
        }
        if (!banner || cut == 0) return null;
        MutableComponent core = Component.empty();
        MutableComponent badge = Component.empty();
        for (int i = 0; i < parts.size(); i++) {
            (i < cut ? core : badge).append(Component.literal(parts.get(i)).setStyle(styles.get(i)));
        }
        return new Component[] {core, badge};
    }

    public static boolean isIconFont(Style style) {
        FontDescription font = style.getFont();
        String fontStr = font == null ? "" : font.toString();
        return fontStr.contains("hud/dialogue/text/common/")
                || fontStr.contains("minecraft:common")
                || fontStr.contains("minecraft:keybind")
                || fontStr.contains("minecraft:interface")
                || fontStr.contains("minecraft:tooltip")
                || fontStr.contains("minecraft:space");
    }

    private static void walk(Component node, Style parentStyle, StringBuilder out,
                              List<Component> icons, Style[] firstContentStyle, List<Style> styles) {
        Style merged = node.getStyle().applyTo(parentStyle);
        FontDescription font = merged.getFont();
        String fontStr = font == null ? "" : font.toString();

        if (isIconFont(merged)) {
            out.append("<em>");
            MutableComponent iconCopy = node.plainCopy();
            iconCopy.setStyle(merged);
            icons.add(iconCopy);
        } else {
        final Style finalMerged = merged;
        node.getContents().visitUnbounded(s -> {
            StringBuilder currentText = new StringBuilder();
            for (int i = 0; i < s.length(); i++) {
                char c = s.charAt(i);

                boolean isSurrogatePua = false;
                if (Character.isHighSurrogate(c) && i + 1 < s.length()) {
                    char low = s.charAt(i + 1);
                    int codePoint = Character.toCodePoint(c, low);
                    if (codePoint >= 0xF0000 && codePoint <= 0x10FFFD) {
                        isSurrogatePua = true;
                    }
                }

                if ((c >= '\uE000' && c <= '\uF8FF') || isSurrogatePua) {
                    if (currentText.length() > 0) {
                        out.append(currentText.toString());
                        currentText.setLength(0);
                    }
                    out.append("<em>");
                    String iconStr;
                    if (isSurrogatePua) {
                        iconStr = s.substring(i, i + 2);
                        i++;
                    } else {
                        iconStr = String.valueOf(c);
                    }
                    icons.add(Component.literal(iconStr).setStyle(finalMerged));
                } else {
                    currentText.append(c);
                }
            }
            if (currentText.length() > 0) {
                String t = currentText.toString();
                out.append(t);

                if (firstContentStyle[0] == null || firstContentStyle[0] == Style.EMPTY) {
                    String stripped = t.replaceAll("§.", "").trim();

                    if (!stripped.isEmpty()) {
                        if (stripped.codePoints().anyMatch(Character::isLetter)) {
                            firstContentStyle[0] = finalMerged;
                        } else if (!fontStr.contains("chat") && !fontStr.contains("banner")
                                && !fontStr.contains("prefix")) {
                            firstContentStyle[0] = finalMerged;
                        }
                    }
                }
            }
            return java.util.Optional.empty();
        });
        }

        while (styles.size() < out.length()) styles.add(merged);

        for (Component child : node.getSiblings()) {
            walk(child, merged, out, icons, firstContentStyle, styles);
        }
    }

    private static boolean isWynncraftPixelFont(Style style) {
        FontDescription font = style.getFont();
        String fontStr = font == null ? "" : font.toString();
        return fontStr.contains("minecraft:language/wynncraft")
                || fontStr.contains("minecraft:offset/wynncraft")
                || fontStr.contains("wynnrunica:language/wynncraft_cyrillic");
    }

    public static int dialogueLeadEnd(String text) {
        int at = 0;
        while (at < text.length()) {
            int codePoint = text.codePointAt(at);
            if (codePoint < 0xC0000 || codePoint >= 0xD0000) break;
            at += Character.charCount(codePoint);
        }
        return at;
    }

    public static boolean dialogueCentered(String text) {
        int at = dialogueLeadEnd(text);
        return at < text.length() && text.codePointAt(at) > 0xD0000;
    }

    public static Component rebuild(String translated, List<Component> icons, Style rootStyle) {
        return rebuild(translated, icons, rootStyle, false, null);
    }

    public static Component rebuild(String translated, List<Component> icons, Style rootStyle,
                               String original) {
        return rebuild(translated, icons, rootStyle, false, original);
    }

    public static Component rebuildDialogue(String translated, List<Component> icons, Style rootStyle) {
        return rebuild(translated, icons, rootStyle, true, null);
    }

    public static Component replaceFirstPixelLabel(Component source, String original, String translated) {
        return replaceFirstPixelLabel(source, original, translated, false);
    }

    public static Component replaceFirstPixelLabel(Component source, String original, String translated,
                                              boolean keepRightEdge) {
        String plain = source.getString();
        int start = plain.indexOf(original);
        if (start < 0)
            return source;

        int next = start + original.length();
        while (next < plain.length() && Character.isWhitespace(plain.charAt(next))) next++;
        boolean aligned = keepRightEdge || next < plain.length()
                && plain.codePointAt(next) >= 0xC0000 && plain.codePointAt(next) <= 0xDFFFF;

        int[] offset = {0};
        boolean[] inserted = {false};
        MutableComponent copy = copyReplacingLabel(
                source, Style.EMPTY, start, start + original.length(),
                original, translated, keepRightEdge, aligned, offset, inserted);
        return inserted[0] ? copy : source;
    }

    private static MutableComponent copyReplacingLabel(Component node, Style parent,
                                                  int start, int end,
                                                  String original, String translated,
                                                  boolean keepRightEdge, boolean aligned,
                                                  int[] offset, boolean[] inserted) {
        Style effectiveStyle = node.getStyle().applyTo(parent);
        String value = node.getContents() instanceof PlainTextContents plain
                ? plain.text() : null;
        MutableComponent result;

        if (value == null) {
            result = node.plainCopy().setStyle(node.getStyle());
        } else {
            int nodeStart = offset[0];
            int nodeEnd = nodeStart + value.length();
            int overlapStart = Math.max(start, nodeStart);
            int overlapEnd = Math.min(end, nodeEnd);

            if (overlapStart >= overlapEnd) {
                result = Component.literal(value).setStyle(node.getStyle());
            } else {
                int localStart = overlapStart - nodeStart;
                int localEnd = overlapEnd - nodeStart;
                String before = value.substring(0, localStart);
                Matcher number = keepRightEdge && !inserted[0] ? TRAILING_NUMBER.matcher(before) : null;
                int split = number != null && number.find() ? number.start() : before.length();
                result = Component.literal(before.substring(0, split)).setStyle(node.getStyle());
                String legacy = activeLegacyCodes(before);

                if (!inserted[0]) {
                    int widthOrig = width.applyAsInt(Component.literal(original).setStyle(effectiveStyle));
                    MutableComponent translatedText = Component.literal("");
                    appendStyled(translatedText, legacy + translated, effectiveStyle);
                    int widthDelta = widthOrig - width.applyAsInt(translatedText);
                    Component spacer = widthDelta == 0 || !aligned ? Component.empty()
                            : Component.literal(new String(Character.toChars(0xD0000 + widthDelta)))
                                    .setStyle(Style.EMPTY.withFont(SPACE_FONT));
                    if (keepRightEdge) result.append(spacer);
                    if (split < before.length()) {
                        result.append(Component.literal(activeLegacyCodes(before.substring(0, split)) + before.substring(split))
                                .setStyle(node.getStyle()));
                    }
                    result.append(translatedText);
                    if (!keepRightEdge) result.append(spacer);
                    inserted[0] = true;
                }

                if (localEnd < value.length()) {
                    result.append(Component.literal(legacy + value.substring(localEnd)).setStyle(node.getStyle()));
                }
            }
            offset[0] = nodeEnd;
        }

        for (Component sibling : node.getSiblings()) {
            result.append(copyReplacingLabel(
                    sibling, effectiveStyle, start, end,
                    original, translated, keepRightEdge, aligned, offset, inserted));
        }
        return result;
    }

    static String accentCode(Component original) {
        List<TextColor> colors = new ArrayList<>();
        original.visitUnbounded((style, value) -> {
            if (!isIconFont(style) && style.getColor() != null && value.codePoints().anyMatch(Character::isLetter)) {
                colors.add(style.getColor());
            }
            return java.util.Optional.empty();
        }, Style.EMPTY);
        if (colors.isEmpty()) return "";
        TextColor accent = colors.getFirst();
        for (TextColor color : colors) {
            if (!color.equals(colors.getFirst())) {
                accent = color;
                break;
            }
        }
        return String.format("§#%06X", accent.getValue() & 0xFFFFFF);
    }

    static String activeLegacyCodes(String text) {
        String active = "";
        for (int i = 0; i + 1 < text.length(); i++) {
            if (text.charAt(i) != '§') continue;
            char code = Character.toLowerCase(text.charAt(i + 1));
            boolean color = code == 'r' || Character.digit(code, 16) >= 0;
            if (color) active = text.substring(i, i + 2);
            if (!color) active += text.substring(i, i + 2);
            i++;
        }
        return active;
    }

    private static Component rebuild(String translated, List<Component> icons, Style rootStyle,
                                boolean dialogue, String original) {
        return rebuild(translated, icons, rootStyle, dialogue, original, true);
    }

    static Component rebuildChat(String translated, List<Component> icons, Style rootStyle, String original) {
        return rebuild(translated, icons, rootStyle, false, original, false);
    }

    private static Component rebuild(String translated, List<Component> icons, Style rootStyle,
                                boolean dialogue, String original, boolean align) {
        MutableComponent result = Component.literal("");

        Style baseStyle = rootStyle != null ? rootStyle : Style.EMPTY;
        boolean keepBold = dialogue && baseStyle.isBold();
        Style resetStyle = baseStyle.withBold(keepBold).withUnderlined(false).withStrikethrough(false);
        if (resetStyle.getColor() == null) {
            resetStyle = resetStyle.withColor(ChatFormatting.WHITE);
        }
        if (!baseStyle.isItalic()) {
            resetStyle = resetStyle.withItalic(false);
        }
        Style current = baseStyle;
        boolean ownColor = false;
        StringBuilder buf = new StringBuilder();
        int iconIdx = 0;
        boolean[] usedIcons = dialogue ? new boolean[icons.size()] : null;

        String[] originalRuns = align ? alignmentRuns(translated, original, icons) : null;
        MutableComponent run = Component.literal("");
        int runIdx = 0;

        for (int i = 0; i < translated.length(); i++) {

            if (translated.startsWith("<em>", i)) {
                if (buf.length() > 0) {
                    appendStyled(run, buf.toString(), current);
                    buf.setLength(0);
                }
                flushRun(result, run, originalRuns, runIdx++, baseStyle);
                run = Component.literal("");
                int selected = dialogue ? selectIcon(icons, usedIcons, current.getColor()) : iconIdx++;
                if (selected >= 0 && selected < icons.size()) {
                    Component icon = icons.get(selected);
                    MutableComponent fixedIcon = icon.copy();
                    fixedIcon.setStyle(icon.getStyle());
                    result.append(fixedIcon);
                }

                i += 3;
                continue;
            }

            char c = translated.charAt(i);
            if (dialogue && c == '[' && !ownColor) {
                int end = translated.indexOf(']', i);
                if (end >= 0 && translated.indexOf('§', i) > end || end >= 0 && translated.indexOf('§', i) < 0) {
                    if (buf.length() > 0) {
                        appendStyled(run, buf.toString(), current);
                        buf.setLength(0);
                    }
                    appendStyled(run, translated.substring(i, end + 1),
                            baseStyle.withColor(ChatFormatting.LIGHT_PURPLE));
                    i = end;
                    continue;
                }
            }
            if (c == '§' && i + 1 < translated.length()) {

                if (buf.length() > 0) {
                    appendStyled(run, buf.toString(), current);
                    buf.setLength(0);
                }

                char code = translated.charAt(i + 1);
                if (code == '#' && i + 7 < translated.length()) {
                    String hex = translated.substring(i + 2, i + 8);
                    try {
                        current = resetStyle.withColor(Integer.parseInt(hex, 16));
                        ownColor = true;
                        i += 7;
                        continue;
                    } catch (NumberFormatException ignored) {}
                }
                ChatFormatting fmt = ChatFormatting.getByCode(code);

                if (fmt != null) {
                    if (fmt == ChatFormatting.RESET) {
                        current = resetStyle;
                        ownColor = false;
                    } else if (TextColor.fromLegacyFormat(fmt) != null) {
                        current = resetStyle.withColor(fmt);
                        ownColor = true;
                    } else {
                        current = current.applyFormat(fmt);
                    }
                    i++;
                } else {
                    buf.append(c);
                }
            } else {
                buf.append(c);
            }
        }

        if (buf.length() > 0) {
            appendStyled(run, buf.toString(), current);
        }
        flushRun(result, run, originalRuns, runIdx, baseStyle);
        return result;
    }

    private static String[] alignmentRuns(String translated, String original, List<Component> icons) {
        Minecraft client = Minecraft.getInstance();
        if (original == null || client != null && client.font == null) return null;
        int spacers = 0;
        for (Component icon : icons) {
            FontDescription font = icon.getStyle().getFont();
            if (font != null && font.toString().contains("minecraft:space")) spacers++;
        }
        if (spacers < 2) return null;
        String[] originalRuns = plainRuns(original);
        return originalRuns.length == plainRuns(translated).length ? originalRuns : null;
    }

    private static String[] plainRuns(String value) {
        String[] runs = value.split("<em>", -1);
        for (int i = 0; i < runs.length; i++)
            runs[i] = runs[i].replaceAll("§(?:#[0-9a-fA-F]{6}|.)", "");
        return runs;
    }

    private static void flushRun(MutableComponent result, MutableComponent run, String[] originalRuns,
                                 int index, Style baseStyle) {
        if (originalRuns == null || index >= originalRuns.length) {
            result.append(run);
            return;
        }
        int delta = width.applyAsInt(Component.literal(originalRuns[index]).setStyle(baseStyle))
                - width.applyAsInt(run);
        if (delta <= 0) {
            result.append(run);
            return;
        }
        int before = delta / 2;
        appendSpacer(result, before);
        result.append(run);
        appendSpacer(result, delta - before);
    }

    private static void appendSpacer(MutableComponent result, int pixels) {
        if (pixels <= 0) return;
        result.append(Component.literal(new String(Character.toChars(0xD0000 + pixels)))
                .setStyle(Style.EMPTY.withFont(SPACE_FONT)));
    }

    public static List<MutableComponent> wrap(Component text, int width) {
        List<MutableComponent> result = new ArrayList<>();
        for (FormattedText line : Minecraft.getInstance().font
                .splitIgnoringLanguage(text, width)) {
            MutableComponent copy = Component.literal("");
            line.visitUnbounded((style, value) -> {
                copy.append(Component.literal(value).setStyle(style));
                return java.util.Optional.empty();
            }, Style.EMPTY);
            result.add(copy);
        }
        return result;
    }

    private static int selectIcon(List<Component> icons, boolean[] used, TextColor color) {
        if (icons.isEmpty()) return -1;
        if (color != null) {
            int rgb = color.getValue() & 0xFFFFFF;
            for (int i = 0; i < icons.size(); i++) {
                TextColor iconColor = icons.get(i).getStyle().getColor();
                if (!used[i] && iconColor != null
                        && (iconColor.getValue() & 0xFFFFFF) == rgb) {
                    used[i] = true;
                    return i;
                }
            }
        }
        for (int i = 0; i < icons.size(); i++) {
            if (!used[i]) {
                used[i] = true;
                return i;
            }
        }
        return -1;
    }

    private static void appendStyled(MutableComponent result, String value, Style style) {
        if (value == null || value.isEmpty()) return;

        FontDescription font = style.getFont();
        String fontName = font == null ? "" : font.toString();
        boolean isDialogue = fontName.contains("hud/dialogue/text/");
        boolean canUseCyrillicPixel = !isDialogue
                && (fontName.contains("wynncraft")
                || fontName.contains("banner")
                || fontName.contains("tooltip")
                || fontName.contains("offset")
                || fontName.contains("interface")
                || fontName.contains("prefix")
                || fontName.contains("chat")
                || fontName.isEmpty()
                || fontName.equals("minecraft:default"));

        StringBuilder run = new StringBuilder();
        Integer runType = null;

        for (int offset = 0; offset < value.length();) {
            int codePoint = value.codePointAt(offset);
            int charCount = Character.charCount(codePoint);

            int type = 0;
            if (codePoint >= 0xC0000 && codePoint <= 0xDFFFF) {
                type = 1;
            } else if (canUseCyrillicPixel && useCyrillicFontFor(value, offset)) {
                type = 2;
            }

            if (runType != null && runType != type) {
                flushStyledRun(result, run.toString(), style, runType);
                run.setLength(0);
            }
            runType = type;
            run.appendCodePoint(codePoint);
            offset += charCount;
        }

        if (run.length() > 0 && runType != null) {
            flushStyledRun(result, run.toString(), style, runType);
        }
    }

    private static void flushStyledRun(MutableComponent result, String text, Style style, int runType) {
        if (runType == 1) {
            result.append(Component.literal(text).setStyle(Style.EMPTY.withFont(SPACE_FONT)));
        } else if (runType == 2) {
            result.append(Component.literal(text).setStyle(style.withFont(WYNNCRAFT_CYRILLIC_FONT)));
        } else {
            result.append(Component.literal(text).setStyle(style));
        }
    }

    private static boolean isCyrillic(int codePoint) {
        Character.UnicodeBlock block = Character.UnicodeBlock.of(codePoint);
        return block == Character.UnicodeBlock.CYRILLIC
                || block == Character.UnicodeBlock.CYRILLIC_SUPPLEMENTARY
                || block == Character.UnicodeBlock.CYRILLIC_EXTENDED_A
                || block == Character.UnicodeBlock.CYRILLIC_EXTENDED_B;
    }

    private static boolean useCyrillicFontFor(String value, int offset) {
        int codePoint = value.codePointAt(offset);
        if (isCyrillic(codePoint)) return true;
        if (!Character.isWhitespace(codePoint)) return false;

        int before = offset;
        while (before > 0) {
            int previous = value.codePointBefore(before);
            if (!Character.isWhitespace(previous)) {
                if (isCyrillic(previous)) return true;
                break;
            }
            before -= Character.charCount(previous);
        }

        int after = offset + Character.charCount(codePoint);
        while (after < value.length()) {
            int next = value.codePointAt(after);
            if (!Character.isWhitespace(next)) return isCyrillic(next);
            after += Character.charCount(next);
        }
        return false;
    }

}
