package com.WynnRunica;

import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.FontDescription;
import net.minecraft.network.chat.Style;
import net.minecraft.resources.Identifier;

import java.util.Arrays;
import java.util.List;

public final class ChoiceMarqueeTest {
    public static void main(String[] args) {
        ChoiceTicker.Marquee animation = new ChoiceTicker.Marquee(0);
        expect(animation.startAt(ms(999), 10) == 0, "Initial pause");
        expect(animation.startAt(ms(1000), 10) == 1, "First character");
        expect(animation.startAt(ms(1110), 10) == 2, "Forward cadence");
        expect(animation.startAt(ms(1990), 10) == 10, "Last window");
        expect(animation.startAt(ms(3489), 10) == 10, "Tail remains for 1.5 seconds");
        expect(animation.startAt(ms(3665), 10) < 5, "Fast eased return");
        expect(animation.startAt(ms(3840), 10) == 0, "Return to the beginning");
        expect(animation.startAt(ms(4800), 10) == 0, "Pause after returning");
        expect(animation.startAt(ms(10000), 0) == 0, "Fitting text does not move");
        expect(animation.startAt(-1, 10) == 0, "Clock before initialization");

        int previous = 10;
        for (int time = 3490; time < 3840; time++) {
            int start = animation.startAt(ms(time), 10);
            expect(start <= previous && start >= 0, "Return never reverses direction");
            previous = start;
        }
        for (int fps : new int[]{30, 60, 144, 240}) {
            for (int frame = 0; frame < fps * 9; frame++) {
                long now = frame * 1_000_000_000L / fps;
                expect(animation.startAt(now, 10) == new ChoiceTicker.Marquee(0).startAt(now, 10),
                        "Position depends on time, not previous frames");
            }
        }

        int[] widths = {6, 3, 8, 5, 2, 7, 4};
        expect(ChoiceTicker.Marquee.maxStart(widths, 40) == 0, "Whole text fits");
        expect(ChoiceTicker.Marquee.maxStart(widths, 13) == 4, "Earliest complete tail");
        expect(ChoiceTicker.Marquee.endAt(widths, 4, 13) == widths.length, "Tail is not truncated");
        expect(ChoiceTicker.Marquee.endAt(widths, 0, 13) == 2, "No overflowing glyph");
        expect(ChoiceTicker.Marquee.maxStart(new int[0], 13) == 0, "Empty text");
        int[] uniform = new int[100];
        Arrays.fill(uniform, 6);
        int last = ChoiceTicker.Marquee.maxStart(uniform, 60);
        for (int start = 0; start <= last; start++) {
            expect(ChoiceTicker.Marquee.endAt(uniform, start, 60) - start == 10,
                    "Window does not delete trailing characters on its own");
        }
        Style choiceStyle = Style.EMPTY.withFont(new FontDescription.Resource(
                Identifier.fromNamespaceAndPath("minecraft", "hud/dialogue/text/wynncraft/choice_3")));
        Style purpleChoice = choiceStyle.withColor(0xFF55FF);
        Component wrappedChoice = Component.empty().setStyle(choiceStyle)
                .append(Component.literal(new String(Character.toChars(0xD002A))).setStyle(choiceStyle))
                .append(Component.literal("Where did they go?").setStyle(purpleChoice))
                .append(Component.literal(new String(Character.toChars(0xD0000 - 132))).setStyle(choiceStyle));
        ChoiceTicker.ChoiceParts extracted = ChoiceTicker.extractParts(
                List.of(wrappedChoice), List.of(0), ChoiceMarqueeTest::mockWidth);
        expect(extracted.leadWidth() == 42, "Choice lead shift must be preserved: " + extracted.leadWidth());
        expect(extracted.totalWidth() == 0, "Choice total width must stay zero: " + extracted.totalWidth());
        expect(extracted.visibleWidth() == 90, "Choice visible text width: " + extracted.visibleWidth());
        expect(purpleChoice.equals(extracted.textStyle()), "Choice text style must come from visible text");
        System.out.println("Choice marquee checks passed");
    }

    private static int mockWidth(Component component) {
        int[] total = {0};
        component.visitUnbounded((style, value) -> {
            for (int i = 0; i < value.length(); ) {
                int cp = value.codePointAt(i);
                i += Character.charCount(cp);
                if (cp >= 0xC0000 && cp <= 0xDFFFF) total[0] += cp - 0xD0000;
                else total[0] += 5;
            }
            return java.util.Optional.empty();
        }, Style.EMPTY);
        return total[0];
    }

    private static long ms(long value) {
        return value * 1_000_000;
    }

    private static void expect(boolean condition, String message) {
        if (!condition) throw new AssertionError(message);
    }
}
