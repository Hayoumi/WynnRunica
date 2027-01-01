package com.WynnRunica;

import java.util.List;
import java.util.Locale;
import java.util.Map;

public final class DialogueTypingMatcher {
    private static final int CONTEXTUAL_NEXT_MINIMUM = 1;
    private static final int QUEST_PREFIX_MINIMUM = 2;
    private static final int SPEAKER_PREFIX_MINIMUM = 3;
    private static final int GLOBAL_PREFIX_MINIMUM = 9;
    private static final int FUZZY_PREFIX_MINIMUM = 8;
    private static final int SHARED_PREVIEW_MINIMUM = 2;
    private static final int SHARED_PREVIEW_MIN_RU = 3;

    private String previous = "";
    private String lockedSource;
    private int sourceProgress;
    private String lastCompletedSource;
    private String missed;
    private long lastCompletedAt;

    public Result find(String observed, String quest, boolean settled,
                       Map<String, String> translations,
                       Map<String, ? extends Map<String, String>> questTranslations,
                       Map<String, List<String>> questToKeys) {
        return find(observed, quest, null, settled, translations, questTranslations, questToKeys,
                Map.of(), Map.of(), Map.of());
    }

    public Result find(String observed, String quest, String speaker, boolean settled,
                       Map<String, String> translations,
                       Map<String, ? extends Map<String, String>> questTranslations,
                       Map<String, List<String>> questToKeys,
                       Map<String, List<String>> questSpeakerToKeys,
                       Map<String, List<String>> speakerToKeys,
                       Map<String, ? extends Map<String, String>> speakerTranslations) {
        if (observed == null || observed.isEmpty()) {
            reset();
            return null;
        }

        if (!previous.isEmpty() && !observed.startsWith(previous)) {
            rememberLockedSource();
            clearLock();
        }
        previous = observed;

        String speakerKey = speaker == null ? "" : speaker.trim().toLowerCase(Locale.ROOT);
        if (lockedSource != null && isAnotherLine(observed, lockedSource, settled)) clearLock();
        if (lockedSource == null && !observed.equals(missed)) {
            lockedSource = findCandidate(observed, quest, speakerKey, translations, questTranslations, questToKeys,
                    questSpeakerToKeys, speakerToKeys, speakerTranslations, recentCompletedSource());
            sourceProgress = 0;
            if (lockedSource != null && isAnotherLine(observed, lockedSource, settled)) clearLock();
            if (lockedSource == null) missed = observed;
        }
        if (lockedSource == null) {
            return sharedPrefixPreview(observed, quest, speakerKey, translations, questTranslations, questToKeys,
                    questSpeakerToKeys, speakerToKeys, speakerTranslations);
        }

        Alignment alignment = alignPrefix(observed, lockedSource);
        boolean diverged = !lockedSource.startsWith(observed);

        int observedProgress = diverged
                ? Math.min(lockedSource.length(), observed.length()) : 0;
        sourceProgress = Math.max(sourceProgress,
                Math.max(alignment.sourceLength(), observedProgress));
        if (settled || observed.equals(lockedSource)) sourceProgress = lockedSource.length();

        Map<String, String> scopedTranslations = quest == null ? null : questTranslations.get(quest);
        String translation = scopedTranslations == null ? null : scopedTranslations.get(lockedSource);
        if (translation == null && !speakerKey.isEmpty()) {
            Map<String, String> bySpeaker = speakerTranslations.get(speakerKey);
            if (bySpeaker != null) translation = bySpeaker.get(lockedSource);
        }
        if (translation == null) translation = translations.get(lockedSource);
        if (translation == null || translation.isEmpty()) return null;

        Result result = new Result(lockedSource, translation,
                proportionalPrefix(translation, sourceProgress, lockedSource.length()));
        return result;
    }

    public void reset() {
        previous = "";
        missed = null;
        clearLock();
    }

    public void observeExact(String source) {
        if (source == null || source.isEmpty()) return;
        if (lockedSource != null && source.equals(lockedSource)) {
            remember(source);
        } else if (!source.equals(lastCompletedSource)) {
            remember(source);
        }
        previous = source;
        clearLock();
    }

    private void rememberLockedSource() {
        if (lockedSource != null && sourceProgress >= Math.min(lockedSource.length(), 8)) {
            remember(lockedSource);
        }
    }

    private void remember(String source) {
        lastCompletedSource = source;
        lastCompletedAt = System.nanoTime();
    }

    private String recentCompletedSource() {
        return lastCompletedSource != null
                && System.nanoTime() - lastCompletedAt <= 15_000_000_000L
                ? lastCompletedSource : null;
    }

    private void clearLock() {
        lockedSource = null;
        sourceProgress = 0;
    }

    private static String findCandidate(String observed, String quest, String speakerKey,
                                        Map<String, String> translations,
                                        Map<String, ? extends Map<String, String>> questTranslations,
                                        Map<String, List<String>> questToKeys,
                                        Map<String, List<String>> questSpeakerToKeys,
                                        Map<String, List<String>> speakerToKeys,
                                        Map<String, ? extends Map<String, String>> speakerTranslations,
                                        String previousSource) {
        List<String> scoped = quest == null ? null : questToKeys.get(quest);
        Map<String, String> scopedTranslations = quest == null ? null : questTranslations.get(quest);
        Map<String, String> local = scopedTranslations == null ? translations : scopedTranslations;
        String source = contextualNextPrefix(observed, scoped, local, previousSource);
        if (source != null) return source;

        if (quest != null && !speakerKey.isEmpty()) {
            List<String> questSpeaker = questSpeakerToKeys.get(quest + "\u001e" + speakerKey);
            source = uniquePrefix(observed, questSpeaker, local, QUEST_PREFIX_MINIMUM);
            if (source != null) return source;
        }

        source = uniquePrefix(observed, scoped, local, QUEST_PREFIX_MINIMUM);
        if (source != null) return source;

        if (!speakerKey.isEmpty()) {
            List<String> bySpeakerKeys = speakerToKeys.get(speakerKey);
            Map<String, String> bySpeakerMap = speakerTranslations.get(speakerKey);
            Map<String, String> speakerMap = bySpeakerMap == null ? translations : bySpeakerMap;
            source = uniquePrefix(observed, bySpeakerKeys, speakerMap, SPEAKER_PREFIX_MINIMUM);
            if (source != null) return source;
        }

        source = uniquePrefix(observed, translations.keySet(), translations,
                GLOBAL_PREFIX_MINIMUM);
        if (source != null) return source;

        return fuzzyPrefix(observed, scoped, local);
    }

    private static String contextualNextPrefix(String observed, List<String> candidates,
                                               Map<String, String> translations,
                                               String previousSource) {
        if (previousSource == null || candidates == null
                || observed.length() < CONTEXTUAL_NEXT_MINIMUM) return null;
        String previousTranslation = translations.get(previousSource);
        String previousPlain = previousTranslation == null ? null : plainTranslation(previousTranslation);
        String match = null;
        String matchTranslation = null;
        String matchPlain = null;
        int matchRichness = -1;
        for (int index = 0; index + 1 < candidates.size(); index++) {
            String candidate = candidates.get(index);
            boolean isPrev = previousSource.equals(candidate);
            if (!isPrev && previousPlain != null) {
                String candidateTranslation = translations.get(candidate);
                isPrev = candidateTranslation != null && plainTranslation(candidateTranslation).equals(previousPlain);
            }
            if (!isPrev) continue;
            String next = candidates.get(index + 1);
            if (!next.startsWith(observed)) continue;
            String nextTranslation = translations.get(next);
            if (nextTranslation == null) continue;
            if (match == null) {
                match = next;
                matchTranslation = nextTranslation;
                continue;
            }
            if (matchPlain == null) {
                matchPlain = plainTranslation(matchTranslation);
                matchRichness = formattingRichness(matchTranslation);
            }
            if (!plainTranslation(nextTranslation).equals(matchPlain)) return null;
            int richness = formattingRichness(nextTranslation);
            if (richness >= matchRichness) {
                match = next;
                matchTranslation = nextTranslation;
                matchRichness = richness;
            }
        }
        return match;
    }

    private static Result sharedPrefixPreview(String observed, String quest, String speakerKey,
                                              Map<String, String> translations,
                                              Map<String, ? extends Map<String, String>> questTranslations,
                                              Map<String, List<String>> questToKeys,
                                              Map<String, List<String>> questSpeakerToKeys,
                                              Map<String, List<String>> speakerToKeys,
                                              Map<String, ? extends Map<String, String>> speakerTranslations) {
        if (observed.length() < SHARED_PREVIEW_MINIMUM) return null;
        List<String> candidates = null;
        Map<String, String> lookup = null;
        if (quest != null && !speakerKey.isEmpty()) {
            candidates = questSpeakerToKeys.get(quest + "\u001e" + speakerKey);
            lookup = questTranslations.get(quest);
        }
        if (candidates == null && quest != null) {
            candidates = questToKeys.get(quest);
            lookup = questTranslations.get(quest);
        }
        if (candidates == null && !speakerKey.isEmpty() && observed.length() >= SPEAKER_PREFIX_MINIMUM) {
            candidates = speakerToKeys.get(speakerKey);
            lookup = speakerTranslations.get(speakerKey);
        }
        if (candidates == null) return null;
        if (lookup == null) lookup = translations;

        String commonPlain = null;
        String shortestSource = null;
        String shortestTranslation = null;
        int count = 0;
        for (String candidate : candidates) {
            if (!candidate.startsWith(observed)) continue;
            String translation = lookup.get(candidate);
            if (translation == null) continue;
            String plain = plainTranslation(translation);
            if (plain.isEmpty()) return null;
            if (commonPlain == null) {
                commonPlain = plain;
            } else {
                commonPlain = commonPrefix(commonPlain, plain);
                if (commonPlain.length() < SHARED_PREVIEW_MIN_RU) return null;
            }
            if (shortestSource == null || candidate.length() < shortestSource.length()) {
                shortestSource = candidate;
                shortestTranslation = translation;
            }
            count++;
        }
        if (count < 2 || commonPlain == null || commonPlain.length() < SHARED_PREVIEW_MIN_RU) return null;
        int commonVisible = visibleLength(commonPlain);
        int totalVisible = visibleLength(shortestTranslation);
        int target = Math.max(1, Math.round((float) totalVisible * observed.length() / shortestSource.length()));
        target = Math.min(target, commonVisible);
        return new Result(shortestSource, shortestTranslation, takeVisible(shortestTranslation, target));
    }

    private static String commonPrefix(String first, String second) {
        int limit = Math.min(first.length(), second.length());
        int index = 0;
        while (index < limit && first.charAt(index) == second.charAt(index)) {
            index++;
        }
        return first.substring(0, index);
    }

    private static String uniquePrefix(String observed, Iterable<String> candidates,
                                       Map<String, String> translations, int minimum) {
        if (candidates == null || observed.length() < minimum) return null;

        String match = null;
        String matchTranslation = null;
        String matchPlain = null;
        int matchRichness = -1;
        for (String candidate : candidates) {
            if (!candidate.startsWith(observed)) continue;
            String translation = translations.get(candidate);
            if (translation == null) continue;
            if (match == null) {
                match = candidate;
                matchTranslation = translation;
                continue;
            }
            if (matchPlain == null) {
                matchPlain = plainTranslation(matchTranslation);
                matchRichness = formattingRichness(matchTranslation);
            }
            if (!plainTranslation(translation).equals(matchPlain)) return null;
            int richness = formattingRichness(translation);
            if (richness >= matchRichness) {
                match = candidate;
                matchTranslation = translation;
                matchRichness = richness;
            }
        }
        return match;
    }

    private static String fuzzyPrefix(String observed, Iterable<String> candidates,
                                      Map<String, String> translations) {
        if (candidates == null || observed.length() < FUZZY_PREFIX_MINIMUM) return null;

        String best = null;
        String bestPlain = null;
        double bestScore = 0.0;
        double secondScore = 0.0;
        for (String candidate : candidates) {
            String translation = translations.get(candidate);
            if (translation == null) continue;
            int same = 0;
            for (int i = 0; i < 3 && i < candidate.length(); i++) {
                if (candidate.charAt(i) == observed.charAt(i)) same++;
            }
            if (same < 2) continue;
            double score = alignPrefix(observed, candidate).similarity();
            if (score > bestScore) {
                String plain = plainTranslation(translation);
                if (bestPlain != null && !plain.equals(bestPlain)) {
                    secondScore = bestScore;
                }
                bestScore = score;
                best = candidate;
                bestPlain = plain;
            } else if (score > secondScore) {
                String plain = plainTranslation(translation);
                if (bestPlain == null || !plain.equals(bestPlain)) {
                    secondScore = score;
                }
            }
        }

        double requiredScore = requiredSimilarity(observed.length());
        double requiredMargin = observed.length() < 24 ? 0.08 : 0.04;
        return bestScore >= requiredScore && bestScore - secondScore >= requiredMargin
                ? best : null;
    }

    private static String plainTranslation(String value) {
        StringBuilder out = new StringBuilder(value.length());
        for (int index = 0; index < value.length();) {
            int next = colorFormattingEnd(value, index);
            if (next > index) {
                index = next;
                continue;
            }
            out.append(value.charAt(index));
            index++;
        }
        return out.toString().trim();
    }

    private static int colorFormattingEnd(String value, int index) {
        if (value.charAt(index) == '\u00A7' && index + 1 < value.length()) {
            return value.charAt(index + 1) == '#' && index + 8 <= value.length()
                    ? index + 8 : index + 2;
        }
        return index;
    }

    private static int formattingRichness(String value) {
        int score = 0;
        for (int index = 0; index < value.length();) {
            int next = colorFormattingEnd(value, index);
            if (next > index) {
                if (next - index == 8) {
                    score += 2;
                } else {
                    char code = Character.toLowerCase(value.charAt(index + 1));
                    if (code != 'r' && code != 'f') score++;
                }
                index = next;
                continue;
            }
            index++;
        }
        return score;
    }

    private static boolean isAnotherLine(String observed, String source, boolean settled) {
        if (source.startsWith(observed)) return false;
        if (settled) return Epstein.similarity(observed, source) < 0.82;
        return alignPrefix(observed, source).similarity() < requiredSimilarity(observed.length());
    }

    private static double requiredSimilarity(int length) {
        if (length < 16) return 0.82;
        if (length < 32) return 0.74;
        return 0.68;
    }

    private static Alignment alignPrefix(String observed, String source) {
        int sourceLength = Math.min(source.length(), observed.length() * 3 / 2 + 4);
        int[] previousRow = new int[sourceLength + 1];
        int[] currentRow = new int[sourceLength + 1];
        for (int j = 0; j <= sourceLength; j++) previousRow[j] = j;

        for (int i = 1; i <= observed.length(); i++) {
            currentRow[0] = i;
            char observedChar = observed.charAt(i - 1);
            for (int j = 1; j <= sourceLength; j++) {
                int replace = previousRow[j - 1]
                        + (observedChar == source.charAt(j - 1) ? 0 : 1);
                int insert = currentRow[j - 1] + 1;
                int delete = previousRow[j] + 1;
                currentRow[j] = Math.min(replace, Math.min(insert, delete));
            }
            int[] swap = previousRow;
            previousRow = currentRow;
            currentRow = swap;
        }

        int bestLength = 1;
        int bestDistance = previousRow[1];
        double bestSimilarity = similarity(observed.length(), 1, bestDistance);
        for (int length = 2; length <= sourceLength; length++) {
            int distance = previousRow[length];
            double similarity = similarity(observed.length(), length, distance);
            if (similarity > bestSimilarity
                    || similarity == bestSimilarity && length > bestLength) {
                bestLength = length;
                bestDistance = distance;
                bestSimilarity = similarity;
            }
        }
        return new Alignment(bestLength, bestDistance, bestSimilarity);
    }

    private static double similarity(int observedLength, int sourceLength, int distance) {
        return 1.0 - (double) distance / Math.max(observedLength, sourceLength);
    }

    private static String proportionalPrefix(String value, int typedLength, int sourceLength) {
        if (sourceLength <= 0 || typedLength >= sourceLength) return value;
        int visible = visibleLength(value);
        int target = Math.max(1, Math.round((float) visible * typedLength / sourceLength));
        return takeVisible(value, target);
    }

    private static int visibleLength(String value) {
        int count = 0;
        for (int index = 0; index < value.length();) {
            if (value.startsWith("<playername>", index)) {
                count++;
                index += "<playername>".length();
                continue;
            }
            int next = formattingEnd(value, index);
            if (next > index) {
                index = next;
                continue;
            }
            int codePoint = value.codePointAt(index);
            count++;
            index += Character.charCount(codePoint);
        }
        return count;
    }

    private static String takeVisible(String value, int target) {
        StringBuilder result = new StringBuilder();
        int count = 0;
        for (int index = 0; index < value.length() && count < target;) {
            if (value.startsWith("<playername>", index)) {
                result.append("<playername>");
                count++;
                index += "<playername>".length();
                continue;
            }
            int next = formattingEnd(value, index);
            if (next > index) {
                result.append(value, index, next);
                index = next;
                continue;
            }
            int codePoint = value.codePointAt(index);
            result.appendCodePoint(codePoint);
            count++;
            index += Character.charCount(codePoint);
        }
        return result.toString();
    }

    private static int formattingEnd(String value, int index) {
        if (value.charAt(index) == '\u00A7' && index + 1 < value.length()) {
            return value.charAt(index + 1) == '#' && index + 8 <= value.length()
                    ? index + 8 : index + 2;
        }
        if (value.startsWith("<em>", index)) return index + 4;
        return index;
    }

    public record Result(String source, String translation, String visibleTranslation) {
    }

    private record Alignment(int sourceLength, int distance, double similarity) {
    }
}
