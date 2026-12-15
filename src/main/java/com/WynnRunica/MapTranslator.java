package com.WynnRunica;

import java.util.HashMap;
import java.util.Locale;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.function.BooleanSupplier;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

public final class MapTranslator {
    private static final Map<String, String> ENTRIES = new HashMap<>();
    private static final Map<String, String> CACHE = new ConcurrentHashMap<>();
    private static volatile BooleanSupplier enabledCheck =
            () -> Config.isTranslationEnabled() && Config.isEnabled("Карта Wynntils");
    private static final Pattern COLOR_PREFIX = Pattern.compile("^((?:§(?:#[0-9a-fA-F]{6}|.))+)(.*)$");
    private static final Pattern FAST_TRAVEL = Pattern.compile("^Fast Travel:\\s*(.+)$", Pattern.CASE_INSENSITIVE);
    private static final Pattern CORRUPTED = Pattern.compile("^Corrupted\\s+(.+)$", Pattern.CASE_INSENSITIVE);
    private static final Pattern LEVEL_TAG = Pattern.compile("\\[Lv\\.\\s*(\\d+)]");

    private MapTranslator() {}

    public static void clear() {
        ENTRIES.clear();
        CACHE.clear();
    }

    public static void clearCache() {
        CACHE.clear();
    }

    public static void put(String en, String ru) {
        if (en == null || ru == null) return;
        String key = normalizeKey(en);
        String val = ru.trim();
        if (!key.isEmpty() && !val.isEmpty()) {
            ENTRIES.put(key, val);
        }
    }

    public static int size() {
        return ENTRIES.size();
    }

    static String lookupDirect(String name) {
        if (name == null || name.isBlank()) return null;
        return ENTRIES.get(normalizeKey(name));
    }

    public static String translateLabel(String original) {
        if (original == null || original.isBlank()) return original;
        if (!enabledCheck.getAsBoolean()) return original;

        String cached = CACHE.get(original);
        if (cached != null) return cached;

        String result = compute(original);
        CACHE.put(original, result);
        return result;
    }

    public static String translatePoiName(String original) {
        return translateLabel(original);
    }

    private static String compute(String original) {
        String prefix = "";
        String body = original;
        Matcher colorMatcher = COLOR_PREFIX.matcher(original);
        if (colorMatcher.matches()) {
            prefix = colorMatcher.group(1);
            body = colorMatcher.group(2);
        }

        String trimmed = body.trim();
        if (trimmed.isEmpty()) return original;

        String translated = resolveText(trimmed);
        if (translated != null) {
            return prefix + translated;
        }

        String withLevel = LEVEL_TAG.matcher(trimmed).replaceAll("[Ур. $1]");
        if (!withLevel.equals(trimmed)) {
            return prefix + withLevel;
        }

        return original;
    }

    private static String resolveText(String text) {
        String direct = ENTRIES.get(normalizeKey(text));
        if (direct != null) return direct;

        Matcher fastTravel = FAST_TRAVEL.matcher(text);
        if (fastTravel.matches()) {
            String target = fastTravel.group(1).trim();
            String translatedTarget = resolveText(target);
            return "Быстрое перемещение: " + (translatedTarget != null ? translatedTarget : target);
        }

        Matcher corrupted = CORRUPTED.matcher(text);
        if (corrupted.matches()) {
            String target = corrupted.group(1).trim();
            String translatedTarget = resolveText(target);
            if (translatedTarget != null) {
                return "Искаж.: " + translatedTarget;
            }
        }

        String npc = NpcNameResolver.resolve(text);
        if (npc != null && !npc.equals(text)) return npc;

        String gui = TranslationManager.guiTranslations.get(text);
        if (gui != null && !gui.isBlank()) {
            return gui.replaceAll("§(?:#[0-9a-fA-F]{6}|.)", "").trim();
        }

        return null;
    }

    private static String normalizeKey(String raw) {
        return raw.replaceAll("§(?:#[0-9a-fA-F]{6}|.)", "")
                .replace('\u2019', '\'')
                .replaceAll("\\s+", " ")
                .trim()
                .toLowerCase(Locale.ROOT);
    }

    static void setEnabledForTest(boolean enabled) {
        enabledCheck = () -> enabled;
        CACHE.clear();
    }

    static void resetForTest() {
        enabledCheck = () -> Config.isTranslationEnabled() && Config.isEnabled("Карта Wynntils");
        CACHE.clear();
    }
}
