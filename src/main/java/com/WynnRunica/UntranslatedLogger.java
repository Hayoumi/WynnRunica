package com.WynnRunica;

import com.google.gson.Gson;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.network.chat.Style;
import net.minecraft.network.chat.FontDescription;
import net.minecraft.network.chat.Component;

import java.io.BufferedWriter;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardOpenOption;
import java.util.Locale;
import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ConcurrentLinkedQueue;
import java.util.regex.Pattern;

public final class UntranslatedLogger {

    private static final boolean DEBUG_CAPTURE_LOG = Boolean.getBoolean("wynnrunica.debug.captureLog");

    private static final Pattern HAS_WORD = Pattern.compile("\\p{L}{2,}");
    private static final Pattern GUI_NUMBER =
            Pattern.compile("(?<!§)\\d+(?:[.,/]\\d+)*");
    private static final Pattern WHITESPACE = Pattern.compile("\\s+");
    private static final Gson GSON = new Gson();

    private static final Set<String> seenGui = ConcurrentHashMap.newKeySet();
    private static final Set<String> seenDialogues = ConcurrentHashMap.newKeySet();
    private static final ConcurrentLinkedQueue<String> guiQueue = new ConcurrentLinkedQueue<>();
    private static final ConcurrentLinkedQueue<DialogueEntry> dialogueQueue = new ConcurrentLinkedQueue<>();

    private static Path guiLogFile;
    private static Path dialogueLogFile;
    private static volatile boolean writerStarted = false;

    private record DialogueEntry(
            String id,
            String text,
            String speaker,
            boolean choice,
            String quest,
            long capturedAt,
            boolean translated,
            List<Segment> segments
    ) {}

    private record Segment(String text, String color, String font, boolean bold,
                           boolean italic, boolean underlined, boolean strikethrough,
                           boolean obfuscated, boolean icon) {}

    static {
        if (!DEBUG_CAPTURE_LOG) {
            guiLogFile = null;
            dialogueLogFile = null;
        } else try {
            Path configDir = FabricLoader.getInstance().getConfigDir().resolve("WynnRunica");
            Files.createDirectories(configDir);
            guiLogFile = configDir.resolve("untranslated-debug.txt");
            dialogueLogFile = configDir.resolve("untranslated-dialogues-debug.jsonl");
            loadGuiEntries();
            loadDialogueEntries();
        } catch (IOException e) {
            System.out.println("[WynnRunica] Failed to initialize debug capture log: " + e.getMessage());
        }
    }

    private UntranslatedLogger() {}

    public static void log(String text) {
        if (!DEBUG_CAPTURE_LOG || guiLogFile == null || text == null) return;

        String clean = singleLine(text);
        if (!isUsefulEnglishText(clean)) return;

        String normalized = GUI_NUMBER.matcher(clean).replaceAll("<num>");
        if (!seenGui.add(normalized)) return;

        guiQueue.add(normalized);
        ensureWriterStarted();
    }

    public static void logDialogue(String text, String speaker, boolean choice, String quest) {
        logDialogue(text, speaker, choice, quest, null);
    }

    public static void logDialogue(String text, String speaker, boolean choice, String quest,
                                   Component visual) {
        if (!DEBUG_CAPTURE_LOG || dialogueLogFile == null || text == null) return;

        String clean = singleLine(text);
        if (!isUsefulEnglishText(clean) || clean.indexOf('@') >= 0) return;

        String lookupKey = dialogueLookupKey(clean);
        if (!seenDialogues.add(lookupKey)) return;

        String cleanSpeaker = singleLine(speaker == null ? "" : speaker);
        String cleanQuest = singleLine(quest == null ? "" : quest);

        dialogueQueue.add(new DialogueEntry(
                UUID.randomUUID().toString(),
                clean,
                cleanSpeaker,
                choice,
                cleanQuest,
                System.currentTimeMillis(),
                TranslationManager.translations.containsKey(lookupKey),
                visual == null ? List.of() : serialize(visual)
        ));
        ensureWriterStarted();
    }

    private static void loadGuiEntries() throws IOException {
        if (!Files.exists(guiLogFile)) return;
        for (String line : Files.readAllLines(guiLogFile, StandardCharsets.UTF_8)) {
            if (!line.isBlank()) seenGui.add(line);
        }
    }

    private static void loadDialogueEntries() throws IOException {
        if (!Files.exists(dialogueLogFile)) return;

        for (String line : Files.readAllLines(dialogueLogFile, StandardCharsets.UTF_8)) {
            if (line.isBlank()) continue;
            try {
                DialogueEntry entry = GSON.fromJson(line, DialogueEntry.class);
                if (entry != null && entry.text() != null
                        && entry.segments() != null && !entry.segments().isEmpty()) {
                    seenDialogues.add(dialogueLookupKey(singleLine(entry.text())));
                }
            } catch (Exception ignored) {}
        }
    }

    private static void ensureWriterStarted() {
        if (writerStarted) return;

        synchronized (UntranslatedLogger.class) {
            if (writerStarted) return;
            writerStarted = true;

            Thread writer = new Thread(UntranslatedLogger::writerLoop, "WynnRunica-UntranslatedWriter");
            writer.setDaemon(true);
            writer.start();
        }
    }

    private static void writerLoop() {
        while (!Thread.currentThread().isInterrupted()) {
            try {
                boolean wroteAnything = writeGuiBatch();
                wroteAnything |= writeDialogueBatch();
                if (!wroteAnything) Thread.sleep(150);
            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
            } catch (IOException e) {
                System.out.println("[WynnRunica] Failed to write untranslated text: " + e.getMessage());
                try {
                    Thread.sleep(1000);
                } catch (InterruptedException interrupted) {
                    Thread.currentThread().interrupt();
                }
            }
        }
    }

    private static boolean writeGuiBatch() throws IOException {
        if (guiQueue.isEmpty() || guiLogFile == null) return false;

        try (BufferedWriter writer = Files.newBufferedWriter(guiLogFile, StandardCharsets.UTF_8,
                StandardOpenOption.CREATE, StandardOpenOption.APPEND)) {
            String line;
            while ((line = guiQueue.poll()) != null) {
                writer.write(line);
                writer.newLine();
            }
        }
        return true;
    }

    private static boolean writeDialogueBatch() throws IOException {
        if (dialogueQueue.isEmpty() || dialogueLogFile == null) return false;

        try (BufferedWriter writer = Files.newBufferedWriter(dialogueLogFile, StandardCharsets.UTF_8,
                StandardOpenOption.CREATE, StandardOpenOption.APPEND)) {
            DialogueEntry entry;
            while ((entry = dialogueQueue.poll()) != null) {
                writer.write(GSON.toJson(entry));
                writer.newLine();
            }
        }
        return true;
    }

    private static String dialogueLookupKey(String text) {
        return text.replace(" ", "").toLowerCase(Locale.ROOT);
    }

    private static List<Segment> serialize(Component source) {
        List<Segment> result = new ArrayList<>();
        walk(source, Style.EMPTY, result);
        return result;
    }

    private static void walk(Component node, Style parent, List<Segment> out) {
        Style style = node.getStyle().applyTo(parent);
        node.getContents().visitUnbounded(value -> {
            if (!value.isEmpty()) out.add(segment(value, style));
            return java.util.Optional.empty();
        });
        for (Component sibling : node.getSiblings()) walk(sibling, style, out);
    }

    private static Segment segment(String value, Style style) {
        String color = style.getColor() == null
                ? null : String.format("#%06X", style.getColor().getValue() & 0xFFFFFF);
        String font = "minecraft:default";
        boolean icon = false;
        FontDescription source = style.getFont();
        if (source instanceof FontDescription.Resource fontSource) {
            font = fontSource.id().toString();
            icon = !font.equals("minecraft:default") && !font.equals("minecraft:uniform");
        } else if (source instanceof FontDescription.AtlasSprite spriteSource) {
            font = "sprite:" + spriteSource.atlasId() + "/" + spriteSource.spriteId();
            icon = true;
        }
        return new Segment(value, color, font, style.isBold(), style.isItalic(),
                style.isUnderlined(), style.isStrikethrough(), style.isObfuscated(), icon);
    }

    private static String singleLine(String text) {
        return WHITESPACE.matcher(text.replace('\u0000', ' ')).replaceAll(" ").trim();
    }

    private static boolean isUsefulEnglishText(String text) {
        if (text.isEmpty() || containsCyrillic(text)) return false;
        return HAS_WORD.matcher(stripDecor(text)).find();
    }

    private static String stripDecor(String text) {
        StringBuilder clean = new StringBuilder(text.length());
        for (int i = 0; i < text.length(); i++) {
            char c = text.charAt(i);
            if (c == '§' && i + 1 < text.length()) {
                i++;
                continue;
            }
            if (c >= 0xE000 && c <= 0xF8FF) continue;
            if (Character.isHighSurrogate(c) && i + 1 < text.length()) {
                int codePoint = Character.toCodePoint(c, text.charAt(i + 1));
                if (codePoint >= 0xF0000 && codePoint <= 0x10FFFD) {
                    i++;
                    continue;
                }
            }
            clean.append(c);
        }
        return clean.toString().replace("<em>", "").trim();
    }

    private static boolean containsCyrillic(String text) {
        for (int i = 0; i < text.length(); i++) {
            char c = text.charAt(i);
            if (c >= 0x0400 && c <= 0x052F) return true;
        }
        return false;
    }
}
