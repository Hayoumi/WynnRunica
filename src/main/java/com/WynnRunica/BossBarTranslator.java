package com.WynnRunica;

import com.google.gson.JsonArray;
import com.google.gson.JsonObject;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.text.MutableText;
import net.minecraft.text.Style;
import net.minecraft.text.Text;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.StandardOpenOption;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.WeakHashMap;
import java.util.concurrent.ConcurrentHashMap;
import java.util.function.BooleanSupplier;
import java.util.regex.Pattern;

public final class BossBarTranslator {
    private static final Map<Text, Text> CACHE = new WeakHashMap<>();
    private static final Pattern LEVEL_BAR = Pattern.compile("^(?:§.)*Lv\\. \\d+.* - (?:§.)*[\\d.,]+% XP$");
    private static final boolean DEBUG = Boolean.getBoolean("wynnrunica.debug");
    private static final Set<String> REMEMBERED = ConcurrentHashMap.newKeySet();
    private static volatile BooleanSupplier npcEnabled =
            () -> Config.isTranslationEnabled() && Config.isEnabled("Имена NPC");
    private static volatile BooleanSupplier chatEnabled =
            () -> Config.isTranslationEnabled() && Config.isEnabled("Уведомления чата");

    private BossBarTranslator() {}

    public static void clear() {
        CACHE.clear();
    }

    public static Text translate(Text original) {
        if (original == null) return null;
        boolean allowNpc = npcEnabled.getAsBoolean();
        boolean allowChat = chatEnabled.getAsBoolean();
        if (!allowNpc && !allowChat) return original;

        Text cached = CACHE.get(original);
        if (cached != null) return cached;

        Text result = compute(original, allowNpc, allowChat);
        CACHE.put(original, result);
        return result;
    }

    private static Text compute(Text original, boolean allowNpc, boolean allowChat) {
        String raw = original.getString();
        if (raw == null || raw.isBlank()) return original;

        if (allowNpc) {
            Text named = translateName(original, raw);
            if (named != null) return named;
        }

        if (allowChat) {
            if (LEVEL_BAR.matcher(raw).matches()) return translateLevelBar(original);
            Text titleTranslated = GuiTranslator.translateTitle(original);
            if (titleTranslated != null && titleTranslated != original) return titleTranslated;
        }

        TelemetrySender.recordBossBar(raw, original);
        if (DEBUG) remember(original);
        return original;
    }

    private static Text translateName(Text original, String raw) {
        Text whole = styledName(original);
        if (whole != null) return whole;
        Text[] parts = NameplateStyler.splitTail(original);
        if (parts == null) parts = TextEmojiUtils.splitTrailingBanner(original);
        if (parts != null) {
            Text head = styledName(parts[0]);
            if (head != null) return Text.empty().append(head).append(parts[1]);
        }
        int dash = raw.indexOf(" - ");
        while (dash > 0) {
            Text[] split = NameplateStyler.splitAt(original, dash);
            Text head = styledName(split[0]);
            if (head != null) return Text.empty().append(head).append(split[1]);
            dash = raw.indexOf(" - ", dash + 3);
        }
        return null;
    }

    private static Text styledName(Text text) {
        String raw = text.getString();
        String ru = NpcNameResolver.resolveNameplate(raw);
        if (ru == null) ru = MapTranslator.lookupDirect(raw.replaceAll("§.", "").trim());
        if (ru == null) return null;
        return NameplateStyler.apply(text, ru);
    }

    private static Text translateLevelBar(Text original) {
        MutableText out = Text.empty();
        original.visit((style, value) -> {
            out.append(Text.literal(value.replace("Lv. ", "Ур. ").replace("% XP", "% опыта")).setStyle(style));
            return Optional.empty();
        }, Style.EMPTY);
        return out;
    }

    private static void remember(Text original) {
        if (!REMEMBERED.add(original.getString().replaceAll("\\d+", "#"))) return;
        JsonArray segments = new JsonArray();
        original.visit((style, value) -> {
            JsonObject part = new JsonObject();
            part.addProperty("text", value);
            if (style.getColor() != null) part.addProperty("color", style.getColor().getHexCode());
            if (style.getFont() != null) part.addProperty("font", style.getFont().toString());
            segments.add(part);
            return Optional.empty();
        }, Style.EMPTY);
        JsonObject entry = new JsonObject();
        entry.addProperty("text", original.getString());
        entry.add("segments", segments);
        try {
            Files.writeString(FabricLoader.getInstance().getConfigDir().resolve("WynnRunica/bossbar-names.jsonl"),
                    entry + "\n", StandardCharsets.UTF_8, StandardOpenOption.CREATE, StandardOpenOption.APPEND);
        } catch (IOException ignored) {
        }
    }

    static void setEnabledForTest(boolean allowNpc, boolean allowChat) {
        npcEnabled = () -> allowNpc;
        chatEnabled = () -> allowChat;
        CACHE.clear();
    }

    static void resetForTest() {
        npcEnabled = () -> Config.isTranslationEnabled() && Config.isEnabled("Имена NPC");
        chatEnabled = () -> Config.isTranslationEnabled() && Config.isEnabled("Уведомления чата");
        CACHE.clear();
    }
}
