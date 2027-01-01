package com.WynnRunica;

import net.minecraft.network.chat.Style;
import net.minecraft.network.chat.Component;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

public final class AbilityStyleTest {
    private static void expect(boolean condition, String message) {
        if (!condition) throw new AssertionError(message);
    }

    private static List<Style> styles(Component text) {
        List<Style> result = new ArrayList<>();
        text.visitUnbounded((style, value) -> {
            if (!value.isBlank()) result.add(style);
            return Optional.empty();
        }, Style.EMPTY);
        return result;
    }

    private static Component unlockTitle(String name, int color) {
        return Component.empty()
                .append(Component.literal("§aUnlock ").setStyle(Style.EMPTY.withColor(0xFFFFFF)))
                .append(Component.literal(name + "§a ability").setStyle(Style.EMPTY.withColor(color).withBold(true)));
    }

    public static void run() {
        for (int color : new int[]{0xFFE14D, 0xFFFFFF, 0xE14DFF}) {
            Component original = unlockTitle("Counter", color);
            var extracted = TextEmojiUtils.extractTooltip(original);
            String translated = ("§a" + TranslationManager.getGuiTranslation("Unlock Ability") + " §*§lКонтрудар")
                    .replace("§*", TextEmojiUtils.accentCode(original));
            List<Style> result = styles(TextEmojiUtils.rebuild(translated, extracted.icons, extracted.contentStyle, extracted.key));
            expect(result.getFirst().getColor().getValue() == 0x55FF55,
                    "08.10: the words before the ability name stay green");
            expect(result.getLast().getColor().getValue() == color && result.getLast().isBold(),
                    "08.10: the ability name takes the colour the server gave it: " + Integer.toHexString(color));
        }

        String label = TranslationManager.getGuiTranslation("Paladin Archetype");
        expect(TranslationLoader.hasCyrillic(label) && !label.contains("§"),
                "08.10: an archetype label is translated and sets no colour of its own: " + label);
        for (int color : new int[]{0x60C5CD, 0x555555}) {
            Component original = Component.literal("Paladin Archetype").setStyle(Style.EMPTY.withColor(color).withBold(true));
            var extracted = TextEmojiUtils.extractTooltip(original);
            Style shown = styles(TextEmojiUtils.rebuild(label, extracted.icons, extracted.contentStyle, extracted.key)).getFirst();
            expect(shown.getColor().getValue() == color && shown.isBold(),
                    "08.10: an archetype label keeps the colour and weight of the original: " + Integer.toHexString(color));
        }
        expect(TranslationManager.getGuiTranslation("You have reached the Paladin Archetype")
                        .equals("You have reached the Paladin Archetype"),
                "08.10: a sentence that ends with an archetype name is not an archetype label");

        List<String> ripple = List.of("§7§7Falling §f5§7 blocks or more deals", "§7§7damage around you when you land.");
        GuiScope scope = TranslationManager.findScopeByTitle("Ripple", ripple, "", "");
        expect(TranslationLoader.hasCyrillic(TranslationManager.getGuiTranslation(ripple.getFirst(), scope)),
                "16.10: a same-titled cosmetic with a high hub priority does not hide the ability node");
        expect(TranslationLoader.hasCyrillic(TranslationManager.getGuiTranslation("§7§a✔ §7Required Ability: §fSurprise Strike")),
                "16.10: a required ability is named even when an event item shares its title");

        Component darkGrayOrig = Component.empty()
                .append(Component.literal("§7").setStyle(Style.EMPTY.withColor(0xAA00AA)))
                .append(Component.literal("(Max 5 flints per main attack)").setStyle(Style.EMPTY.withColor(0x555555)));
        GuiScope arsenalScope = TranslationManager.findScopeByTitle("Arsenal Synergy",
                List.of("§7(Max 5 flints per main attack)"), "", "");
        var arsenalEx = TextEmojiUtils.extractTooltip(darkGrayOrig);
        String arsenalRu = TranslationManager.getGuiTranslation(arsenalEx.key, arsenalScope);
        Component arsenalBuilt = TooltipNumberColors.preserve(darkGrayOrig,
                TextEmojiUtils.rebuild(arsenalRu, arsenalEx.icons, arsenalEx.contentStyle, arsenalEx.key));
        for (Style st : styles(arsenalBuilt)) {
            expect(st.getColor() != null && st.getColor().getValue() == 0x555555,
                    "Arsenal Synergy parenthetical must remain uniformly dark gray #555555, got: " + st.getColor());
        }

        GuiScope snifferScope = TranslationManager.findScopeByTitle("Sniffer Dogs",
                List.of("§7Your Hounds dig up Explosive Traps"), "", "");
        expect(snifferScope != null && "Ищейки".equals(snifferScope.nameRu),
                "Sniffer Dogs ability is registered and translated");

        GuiScope mantleScope = TranslationManager.findScopeByTitle("Mantle of the Bovemists",
                List.of("§7When casting §nWar Scream§7, create a holy",
                        "§7shield around you that reduces all",
                        "§7incoming damage by §f-50%§7 for §f3§7 hits."), "", "");
        expect(mantleScope != null && "Мантия Бовемистов".equals(mantleScope.nameRu),
                "Mantle of the Bovemists scope resolves");
        expect("§7При применении §nБоевого Крика§7 вы создаёте".equals(
                TranslationManager.getGuiTranslation("§7When casting §nWar Scream§7, create a holy", mantleScope)),
                "Mantle line 1 keeps trigger");
        expect("§7вокруг себя святой щит, снижающий весь".equals(
                TranslationManager.getGuiTranslation("§7shield around you that reduces all", mantleScope)),
                "Mantle line 2 keeps verb");
        String mantleLine3 = TranslationManager.getGuiTranslation("§7incoming damage by §f-50%§7 for §f3§7 hits.", mantleScope);
        expect("§7входящий урон на §f50%§7 на §f3§7 удара.".equals(mantleLine3),
                "Mantle line 3 strips redundant minus via <abs>: " + mantleLine3);
        Component mantleOrig = Component.literal("incoming damage by ").setStyle(Style.EMPTY.withColor(0xAAAAAA))
                .append(Component.literal("-50%").setStyle(Style.EMPTY.withColor(0xFFFFFF)))
                .append(Component.literal(" for ").setStyle(Style.EMPTY.withColor(0xAAAAAA)))
                .append(Component.literal("3").setStyle(Style.EMPTY.withColor(0xFFFFFF)))
                .append(Component.literal(" hits.").setStyle(Style.EMPTY.withColor(0xAAAAAA)));
        var mantleEx = TextEmojiUtils.extractTooltip(mantleOrig);
        Component mantleBuilt = TooltipNumberColors.preserve(mantleOrig,
                TextEmojiUtils.rebuild(mantleLine3, mantleEx.icons, mantleEx.contentStyle, mantleEx.key));
        expect("входящий урон на 50% на 3 удара.".equals(mantleBuilt.getString()),
                "Mantle rendered text: " + mantleBuilt.getString());
        expect(colorOf(mantleBuilt, "50%") == 0xFFFFFF && colorOf(mantleBuilt, "3") == 0xFFFFFF,
                "Mantle unsigned 50% and 3 preserve original white color");

        checkAbilityLine("Counter", "§7You take §f-30%§7 reduced damage and", "Вы получаете на 30% меньше урона и");
        checkAbilityLine("Uncontainable Corruption", "§7by §f-5s§7, and increases the raw damage", "на 5с и увеличивает чистый урон");
        checkAbilityLine("Riposte", "§7cooldown by §f-0.5s§7.", "его перезарядку на 0.5с.");
        checkAbilityLine("Triple Shots", "§7§f-10% §7of normal §nMain Attack§7 arrow damage.", "наносит на 10% меньше обычного урона Основной Атаки.");
        checkAbilityLine("Mirror Image", "§7§f-25%§7 of incoming damage and granting you", "входящий урон на 25% и получая");
        checkAbilityLine("Double Slice", "§7but deal §f-40% §7damage per hit.", "но наносит на 40% меньше урона за удар.");
        checkAbilityLine("Dextrous Hands", "§7You can prepare +3 total shurikens. (Max 12)", "Вы можете подготовить на 3 сюрикена больше. (Макс. 12)");
        checkAbilityLine("Blitz", "§7§nFrost Dragon's Breath§7 attacks §f-0.15s§7 faster", "Дыхание Ледяного Дракона атакует на 0.15с быстрее,");
        checkAbilityLine("Blitz", "§7but gains §f-0.5s§7 duration per cast and §f-2", "но теряет 0.5с длительности и даёт на 2 меньше");
        checkAbilityLine("Runic Searing", "§c<em> §7Total Damage: §f+60% §8(of your DPS)", "<em> Общий Урон: +60% (от вашего DPS)");
        checkAbilityLine("Greater Sacrifice", "§7Reduce §nEldritch Call's §bBlood Pool §4<em>§7 cost by §f-5§7.", "Снижает затраты Кровяного Резервуара <em> у Потустороннего Призывания на 5.");
        checkAbilityLine("Manachism", "§7If you receive a hit that's less than", "Если удар наносит меньше");
        checkAbilityLine("Manachism", "§7§f5%§7 of your max health, gain §f10§7 Mana.", "5% от вашего макс. здоровья, вы получаете 10 Маны.");
        checkAbilityLine("Sandbagging", "§7for less than §f5% §7of your max health or", "меньше 5% от вашего макс. здоровья или");
        checkAbilityLine("Divine Intervention", "§7Casting §nArrow Storm§7 will cause them to", "После Шторма Стрел они");

        String ritTail = TranslationManager.getGuiTranslation("§8Versatility)");
        expect("§8Универсальность)".equals(ritTail), "Ritualist archetype tail is translated: " + ritTail);
    }

    private static void checkAbilityLine(String abilityName, String sourceLine, String expectedPlain) {
        GuiScope scope = TranslationManager.findScopeByTitle(abilityName, List.of(sourceLine), "", "");
        expect(scope != null, "Scope found for " + abilityName);
        String translated = TranslationManager.getGuiTranslation(sourceLine, scope);
        String plain = translated.replaceAll("§#[0-9a-fA-F]{6}|§.", "");
        expect(expectedPlain.equals(plain), abilityName + " expected '" + expectedPlain + "' got '" + plain + "'");
    }

    private static int colorOf(Component text, String needle) {
        String full = text.getString();
        int idx = full.indexOf(needle);
        expect(idx >= 0, "Needle not found: " + needle + " in " + full);
        int[] pos = {0};
        int[] color = {-1};
        text.visitUnbounded((style, value) -> {
            if (idx >= pos[0] && idx < pos[0] + value.length() && style.getColor() != null) {
                color[0] = style.getColor().getValue();
            }
            pos[0] += value.length();
            return Optional.empty();
        }, Style.EMPTY);
        return color[0];
    }
}
