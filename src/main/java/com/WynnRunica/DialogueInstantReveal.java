package com.WynnRunica;

import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.client.Minecraft;
import net.minecraft.network.protocol.game.ServerboundPlayerInputPacket;
import net.minecraft.network.chat.Style;
import net.minecraft.network.chat.FontDescription;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Input;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.nio.file.StandardOpenOption;

import static com.WynnRunica.TextUtils.extractCleanText;

public final class DialogueInstantReveal {
    private static final Logger LOGGER = LoggerFactory.getLogger("WynnRunica/Reveal");
    private static final Path LOG_PATH = FabricLoader.getInstance().getConfigDir()
            .resolve("WynnRunica/reveal_debug.log");
    private static final DialogueRevealController controller = new DialogueRevealController(
            DialogueInstantReveal::log);
    private static boolean logStarted;
    private static boolean logFailureReported;
    private static long clientTick;

    private DialogueInstantReveal() {}

    public static void observe(Component message) {
        observe(message, false, true);
    }

    public static void observe(Component message, boolean choicesPresent) {
        observe(message, choicesPresent, true);
    }

    public static boolean isComplete(Component message, boolean choicesPresent) {
        if (message == null) return false;
        Snapshot snapshot = new Snapshot();
        collect(message, Style.EMPTY, snapshot);
        return !snapshot.body.isEmpty()
                && (snapshot.ready || !snapshot.typing && (choicesPresent || snapshot.choices));
    }

    public static void observe(Component message, boolean choicesPresent, boolean dialoguePresent) {
        Minecraft client = Minecraft.getInstance();
        if (!enabled()) {
            apply(client, controller.reset("DISABLED"));
            return;
        }
        Snapshot snapshot = new Snapshot();
        collect(message, Style.EMPTY, snapshot);
        DialogueRevealController.Control control = snapshot.ready
                ? DialogueRevealController.Control.READY
                : snapshot.typing ? DialogueRevealController.Control.TYPING
                : DialogueRevealController.Control.UNKNOWN;
        apply(client, controller.observe(snapshot.body.toString().replaceAll("\\s+", ""),
                snapshot.speaker.toString().trim(), control, choicesPresent || snapshot.choices,
                dialoguePresent, clientTick, System.nanoTime()));
    }

    public static void expect(String fullLine) {
        String compact = fullLine == null ? "" : fullLine.replaceAll("\\s+", "");
        controller.expect(fullLine == null ? -1 : compact.codePointCount(0, compact.length()));
    }

    public static void expectFromCatalog(String typed) {
        controller.expect(DialogueRevealController.lineLength(typed));
    }

    public static void tick(Minecraft client) {
        clientTick++;
        if (client != null && client.player != null && client.getConnection() != null) {
            var entry = client.getConnection().getPlayerInfo(client.player.getUUID());
            if (entry != null) controller.latency((entry.getLatency() + 49) / 50);
        }
        boolean connected = client != null && client.player != null && client.getConnection() != null;
        apply(client, controller.tick(clientTick, System.nanoTime(), connected && enabled(),
                connected && client.player.input.keyPresses.shift(),
                client != null && client.gui.screen() != null));
    }

    public static void reset() {
        apply(Minecraft.getInstance(), controller.reset("RESET"));
    }

    private static boolean enabled() {
        return Config.isTranslationEnabled() && Config.isEnabled("Быстрый диалог");
    }

    private static void apply(Minecraft client, DialogueRevealController.Action action) {
        if (action == DialogueRevealController.Action.NONE || client == null || client.player == null
                || client.getConnection() == null) return;
        Input input = client.player.input.keyPresses;
        boolean sneak = action == DialogueRevealController.Action.PRESS || input.shift();
        client.getConnection().send(new ServerboundPlayerInputPacket(new Input(
                input.forward(), input.backward(), input.left(), input.right(),
                input.jump(), sneak, input.sprint())));
    }

    private static void collect(Component node, Style parent, Snapshot snapshot) {
        Style style = node.getStyle().applyTo(parent);
        FontDescription fontSource = style.getFont();
        String font = fontSource instanceof FontDescription.Resource source
                ? source.id().toString() : "";
        node.getContents().visitUnbounded(value -> {
            if (font.contains("dialogue/text/wynncraft/body_")) {
                snapshot.body.append(extractCleanText(value));
            } else if (font.contains("dialogue/text/nameplate")) {
                snapshot.speaker.append(extractCleanText(value));
            } else if (font.equals("minecraft:hud/dialogue/text/control")) {
                snapshot.typing |= value.indexOf('\uE000') >= 0;
                snapshot.ready |= value.indexOf('\uE001') >= 0;
            } else if (font.contains("dialogue/text/wynncraft/choice_")) {
                snapshot.choices |= !extractCleanText(value).isBlank();
            }
            return java.util.Optional.empty();
        });
        for (Component sibling : node.getSiblings()) collect(sibling, style, snapshot);
    }

    private static void log(String message) {
        if (!Config.DEBUG) return;
        try {
            Files.createDirectories(LOG_PATH.getParent());
            if (Files.exists(LOG_PATH) && Files.size(LOG_PATH) > 8 * 1024 * 1024) {
                Files.move(LOG_PATH, LOG_PATH.resolveSibling("reveal_debug.previous.log"),
                        StandardCopyOption.REPLACE_EXISTING);
                logStarted = false;
            }
            String header = logStarted ? "" : System.currentTimeMillis()
                    + " REVEAL_LOG_VERSION=4 single_pulse=true max_hold_ms=200 max_hold_ticks=4 fallback_enabled=true\n";
            Files.writeString(LOG_PATH, header + System.currentTimeMillis() + " " + message + "\n",
                    StandardOpenOption.CREATE, StandardOpenOption.APPEND);
            logStarted = true;
        } catch (Exception error) {
            if (!logFailureReported) {
                LOGGER.warn("Unable to write dialogue reveal diagnostics to {}", LOG_PATH, error);
                logFailureReported = true;
            }
        }
    }

    private static final class Snapshot {
        private final StringBuilder body = new StringBuilder();
        private final StringBuilder speaker = new StringBuilder();
        private boolean choices;
        private boolean typing;
        private boolean ready;
    }
}
