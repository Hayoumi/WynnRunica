package com.WynnRunica;

import java.util.HashMap;
import java.util.Locale;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.function.BooleanSupplier;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

public final class QuestNameTranslator {
    private static final Map<String, String> ENTRIES = new HashMap<>();
    private static final Map<String, String> REVERSE_ENTRIES = new HashMap<>();
    private static final Map<String, String> CACHE = new ConcurrentHashMap<>();
    private static volatile BooleanSupplier enabledCheck = QuestNameTranslator::defaultEnabled;

    private static boolean defaultEnabled() {
        try {
            return Config.isTranslationEnabled() && Config.isEnabled("Задачи квестов") && Config.isQuestNamesRu();
        } catch (Throwable ignored) {
            return false;
        }
    }

    private static final Pattern COLOR_PREFIX = Pattern.compile("^((?:§(?:#[0-9a-fA-F]{6}|.))+)(.*)$");
    private static final Pattern LEVEL_SUFFIX = Pattern.compile("^(.*?)(\\s*\\[(?:Lv|Ур)\\.\\s*\\d+])$");
    private static final Pattern MINI_PREFIX = Pattern.compile("^Mini-Quest\\s*-\\s*(.+)$", Pattern.CASE_INSENSITIVE);
    private static final Pattern RU_MINI_PREFIX = Pattern.compile("^Мини-квест\\s*-\\s*(.+)$", Pattern.CASE_INSENSITIVE);
    private static final Pattern BANNER_PREFIX = Pattern.compile(
            "^(New Quest Started|Quest Started|Quest Completed)\\s*:\\s*(.+)$", Pattern.CASE_INSENSITIVE);
    private static final Pattern QUEST_REQ = Pattern.compile(
            "^(.*?)(Quest Req:\\s*)((?:§(?:#[0-9a-fA-F]{6}|.))*)([^§\\[\\n]+?)(\\s*(?:§.*|\\[.*)?)$");

    private static final Pattern CONTENT_QUEST = Pattern.compile(
            "^(.*[✔✖].*?)Quest:\\s*((?:§(?:#[0-9a-fA-F]{6}|[0-9a-fk-orA-FK-OR]))*)(.+)$");

    private QuestNameTranslator() {}

    public static String translateContentRequirement(String text) {
        if (text == null || !text.contains("Quest:")) return null;
        Matcher m = CONTENT_QUEST.matcher(text);
        if (!m.matches()) return null;
        String name = m.group(3).trim();
        String ru = enabledCheck.getAsBoolean() ? lookupDirect(name) : null;
        String codes = m.group(2).isEmpty() ? "§f" : m.group(2);
        return m.group(1) + "Квест: " + codes + (ru != null ? ru : name);
    }

    public static void clear() {
        ENTRIES.clear();
        REVERSE_ENTRIES.clear();
        CACHE.clear();
    }

    public static void clearCache() {
        CACHE.clear();
    }

    public static void put(String en, String ru) {
        if (en == null || ru == null) return;
        String cleanEn = stripDecor(en);
        String key = normalizeKey(cleanEn);
        String val = ru.trim();
        if (!key.isEmpty() && !val.isEmpty()) {
            ENTRIES.put(key, val);
            REVERSE_ENTRIES.putIfAbsent(normalizeKey(val), cleanEn);
        }
    }

    public static String toEnglish(String name) {
        if (name == null || name.isBlank()) return name;
        String clean = stripDecor(name);
        if (clean.isEmpty()) return clean;
        String direct = REVERSE_ENTRIES.get(normalizeKey(clean));
        if (direct != null) return direct;

        Matcher lvl = LEVEL_SUFFIX.matcher(clean);
        if (lvl.matches()) {
            String base = REVERSE_ENTRIES.get(normalizeKey(lvl.group(1)));
            if (base != null) return base;
        }

        Matcher ruMini = RU_MINI_PREFIX.matcher(clean);
        if (ruMini.matches()) {
            String base = REVERSE_ENTRIES.get(normalizeKey(ruMini.group(1)));
            if (base != null) return "Mini-Quest - " + base;
        }
        return clean;
    }

    public static int size() {
        return ENTRIES.size();
    }

    public static boolean isKnown(String name) {
        if (name == null || name.isBlank()) return false;
        String clean = stripDecor(name);
        if (ENTRIES.containsKey(normalizeKey(clean))) return true;
        Matcher lvl = LEVEL_SUFFIX.matcher(clean);
        if (lvl.matches() && ENTRIES.containsKey(normalizeKey(lvl.group(1)))) return true;
        Matcher mini = MINI_PREFIX.matcher(clean);
        return mini.matches() && ENTRIES.containsKey(normalizeKey(mini.group(1)));
    }

    public static String lookupDirect(String name) {
        if (name == null || name.isBlank()) return null;
        String clean = stripDecor(name);
        String direct = ENTRIES.get(normalizeKey(clean));
        if (direct != null) return direct;

        Matcher lvl = LEVEL_SUFFIX.matcher(clean);
        if (lvl.matches()) {
            String base = ENTRIES.get(normalizeKey(lvl.group(1)));
            if (base != null) {
                return base + lvl.group(2).replace("Lv.", "Ур.");
            }
        }

        Matcher mini = MINI_PREFIX.matcher(clean);
        if (mini.matches()) {
            String base = ENTRIES.get(normalizeKey(mini.group(1)));
            if (base != null) {
                return "Мини-квест - " + base;
            }
        }
        return null;
    }

    public static String translate(String original) {
        if (original == null || original.isBlank()) return original;
        if (!enabledCheck.getAsBoolean()) return original;

        String cached = CACHE.get(original);
        if (cached != null) return cached;

        String result = compute(original);
        CACHE.put(original, result);
        return result;
    }

    public static String translateBannerValue(String originalEn, String translatedBanner) {
        if (originalEn == null || translatedBanner == null || !enabledCheck.getAsBoolean()) {
            return translatedBanner;
        }
        Matcher m = BANNER_PREFIX.matcher(stripDecor(originalEn));
        if (!m.matches()) return translatedBanner;
        String questEn = m.group(2).trim();
        String questRu = lookupDirect(questEn);
        if (questRu == null || questRu.equals(questEn)) return translatedBanner;
        int idx = translatedBanner.lastIndexOf(questEn);
        if (idx < 0) return translatedBanner;
        return translatedBanner.substring(0, idx) + questRu + translatedBanner.substring(idx + questEn.length());
    }

    public static String translateRequirementLine(String original) {
        if (original == null || !original.contains("Quest Req:")) return original;
        Matcher m = QUEST_REQ.matcher(original);
        if (!m.matches()) return original;
        String prefix = m.group(1);
        String colorCodes = m.group(3);
        String questName = m.group(4).trim();
        String tail = m.group(5);
        if (questName.equalsIgnoreCase("None") || questName.startsWith("#")) return original;

        String ruName = enabledCheck.getAsBoolean() ? lookupDirect(questName) : null;
        String finalName = ruName != null ? ruName : questName;
        String finalTail = tail.replace("[Lv. ", "[Ур. ").replace("[Lv.", "[Ур.");
        return prefix + "Требуется квест: " + colorCodes + finalName + finalTail;
    }

    private static String compute(String original) {
        String prefix = "";
        String body = original;
        Matcher cm = COLOR_PREFIX.matcher(original);
        if (cm.matches()) {
            prefix = cm.group(1);
            body = cm.group(2);
        }
        String trimmed = body.trim();
        if (trimmed.isEmpty()) return original;

        String direct = lookupDirect(trimmed);
        if (direct != null) return prefix + direct;

        Matcher banner = BANNER_PREFIX.matcher(trimmed);
        if (banner.matches()) {
            String kind = banner.group(1).toLowerCase(Locale.ROOT);
            String questEn = banner.group(2).trim();
            String questRu = lookupDirect(questEn);
            if (questRu != null) {
                String ruKind = kind.contains("completed") ? "Квест завершён: " : "Новый квест: ";
                return prefix + ruKind + questRu;
            }
        }
        return original;
    }

    private static String stripDecor(String raw) {
        return raw.replaceAll("§(?:#[0-9a-fA-F]{6}|.)", "").trim();
    }

    private static String normalizeKey(String raw) {
        return stripDecor(raw)
                .replace('\u2019', '\'')
                .replaceAll("\\s+", " ")
                .toLowerCase(Locale.ROOT);
    }

    static void setEnabledForTest(boolean enabled) {
        enabledCheck = () -> enabled;
        CACHE.clear();
    }

    static void resetForTest() {
        enabledCheck = QuestNameTranslator::defaultEnabled;
        CACHE.clear();
    }
}
