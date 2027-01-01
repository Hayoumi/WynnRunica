package com.WynnRunica;

import net.minecraft.network.chat.ClickEvent;
import net.minecraft.network.chat.Style;
import net.minecraft.network.chat.FontDescription;
import net.minecraft.resources.Identifier;
import net.minecraft.network.chat.Component;

import java.net.URI;

public final class ChatMessageClassifierTest {
    public static void main(String[] args) {
        mods();
        accepted("You gained 300 experience points.");
        accepted("Quest completed: The Cursed One");
        accepted("A cold breeze runs down your spine.\nSomething is watching you.");
        accepted("§bYour weapon has been identified.");
        rejected("PlayerName: Quest completed: a joke");
        rejected("[HERO] Custom Nickname: You gained 300 experience points.");
        rejected("From PlayerName: hello");
        rejected("To PlayerName: hello");
        rejected("<PlayerName> hello");
        rejected("Nickname shouts: hello");
        rejected("\uE040\uE041\uE060 PlayerName: hello");
        rejected("\uE005 PartyMember: hello");
        rejected("\uE006 GuildMember: hello");
        rejected("\uE007 Someone: hello");
        rejected("\uDB00\uDC06 Nickname says hello");
        rejected("[WynnRunica] connected");
        rejected("⁤ ›› Trying to connect to ping server...");
        rejected("⁤ ›› Connected to ping server!");
        rejected("⁤ ›› Successfully co");
        rejected("Successfully connected to the remote player server.");
        rejected("Disconnected from the remote player server.");
        accepted("§4[!] Congratulations to enui_ for reaching level 110 in Ⓒ Woodcutting!");
        accepted("Congratulations to care package for reaching level 100 in Mining!");
        accepted("Someone has logged into server AS12 as a Knight");
        accepted("The Necromantic Site World Event starts in 2m 59s! (399 blocks away) Click to track");
        accepted("\uDB00\uDC06 The Necromantic Site World Event starts in 2m 59s! (399 blocks away) Click to track");
        accepted("           §7Area Discovered: §fMaltic Coast§d (+50 XP)");
        accepted("              §6Area Discovered: §eMaltic§d (+80 XP)");
        accepted("Festival of the Blizzard: Purchase Blizzard Crates on our store at wynncraft.com/store! The festival closes its doors in 5 days.");
        accepted(" \n§2                       [Cave Completed]\n§e                     §lTidepool Terrace\n \n§d           - Rewards:\n§d           - §7+13 Experience Points\n");
        accepted("\uE060\uE046\uE048\uE043\uE042\uE062\uE016 Having issues with your content tracker not updating? Enable autotracking.");
        rejected("\uE040\uE041\uE060 Corvala: is there anyone who'd be willing to give me ability shards?");
        rejected(" ");
        rejected("A".repeat(2049));
        check(!ServerNotificationTranslator.eligible("You gained 300 experience points.",true),"player interaction");
        check(ServerNotificationTranslator.normalizeNumbers("§7You gained §#55FFFF300§r points.")
                .equals("§7You gained §#55FFFF<num>§r points."), "hex colors remain intact");
        check(ServerNotificationTranslator.normalizeNumbers("§8§l-12.5 / +300").equals("§8§l<num> / <num>"), "signed values");
        check(ServerNotificationTranslator.normalizeNumbers("Hanqiru has invited Hardt4chno to the guild")
                        .equals("Hanqiru has invited Hardt4chno to the guild")
                        && ServerNotificationTranslator.normalizeNumbers("Wait 5m30s, tier T3 x2 Lv.105").equals("Wait <num>m<num>s, tier T<num> x<num> Lv.<num>"),
                "08.10: a digit inside a name is not a number, units and prefixes still are");
        check(ServerNotificationTranslator.hideNames("RamenTozz's Pouch", java.util.List.of("RamenTozz")).equals("<actor>'s Pouch")
                        && ServerNotificationTranslator.hideNames("Eggplant", java.util.List.of("Egg")).equals("Eggplant"),
                "08.10: a nickname in a screen title is hidden, a word that only starts with it is not");
        check(ServerNotificationTranslator.normalizeNumbers("You gained 300 points.")
                .equals(ServerNotificationTranslator.normalizeNumbers("You gained 500 points.")), "one numeric family");
        Component linked = Component.literal("Read ").append(Component.literal("wynncraft.com")
                .setStyle(Style.EMPTY.withClickEvent(new ClickEvent.OpenUrl(URI.create("https://wynncraft.com")))));
        Component preserved = ServerNotificationTranslator.restoreLinks(Component.literal("Подробнее: wynncraft.com"), linked);
        check(preserved != null && preserved.getString().equals("Подробнее: wynncraft.com"), "link text survives");
        boolean[] clickable = {false};
        preserved.visitUnbounded((style, value) -> {
            if (value.equals("wynncraft.com") && style.getClickEvent() instanceof ClickEvent.OpenUrl)
                clickable[0] = true;
            return java.util.Optional.empty();
        }, Style.EMPTY);
        check(clickable[0], "translated URL keeps its click action");
        Style site = Style.EMPTY.withClickEvent(new ClickEvent.OpenUrl(URI.create("https://wynncraft.com")));
        Component twoLinks = Component.literal("").append(Component.literal("play.wynncraft.com").setStyle(site))
                .append(Component.literal(" -/- ")).append(Component.literal("wynncraft.com").setStyle(site));
        check(ServerNotificationTranslator.restoreLinks(Component.literal("play.wynncraft.com -/- wynncraft.com"), twoLinks) != null,
                "02.10: one link inside the text of another does not cancel the translation");
        Component command = Component.literal("Event starts soon! ").append(Component.literal("Click to track")
                .setStyle(Style.EMPTY.withClickEvent(new ClickEvent.RunCommand("/track"))));
        Component tracked = ServerNotificationTranslator.restoreLinks(Component.literal("Событие скоро начнётся! Нажми, чтобы отследить"), command);
        boolean[] everywhere = {tracked != null};
        if (tracked != null) tracked.visitUnbounded((style, value) -> {
            if (!(style.getClickEvent() instanceof ClickEvent.RunCommand)) everywhere[0] = false;
            return java.util.Optional.empty();
        }, Style.EMPTY);
        check(everywhere[0], "a command click whose words were translated covers the whole message");
        check(ServerNotificationTranslator.restoreLinks(Component.literal("Подробнее"), linked) == null,
                "missing URL must not lose its click action");
        Style aspect = Style.EMPTY.withHoverEvent(new net.minecraft.network.chat.HoverEvent.ShowText(Component.literal("Aspect tooltip")));
        Component claimed = Component.literal("You have claimed ").append(Component.literal("Aspect of Earthshaking").setStyle(aspect))
                .append(Component.literal(" and ")).append(Component.literal("Aspect of the Unyielding").setStyle(aspect));
        Component shown = ServerNotificationTranslator.restoreLinks(
                Component.literal("Вы получили Aspect of Earthshaking и Aspect of the Unyielding"), claimed);
        int[] hovered = {0};
        if (shown != null) shown.visitUnbounded((style, value) -> {
            if (value.startsWith("Aspect") && style.getHoverEvent() != null) hovered[0]++;
            return java.util.Optional.empty();
        }, Style.EMPTY);
        check(hovered[0] == 2, "21.10: hover-only names in a translated chat line keep their tooltip");
        System.out.println("Chat classification and capture normalization passed");
    }
    private static void mods() {
        Style pill = Style.EMPTY.withFont(new FontDescription.Resource(Identifier.fromNamespaceAndPath("minecraft", "banner/pill")));
        Component wynntilsTip = Component.literal("").setStyle(pill)
                .append(Component.literal(" Press Middle Button on a player to perform quick actions."));
        check(ServerNotificationTranslator.fromOtherMod(wynntilsTip), "Wynntils badge marks a mod message");
        Component wynntilsPrefix = Component.literal(" ").setStyle(Style.EMPTY.withFont(
                new FontDescription.Resource(Identifier.fromNamespaceAndPath("wynntils", "prefix")))).append(Component.literal("Trying to connect to Hades failed."));
        check(ServerNotificationTranslator.fromOtherMod(wynntilsPrefix), "Non-minecraft font marks a mod message");
        check(ServerNotificationTranslator.fromOtherMod(Component.literal("⁤ ›› Successfully connected to WynnAspects!")),
                "WynnAspects arrow prefix");
        check(ServerNotificationTranslator.fromOtherMod(Component.literal("wmd >> Reconnected to Wynnmod Server")), "Wynnmod prefix");
        Component rank = Component.literal("").setStyle(pill).append(Component.literal(" You gained 300 experience points."));
        check(!ServerNotificationTranslator.fromOtherMod(rank), "Wynncraft's own badges stay");
        check(!ServerNotificationTranslator.fromOtherMod(Component.literal("The war for Detlas will start in 2 minutes.")),
                "Plain server message stays");
    }

    private static void accepted(String text) { check(ServerNotificationTranslator.eligible(text,false),text); }
    private static void rejected(String text) { check(!ServerNotificationTranslator.eligible(text,false),text); }
    private static void check(boolean value,String label) { if(!value) throw new AssertionError(label); }
}
