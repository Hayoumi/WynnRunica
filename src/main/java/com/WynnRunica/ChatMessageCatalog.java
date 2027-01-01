package com.WynnRunica;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import net.fabricmc.loader.api.FabricLoader;

import java.io.Reader;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

final class ChatMessageCatalog {
    private static final Pattern LEADING_LAYOUT = Pattern.compile(
            "^((?:§(?:#[0-9a-fA-F]{6}|[0-9a-fA-FklmnorKLMNOR]))*)[ \\t]+");
    private static final Pattern SLOT = Pattern.compile("<(num|actor|territory|area)>");
    private static final Pattern PLURAL = Pattern.compile("<pl:([^|<>]*)\\|([^|<>]*)\\|([^|<>]*)>");
    private static final Pattern CODE = Pattern.compile("§(?:#[0-9a-fA-F]{6}|.)");
    private static final Pattern NOT_TEXT_CODES = Pattern.compile("§(?:#[0-9a-fA-F]{6}|.)|<em>");
    private static final Pattern NOT_TEXT = Pattern.compile("§(?:#[0-9a-fA-F]{6}|.)|<em>|\\s+|<(?:num|actor|territory|area)>");
    private static volatile List<Rule> rules = List.of();

    private static final class Line {
        Pattern pattern;
        List<String> slots = new ArrayList<>();
        String ru;
        String lead = "";
        int baseSlot = -1;
        int baseOffset;
    }

    private static final class Rule {
        List<Line> lines = new ArrayList<>();
        int slots;
        int literal;
    }

    private ChatMessageCatalog() {}

    static void reload() {
        Path file = FabricLoader.getInstance().getConfigDir().resolve("WynnRunica/chat/messages.json");
        TranslationLoader.copyBundledJsonIfMissing("chat", file.getParent());
        if (!Files.isRegularFile(file)) throw new IllegalStateException("chat/messages.json is missing");
        loadFrom(file);
    }

    static void loadFrom(Path file) {
        List<Rule> loaded = new ArrayList<>();
        try (Reader reader = Files.newBufferedReader(file, StandardCharsets.UTF_8)) {
            JsonObject root = JsonParser.parseReader(reader).getAsJsonObject();
            if (root.get("schemaVersion").getAsInt() != 2 || !"chat-messages".equals(root.get("domain").getAsString())) {
                throw new IllegalArgumentException("invalid chat catalog");
            }
            for (JsonElement item : root.getAsJsonArray("entries")) {
                Rule rule = new Rule();
                for (JsonElement element : item.getAsJsonObject().getAsJsonArray("lines")) {
                    JsonObject row = element.getAsJsonObject();
                    Line line = line(normalizeLayout(row.get("en").getAsString()), row.get("ru").getAsString());
                    rule.lines.add(line);
                    rule.slots += line.slots.size();
                    rule.literal += SLOT.matcher(NOT_TEXT_CODES.matcher(row.get("en").getAsString()).replaceAll("")).replaceAll("").length();
                }
                if (!rule.lines.isEmpty()) loaded.add(rule);
            }
        } catch (Exception error) {
            throw new IllegalStateException("invalid chat/messages.json: " + error.getMessage(), error);
        }
        rules = loaded;
    }

    private static Line line(String en, String ru) {
        Line line = new Line();
        line.ru = ru;
        StringBuilder regex = new StringBuilder();
        Matcher slot = SLOT.matcher(en);
        int at = 0;
        while (slot.find()) {
            regex.append(Pattern.quote(en.substring(at, slot.start())));
            if (slot.group(1).equals("num")) {
                regex.append("([+\\-]?\\d+(?:[.,/]\\d+)*)");
            } else if (slot.group(1).equals("actor") && isSinglePlayerSlot(en, slot.start(), slot.end())) {
                regex.append("((?:§(?:#[0-9a-fA-F]{6}|.))?[A-Za-z0-9_]{2,20}(?:§r)?)");
            } else {
                regex.append("(.{1,64}?)");
            }
            line.slots.add(slot.group(1));
            at = slot.end();
        }
        regex.append(Pattern.quote(en.substring(at)));
        line.pattern = Pattern.compile(regex.toString());
        findBase(line, en);
        return line;
    }

    private static boolean isSinglePlayerSlot(String en, int slotStart, int slotEnd) {
        if (slotEnd != en.length()) return false;
        String before = NOT_TEXT_CODES.matcher(en.substring(0, slotStart)).replaceAll("").trim();
        return before.equals("Thank") || before.equals("Claim LootThank") || before.equals("by");
    }

    private static void findBase(Line line, String en) {
        Matcher skip = NOT_TEXT.matcher(en);
        int at = 0;
        int slots = 0;
        int slotEnd = 0;
        int leadEnd = -1;
        while (at < en.length() && skip.region(at, en.length()).lookingAt()) {
            if (SLOT.matcher(skip.group()).matches()) {
                if (leadEnd < 0) leadEnd = at;
                slots++;
                slotEnd = skip.end();
            }
            at = skip.end();
        }
        if (leadEnd < 0) leadEnd = at;
        line.lead = en.substring(0, leadEnd).stripTrailing();
        if (at == en.length()) return;
        line.baseSlot = slots;
        line.baseOffset = at - slotEnd;
    }

    static String translate(String message, String[] codes) {
        String[] lines = message.split("\n", -1);
        String best = null;
        int bestSlots = Integer.MAX_VALUE;
        int bestLiteral = -1;
        boolean conflict = false;
        for (Rule rule : rules) {
            if (rule.lines.size() != lines.length) continue;
            String candidate = apply(rule, message, lines, codes);
            if (candidate == null) continue;
            if (rule.literal > bestLiteral || rule.literal == bestLiteral && rule.slots < bestSlots) {
                bestLiteral = rule.literal;
                bestSlots = rule.slots;
                best = candidate;
                conflict = false;
            } else if (rule.literal == bestLiteral && rule.slots == bestSlots && !candidate.equals(best)) {
                conflict = true;
            }
        }
        if (conflict) return message;
        if (best != null) return best;
        if (lines.length > 1) return translateLineByLine(message, lines, codes);
        return null;
    }

    private static String translateLineByLine(String message, String[] lines, String[] codes) {
        String[] translated = new String[lines.length];
        boolean anyRule = false;
        boolean hasBannerHeader = false;
        int lineStart = 0;
        for (int i = 0; i < lines.length; i++) {
            int lineEnd = lineStart + lines[i].length();
            if (!lines[i].isBlank()) {
                String single = matchSingleLine(lines[i], message, codes, lineStart, lineEnd);
                if (single != null) {
                    translated[i] = single;
                    anyRule = true;
                    String plain = CODE.matcher(lines[i]).replaceAll("").strip();
                    if (plain.startsWith("[") && plain.endsWith("]") && plain.contains("Completed")) {
                        hasBannerHeader = true;
                    }
                }
            }
            lineStart = lineEnd + 1;
        }
        if (!anyRule) return null;

        StringBuilder out = new StringBuilder();
        lineStart = 0;
        for (int i = 0; i < lines.length; i++) {
            int lineEnd = lineStart + lines[i].length();
            if (i > 0) out.append("\n§r");
            if (translated[i] != null) {
                out.append(translated[i]);
            } else if (hasBannerHeader && !lines[i].isBlank()) {
                String place = translateBannerLine(lines[i], message, codes, lineStart, lineEnd);
                out.append(place != null ? place : colored(message, lineStart, lineEnd, codes, ""));
            } else {
                out.append(colored(message, lineStart, lineEnd, codes, ""));
            }
            lineStart = lineEnd + 1;
        }
        return out.toString();
    }

    private static String matchSingleLine(String rawLine, String message, String[] codes, int lineStart, int lineEnd) {
        String normalized = normalizeLayout(rawLine);
        int shift = lineEnd - normalized.length();
        String best = null;
        int bestSlots = Integer.MAX_VALUE;
        int bestLiteral = -1;
        boolean conflict = false;
        for (Rule rule : rules) {
            if (rule.lines.size() != 1) continue;
            Line line = rule.lines.getFirst();
            if (line.ru.isBlank()) continue;
            Matcher found = line.pattern.matcher(normalized);
            if (!found.matches()) continue;
            StringBuilder candidate = new StringBuilder();
            Matcher layout = LEADING_LAYOUT.matcher(rawLine);
            if (layout.find()) candidate.append(rawLine, 0, layout.end());
            candidate.append(fill(line, found, message, codes, shift));
            String value = candidate.toString();
            if (rule.literal > bestLiteral || rule.literal == bestLiteral && rule.slots < bestSlots) {
                bestLiteral = rule.literal;
                bestSlots = rule.slots;
                best = value;
                conflict = false;
            } else if (rule.literal == bestLiteral && rule.slots == bestSlots && !value.equals(best)) {
                conflict = true;
            }
        }
        return conflict ? null : best;
    }

    private static String translateBannerLine(String rawLine, String message, String[] codes, int lineStart, int lineEnd) {
        String plain = CODE.matcher(rawLine).replaceAll("").strip();
        if (plain.isEmpty() || plain.startsWith("-") || plain.startsWith("+")) return null;
        String ru = MapTranslator.lookupDirect(plain);
        if (ru == null || ru.equals(plain)) {
            String questRu = QuestNameTranslator.translate(plain);
            if (questRu != null && !questRu.equals(plain)) ru = questRu;
        }
        if (ru == null || ru.equals(plain)) return null;
        int idx = rawLine.indexOf(plain);
        if (idx < 0) return null;
        String styleCode = lineStart + idx < codes.length ? codes[lineStart + idx] : "";
        return rawLine.substring(0, idx) + styleCode + ru + rawLine.substring(idx + plain.length());
    }

    private static String apply(Rule rule, String message, String[] lines, String[] codes) {
        StringBuilder output = new StringBuilder();
        boolean translated = false;
        int lineStart = 0;
        for (int i = 0; i < lines.length; i++) {
            Line line = rule.lines.get(i);
            String normalized = normalizeLayout(lines[i]);
            Matcher found = line.pattern.matcher(normalized);
            if (!found.matches()) return null;
            if (i > 0) output.append("\n§r");
            int lineEnd = lineStart + lines[i].length();
            if (line.ru.isBlank()) {
                output.append(colored(message, lineStart, lineEnd, codes, ""));
            } else {
                translated = true;
                Matcher layout = LEADING_LAYOUT.matcher(lines[i]);
                if (layout.find()) output.append(lines[i], 0, layout.end());
                output.append(fill(line, found, message, codes, lineEnd - normalized.length()));
            }
            lineStart = lineEnd + 1;
        }
        if (!translated) return message;
        return output.toString();
    }

    private static String fill(Line line, Matcher found, String message, String[] codes, int shift) {
        String base = "";
        if (line.baseSlot == 0) base = codes[shift + line.baseOffset];
        if (line.baseSlot > 0) base = codes[shift + found.end(line.baseSlot) + line.baseOffset];

        StringBuilder out = new StringBuilder();
        int at = 0;
        if (line.ru.startsWith(line.lead)) at = line.lead.length();
        out.append(line.ru, 0, at).append(base);

        String active = base;
        String number = null;
        boolean[] used = new boolean[line.slots.size()];
        Matcher slot = SLOT.matcher(line.ru);
        while (slot.find()) {
            String piece = line.ru.substring(at, slot.start());
            out.append(plural(piece, number));
            active = activeCode(active, piece);
            String value = slot.group();
            for (int i = 0; i < used.length; i++) {
                if (used[i] || !line.slots.get(i).equals(slot.group(1))) continue;
                used[i] = true;
                int sStart = shift + found.start(i + 1);
                int sEnd = shift + found.end(i + 1);
                if (slot.group(1).equals("area")) {
                    String captured = message.substring(sStart, sEnd);
                    String plain = CODE.matcher(captured).replaceAll("").strip();
                    String mapRu = MapTranslator.lookupDirect(plain);
                    if (mapRu != null && !mapRu.isBlank() && !mapRu.equals(plain)) {
                        String leadColor = sStart < codes.length ? codes[sStart] : "";
                        String trailReset = !leadColor.isEmpty() && !leadColor.equals(active) ? active : "";
                        value = leadColor + captured.replace(plain, mapRu) + trailReset;
                    } else {
                        value = colored(message, sStart, sEnd, codes, active);
                    }
                } else {
                    value = colored(message, sStart, sEnd, codes, active);
                }
                if (slot.group(1).equals("num")) number = found.group(i + 1);
                break;
            }
            out.append(value);
            at = slot.end();
        }
        return out.append(plural(line.ru.substring(at), number)).toString();
    }

    private static String plural(String piece, String number) {
        Matcher token = PLURAL.matcher(piece);
        StringBuilder out = new StringBuilder();
        while (token.find()) {
            String[] forms = {token.group(1), token.group(2), token.group(3)};
            token.appendReplacement(out, Matcher.quoteReplacement(TranslationManager.pluralForm(number, forms)));
        }
        return token.appendTail(out).toString();
    }

    private static String colored(String message, int start, int end, String[] codes, String active) {
        StringBuilder out = new StringBuilder();
        String last = active;
        for (int i = start; i < end; i++) {
            if (!codes[i].isEmpty() && !codes[i].equals(last)) {
                out.append(codes[i]);
                last = codes[i];
            }
            out.append(message.charAt(i));
        }
        if (!last.equals(active)) out.append(active);
        return out.toString();
    }

    private static String activeCode(String active, String piece) {
        Matcher code = CODE.matcher(piece);
        while (code.find()) {
            char kind = Character.toLowerCase(code.group().charAt(1));
            boolean color = kind == '#' || kind == 'r' || Character.digit(kind, 16) >= 0;
            if (color) active = code.group();
            if (!color) active += code.group();
        }
        return active;
    }

    static String normalizeLayout(String line) {
        if (line.isBlank()) return "";
        return LEADING_LAYOUT.matcher(line).replaceFirst("$1");
    }
}
