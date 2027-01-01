package com.WynnRunica;

import com.WynnRunica.mixin.InGameHudAccessor;
import net.minecraft.client.Minecraft;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.network.chat.Style;
import net.minecraft.network.chat.FontDescription;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

public final class ChoiceTicker {
    private static final int CHOICE_TEXT_WIDTH = 134;
    private static final Style SPACE_STYLE = Style.EMPTY.withFont(
            new FontDescription.Resource(Identifier.fromNamespaceAndPath("minecraft", "space")));
    private static final Map<Integer, SlotState> activeSlots = new HashMap<>();
    private static final Set<Integer> frameSlots = new HashSet<>();
    private static String choiceSet = "";
    private static MutableComponent activeOverlay;

    public record ChoiceParts(Component lead, int leadWidth, int totalWidth, int visibleWidth, Style textStyle) {}

    private record GlyphCell(int codePoint, Style style) {}

    private static final class SlotState {
        final String fullRu;
        final String playerName;
        final Style style;
        final List<Component> glyphs = new ArrayList<>();
        final int[] widths;
        final Marquee animation = new Marquee(System.nanoTime());
        Component lead;
        int leadWidth;
        int totalWidth;
        int viewportWidth;
        int siblingIndex;
        int lastStart = -1;

        SlotState(String fullRu, ChoiceParts parts, int siblingIndex,
                  String playerName, List<Component> icons) {
            this.fullRu = fullRu;
            this.playerName = playerName;
            this.style = parts.textStyle();
            this.lead = parts.lead();
            this.leadWidth = parts.leadWidth();
            this.totalWidth = parts.totalWidth();
            this.siblingIndex = siblingIndex;
            Component text = TextEmojiUtils.rebuildDialogue(
                    fullRu.replace("<playername>", playerName), icons, parts.textStyle());
            text.visitUnbounded((glyphStyle, value) -> {
                value.codePoints().forEach(codePoint -> glyphs.add(
                        Component.literal(new String(Character.toChars(codePoint))).setStyle(glyphStyle)));
                return java.util.Optional.empty();
            }, Style.EMPTY);
            widths = glyphs.stream().mapToInt(ChoiceTicker::width).toArray();
            this.viewportWidth = Math.max(parts.visibleWidth(), CHOICE_TEXT_WIDTH);
        }

        int start(long now) {
            return animation.startAt(now, Marquee.maxStart(widths, viewportWidth));
        }

        MutableComponent window(int start) {
            MutableComponent result = Component.empty();
            if (lead != null && !lead.getString().isEmpty()) {
                result.append(lead.copy());
            }
            MutableComponent body = Component.empty();
            int end = Marquee.endAt(widths, start, viewportWidth);
            for (int i = start; i < end; i++) body.append(glyphs.get(i));
            int bodyWidth = width(body);
            result.append(body);
            compensate(result, totalWidth - leadWidth - bodyWidth);
            return result;
        }
    }

    private ChoiceTicker() {}

    public static ChoiceParts extractParts(List<Component> siblings, List<Integer> group,
                                           java.util.function.ToIntFunction<Component> measurer) {
        List<GlyphCell> cells = new ArrayList<>();
        int totalWidth = 0;
        for (int index : group) {
            Component sibling = siblings.get(index);
            totalWidth += measurer.applyAsInt(sibling);
            sibling.visitUnbounded((style, value) -> {
                for (int i = 0; i < value.length(); ) {
                    int cp = value.codePointAt(i);
                    i += Character.charCount(cp);
                    cells.add(new GlyphCell(cp, style));
                }
                return java.util.Optional.empty();
            }, Style.EMPTY);
        }

        int firstVisible = -1;
        int lastVisible = -1;
        for (int i = 0; i < cells.size(); i++) {
            int cp = cells.get(i).codePoint();
            if (!isPositional(cp) && !Character.isWhitespace(cp)) {
                if (firstVisible == -1) firstVisible = i;
                lastVisible = i;
            }
        }

        Style fallback = siblings.get(group.getFirst()).getStyle();
        if (firstVisible == -1) {
            return new ChoiceParts(Component.empty(), 0, totalWidth, Math.max(0, totalWidth), fallback);
        }

        MutableComponent lead = buildCells(cells, 0, firstVisible);
        MutableComponent trail = buildCells(cells, lastVisible + 1, cells.size());
        int leadWidth = lead.getString().isEmpty() ? 0 : measurer.applyAsInt(lead);
        int trailWidth = trail.getString().isEmpty() ? 0 : measurer.applyAsInt(trail);
        int visibleWidth = Math.max(0, totalWidth - leadWidth - trailWidth);
        return new ChoiceParts(lead, leadWidth, totalWidth, visibleWidth, cells.get(firstVisible).style());
    }

    private static boolean isPositional(int cp) {
        return cp >= 0xC0000 && cp <= 0xDFFFF;
    }

    private static MutableComponent buildCells(List<GlyphCell> cells, int from, int to) {
        MutableComponent out = Component.empty();
        if (from >= to) return out;
        StringBuilder run = new StringBuilder();
        Style current = cells.get(from).style();
        for (int i = from; i < to; i++) {
            GlyphCell cell = cells.get(i);
            if (!cell.style().equals(current)) {
                if (!run.isEmpty()) {
                    out.append(Component.literal(run.toString()).setStyle(current));
                    run.setLength(0);
                }
                current = cell.style();
            }
            run.appendCodePoint(cell.codePoint());
        }
        if (!run.isEmpty()) {
            out.append(Component.literal(run.toString()).setStyle(current));
        }
        return out;
    }

    public static void beginChoices(String key) {
        if (!choiceSet.equals(key)) {
            reset();
            choiceSet = key;
        }
        frameSlots.clear();
    }

    public static void endChoices() {
        activeSlots.keySet().retainAll(frameSlots);
    }

    public static void setActiveOverlay(MutableComponent overlay) {
        activeOverlay = overlay;
    }

    public static MutableComponent getOrUpdateSlot(int slotIndex, String fullRu, ChoiceParts parts,
                                             int siblingIndex, String playerName,
                                             List<Component> icons) {
        frameSlots.add(slotIndex);
        SlotState slot = activeSlots.get(slotIndex);
        if (slot == null || !slot.fullRu.equals(fullRu) || !slot.style.equals(parts.textStyle())
                || !slot.playerName.equals(playerName)) {
            slot = new SlotState(fullRu, parts, siblingIndex, playerName, icons);
            activeSlots.put(slotIndex, slot);
        } else {
            slot.lead = parts.lead();
            slot.leadWidth = parts.leadWidth();
            slot.totalWidth = parts.totalWidth();
            slot.viewportWidth = Math.max(parts.visibleWidth(), CHOICE_TEXT_WIDTH);
            slot.siblingIndex = siblingIndex;
        }
        slot.lastStart = slot.start(System.nanoTime());
        return slot.window(slot.lastStart);
    }

    private static boolean isOverlayActive(Minecraft client) {
        return activeOverlay != null && client != null && client.gui.hud != null
                && ((InGameHudAccessor) client.gui.hud).getOverlayRemaining() > 0
                && ((InGameHudAccessor) client.gui.hud).getOverlayMessage() == activeOverlay;
    }

    public static void clientTick(Minecraft client) {
        if (!isOverlayActive(client) || !Config.isTranslationEnabled()
                || !Config.isEnabled("Диалоги")) reset();
    }

    public static void renderFrame() {
        Minecraft client = Minecraft.getInstance();
        if (activeSlots.isEmpty() || !isOverlayActive(client)) return;
        long now = System.nanoTime();
        MutableComponent next = null;
        for (SlotState slot : activeSlots.values()) {
            int start = slot.start(now);
            if (start == slot.lastStart) continue;
            slot.lastStart = start;
            if (next == null) next = activeOverlay.copy();
            if (slot.siblingIndex >= 0 && slot.siblingIndex < next.getSiblings().size()) {
                next.getSiblings().set(slot.siblingIndex, slot.window(start));
            }
        }
        if (next != null) {
            activeOverlay = next;
            ((InGameHudAccessor) client.gui.hud).setOverlayMessage(next);
        }
    }

    public static void reset() {
        activeSlots.clear();
        frameSlots.clear();
        choiceSet = "";
        activeOverlay = null;
    }

    private static void compensate(MutableComponent text, int pixels) {
        if (pixels != 0) {
            int clamped = Math.max(-65535, Math.min(65535, pixels));
            text.append(Component.literal(new String(Character.toChars(0xD0000 + clamped)))
                    .setStyle(SPACE_STYLE));
        }
    }

    private static int width(Component text) {
        return Minecraft.getInstance().font.width(text);
    }

    static final class Marquee {
        private static final double START_HOLD_MS = 1000;
        private static final double STEP_MS = 110;
        private static final double END_HOLD_MS = 1500;
        private static final double RETURN_MS = 350;
        private final long startedAt;

        Marquee(long now) {
            startedAt = now;
        }

        public int startAt(long now, int maxStart) {
            if (maxStart <= 0) return 0;
            double forwardMs = (maxStart - 1) * STEP_MS;
            double cycleMs = START_HOLD_MS + forwardMs + END_HOLD_MS + RETURN_MS;
            double elapsed = Math.max(0, (now - startedAt) / 1_000_000.0) % cycleMs;
            if (elapsed < START_HOLD_MS) return 0;
            elapsed -= START_HOLD_MS;
            if (elapsed < forwardMs) return Math.min(maxStart, 1 + (int) (elapsed / STEP_MS));
            elapsed -= forwardMs;
            if (elapsed < END_HOLD_MS) return maxStart;
            double progress = (elapsed - END_HOLD_MS) / RETURN_MS;
            double eased = 1 - Math.pow(1 - progress, 3);
            return Math.max(0, maxStart - (int) Math.round(maxStart * eased));
        }

        public static int maxStart(int[] widths, int available) {
            if (available <= 0) return 0;
            int start = widths.length;
            int suffixWidth = 0;
            while (start > 0 && suffixWidth + widths[start - 1] <= available) {
                suffixWidth += widths[--start];
            }
            return Math.min(start, Math.max(0, widths.length - 1));
        }

        public static int endAt(int[] widths, int start, int available) {
            int end = start;
            int used = 0;
            while (end < widths.length && used + widths[end] <= available) {
                used += widths[end++];
            }
            return end;
        }
    }
}
