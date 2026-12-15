package com.WynnRunica;

import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.client.Minecraft;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.scores.DisplaySlot;
import net.minecraft.world.scores.Objective;
import net.minecraft.world.scores.PlayerScoreEntry;
import net.minecraft.world.scores.Scoreboard;

import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.util.Collection;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

public final class QuestTracker {
    public record QuestInfo(String name, String stage, String objective, Component objectiveVisual) {
        public static final QuestInfo UNKNOWN = new QuestInfo("", "", "", null);

        public QuestInfo(String name, String stage, String objective) {
            this(name, stage, objective, null);
        }
    }

    private static final Pattern STAGE_PATTERN = Pattern.compile("(?:Stage|Этап)\\s+(\\d+)", Pattern.CASE_INSENSITIVE);
    private static final Pattern TRACKING_PATTERN = Pattern.compile("(?:Tracking|Отслеживается):\\s*(.+)", Pattern.CASE_INSENSITIVE);
    private static final Pattern CLEAN_DECOR = Pattern.compile("§(?:#[0-9a-fA-F]{6}|[0-9a-fk-orA-FK-OR])");
    private static final Pattern COORDS_ONLY = Pattern.compile("^\\[?\\s*[-+]?\\d+(?:\\s*,\\s*[-+]?\\d+){1,2}\\s*]?$");
    private static final Pattern LEVEL_BRACKET = Pattern.compile("^\\[?\\s*(?:Lv|Ур)\\.\\s*\\d+\\s*]?$", Pattern.CASE_INSENSITIVE);

    private static Boolean wynntilsPresent = null;
    private static Field activityField = null;
    private static Method getTrackedNameMethod = null;
    private static Method getTrackedTaskMethod = null;
    private static Method isTrackingMethod = null;

    private QuestTracker() {}

    public static QuestInfo detect() {
        QuestInfo fromWynntils = detectWynntils();
        if (fromWynntils != null && !fromWynntils.name().isBlank()) {
            return fromWynntils;
        }

        QuestInfo fromScoreboard = detectScoreboard();
        if (fromScoreboard != null && !fromScoreboard.name().isBlank()) {
            return fromScoreboard;
        }

        QuestInfo fromCompass = detectCompass();
        if (fromCompass != null && !fromCompass.name().isBlank()) {
            return fromCompass;
        }

        String fallbackQuest = sanitizeQuestName(TranslationManager.getCurrentQuest());
        if (!fallbackQuest.isEmpty()) {
            return new QuestInfo(fallbackQuest, "", "", null);
        }

        return QuestInfo.UNKNOWN;
    }

    static String sanitizeQuestName(String raw) {
        if (raw == null || raw.isBlank()) return "";
        String clean = CLEAN_DECOR.matcher(raw).replaceAll("").trim();
        if (clean.isEmpty()) return "";
        if (COORDS_ONLY.matcher(clean).matches() || LEVEL_BRACKET.matcher(clean).matches()) return "";
        if (!clean.codePoints().anyMatch(Character::isLetter)) return "";
        String english = QuestNameTranslator.toEnglish(clean);
        if (english == null || english.isBlank() || COORDS_ONLY.matcher(english).matches()) return "";
        return english.trim();
    }

    private static QuestInfo detectWynntils() {
        if (wynntilsPresent == null) {
            wynntilsPresent = FabricLoader.getInstance().isModLoaded("wynntils");
            if (wynntilsPresent) {
                try {
                    Class<?> modelsClass = Class.forName("com.wynntils.core.components.Models");
                    activityField = modelsClass.getField("Activity");
                    Class<?> activityClass = activityField.getType();
                    getTrackedNameMethod = activityClass.getMethod("getTrackedName");
                    getTrackedTaskMethod = activityClass.getMethod("getTrackedTask");
                    isTrackingMethod = activityClass.getMethod("isTracking");
                } catch (Throwable e) {
                    wynntilsPresent = false;
                }
            }
        }

        if (!Boolean.TRUE.equals(wynntilsPresent) || activityField == null) return null;

        try {
            Object activityInstance = activityField.get(null);
            if (activityInstance != null && isTrackingMethod != null) {
                boolean tracking = (boolean) isTrackingMethod.invoke(activityInstance);
                if (tracking) {
                    String name = sanitizeQuestName((String) getTrackedNameMethod.invoke(activityInstance));
                    String stage = "";
                    String objective = "";
                    Component visual = null;
                    if (getTrackedTaskMethod != null) {
                        Object taskObj = getTrackedTaskMethod.invoke(activityInstance);
                        if (taskObj instanceof java.util.Optional<?> optional) {
                            taskObj = optional.orElse(null);
                        }
                        if (taskObj != null) {
                            visual = readableTaskComponent(taskObj);
                            String taskText = readableTaskText(taskObj);
                            Matcher m = STAGE_PATTERN.matcher(taskText);
                            if (m.find()) {
                                stage = "Stage " + m.group(1);
                            }
                            String withoutStage = STAGE_PATTERN.matcher(taskText).replaceAll("").trim();
                            if (!withoutStage.isBlank() && withoutStage.length() <= 300) {
                                objective = withoutStage;
                            }
                        }
                    }
                    if (!name.isEmpty()) {
                        return new QuestInfo(name, stage, objective, visual);
                    }
                }
            }
        } catch (Throwable ignored) {}
        return null;
    }

    private static QuestInfo detectScoreboard() {
        Minecraft client = Minecraft.getInstance();
        if (client == null || client.level == null) return null;

        Scoreboard scoreboard = client.level.getScoreboard();
        if (scoreboard == null) return null;

        Objective objective = scoreboard.getDisplayObjective(DisplaySlot.SIDEBAR);
        if (objective == null) return null;

        Collection<PlayerScoreEntry> entries = scoreboard.listPlayerScores(objective);
        if (entries == null || entries.isEmpty()) return null;

        String foundQuest = "";
        String foundStage = "";

        for (PlayerScoreEntry entry : entries) {
            Component display = entry.display();
            String raw = display != null ? display.getString() : entry.owner();
            if (raw == null) continue;
            String clean = CLEAN_DECOR.matcher(raw).replaceAll("").trim();
            if (clean.isEmpty()) continue;

            Matcher stageMatcher = STAGE_PATTERN.matcher(clean);
            if (stageMatcher.find()) {
                foundStage = "Stage " + stageMatcher.group(1);
            }

            if (clean.startsWith("Quest:") || clean.startsWith("Tracking:")
                    || clean.startsWith("Квест:") || clean.startsWith("Отслеживается:")) {
                String candidate = sanitizeQuestName(clean.substring(clean.indexOf(':') + 1));
                if (!candidate.isEmpty()) foundQuest = candidate;
            } else if (clean.startsWith("[") && clean.endsWith("]")) {
                String inner = clean.substring(1, clean.length() - 1).trim();
                if (!inner.equalsIgnoreCase("Info") && !inner.equalsIgnoreCase("Wynncraft")) {
                    String candidate = sanitizeQuestName(inner);
                    if (!candidate.isEmpty() && foundQuest.isEmpty()) {
                        foundQuest = candidate;
                    }
                }
            }
        }

        if (!foundQuest.isBlank()) {
            return new QuestInfo(foundQuest, foundStage, "", null);
        }
        return null;
    }

    private static Component readableTaskComponent(Object value) {
        if (value instanceof Component text) return text;
        try {
            Method getComponent = value.getClass().getMethod("getComponent");
            Object result = getComponent.invoke(value);
            if (result instanceof Component text) return text;
        } catch (Throwable ignored) {}
        try {
            Method getString = value.getClass().getMethod("getString");
            Object result = getString.invoke(value);
            if (result instanceof String text && !text.isBlank()) {
                return TextEmojiUtils.rebuild(text, java.util.List.of(), net.minecraft.network.chat.Style.EMPTY);
            }
        } catch (Throwable ignored) {}
        return null;
    }

    private static String readableTaskText(Object value) {
        if (value instanceof Component text) return text.getString();
        try {
            Method getString = value.getClass().getMethod("getString");
            Object result = getString.invoke(value);
            if (result instanceof String text) return text;
        } catch (Throwable ignored) {}
        return String.valueOf(value);
    }

    private static QuestInfo detectCompass() {
        Minecraft client = Minecraft.getInstance();
        if (client == null || client.player == null) return null;

        for (int i = 0; i < 9; i++) {
            ItemStack stack = client.player.getInventory().getItem(i);
            if (stack == null || stack.isEmpty()) continue;
            String name = stack.getHoverName().getString();
            if (name != null && name.toLowerCase().contains("compass")) {
                String fullText = stack.toString();
                Matcher m = TRACKING_PATTERN.matcher(fullText);
                if (m.find()) {
                    String quest = sanitizeQuestName(m.group(1));
                    if (!quest.isEmpty()) {
                        Matcher sm = STAGE_PATTERN.matcher(fullText);
                        String stage = sm.find() ? "Stage " + sm.group(1) : "";
                        return new QuestInfo(quest, stage, "", null);
                    }
                }
            }
        }
        return null;
    }
}
