package com.WynnRunica;

import com.google.gson.JsonArray;
import com.google.gson.JsonObject;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.components.ChatComponent;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.FontDescription;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.network.chat.Style;
import net.minecraft.resources.Identifier;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.function.ToIntBiFunction;

public final class ChatReflow {
    private record Cell(int codePoint, Style style) {}
    private record Column(List<Cell> body, List<Cell> leadingCodes, int left, int width) {
        int center() { return left + width / 2; }
    }

    static final int DEFAULT_CHAT_WIDTH = 320;
    private static final int SERVER_CENTER = 160;
    private static final int CENTER_MIN = 120;
    private static final int CENTER_MAX = 192;
    private static final int CENTER_TOLERANCE = 32;
    private static final int CARD_RIGHT_MIN_LEFT = 150;
    private static final int CARD_RIGHT_MIN_CENTER = 190;
    private static final int CARD_RIGHT_MAX_CENTER = 275;
    private static final int COLUMN_GAP = 4;
    private static final int MIN_COLUMN_WIDTH = 24;
    private static final Style SPACE = Style.EMPTY.withFont(
            new FontDescription.Resource(Identifier.fromNamespaceAndPath("minecraft", "space")));

    public record Parts(Component firstPrefix, Component nextPrefix, Component body) {}

    private static int lastLineLead = -1;
    private static int lastLineBody;
    private static boolean lastLineSingle;
    private static boolean lastLineBullet;
    private static long lastLineAt;

    private ChatReflow() {}

    public static void observe(Component message) {
        if (message == null) return;
        Minecraft client = Minecraft.getInstance();
        if (client == null || client.font == null) return;
        observe(message, (text, style) -> client.font.width(Component.literal(text).setStyle(style)));
    }

    static void observe(Component message, ToIntBiFunction<String, Style> width) {
        if (message == null) return;
        List<List<Cell>> en = lines(message);
        if (en.isEmpty()) return;
        List<Cell> last = en.getLast();
        int barEnd = prefixBarEnd(last);
        int originX = barEnd > 0 ? measure(last.subList(0, barEnd), width) : 0;
        List<Cell> slice = barEnd > 0 ? last.subList(barEnd, last.size()) : last;
        List<Column> cols = columns(slice, originX, width);
        boolean isSingle = cols.size() == 1 && barEnd == 0;
        if (cols.size() == 1) {
            lastLineLead = cols.getFirst().left();
            lastLineBody = cols.getFirst().width();
            lastLineBullet = isBulletBody(cols.getFirst().body());
        } else {
            int lead = leadEnd(last);
            lastLineLead = measure(last.subList(0, lead), width);
            lastLineBody = measure(last.subList(lead, last.size()), width);
            lastLineBullet = false;
        }
        lastLineSingle = isSingle;
        lastLineAt = System.nanoTime();
    }

    public static Parts split(Component message) {
        List<List<Cell>> lines = new ArrayList<>();
        lines.add(new ArrayList<>());
        message.visitUnbounded((style, value) -> {
            for (int i = 0; i < value.length(); ) {
                int codePoint = value.codePointAt(i);
                i += Character.charCount(codePoint);
                if (codePoint == '\n') {
                    lines.add(new ArrayList<>());
                } else {
                    lines.getLast().add(new Cell(codePoint, style));
                }
            }
            return Optional.empty();
        }, Style.EMPTY);

        List<List<Cell>> prefixes = new ArrayList<>();
        for (List<Cell> line : lines) {
            prefixes.add(line.subList(0, prefixEnd(line)));
        }
        if (lines.size() > 1) {
            String marker = string(prefixes.get(1));
            for (List<Cell> prefix : prefixes) {
                if (prefix.isEmpty()) return null;
            }
            for (int i = 2; i < prefixes.size(); i++) {
                if (!string(prefixes.get(i)).equals(marker)) return null;
            }
        }

        List<Cell> body = new ArrayList<>();
        for (int i = 0; i < lines.size(); i++) {
            List<Cell> part = lines.get(i).subList(prefixes.get(i).size(), lines.get(i).size());
            int end = part.size();
            while (end > 0 && part.get(end - 1).codePoint() == ' ') end--;
            part = part.subList(0, end);
            if (part.isEmpty()) continue;
            if (!body.isEmpty()) body.add(new Cell(' ', part.getFirst().style()));
            body.addAll(part);
        }
        Component nextPrefix = null;
        if (lines.size() > 1) nextPrefix = text(prefixes.get(1));
        return new Parts(text(prefixes.getFirst()), nextPrefix, text(body));
    }

    public static Component join(Parts parts, Component body) {
        Minecraft client = Minecraft.getInstance();
        int width = currentChatWidth(client);
        return join(parts, body, width,
                (text, style) -> client.font.width(Component.literal(text).setStyle(style)));
    }

    public static Component join(Parts parts, Component body, int maxWidth, ToIntBiFunction<String, Style> width) {
        MutableComponent result = Component.empty().append(parts.firstPrefix());
        if (parts.nextPrefix() == null) return result.append(body);

        List<Cell> cells = cells(body);
        int room = Math.max(24, maxWidth - measure(cells(parts.firstPrefix()), width));
        int start = 0;
        while (start < cells.size()) {
            int end = start;
            int lastSpace = -1;
            while (end < cells.size() && measure(cells.subList(start, end + 1), width) <= room) {
                if (cells.get(end).codePoint() == ' ') lastSpace = end;
                end++;
            }
            if (end < cells.size() && lastSpace > start) end = lastSpace;
            if (end == start) end = start + 1;
            result.append(text(cells.subList(start, end)));

            start = end;
            while (start < cells.size() && cells.get(start).codePoint() == ' ') start++;
            if (start < cells.size()) {
                result.append(Component.literal("\n")).append(parts.nextPrefix());
                room = Math.max(24, maxWidth - measure(cells(parts.nextPrefix()), width));
            }
        }
        return result;
    }

    public static Component recenter(Component translated, Component original) {
        Minecraft client = Minecraft.getInstance();
        int chatWidth = currentChatWidth(client);
        return recenter(translated, original, chatWidth,
                (text, style) -> client.font.width(Component.literal(text).setStyle(style)));
    }

    public static Component recenter(Component translated, Component original, ToIntBiFunction<String, Style> width) {
        return recenter(translated, original, DEFAULT_CHAT_WIDTH, width);
    }

    public static Component recenter(Component translated, Component original, int chatWidth,
                                     ToIntBiFunction<String, Style> width) {
        int effectiveWidth = Math.max(120, chatWidth);
        List<List<Cell>> ru = lines(translated);
        List<List<Cell>> en = lines(original);
        if (ru.size() != en.size()) return translated;

        int[] leads = new int[en.size()];
        int[] bodies = new int[en.size()];
        boolean[] single = new boolean[en.size()];
        boolean[] bullet = new boolean[en.size()];
        int[] origins = new int[en.size()];
        List<List<Column>> enAllCols = new ArrayList<>(en.size());
        for (int i = 0; i < en.size(); i++) {
            List<Cell> line = en.get(i);
            int barEnd = prefixBarEnd(line);
            origins[i] = barEnd > 0 ? measure(line.subList(0, barEnd), width) : 0;
            List<Cell> slice = barEnd > 0 ? line.subList(barEnd, line.size()) : line;
            List<Column> cols = columns(slice, origins[i], width);
            enAllCols.add(cols);
            single[i] = cols.size() == 1 && barEnd == 0;
            if (cols.size() == 1) {
                leads[i] = cols.getFirst().left();
                bodies[i] = cols.getFirst().width();
                bullet[i] = isBulletBody(cols.getFirst().body());
            } else {
                int lead = leadEnd(line);
                leads[i] = measure(line.subList(0, lead), width);
                bodies[i] = measure(line.subList(lead, line.size()), width);
            }
        }
        long now = System.nanoTime();
        boolean afterRecent = now - lastLineAt < 1_500_000_000L;

        MutableComponent result = Component.empty();
        for (int i = 0; i < ru.size(); i++) {
            if (i > 0) result.append(Component.literal("\n"));
            List<Cell> ruLine = ru.get(i);
            List<Cell> enLine = en.get(i);
            List<Column> enCols = enAllCols.get(i);

            int enBarEnd = prefixBarEnd(enLine);
            int ruBarEnd = enBarEnd > 0 ? prefixBarEnd(ruLine) : 0;
            Component prefixBar = (enBarEnd > 0 && ruBarEnd > 0) ? text(enLine.subList(0, enBarEnd)) : null;
            int originX = prefixBar != null ? origins[i] : 0;
            List<Cell> enSlice = prefixBar != null ? enLine.subList(enBarEnd, enLine.size()) : enLine;
            List<Cell> ruSlice = prefixBar != null ? ruLine.subList(ruBarEnd, ruLine.size()) : ruLine;
            List<Column> ruCols = columns(ruSlice, originX, width);

            boolean listed = leads[i] > 0 && single[i]
                    && (bullet[i]
                    || i > 0 && isListedPair(leads[i], bodies[i], bullet[i], leads[i - 1], bodies[i - 1], single[i - 1], bullet[i - 1])
                    || i + 1 < leads.length && isListedPair(leads[i], bodies[i], bullet[i], leads[i + 1], bodies[i + 1], single[i + 1], bullet[i + 1])
                    || i == 0 && afterRecent && isListedPair(leads[i], bodies[i], bullet[i], lastLineLead, lastLineBody, lastLineSingle, lastLineBullet));
            if (listed) {
                appendListedLine(result, ruLine, leads[i], effectiveWidth, width);
                continue;
            }

            if (enCols.size() >= 2 && ruCols.size() == enCols.size()) {
                appendColumns(result, prefixBar, originX, effectiveWidth, enCols, ruCols, width);
                continue;
            }

            if (enCols.size() == 1 && ruCols.size() == 1 && !bullet[i] && cardColumns(enSlice, enCols)) {
                appendSingleCardColumn(result, prefixBar, originX, effectiveWidth, enCols.getFirst(), ruCols.getFirst(), width);
                continue;
            }

            if (enCols.size() == 1 && ruCols.size() == 1) {
                Column enCol = enCols.getFirst();
                Column ruCol = ruCols.getFirst();
                boolean hasIndent = enCol.left() > originX || hasLeadingSpaceFont(enSlice);
                int center = enCol.center();
                boolean centered = hasIndent && center >= CENTER_MIN && center <= CENTER_MAX;
                if (centered && ruCol.width() > 0) {
                    int targetCenter = effectiveWidth < DEFAULT_CHAT_WIDTH
                            ? originX + (effectiveWidth - originX) / 2
                            : center;
                    appendCenteredSingle(result, prefixBar, originX, effectiveWidth, targetCenter, ruCol, width);
                    continue;
                }
            }

            result.append(text(ruLine));
        }

        if (leads.length > 0) {
            lastLineLead = leads[leads.length - 1];
            lastLineBody = bodies[leads.length - 1];
            lastLineSingle = single[leads.length - 1];
            lastLineBullet = bullet[leads.length - 1];
            lastLineAt = now;
        }
        return result;
    }

    static boolean hasCardColumns(Component original) {
        Minecraft client = Minecraft.getInstance();
        return hasCardColumns(original,
                (value, style) -> client.font.width(Component.literal(value).setStyle(style)));
    }

    static boolean hasCardColumns(Component original, ToIntBiFunction<String, Style> width) {
        for (List<Cell> line : lines(original)) {
            int barEnd = prefixBarEnd(line);
            int originX = barEnd > 0 ? measure(line.subList(0, barEnd), width) : 0;
            List<Cell> slice = barEnd > 0 ? line.subList(barEnd, line.size()) : line;
            List<Column> cols = columns(slice, originX, width);
            if (cols.size() >= 2 || cardColumns(slice, cols)) return true;
        }
        return false;
    }

    static List<JsonObject> captureLayouts(Component original) {
        Minecraft client = Minecraft.getInstance();
        if (client == null || client.font == null) return List.of();
        int chatWidth = currentChatWidth(client);
        ToIntBiFunction<String, Style> width =
                (value, style) -> client.font.width(Component.literal(value).setStyle(style));
        return captureLayouts(original, chatWidth, width);
    }

    static List<JsonObject> captureLayouts(Component original, int chatWidth, ToIntBiFunction<String, Style> width) {
        List<JsonObject> out = new ArrayList<>();
        for (List<Cell> line : lines(original)) {
            int barEnd = prefixBarEnd(line);
            int originX = barEnd > 0 ? measure(line.subList(0, barEnd), width) : 0;
            List<Cell> slice = barEnd > 0 ? line.subList(barEnd, line.size()) : line;
            List<Column> cols = columns(slice, originX, width);
            JsonObject obj = new JsonObject();
            obj.addProperty("chatWidth", chatWidth);
            obj.addProperty("originX", originX);
            if (!cols.isEmpty()) {
                obj.addProperty("leadWidth", cols.getFirst().left());
                int rightEdge = cols.getLast().left() + cols.getLast().width();
                obj.addProperty("textWidth", Math.max(0, rightEdge - cols.getFirst().left()));
            } else {
                obj.addProperty("leadWidth", 0);
                obj.addProperty("textWidth", 0);
            }
            JsonArray colArray = new JsonArray();
            for (Column col : cols) {
                JsonObject c = new JsonObject();
                c.addProperty("left", col.left());
                c.addProperty("width", col.width());
                c.addProperty("center", col.center());
                colArray.add(c);
            }
            obj.add("columns", colArray);
            out.add(obj);
        }
        return out;
    }

    static int currentChatWidth(Minecraft client) {
        if (client == null || client.options == null) return DEFAULT_CHAT_WIDTH;
        double scale = client.options.chatScale().get();
        if (scale <= 0.0) return DEFAULT_CHAT_WIDTH;
        int w = (int) Math.floor(ChatComponent.getWidth(client.options.chatWidth().get()) / scale);
        return Math.max(160, Math.min(640, w));
    }

    private static boolean isListedPair(int lead, int body, boolean bullet,
                                        int otherLead, int otherBody, boolean otherSingle, boolean otherBullet) {
        if (!otherSingle || otherLead != lead || otherBody == body) return false;
        if (bullet || otherBullet) return true;
        int center = lead + body / 2;
        int otherCenter = otherLead + otherBody / 2;
        if (lead >= 60 && center >= CENTER_MIN && center <= CENTER_MAX
                && otherCenter >= CENTER_MIN && otherCenter <= CENTER_MAX) {
            return false;
        }
        if (center >= 130 && center <= 172
                && otherCenter >= 130 && otherCenter <= 172
                && Math.abs(center - otherCenter) <= 10) {
            return false;
        }
        return true;
    }

    private static boolean isBulletBody(List<Cell> body) {
        int i = 0;
        while (i < body.size()) {
            int step = formattingLength(body, i);
            if (step > 0) {
                i += step;
                continue;
            }
            int cp = body.get(i).codePoint();
            if (cp == ' ') {
                i++;
                continue;
            }
            if ((cp == '-' || cp == '\u2022' || cp == '+')
                    && i + 1 < body.size() && body.get(i + 1).codePoint() == ' ') {
                return true;
            }
            return false;
        }
        return false;
    }

    private static boolean cardColumns(List<Cell> line, List<Column> columns) {
        if (columns.size() >= 2) return true;
        if (columns.size() != 1 || !hasAnySpaceFont(line)) return false;
        Column col = columns.getFirst();
        if (isBulletBody(col.body())) return false;
        int center = col.center();
        if (col.left() >= CARD_RIGHT_MIN_LEFT
                && center >= CARD_RIGHT_MIN_CENTER && center <= CARD_RIGHT_MAX_CENTER) {
            return true;
        }
        return hasTrailingSpaceAfterBody(line) && center < CENTER_MIN;
    }

    private static boolean hasTrailingSpaceAfterBody(List<Cell> line) {
        boolean sawSpaceAtEnd = false;
        for (int i = line.size() - 1; i >= 0; i--) {
            Cell cell = line.get(i);
            if (isSpaceCell(cell)) {
                sawSpaceAtEnd = true;
                continue;
            }
            if (cell.codePoint() == ' ') continue;
            return sawSpaceAtEnd;
        }
        return false;
    }

    private static void appendListedLine(MutableComponent result, List<Cell> ruLine, int leftEdge,
                                         int chatWidth, ToIntBiFunction<String, Style> width) {
        List<Column> ruCols = columns(ruLine, 0, width);
        if (ruCols.size() != 1) {
            result.append(text(ruLine));
            return;
        }
        Column col = ruCols.getFirst();
        if (leftEdge + col.width() <= chatWidth) {
            result.append(text(ruLine));
            return;
        }
        int room = Math.max(MIN_COLUMN_WIDTH, chatWidth - leftEdge);
        List<List<Cell>> rows = wrapColumn(col.body(), room, width);
        for (int r = 0; r < rows.size(); r++) {
            if (r > 0) result.append(Component.literal("\n"));
            appendShift(result, leftEdge);
            if (!col.leadingCodes().isEmpty()) result.append(text(col.leadingCodes()));
            result.append(text(rows.get(r)));
        }
    }

    private static void appendCenteredSingle(MutableComponent result, Component prefixBar, int originX,
                                             int chatWidth, int targetCenter, Column ruCol,
                                             ToIntBiFunction<String, Style> width) {
        int minLeft = prefixBar != null ? originX + 2 : originX;
        int avail = Math.max(MIN_COLUMN_WIDTH, chatWidth - minLeft);
        List<List<Cell>> rows = ruCol.width() <= avail
                ? List.of(ruCol.body())
                : wrapColumn(ruCol.body(), avail, width);
        for (int r = 0; r < rows.size(); r++) {
            if (r > 0) result.append(Component.literal("\n"));
            if (prefixBar != null) result.append(prefixBar.copy());
            List<Cell> body = rows.get(r);
            int rowWidth = measure(body, width);
            int idealLeft = targetCenter - rowWidth / 2;
            int clampedLeft = Math.max(minLeft, Math.min(chatWidth - rowWidth, idealLeft));
            clampedLeft = Math.max(minLeft, clampedLeft);
            appendShift(result, clampedLeft - originX);
            if (!ruCol.leadingCodes().isEmpty()) result.append(text(ruCol.leadingCodes()));
            result.append(text(body));
        }
    }

    private static void appendSingleCardColumn(MutableComponent result, Component prefixBar, int originX,
                                               int chatWidth, Column enCol, Column ruCol,
                                               ToIntBiFunction<String, Style> width) {
        int minLeft = prefixBar != null ? originX + 2 : originX;
        int center = enCol.center();
        boolean rightCard = enCol.left() >= CARD_RIGHT_MIN_LEFT && center >= CARD_RIGHT_MIN_CENTER;
        boolean leftCard = !rightCard && center < CENTER_MIN;
        int slotLeft = rightCard ? Math.max(minLeft, SERVER_CENTER + COLUMN_GAP / 2) : minLeft;
        int slotRight = leftCard ? Math.min(chatWidth, SERVER_CENTER - COLUMN_GAP / 2) : chatWidth;
        if (slotRight - slotLeft < MIN_COLUMN_WIDTH) {
            slotLeft = minLeft;
            slotRight = chatWidth;
        }
        int targetCenter = (leftCard && enCol.left() < minLeft)
                ? slotLeft + (slotRight - slotLeft) / 2
                : center;
        int slotWidth = slotRight - slotLeft;
        List<List<Cell>> rows;
        if (ruCol.width() <= slotWidth) {
            rows = List.of(ruCol.body());
        } else {
            int symRoom = 2 * Math.min(targetCenter - slotLeft, slotRight - targetCenter);
            int wrapWidth = (symRoom >= 48 && symRoom >= slotWidth / 2) ? symRoom : slotWidth;
            rows = wrapColumn(ruCol.body(), Math.max(MIN_COLUMN_WIDTH, wrapWidth), width);
        }
        for (int r = 0; r < rows.size(); r++) {
            if (r > 0) result.append(Component.literal("\n"));
            if (prefixBar != null) result.append(prefixBar.copy());
            List<Cell> body = rows.get(r);
            int size = measure(body, width);
            int left = Math.max(slotLeft, Math.min(slotRight - size, targetCenter - size / 2));
            left = Math.max(minLeft, left);
            appendShift(result, left - originX);
            if (!ruCol.leadingCodes().isEmpty()) result.append(text(ruCol.leadingCodes()));
            result.append(text(body));
        }
    }

    private static void appendColumns(MutableComponent result, Component prefixBar, int originX,
                                      int chatWidth, List<Column> original, List<Column> translated,
                                      ToIntBiFunction<String, Style> width) {
        int count = original.size();
        int minLeft = prefixBar != null ? originX + 2 : originX;
        int[] centers = new int[count];
        int[] ruWidths = new int[count];
        for (int i = 0; i < count; i++) {
            centers[i] = original.get(i).center();
            ruWidths[i] = translated.get(i).width();
        }

        int[] boundaries = new int[count - 1];
        for (int i = 0; i < count - 1; i++) {
            boundaries[i] = (centers[i] + centers[i + 1]) / 2;
        }
        for (int i = 0; i < count - 1; i++) {
            int leftBound = i == 0 ? minLeft : boundaries[i - 1] + COLUMN_GAP / 2;
            int rightBound = i + 1 == count - 1 ? chatWidth : boundaries[i + 1] - COLUMN_GAP / 2;
            int idealLeftL = Math.max(leftBound, centers[i] - ruWidths[i] / 2);
            int idealRightL = idealLeftL + ruWidths[i];
            int idealLeftR = Math.min(rightBound - ruWidths[i + 1], centers[i + 1] - ruWidths[i + 1] / 2);
            int low = idealRightL + COLUMN_GAP / 2;
            int high = idealLeftR - COLUMN_GAP / 2;
            if (low <= high) {
                boundaries[i] = Math.max(low, Math.min(high, boundaries[i]));
            } else {
                int minBoundary = leftBound + MIN_COLUMN_WIDTH;
                int maxBoundary = rightBound - MIN_COLUMN_WIDTH;
                if (minBoundary <= maxBoundary) {
                    boundaries[i] = Math.max(minBoundary, Math.min(maxBoundary, boundaries[i]));
                }
            }
        }

        int[] slotLefts = new int[count];
        int[] slotRights = new int[count];
        List<List<List<Cell>>> wrapped = new ArrayList<>(count);
        int height = 1;
        for (int i = 0; i < count; i++) {
            int slotLeft = i == 0 ? minLeft : boundaries[i - 1] + COLUMN_GAP / 2;
            int slotRight = i == count - 1 ? chatWidth : boundaries[i] - COLUMN_GAP / 2;
            if (slotRight - slotLeft < MIN_COLUMN_WIDTH) {
                slotRight = Math.min(chatWidth, slotLeft + MIN_COLUMN_WIDTH);
            }
            slotLefts[i] = slotLeft;
            slotRights[i] = slotRight;
            int slotWidth = Math.max(MIN_COLUMN_WIDTH, slotRight - slotLeft);
            List<List<Cell>> rows;
            if (ruWidths[i] <= slotWidth) {
                rows = List.of(translated.get(i).body());
            } else {
                int symRoom = 2 * Math.min(centers[i] - slotLeft, slotRight - centers[i]);
                int wrapWidth = (symRoom >= 48 && symRoom >= slotWidth / 2) ? symRoom : slotWidth;
                rows = wrapColumn(translated.get(i).body(), Math.max(MIN_COLUMN_WIDTH, wrapWidth), width);
            }
            wrapped.add(rows);
            height = Math.max(height, rows.size());
        }

        for (int row = 0; row < height; row++) {
            if (row > 0) result.append(Component.literal("\n"));
            if (prefixBar != null) result.append(prefixBar.copy());
            int cursor = originX;
            for (int i = 0; i < count; i++) {
                if (row >= wrapped.get(i).size()) continue;
                List<Cell> body = wrapped.get(i).get(row);
                int size = measure(body, width);
                int idealLeft = centers[i] - size / 2;
                int left = Math.max(slotLefts[i], Math.min(slotRights[i] - size, idealLeft));
                left = Math.max(i == 0 ? minLeft : cursor + 2, left);
                appendShift(result, left - cursor);
                if (!translated.get(i).leadingCodes().isEmpty()) {
                    result.append(text(translated.get(i).leadingCodes()));
                }
                result.append(text(body));
                cursor = left + size;
            }
        }
    }

    private static void appendShift(MutableComponent result, int pixels) {
        if (pixels == 0) return;
        int clamped = Math.max(-65535, Math.min(65535, pixels));
        result.append(Component.literal(new String(Character.toChars(0xD0000 + clamped))).setStyle(SPACE));
    }

    private static boolean isSpaceCell(Cell cell) {
        return cell.codePoint() >= 0xC0000 && cell.codePoint() <= 0xDFFFF
                && cell.style().getFont().toString().contains("minecraft:space");
    }

    private static boolean isBadgeOrIconCell(Cell cell) {
        String font = cell.style().getFont().toString();
        if (font.contains("banner/") || font.contains("chat/prefix")) return true;
        int cp = cell.codePoint();
        return (cp >= 0xE000 && cp <= 0xF8FF) || cp >= 0xF0000;
    }

    private static boolean isColumnGap(List<Cell> line, int index, boolean hasContent) {
        Cell cell = line.get(index);
        if (!isSpaceCell(cell)) return false;
        if (!hasContent) return true;
        int delta = cell.codePoint() - 0xD0000;
        if (delta < 0) return false;
        if (delta <= 4 && isAdjacentToBadge(line, index)) return false;
        return true;
    }

    private static boolean isAdjacentToBadge(List<Cell> line, int index) {
        for (int i = index - 1; i >= 0; i--) {
            Cell c = line.get(i);
            if (isSpaceCell(c)) continue;
            if (isBadgeOrIconCell(c)) return true;
            break;
        }
        for (int i = index + 1; i < line.size(); i++) {
            Cell c = line.get(i);
            if (isSpaceCell(c)) continue;
            if (isBadgeOrIconCell(c)) return true;
            break;
        }
        return false;
    }

    private static boolean hasAnySpaceFont(List<Cell> line) {
        for (Cell cell : line) {
            if (isSpaceCell(cell)) return true;
        }
        return false;
    }

    private static boolean hasLeadingSpaceFont(List<Cell> line) {
        int i = 0;
        while (i < line.size()) {
            int step = formattingLength(line, i);
            if (step > 0) {
                i += step;
                continue;
            }
            Cell cell = line.get(i);
            if (isSpaceCell(cell)) return true;
            if (cell.codePoint() == ' ') {
                i++;
                continue;
            }
            break;
        }
        return false;
    }

    private static int prefixBarEnd(List<Cell> line) {
        int i = 0;
        boolean sawPrefix = false;
        while (i < line.size()) {
            int step = formattingLength(line, i);
            if (step > 0) {
                i += step;
                continue;
            }
            Cell cell = line.get(i);
            String font = cell.style().getFont().toString();
            if (font.contains("chat/prefix")) {
                sawPrefix = true;
                i++;
            } else if (!sawPrefix && isSpaceCell(cell) && cell.codePoint() < 0xD0000) {
                i++;
            } else if (sawPrefix && cell.codePoint() == ' ') {
                i++;
            } else if (sawPrefix && isSpaceCell(cell) && cell.codePoint() <= 0xD0008
                    && hasTrailingSpaceCell(line, i + 1)) {
                i++;
            } else {
                break;
            }
        }
        if (!sawPrefix) return 0;
        return i;
    }

    private static boolean hasTrailingSpaceCell(List<Cell> line, int start) {
        int probe = start;
        while (probe < line.size()) {
            int step = formattingLength(line, probe);
            if (step > 0) {
                probe += step;
                continue;
            }
            if (isSpaceCell(line.get(probe))) return true;
            if (line.get(probe).codePoint() == ' ') {
                probe++;
                continue;
            }
            break;
        }
        return false;
    }

    private static List<Column> columns(List<Cell> line, int originX, ToIntBiFunction<String, Style> width) {
        List<Column> result = new ArrayList<>();
        int index = 0;
        while (index < line.size()) {
            int gapStart = index;
            List<Cell> leadCodes = new ArrayList<>();
            while (index < line.size()) {
                int step = formattingLength(line, index);
                if (step > 0) {
                    leadCodes.addAll(line.subList(index, index + step));
                    index += step;
                    continue;
                }
                if (isColumnGap(line, index, false)) {
                    index++;
                    continue;
                }
                break;
            }
            if (index >= line.size()) break;

            int bodyStart = index;
            while (index < line.size() && !isColumnGap(line, index, true)) {
                index++;
            }
            int bodyEnd = index;

            List<Cell> rawBody = line.subList(bodyStart, bodyEnd);
            if (isVisible(rawBody)) {
                int trimStart = 0;
                while (trimStart < rawBody.size()) {
                    int step = formattingLength(rawBody, trimStart);
                    if (step > 0) {
                        leadCodes.addAll(rawBody.subList(trimStart, trimStart + step));
                        trimStart += step;
                    } else if (rawBody.get(trimStart).codePoint() == ' ') {
                        trimStart++;
                    } else {
                        break;
                    }
                }
                int trimEnd = rawBody.size();
                while (trimEnd > trimStart && rawBody.get(trimEnd - 1).codePoint() == ' ') {
                    trimEnd--;
                }
                List<Cell> body = rawBody.subList(trimStart, trimEnd);
                if (!body.isEmpty()) {
                    int left = originX + measure(line.subList(0, bodyStart + trimStart), width);
                    int bodyWidth = measure(body, width);
                    result.add(new Column(body, leadCodes, left, bodyWidth));
                }
            } else if (index == gapStart) {
                index++;
            }
        }
        return result;
    }

    private static boolean isVisible(List<Cell> cells) {
        for (int i = 0; i < cells.size(); ) {
            int step = formattingLength(cells, i);
            if (step > 0) {
                i += step;
                continue;
            }
            int cp = cells.get(i).codePoint();
            if (!Character.isWhitespace(cp) && !isSpaceCell(cells.get(i))) return true;
            i++;
        }
        return false;
    }

    private static int formattingLength(List<Cell> cells, int index) {
        if (cells.get(index).codePoint() != '§' || index + 1 >= cells.size()) return 0;
        if (cells.get(index + 1).codePoint() == '#' && index + 7 < cells.size()) {
            boolean hex = true;
            for (int k = 2; k <= 7; k++) {
                int cp = cells.get(index + k).codePoint();
                if (!((cp >= '0' && cp <= '9') || (cp >= 'a' && cp <= 'f') || (cp >= 'A' && cp <= 'F'))) {
                    hex = false;
                    break;
                }
            }
            if (hex) return 8;
        }
        return 2;
    }

    private static List<List<Cell>> wrapColumn(List<Cell> body, int room, ToIntBiFunction<String, Style> width) {
        List<List<Cell>> rows = new ArrayList<>();
        int start = 0;
        while (start < body.size()) {
            int end = start;
            int lastSpace = -1;
            while (end < body.size() && measure(body.subList(start, end + 1), width) <= room) {
                if (body.get(end).codePoint() == ' ') lastSpace = end;
                end++;
            }
            if (end < body.size() && lastSpace > start) end = lastSpace;
            if (end == start) end++;
            rows.add(body.subList(start, end));
            start = end;
            while (start < body.size() && body.get(start).codePoint() == ' ') start++;
        }
        return rows;
    }

    public static String describeLayout(Component translated, Component original) {
        Minecraft client = Minecraft.getInstance();
        ToIntBiFunction<String, Style> width =
                (text, style) -> client.font.width(Component.literal(text).setStyle(style));
        List<List<Cell>> ru = lines(translated);
        List<List<Cell>> en = lines(original);
        StringBuilder out = new StringBuilder();
        for (int i = 0; i < Math.max(ru.size(), en.size()); i++) {
            out.append("  ");
            if (i < en.size()) out.append(describeLine("было ", en.get(i), width));
            if (i < ru.size()) out.append(describeLine("  стало ", ru.get(i), width));
            out.append('\n');
        }
        return out.toString();
    }

    private static String describeLine(String label, List<Cell> line, ToIntBiFunction<String, Style> width) {
        int lead = leadEnd(line);
        int left = measure(line.subList(0, lead), width);
        int size = measure(line.subList(lead, line.size()), width);
        String text = string(line.subList(lead, line.size()));
        return label + "край " + left + " середина " + (left + size / 2) + " «" + text + "»";
    }

    private static List<List<Cell>> lines(Component text) {
        List<List<Cell>> lines = new ArrayList<>();
        lines.add(new ArrayList<>());
        for (Cell cell : cells(text)) {
            if (cell.codePoint() == '\n') {
                lines.add(new ArrayList<>());
            } else {
                lines.getLast().add(cell);
            }
        }
        return lines;
    }

    private static int leadEnd(List<Cell> line) {
        int end = 0;
        while (end < line.size()) {
            int step = formattingLength(line, end);
            if (step > 0) {
                end += step;
            } else if (line.get(end).codePoint() == ' ' || isSpaceCell(line.get(end))) {
                end++;
            } else {
                break;
            }
        }
        return end;
    }

    private static int prefixEnd(List<Cell> line) {
        int end = 0;
        boolean icon = false;
        while (end < line.size()) {
            Cell cell = line.get(end);
            int codePoint = cell.codePoint();
            if ((codePoint >= 0xE000 && codePoint <= 0xF8FF) || codePoint >= 0xC0000
                    || TextEmojiUtils.isIconFont(cell.style())) {
                icon = true;
            } else if (codePoint != ' ') {
                break;
            }
            end++;
        }
        if (!icon) return 0;
        return end;
    }

    private static List<Cell> cells(Component text) {
        List<Cell> cells = new ArrayList<>();
        text.visitUnbounded((style, value) -> {
            for (int i = 0; i < value.length(); ) {
                int codePoint = value.codePointAt(i);
                i += Character.charCount(codePoint);
                cells.add(new Cell(codePoint, style));
            }
            return Optional.empty();
        }, Style.EMPTY);
        return cells;
    }

    private static String string(List<Cell> cells) {
        StringBuilder text = new StringBuilder();
        for (Cell cell : cells) text.appendCodePoint(cell.codePoint());
        return text.toString();
    }

    private static Component text(List<Cell> cells) {
        MutableComponent out = Component.empty();
        int start = 0;
        for (int i = 1; i <= cells.size(); i++) {
            if (i < cells.size() && cells.get(i).style().equals(cells.get(start).style())) continue;
            out.append(Component.literal(string(cells.subList(start, i))).setStyle(cells.get(start).style()));
            start = i;
        }
        return out;
    }

    private static int measure(List<Cell> cells, ToIntBiFunction<String, Style> width) {
        int total = 0;
        StringBuilder run = new StringBuilder();
        Style runStyle = null;
        for (int i = 0; i < cells.size(); ) {
            int step = formattingLength(cells, i);
            if (step > 0) {
                i += step;
                continue;
            }
            Cell cell = cells.get(i++);
            if (runStyle != null && !cell.style().equals(runStyle)) {
                total += width.applyAsInt(run.toString(), runStyle);
                run.setLength(0);
            }
            runStyle = cell.style();
            run.appendCodePoint(cell.codePoint());
        }
        if (!run.isEmpty() && runStyle != null) {
            total += width.applyAsInt(run.toString(), runStyle);
        }
        return total;
    }
}
